package de.chc.rechnung.ausgang

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Which receipt or supplier invoice does an outgoing bank payment belong to (M2, 23.12.2026)? Plain functions, no
 * database: the caller hands in the payments and documents, the user confirms every match. When in doubt there is no
 * suggestion, because a wrong one costs the user money. Rules and reasons:
 * CHC-KON-Zahlungsausgaenge-261223-v1.md in the storage area.
 */
object OutgoingMatch {

    enum class Kind { EXPENSE, RECEIVED_INVOICE }

    /** An outgoing payment. [cents] is what left the account, as a positive number. */
    data class Payment(val id: Long, val date: LocalDate, val cents: Long, val payee: String, val iban: String = "", val reference: String = "")

    /**
     * A receipt or supplier invoice. [paidCents] = payments already linked to it. [knownIbans] = accounts the user paid
     * this supplier on before. [suggestable] = false keeps it out of the suggestions (paid in cash or privately, credit
     * note, other currency).
     */
    data class Doc(
        val kind: Kind, val id: Long, val party: String, val number: String, val date: LocalDate?, val cents: Long,
        val paidCents: Long = 0, val knownIbans: Set<String> = emptySet(), val suggestable: Boolean = true,
    ) {
        val openCents: Long get() = cents - paidCents
    }

    enum class Rule { NUMBER_AND_AMOUNT, NUMBER_ONLY, AMOUNT_AND_PARTY, AMOUNT_AND_DATE }

    sealed interface Result {
        data class Suggestion(val doc: Doc, val rule: Rule) : Result
        /** Several documents fit equally well: the user chooses, [docs] first. */
        data class Several(val docs: List<Doc>) : Result
        data object None : Result
    }

    /** Euro amount of the database (Double) in cents. */
    fun cents(amount: Double): Long = Math.round(amount * 100)

    private const val EARLIEST_EXPENSE_DAYS = 60L
    private const val EARLIEST_INVOICE_DAYS = 120L
    /** A document may be dated a little after the payment (prepayment, late invoice). */
    private const val LATEST_DAYS = 10L
    private const val DATE_ONLY_DAYS = 7L
    /** Same amount from the same supplier (monthly bills): the nearest must be nearer by this much. */
    private const val CLEARLY_NEARER_DAYS = 14L
    private const val SAFE_NUMBER_LENGTH = 6

    /**
     * One result per payment id. The payments are looked at together, so one document is not suggested for two payments
     * that fit it equally.
     */
    fun suggestAll(payments: List<Payment>, docs: List<Doc>): Map<Long, Result> {
        val open = Open(docs.filter { it.suggestable && it.openCents > 0 })
        val first = payments.associate { it.id to suggest(it, open) }
        val byId = payments.associateBy { it.id }
        // The document's number names it, so several payments (instalments) may point to it. Without a number only one can be right.
        val claims = first.entries.mapNotNull { (id, r) ->
            (r as? Result.Suggestion)?.takeIf { it.rule == Rule.AMOUNT_AND_PARTY || it.rule == Rule.AMOUNT_AND_DATE }?.let { id to it }
        }.groupBy({ it.second.doc.kind to it.second.doc.id }, { it.first to it.second })
        val namedExactly = first.values.mapNotNull { r -> (r as? Result.Suggestion)?.takeIf { it.rule == Rule.NUMBER_AND_AMOUNT }?.doc?.let { it.kind to it.id } }.toSet()
        val out = first.toMutableMap()
        for ((doc, list) in claims) {
            val keep: Long? = when {
                doc in namedExactly -> null
                list.size == 1 -> list.single().first
                else -> {
                    val byParty = list.filter { it.second.rule == Rule.AMOUNT_AND_PARTY }
                    clearlyNearest(byParty) { (id, s) -> distance(byId.getValue(id), s.doc) }?.first
                }
            }
            for ((id, s) in list) if (id != keep) out[id] = Result.Several(listOf(s.doc))
        }
        return out
    }

    /** Documents with money still to pay, prepared once: ten years of payments and receipts are compared in one go. */
    private class Open(docs: List<Doc>) {
        val numbered: List<Triple<Doc, String, Regex>> = docs.mapNotNull { d -> numberPattern(d.number)?.let { Triple(d, compact(d.number), it) } }
        val byAmount: Map<Long, List<Doc>> = docs.groupBy { it.openCents }
    }

    private fun suggest(p: Payment, open: Open): Result {
        if (p.cents <= 0) return Result.None

        // A and B: the document's number is in the reference.
        val reference = p.reference.lowercase()
        val squeezed = compact(p.reference)
        val named = open.numbered.filter { (d, number, pattern) ->
            squeezed.contains(number) && pattern.containsMatchIn(reference) &&
                (d.openCents == p.cents || (number.length >= SAFE_NUMBER_LENGTH && pattern.findAll(reference).any { !writtenAsDate(it.value) }) || partyFits(p, d))
        }.map { it.first }
        if (named.isNotEmpty()) {
            val exact = named.filter { it.openCents == p.cents }
            val best = exact.ifEmpty { named }
            val rule = if (exact.isNotEmpty()) Rule.NUMBER_AND_AMOUNT else Rule.NUMBER_ONLY
            best.singleOrNull()?.let { return Result.Suggestion(it, rule) }
            // Two suppliers can use the same number: the name decides.
            best.filter { partyFits(p, it) }.singleOrNull()?.let { return Result.Suggestion(it, rule) }
            return Result.Several(best)
        }

        val sameAmount = open.byAmount[p.cents].orEmpty().filter { inWindow(p, it) }

        // C: same amount and the payee is the supplier.
        val fitting = sameAmount.filter { partyFits(p, it) }
        if (fitting.isNotEmpty()) {
            clearlyNearest(fitting) { distance(p, it) }?.let { return Result.Suggestion(it, Rule.AMOUNT_AND_PARTY) }
            return Result.Several(fitting.sortedBy { distance(p, it) })
        }

        // D: same amount within a few days, but the name says nothing (card payments).
        val near = sameAmount.filter { d -> d.date != null && ChronoUnit.DAYS.between(d.date, p.date) in 0..DATE_ONLY_DAYS }
        return when (near.size) {
            0 -> Result.None
            1 -> Result.Suggestion(near.single(), Rule.AMOUNT_AND_DATE)
            else -> Result.Several(near.sortedBy { distance(p, it) })
        }
    }

