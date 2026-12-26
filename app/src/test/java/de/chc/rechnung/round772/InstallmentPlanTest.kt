package de.chc.rechnung.round772

import de.chc.rechnung.data.InstallmentInterval
import de.chc.rechnung.domain.InstallmentPlan
import de.chc.rechnung.domain.PaymentEvaluator
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Instalments: amounts add up to the cent, due dates follow the interval, payments count towards the oldest one first. */
class InstallmentPlanTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun eur(s: String) = BigDecimal(s)
    private val plan = InstallmentPlan.schedule(eur("1000"), 3, InstallmentInterval.MONTHLY, d("2027-01-15"))
    private fun on(day: String, vararg paid: Double) = PaymentEvaluator.evaluateSchedule(eur("1000"), paid.toList(), plan, d(day))

    @Test fun amountsAddUpAndTheRestIsOnTheLast() {
        assertEquals(listOf(eur("333.33"), eur("333.33"), eur("333.34")), plan.map { it.amount })
        for (n in 1..24) {
            val sum = InstallmentPlan.schedule(eur("1234.57"), n, InstallmentInterval.WEEKLY, d("2027-01-15")).fold(BigDecimal.ZERO) { a, i -> a + i.amount }
            assertEquals("$n instalments", 0, sum.compareTo(eur("1234.57")))
        }
    }

    @Test fun dueDatesFollowTheInterval() {
        assertEquals(listOf(d("2027-01-15"), d("2027-02-15"), d("2027-03-15")), plan.map { it.dueDate })
        fun dates(i: InstallmentInterval, first: String) = InstallmentPlan.schedule(eur("90"), 3, i, d(first)).map { it.dueDate }
        assertEquals(listOf(d("2027-01-15"), d("2027-01-22"), d("2027-01-29")), dates(InstallmentInterval.WEEKLY, "2027-01-15"))
        assertEquals(listOf(d("2027-01-15"), d("2027-01-29"), d("2027-02-12")), dates(InstallmentInterval.BIWEEKLY, "2027-01-15"))
        // The end of the month stays the end of the month: February is short, March is not.
        assertEquals(listOf(d("2027-01-31"), d("2027-02-28"), d("2027-03-31")), dates(InstallmentInterval.MONTHLY, "2027-01-31"))
    }

    @Test fun onlyWhatIsPastItsDateIsOverdue() {
        assertFalse("on the due day itself", on("2027-01-15").isOverdue)
        val first = on("2027-01-16")
        assertTrue(first.isOverdue)
        assertEquals(eur("333.33"), first.overdueAmount); assertEquals(eur("1000.00"), first.amountDue)
        val paidOne = on("2027-01-20", 333.33)
        assertFalse(paidOne.isOverdue); assertEquals(d("2027-02-15"), paidOne.dueDate)
        assertEquals(eur("333.33"), on("2027-02-16", 333.33).overdueAmount)
        assertTrue(on("2027-03-16", 333.33, 666.67).isFullyPaid)
    }

    @Test fun moneyCountsTowardsTheOldestFirst() {
        val s = on("2027-02-16", 400.0)
        assertEquals(listOf(true, false, false), s.installments.map { it.isPaid })
        assertEquals(eur("66.67"), s.installments[1].paid)
        assertEquals(eur("266.66"), s.overdueAmount)
        assertEquals(d("2027-02-15"), s.dueDate)
    }
}
