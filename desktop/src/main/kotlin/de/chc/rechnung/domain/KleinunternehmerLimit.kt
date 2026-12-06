package de.chc.rechnung.domain

import java.math.BigDecimal
import java.time.LocalDate

/*
 * DESKTOP PORT (D-W2) of app/src/main/java/de/chc/rechnung/domain/KleinunternehmerLimit.kt without
 * `compute(db)` (Room); the desktop computes in StandLogic.limit with the same rule.
 */
object KleinunternehmerLimit {
    val NEXT_YEAR_LIMIT: BigDecimal = BigDecimal("25000")
    val CURRENT_YEAR_LIMIT: BigDecimal = BigDecimal("100000")
    /** From this share of a limit, the Rechnungen list shows a warning too. */
    const val WARN_SHARE = 0.8

    data class Status(val year: Int, val thisYear: BigDecimal, val lastYear: BigDecimal) {
        /** This year's turnover already makes next year ineligible. */
        val nextYearAtRisk get() = thisYear > NEXT_YEAR_LIMIT
        val currentYearExceeded get() = thisYear > CURRENT_YEAR_LIMIT
        val lastYearExceeded get() = lastYear > NEXT_YEAR_LIMIT
        val shareOfNextYearLimit get() = thisYear.toDouble() / NEXT_YEAR_LIMIT.toDouble()
        val warn get() = shareOfNextYearLimit >= WARN_SHARE || lastYearExceeded
    }

    /**
     * Crude projection to 31 December (0.7.2): this year's turnover so far, spread evenly over the
     * days gone by and extended to the whole year. Seasonal businesses (firewood!) will be off -
     * it is a rough second data point, shown only on request. Null in the first 14 days of a year.
     */
    fun projection(status: Status, today: LocalDate = LocalDate.now()): BigDecimal? {
        val day = today.dayOfYear
        if (day < 14) return null
        return status.thisYear.multiply(BigDecimal(today.lengthOfYear())).divide(BigDecimal(day), 0, java.math.RoundingMode.HALF_UP)
    }
}