    private fun <T> clearlyNearest(items: List<T>, days: (T) -> Long): T? {
        val sorted = items.sortedBy(days)
        if (sorted.size == 1) return sorted.single()
        if (sorted.isEmpty()) return null
        return sorted[0].takeIf { days(sorted[1]) - days(sorted[0]) >= CLEARLY_NEARER_DAYS }
    }

    /** Days between document and payment; a document without a date counts as far away. */
    private fun distance(p: Payment, d: Doc): Long = d.date?.let { abs(ChronoUnit.DAYS.between(it, p.date)) } ?: EARLIEST_INVOICE_DAYS

    private fun inWindow(p: Payment, d: Doc): Boolean {
        val date = d.date ?: return true
        val earliest = if (d.kind == Kind.EXPENSE) EARLIEST_EXPENSE_DAYS else EARLIEST_INVOICE_DAYS
        return ChronoUnit.DAYS.between(date, p.date) in -LATEST_DAYS..earliest
    }

    // ------------------------------------------------------------------ document number

    private fun compact(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /**
     * True when [reference] names the document [number]. Banks break and respace references, so separators inside the
     * number don't matter („RE-2026 0815“ = „RE 2026-0815“). It must not be a piece of a longer number or word.
     */
    fun namesNumber(reference: String, number: String): Boolean = numberPattern(number)?.containsMatchIn(reference.lowercase()) ?: false

    /** Null for a number too short or without a digit: it proves nothing. */
    private fun numberPattern(number: String): Regex? {
        val n = compact(number)
        if (n.length < 4 || n.none { it.isDigit() }) return null
        val body = n.map { Regex.escape(it.toString()) }.joinToString("[^\\p{L}\\p{N}]*")
        val before = if (n.first().isDigit()) "(?<!\\p{N})" else "(?<!\\p{L})"
        val after = if (n.last().isDigit()) "(?!\\p{N})" else "(?!\\p{L})"
        return Regex(before + body + after)
    }

    /**
     * „Lohn 2026-12“ or „Miete vom 05.12.2026“ would name the invoices 202612 and 05122026. Small suppliers do number by
     * date, so text that reads as a month or a date proves nothing alone; the amount or the name has to fit too. The way it
     * is written counts: „2026-08-15“ is a date, „2026-0815“ is not.
     */
    private fun writtenAsDate(text: String): Boolean = DATES.any { it.matches(text) }

    private val DATES: List<Regex> = run {
        val sep = "[^\\p{L}\\p{N}]+"; val y = "(19|20)\\d\\d"; val m = "(0[1-9]|1[0-2])"; val d = "(0[1-9]|[12]\\d|3[01])"
        // Six digits in a row with a two-digit year are far more often a number than a date.
        listOf("$y$m", "$y$sep$m", "$m$y", "$m$sep$y", "$y$m$d", "$y$sep$m$sep$d", "$d$m$y", "$d$sep$m$sep$y",
            "$d$sep$m$sep\\d\\d", "\\d\\d$sep$m$sep$d").map(::Regex)
    }

    // ------------------------------------------------------------------ supplier name

    /** Legal forms and words that many suppliers share; they never prove that a name fits. „test“ marks practice data. */
    private val GENERAL_WORDS = setOf(
        "gmbh", "mbh", "gbr", "ohg", "kgaa", "haftungsbeschränkt", "inh", "inhaber", "und", "der", "die", "das", "von", "für", "the", "and",
        "test", "tankstelle", "baumarkt", "supermarkt", "markt", "handel", "handels", "service", "firma", "filiale", "deutschland",
        "germany", "international", "gruppe", "group", "vertrieb", "vertriebs", "gesellschaft", "online", "shop", "stadt", "herr", "frau",
        "rechnung", "zahlung", "lastschrift", "überweisung", "kartenzahlung",
    )

    private val generalWords by lazy { GENERAL_WORDS.flatMap(::words).toSet() }

    private fun words(s: String): List<String> =
        s.lowercase().replace("ae", "ä").replace("oe", "ö").replace("ue", "ü").split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    /** The payee's account was paid for this supplier before, or a distinctive word of the supplier's name appears. */
    fun partyFits(p: Payment, d: Doc): Boolean {
        val iban = compact(p.iban)
        if (iban.isNotEmpty() && d.knownIbans.any { compact(it) == iban }) return true
        val name = words(d.party).filter { w -> w.length >= 3 && w !in generalWords && w.any { it.isLetter() } }
        if (name.isEmpty()) return false
        // Card payments name the shop in the reference. Banks also glue words together („ARALAG“), so a longer word may start one.
        val seen = words(p.payee) + words(p.reference)
        return name.any { w -> seen.any { it == w || (w.length >= 5 && it.startsWith(w)) } }
    }
}
