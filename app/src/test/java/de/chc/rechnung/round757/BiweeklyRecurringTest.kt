/* 757 (C15): recurring invoices „alle 2 Wochen“ with the due day on a weekday after the period. TEST data only. */
package de.chc.rechnung.round757

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.DueRule
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.RecurringInvoice
import de.chc.rechnung.domain.DueDates
import de.chc.rechnung.domain.Holidays
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** Periods of 14 days from any start day; the weekday rule looks at the days after the period. */
class BiweeklyRulesTest {
    @Test fun periodsAndDueDays() {
        val start = LocalDate.of(2027, 1, 8)                       // a Friday
        val i = RecurringInterval.BIWEEKLY
        assertEquals(LocalDate.of(2027, 1, 21), RecurringInvoices.periodEnd(start, i))   // Thursday
        assertEquals(LocalDate.of(2027, 1, 22), i.advance(start))
        assertEquals(LocalDate.of(2027, 2, 1), RecurringInterval.MONTHLY.advance(LocalDate.of(2027, 1, 1)))
        val ni = Holidays.Calendar("NI")
        // Period ends on a Thursday → due the following Thursday, never the same day.
        assertEquals(LocalDate.of(2027, 1, 28), DueDates.dueDate(DueRule.WEEKDAY_AFTER, 1, 4, 14, LocalDate.of(2027, 1, 21), LocalDate.of(2027, 1, 21), ni))
        // Ends Tuesday 25 May 2027 → Thursday 27 May; Fronleichnam in Hessen moves it to Friday 28 May.
        val may = LocalDate.of(2027, 5, 25)
        assertEquals(LocalDate.of(2027, 5, 27), DueDates.dueDate(DueRule.WEEKDAY_AFTER, 1, 4, 14, may, may, ni))
        assertEquals(LocalDate.of(2027, 5, 28), DueDates.dueDate(DueRule.WEEKDAY_AFTER, 1, 4, 14, may, may, Holidays.Calendar("HE")))
        assertEquals("am nächsten Donnerstag nach dem Zeitraum", DueDates.describe(DueRule.WEEKDAY_AFTER, 1, 4, 14))
    }

    @Test fun seasonSkipsWholeMonths() {
        // Winter only (Oct–Mar): the next billed two-week period after one starting in April is in October.
        val winter = listOf(10, 11, 12, 1, 2, 3).fold(0) { a, m -> a or (1 shl (m - 1)) }
        val plan = RecurringInvoice(name = "TEST", customerId = 1, templateId = 1, interval = RecurringInterval.BIWEEKLY,
            monthsMask = winter, nextPeriodStart = LocalDate.of(2027, 4, 2))
        val (s, _) = RecurringInvoices.nextBilledPeriod(plan)!!
        assertEquals(10, s.monthValue)
        assertEquals(6, RecurringInvoices.upcoming(plan, 6).size)
    }
}

/** Generator: one draft per finished two-week period, due on the next Thursday. */
@RunWith(AndroidJUnit4::class)
class BiweeklyDraftsTest {
    @Test fun draftsEveryTwoWeeks(): Unit = runBlocking {
        GuideSeed.base(app)
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(federalState = "NI"))
        val cust = GuideSeed.addCustomer(app, Customer(customerNumber = "10757", name = "TEST Zweiwöchentlich", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
        val source = GuideSeed.draft(app, cust)
        val id = RecurringInvoices.createFromInvoice(app, source, "TEST Treppenhaus", RecurringInterval.BIWEEKLY, LocalDate.of(2027, 1, 8),
            RecurringInvoice.ALL_MONTHS, null, DueRule.WEEKDAY_AFTER, 1, 4)
        RecurringInvoices.createDue(app, LocalDate.of(2027, 2, 5))      // 8.1.–21.1. and 22.1.–4.2. have ended
        val d = app.database.invoiceDao().observeAll().first().filter { it.recurringId == id }.sortedBy { it.performanceDate }
        assertEquals(listOf(LocalDate.of(2027, 1, 8), LocalDate.of(2027, 1, 22)), d.map { it.performanceDate })
        assertEquals(listOf(LocalDate.of(2027, 1, 21), LocalDate.of(2027, 2, 4)), d.map { it.performanceEndDate })
        assertEquals(listOf(LocalDate.of(2027, 1, 28), LocalDate.of(2027, 2, 11)), d.map { it.firstDueDate })
        assertEquals(LocalDate.of(2027, 2, 5), app.database.recurringInvoiceDao().getById(id)!!.nextPeriodStart)
        // Nothing twice.
        assertEquals(0, RecurringInvoices.createDue(app, LocalDate.of(2027, 2, 5)).size)
    }
}
