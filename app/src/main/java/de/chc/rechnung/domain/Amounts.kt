package de.chc.rechnung.domain

import java.text.NumberFormat
import java.util.Locale

/**
 * One way to read amounts and quantities typed by the user (D27), used by
 * every number field:
 * - a comma is the decimal mark ("12,5" = 12.5),
 * - a dot followed by exactly three digits is a thousands separator
 *   ("1.250" = 1250, "1.234,50" = 1234.5),
 * - any other dot is a decimal mark ("12.5" = 12.5, as typed on many keyboards),
 * - spaces and "€" are ignored.
 * Output is always German format, independent of the device setting.
 */
object Amounts {
    /**
     * The largest amount or quantity the app takes: one billion, far above anything a small business writes. It keeps out
     * what is no usable number any more ("1e999" reads as infinity), because sums, lists and printing fail on it later.
     */
    const val LIMIT = 1_000_000_000.0

    /** False for infinity, "not a number" and anything beyond [LIMIT]. */
    fun isPlausible(value: Double): Boolean = kotlin.math.abs(value) <= LIMIT

    /** A number as another app or a file sends it ("12.5", also "12,5"); null when it is none or not [isPlausible]. */
    fun fromWire(text: String?): Double? = text?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf(::isPlausible)

    /** True when [text] is a number, but not [isPlausible]. The caller can say so; it must not count as "nothing entered". */
    fun isAbsurd(text: String?): Boolean = text?.trim()?.replace(',', '.')?.toDoubleOrNull()?.let { !isPlausible(it) } == true

    /** What the user reads then: "Die Menge kann nicht stimmen. …". */
    fun absurdMessage(what: String): String = "$what kann nicht stimmen. Bitte prüfen Sie die Zahl."

    private val thousandsOnly = Regex("""-?\d{1,3}(\.\d{3})+""")

    fun parse(text: String): Double? = typed(text)?.takeIf(::isPlausible)

    /** True when the user typed a number, but not [isPlausible]: the field then says [absurdMessage] instead of asking for a number. */
    fun isAbsurdInput(text: String): Boolean = typed(text)?.let { !isPlausible(it) } == true

    private fun typed(text: String): Double? {
        var t = text.trim().replace("€", "").replace(" ", "").replace(" ", "")
        if (t.isEmpty()) return null
        t = when {
            t.contains(',') -> t.replace(".", "").replace(",", ".")
            thousandsOnly.matches(t) -> t.replace(".", "")
            else -> t
        }
        return t.toDoubleOrNull()
    }

    fun parseOrZero(text: String): Double = parse(text) ?: 0.0

    private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
    private val plain = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 3 }

    fun euro(value: Double): String = eur.format(value)
    fun number(value: Double): String = plain.format(value)

    /**
     * "= 1.250,00 €" under a field when the typed text could be misread
     * (contains a dot or more than one separator); null when it is obvious.
     */
    fun recognisedHint(text: String, asEuro: Boolean): String? {
        val t = text.trim()
        if (!t.contains('.')) return null
        val v = parse(t) ?: return null
        return "= " + if (asEuro) euro(v) else number(v)
    }
}
