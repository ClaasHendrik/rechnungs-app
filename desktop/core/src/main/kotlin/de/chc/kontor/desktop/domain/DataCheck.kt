package de.chc.kontor.desktop.domain

import de.chc.kontor.desktop.changes.CustomerForm
import de.chc.kontor.desktop.changes.Pending
import de.chc.kontor.desktop.stand.Stand
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.InvoiceNumbers
import de.chc.rechnung.domain.Validation
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/**
 * Verwaltung „Prüfen“: everything in a Stand that needs a look, in one list. Read-only – fixing happens in the
 * screens (and reaches the tablet as a change file). Nothing here blocks anything; [Level.WARNING] is worth doing soon,
 * [Level.HINT] whenever convenient.
 */
object DataCheck {
    enum class Level { WARNING, HINT }
    enum class Area(val label: String) { CUSTOMERS("Kunden"), INVOICES("Rechnungen"), RECEIPTS("Belege"), DATA("Daten"), SYNC("Abgleich") }

    /** [customerIds]: the record(s) to jump to; a duplicate finding names two or more. */
    data class Finding(val level: Level, val area: Area, val text: String, val customerIds: List<Long> = emptyList(), val invoiceId: Long? = null)

    const val UNSENT_AFTER_DAYS = 3L

    fun run(stand: Stand, pending: Pending? = null, now: LocalDateTime = LocalDateTime.now()): List<Finding> {
        val d = stand.data
        val out = mutableListOf<Finding>()
        val today = now.toLocalDate()

        // ---- customers
        for (c in d.customers.sortedBy { it.name.lowercase() }) {
            val f = CustomerForm.of(c)
            val ids = listOf(c.id)
            if (c.isDraft) { out += Finding(Level.HINT, Area.CUSTOMERS, "${c.name}: Entwurf – noch unvollständig (${f.missing().joinToString(", ").ifBlank { "bitte prüfen" }}).", ids); continue }
            if (c.name.isBlank()) out += Finding(Level.WARNING, Area.CUSTOMERS, "Kunde ohne Namen (Nr. ${c.customerNumber ?: c.id}).", ids)
            f.missing().takeIf { it.isNotEmpty() }?.let { out += Finding(Level.WARNING, Area.CUSTOMERS, "${c.name}: es fehlt ${it.joinToString(", ")}.", ids) }
            f.postalError()?.let { out += Finding(Level.WARNING, Area.CUSTOMERS, "${c.name}: PLZ – $it", ids) }
                ?: f.postalProblem()?.let { out += Finding(Level.WARNING, Area.CUSTOMERS, "${c.name}: $it", ids) }
            Validation.emailWarning(c.email)?.let { out += Finding(Level.HINT, Area.CUSTOMERS, "${c.name}: $it („${c.email}“).", ids) }
            Validation.phoneWarning(c.phone)?.let { out += Finding(Level.HINT, Area.CUSTOMERS, "${c.name}: $it („${c.phone}“).", ids) }
            if (c.customerNumber.isNullOrBlank()) out += Finding(Level.HINT, Area.CUSTOMERS, "${c.name}: keine Kundennummer.", ids)
        }
        for (g in Duplicates.groups(d.customers)) out += Finding(Level.HINT, Area.CUSTOMERS,
            "Möglicherweise doppelt: " + g.customers.joinToString(" / ") { it.name + (it.customerNumber?.let { n -> " ($n)" } ?: "") } + " – " + g.reason + ".",
            g.customers.map { it.id })
        d.customers.filter { !it.customerNumber.isNullOrBlank() }.groupBy { it.customerNumber }.filter { it.value.size > 1 }.forEach { (n, cs) ->
            out += Finding(Level.WARNING, Area.CUSTOMERS, "Kundennummer $n ist mehrfach vergeben: ${cs.joinToString(", ") { it.name }}.", cs.map { it.id })
        }

        // ---- invoice numbers (all years; the tablet's handover check only looks at the export period)
        val issued = d.invoices.filter { it.status != InvoiceStatus.DRAFT && !it.isImported && it.invoiceSeq != null }
        for ((key, group) in issued.groupBy { (it.invoiceYear ?: 0) to it.numberSeries }.toSortedMap(compareBy({ it.first }, { it.second }))) {
            val (year, series) = key
            val seqs = group.mapNotNull { it.invoiceSeq }.toSortedSet()
            val missing = (seqs.first()..seqs.last()).filter { it !in seqs }
            if (missing.isNotEmpty()) out += Finding(Level.WARNING, Area.INVOICES,
                "Lücke in der Rechnungsnummernfolge $year: " + missing.take(5).joinToString(", ") { InvoiceNumbers.format(year, it, series) } +
                    (if (missing.size > 5) " …" else "") + " fehlt. Bitte mit dem Steuerberater klären.")
        }
        val oldDrafts = d.invoices.filter { it.status == InvoiceStatus.DRAFT && !it.isImported && it.invoiceDate.isBefore(today.minusDays(30)) }
        if (oldDrafts.isNotEmpty()) out += Finding(Level.HINT, Area.INVOICES, "${oldDrafts.size} Rechnungsentwurf/-entwürfe älter als 30 Tage – abschließen oder löschen (am Tablet).")

        // ---- orphans (should never happen; a sign of a damaged or hand-edited database)
        val customerIds = d.customers.map { it.id }.toSet()
        val invoiceIds = d.invoices.map { it.id }.toSet()
        val orphanDocs = d.invoices.count { it.customerId !in customerIds } + d.offers.count { it.customerId !in customerIds } + d.orders.count { it.customerId !in customerIds }
        if (orphanDocs > 0) out += Finding(Level.WARNING, Area.DATA, "$orphanDocs Rechnung(en)/Angebot(e)/Auftrag/Aufträge verweisen auf einen Kunden, den es nicht mehr gibt.")
        val orphanRows = d.payments.count { it.invoiceId !in invoiceIds } + d.invoiceItems.count { it.invoiceId !in invoiceIds }
        if (orphanRows > 0) out += Finding(Level.WARNING, Area.DATA, "$orphanRows Zahlung(en)/Position(en) gehören zu keiner Rechnung mehr.")

        // ---- receipts
        val noPhoto = d.expenses.filter { it.fileName == null || stand.file("belege/${it.fileName}") == null && stand.file(it.fileName!!) == null }
        if (noPhoto.isNotEmpty()) out += Finding(Level.HINT, Area.RECEIPTS, "${noPhoto.size} Beleg(e) ohne Foto/Datei.")
        val lastFinished = today.withDayOfMonth(1).minusDays(1)
        val firstUse = (d.expenses.map { it.date } + d.invoices.map { it.invoiceDate }).minOrNull()
        if (firstUse != null && !lastFinished.isBefore(firstUse)) {
            val from = maxOf(YearMonth.from(firstUse).atDay(1), lastFinished.minusMonths(11).withDayOfMonth(1))
            val missing = Belege.monthsWithoutStatement(d.statements, from, lastFinished)
            if (missing.isNotEmpty()) out += Finding(Level.HINT, Area.RECEIPTS, "Kontoauszug fehlt für ${missing.joinToString(", ") { Belege.monthLabel(it) }}.")
        }

        // ---- sync
        stand.ageDays(now)?.takeIf { it > Stand.OLD_AFTER_DAYS }?.let {
            out += Finding(Level.WARNING, Area.SYNC, "Der Stand ist $it Tage alt. Bitte am Tablet „Für den PC bereitstellen“ und neu öffnen.")
        }
        pending?.records?.filter { it.sentIn == null }?.minOfOrNull { it.at }?.let { oldest ->
            val days = java.time.Duration.between(java.time.Instant.ofEpochMilli(oldest), now.atZone(java.time.ZoneId.systemDefault()).toInstant()).toDays()
            if (days >= UNSENT_AFTER_DAYS) out += Finding(Level.WARNING, Area.SYNC, "Änderungen vom PC warten seit $days Tagen – bitte als Datei speichern und am Tablet einspielen.")
        }
        return out.sortedWith(compareBy({ it.level }, { it.area }))
    }
}

