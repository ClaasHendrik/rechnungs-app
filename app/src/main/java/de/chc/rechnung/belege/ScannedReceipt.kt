package de.chc.rechnung.belege

import de.chc.rechnung.belege.text.DocumentTextSuggestions.Suggestion
import de.chc.rechnung.data.TaxRateType
import de.chc.verbund.ScannerHandover
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.LocalDate

/**
 * The receipt values the user confirmed in the Scanner, checked for Kontor's receipt form (map job 17). They only
 * prefill; nothing is saved from here. Everything comes from another app, so each field is checked on its own and a
 * bad one is simply left out (the PDF reading then fills the gap, as without the Scanner).
 *
 * The values belong to one file: the hand-over activity stores them under the hash of the staged PDF, the form asks
 * for them with the bytes it was given. A different file shared later never picks them up.
 */
data class ScannedReceipt(
    val supplier: String? = null,
    val date: LocalDate? = null,
    val receiptNumber: String? = null,
    val gross: Double? = null,
    /** Set only when the Scanner's tax lines name one rate and add up to [gross]. */
    val rate: TaxRateType? = null,
    /** Gross per rate, set only for two or more rates that add up to [gross]. */
    val perRate: Map<TaxRateType, Double> = emptyMap(),
) {
    val isEmpty: Boolean get() = supplier == null && date == null && receiptNumber == null && gross == null

    /**
     * What a reading of the same file may still suggest: only what was not confirmed. Null = nothing left, no card.
     * A tax split from the reading is kept only if it adds up to the confirmed amount.
     */
    fun rest(reading: Suggestion): Suggestion? {
        if (isEmpty) return reading
        val split = reading.perRate.takeIf { p ->
            p.size >= 2 && perRate.isEmpty() && rate == null && (gross == null || cents(p.values.sum()) == cents(gross))
        }.orEmpty()
        val open = reading.copy(
            supplier = reading.supplier.takeIf { supplier == null },
            date = reading.date.takeIf { date == null },
            receiptNumber = reading.receiptNumber.takeIf { receiptNumber == null },
            // The card counts as empty without an amount, so a split keeps the (equal) confirmed one.
            gross = if (gross == null) reading.gross else gross.takeIf { split.isNotEmpty() },
            perRate = split,
        )
        return open.takeUnless { it.isEmpty }
    }

    companion object {
        private const val MAX_NAME = 100
        private const val MAX_NUMBER = 40
        private val MONEY = Regex("""\d{1,9}(\.\d{1,2})?""")
        private val EARLIEST = LocalDate.of(2000, 1, 1)

        private fun cents(d: Double) = Math.round(d * 100)

        private fun text(s: String?, max: Int): String? = s?.replace(Regex("""[\p{Cc}\p{Cf}\s]+"""), " ")?.trim()
            ?.take(max)?.trim()?.takeIf { it.isNotEmpty() }

        private fun money(s: String?): BigDecimal? = s?.takeIf { MONEY.matches(it) }?.let(::BigDecimal)

        private fun rateOf(s: String): TaxRateType? = when (s) {
            "19" -> TaxRateType.STANDARD; "7" -> TaxRateType.REDUCED; "0" -> TaxRateType.ZERO; else -> null
        }

        /** Null unless [h] is a receipt with at least one usable value. */
        fun from(h: ScannerHandover, today: LocalDate = LocalDate.now()): ScannedReceipt? {
            if (h.art != ScannerHandover.Art.BELEG) return null
            val gross = money(h.gross)?.takeIf { it.signum() > 0 }
            // One entry per rate, its gross from the field or from net + tax.
            val parts = h.vat.mapNotNull { v ->
                val r = rateOf(v.rate) ?: return@mapNotNull null
                val g = money(v.gross) ?: money(v.net)?.let { n -> money(v.vat)?.let(n::add) } ?: return@mapNotNull null
                if (g.signum() > 0) r to g else null
            }
            // The Scanner lets the user correct the amount but not the tax lines: use them only when they still fit.
            val fits = gross != null && parts.size == h.vat.size && parts.isNotEmpty() &&
                parts.map { it.first }.toSet().size == parts.size &&
                parts.fold(BigDecimal.ZERO) { a, p -> a + p.second }.compareTo(gross) == 0
            val result = ScannedReceipt(
                supplier = text(h.party?.name, MAX_NAME),
                date = h.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?.takeIf { !it.isBefore(EARLIEST) && !it.isAfter(today.plusYears(1)) },
                receiptNumber = text(h.number, MAX_NUMBER),
                gross = gross?.toDouble(),
                rate = if (fits && parts.size == 1) parts[0].first else null,
                perRate = if (fits && parts.size >= 2) parts.associate { it.first to it.second.toDouble() } else emptyMap(),
            )
            return result.takeUnless { it.isEmpty }
        }

        private var waiting: Pair<String, ScannedReceipt>? = null

        private fun key(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        /** Called by the hand-over activity with the staged file. A new hand-over replaces the one before. */
        @Synchronized fun remember(file: ByteArray, h: ScannerHandover) {
            waiting = from(h)?.let { key(file) to it }
        }

        /** The confirmed values for exactly this file, once. */
        @Synchronized fun take(file: ByteArray): ScannedReceipt? {
            val (k, v) = waiting ?: return null
            if (k != key(file)) return null
            waiting = null
            return v
        }
    }
}
