package de.chc.rechnung.domain

/**
 * Invoice number format "YYYY-NNN" (e.g. 2027-001):
 * - the year is the year in which the invoice is finalized,
 * - the running number restarts at 1 every 1 January,
 * - at least three digits; above 999 it simply continues (2027-1000),
 * - sorting always uses year + running number as numbers, never the text.
 *
 * Number series per device (0.6.1, widened 0.9.5): a business with a single
 * device uses the empty series code and keeps "2027-001". With several devices
 * the main device takes "A" and every further device another letter or digit
 * (B–Z, 0–9 without O, I, 1: 33 codes in total), e.g. "2027-B-001"; every series counts on its
 * own, so two devices working offline can never issue the same number.
 * The parser already accepts codes of up to 3 characters, so a larger customer
 * with more than 33 devices needs no data migration (Claas 05.12.2026: clarify
 * with any prospect who needs more devices or a different scheme).
 *
 * Numbers are assigned only when an invoice is finalized (see
 * [InvoiceRepository.finalize]) and are never reused.
 */
object InvoiceNumbers {

    const val MIN_DIGITS = 3

    private val pattern = Regex("""^(\d{4})-(?:([A-Z0-9]{1,3})-)?(\d+)$""")

    /**
     * Series codes offered in the app: "A" (main device when there are several), then B–Z and 0–9 without
     * O, I and 1, which are easily confused with 0 and 1 / I on paper (Claas 05.12.2026): 33 codes.
     * Numbers already issued with another code are still read back by [parse] / [seriesOf].
     */
    val SERIES_CODES: List<String> = (('A'..'Z') + ('0'..'9')).filter { it !in setOf('O', 'I', '1') }.map { it.toString() }

    /** Allowed series codes: empty (only device) or one of [SERIES_CODES]. */
    fun isValidSeries(code: String): Boolean = code.isEmpty() || code in SERIES_CODES

    fun format(year: Int, sequence: Int, series: String = ""): String =
        "$year-" + (if (series.isEmpty()) "" else "$series-") + sequence.toString().padStart(MIN_DIGITS, '0')

    /** (year, running number) for a number in the YYYY-[X-]N… format, else null (e.g. imported "Alt …" numbers). */
    fun parse(number: String?): Pair<Int, Int>? {
        val m = pattern.matchEntire(number?.trim() ?: return null) ?: return null
        val year = m.groupValues[1].toInt()
        val seq = m.groupValues[3].toIntOrNull() ?: return null
        return year to seq
    }

    /** Series code of a number ("" for the main device or other formats). */
    fun seriesOf(number: String?): String = pattern.matchEntire(number?.trim().orEmpty())?.groupValues?.get(2).orEmpty()

    /**
     * Short form for narrow fields on paper forms: "27-001" (or "27-B-001"). Falls back to the
     * full text for numbers that are not in the YYYY-NNN format.
     */
    fun compact(number: String): String {
        val (year, seq) = parse(number) ?: return number
        val series = seriesOf(number)
        return "%02d-".format(year % 100) + (if (series.isEmpty()) "" else "$series-") + seq.toString().padStart(MIN_DIGITS, '0')
    }

    /**
     * Running number only ("001", or "B-001"), for paper forms that have the year pre-printed. Numbers in a
     * user-chosen format without the plain "YYYY-…" shape (prefix, no year, other separator) are printed in full.
     */
    fun runningPart(number: String): String {
        if (parse(number) == null) return number
        val series = seriesOf(number)
        val seq = number.substringAfterLast('-')
        return if (series.isEmpty()) seq else "$series-$seq"
    }

    /**
     * Next running number for [year]: one above the highest number already
     * issued in that year, but never below [floor] (the counter kept in the
     * settings, which protects numbers issued after a restored backup).
     */
    fun nextSequence(maxIssuedInYear: Int?, floor: Int): Int = maxOf((maxIssuedInYear ?: 0) + 1, floor, 1)
}