/** Likely duplicate customers (Verwaltung: merge). Deliberately cautious: a hint, never an automatic action. */
object Duplicates {
    data class Group(val customers: List<Customer>, val reason: String)

    private val legal = Regex("""\b(gmbh|ug|ag|kg|ohg|gbr|e\.?\s?k\.?|e\.?\s?v\.?|mbh|co|haftungsbeschränkt)\b""")

    /** "Gasthaus Linde GmbH" → "gasthaus linde"; umlauts folded (ä → ae), punctuation dropped. */
    fun nameKey(name: String): String {
        val folded = name.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        val plain = Normalizer.normalize(folded, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        return plain.replace(legal, " ").replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")
    }

    fun phoneKey(phone: String): String = phone.filter { it.isDigit() }.let { if (it.length >= 6) it.takeLast(8) else "" }

    private fun addressKey(c: Customer) = if (c.street.isBlank() || c.postalCode.isBlank()) "" else
        nameKey(c.street) + "|" + c.houseNumber.trim().lowercase() + "|" + c.postalCode.trim()

    /** Why [a] and [b] look like the same customer, or null. */
    fun reason(a: Customer, b: Customer): String? = when {
        nameKey(a.name).isNotEmpty() && nameKey(a.name) == nameKey(b.name) -> "gleicher Name"
        a.email.isNotBlank() && a.email.trim().equals(b.email.trim(), ignoreCase = true) -> "gleiche E-Mail"
        phoneKey(a.phone).isNotEmpty() && phoneKey(a.phone) == phoneKey(b.phone) -> "gleiche Telefonnummer"
        addressKey(a).isNotEmpty() && addressKey(a) == addressKey(b) &&
            nameKey(a.name).split(' ').toSet().intersect(nameKey(b.name).split(' ').toSet()).any { it.length > 2 } -> "gleiche Adresse, ähnlicher Name"
        else -> null
    }

    fun groups(customers: List<Customer>): List<Group> {
        val parent = HashMap<Long, Long>()
        fun find(x: Long): Long = parent[x]?.takeIf { it != x }?.let { find(it).also { r -> parent[x] = r } } ?: x
        val reasons = HashMap<Pair<Long, Long>, String>()
        for (i in customers.indices) for (j in i + 1 until customers.size) {
            val r = reason(customers[i], customers[j]) ?: continue
            reasons[customers[i].id to customers[j].id] = r
            parent[find(customers[j].id)] = find(customers[i].id)
        }
        return customers.groupBy { find(it.id) }.values.filter { it.size > 1 }.map { g ->
            val ids = g.map { it.id }.toSet()
            Group(g, reasons.filterKeys { it.first in ids }.values.distinct().joinToString(", "))
        }
    }

    /** Existing customers [c] (not yet stored) would duplicate. */
    fun matches(c: Customer, existing: List<Customer>): List<Pair<Customer, String>> =
        existing.mapNotNull { e -> reason(c, e)?.let { e to it } }
}
