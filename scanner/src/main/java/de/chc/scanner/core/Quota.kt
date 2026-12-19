package de.chc.scanner.core

import java.time.LocalDate
import java.time.YearMonth

/**
 * M4 (M #28 point 5/6, Verbund design §7): the Scanner's free quota and the 7-day switch-over window. Pure logic; the
 * state is stored by [QuotaStore]. Generosity rule throughout: when in doubt, the user gets the scan.
 *
 * - Free: [PER_MONTH] scans a month. Lists count per page, invoices/receipts per document. A scan counts only once it is
 *   saved (read + PDF); a cancelled scan costs nothing.
 * - Unused scans carry over one month only; the balance never exceeds [MAX_BALANCE].
 * - Unlimited: test builds, a Scanner subscription, or the Scanner bundle in a paid Kontor.
 * - 7-day window: with a paid Kontor installed, the user picks a start day once; for 7 days old own invoices are free.
 *   A later failed check never ends it early.
 */
data class Quota(
    val month: String,            // yyyy-MM the counters belong to
    val used: Int = 0,            // counted this month
    val carry: Int = 0,           // carried over from last month (≤ PER_MONTH)
    val windowStart: String? = null, // ISO date, once chosen
) {
    val allowance: Int get() = minOf(MAX_BALANCE, PER_MONTH + carry)
    val left: Int get() = maxOf(0, allowance - used)

    fun windowEnd(): LocalDate? = windowStart?.let { LocalDate.parse(it).plusDays(WINDOW_DAYS - 1L) }
    fun inWindow(day: LocalDate): Boolean = windowStart?.let { !day.isBefore(LocalDate.parse(it)) && !day.isAfter(windowEnd()) } ?: false
    val windowUsed: Boolean get() = windowStart != null

    /** Moves the counters to [today]'s month: unused scans of the previous month carry over, older ones lapse. */
    fun rollTo(today: LocalDate): Quota {
        val now = YearMonth.from(today)
        val then = YearMonth.parse(month)
        if (!now.isAfter(then)) return this
        val unused = if (then.plusMonths(1) == now) maxOf(0, minOf(PER_MONTH, allowance - used)) else 0
        return copy(month = now.toString(), used = 0, carry = unused)
    }

    /** Counts a saved scan. */
    fun take(cost: Int): Quota = copy(used = used + cost)
    /** Gives scans back (a scan that turned out to be an old invoice inside the window). Never below zero. */
    fun giveBack(cost: Int): Quota = copy(used = maxOf(0, used - cost))

    companion object {
        const val PER_MONTH = 5
        const val MAX_BALANCE = 10
        const val WINDOW_DAYS = 7

        fun fresh(today: LocalDate) = Quota(YearMonth.from(today).toString())

        /** Lists count per page, documents once. */
        fun cost(list: Boolean, pages: Int): Int = if (list) maxOf(1, pages) else 1
    }
}

/** Why the user may scan without counting, if at all. */
enum class Unlimited(val label: String) {
    TEST("Testversion – unbegrenzt scannen"),
    KONTOR("Mit Ihrem Kontor-Paket unbegrenzt"),
    SUBSCRIPTION("Scanner-Abo – unbegrenzt"),
}
