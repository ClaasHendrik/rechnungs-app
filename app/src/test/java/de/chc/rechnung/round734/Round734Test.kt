/* 734: due day + holidays (C13), double-billing guard (D5), „Endpreise (brutto)“ (D6). TEST data only. One concern per class. */
package de.chc.rechnung.round734

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.DueRule
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.RecurringInvoice
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.DueDates
import de.chc.rechnung.domain.Holidays
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

private suspend fun plan(start: LocalDate, rule: DueRule = DueRule.DAY_OF_MONTH, day: Int = 1, weekday: Int = 4): Long {
    GuideSeed.base(app)
    val cust = GuideSeed.addCustomer(app, Customer(customerNumber = "10734", name = "TEST Wiederkehrend", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
    val source = GuideSeed.draft(app, cust)
    return RecurringInvoices.createFromInvoice(app, source, "TEST Reinigung", RecurringInterval.MONTHLY, start, RecurringInvoice.ALL_MONTHS, null, rule, day, weekday)
}

private suspend fun drafts(planId: Long) =
    app.database.invoiceDao().observeAll().first().filter { it.recurringId == planId }.sortedBy { it.performanceDate }

/** Holiday table: Easter, moving feasts, state differences and the three town-level switches. */
class HolidaysTest {
    @Test fun calendar() {
        assertEquals(LocalDate.of(2027, 3, 28), Holidays.easter(2027))
        assertEquals(LocalDate.of(2026, 4, 5), Holidays.easter(2026))
        val he = Holidays.Calendar("HE")
        val ni = Holidays.Calendar("NI")
        assertTrue("Fronleichnam HE", Holidays.isHoliday(LocalDate.of(2027, 5, 27), he))
        assertFalse("not NI", Holidays.isHoliday(LocalDate.of(2027, 5, 27), ni))
        assertTrue("Reformationstag NI", Holidays.isHoliday(LocalDate.of(2027, 10, 31), ni))
        assertEquals(LocalDate.of(2026, 11, 18), Holidays.bussUndBettag(2026))
        assertTrue(Holidays.isHoliday(LocalDate.of(2026, 11, 18), Holidays.Calendar("SN")))
        assertTrue("Frauentag BE", Holidays.isHoliday(LocalDate.of(2027, 3, 8), Holidays.Calendar("BE")))
        // Town-level switches.
        assertTrue("Mariä Himmelfahrt BY default", Holidays.isHoliday(LocalDate.of(2027, 8, 15), Holidays.Calendar("BY")))
        assertFalse("switched off", Holidays.isHoliday(LocalDate.of(2027, 8, 15), Holidays.Calendar("BY", mariaeHimmelfahrt = false)))
        assertFalse("Augsburg off", Holidays.isHoliday(LocalDate.of(2027, 8, 9), Holidays.Calendar("BY")))
        assertTrue("Augsburg on", Holidays.isHoliday(LocalDate.of(2026, 8, 8), Holidays.Calendar("BY", augsburg = true)))
        assertFalse("Fronleichnam TH off", Holidays.isHoliday(LocalDate.of(2027, 5, 27), Holidays.Calendar("TH")))
        assertTrue("Fronleichnam TH on", Holidays.isHoliday(LocalDate.of(2027, 5, 27), Holidays.Calendar("TH", fronleichnamLocal = true)))
        assertFalse("Heiligabend is no holiday", Holidays.isHoliday(LocalDate.of(2027, 12, 24), Holidays.Calendar("BY")))
        // Nationwide only when no state is chosen.
        assertTrue(Holidays.isHoliday(LocalDate.of(2027, 1, 1), Holidays.Calendar("")))
        assertFalse(Holidays.isHoliday(LocalDate.of(2027, 1, 6), Holidays.Calendar("")))
    }
}

/** Due rules: 1st of the following month (moved past weekends/holidays), fixed day, nth/last weekday. */
class DueRulesTest {
    @Test fun rules() {
        val he = Holidays.Calendar("HE")
        val dec = LocalDate.of(2026, 12, 31)
        // 1 Jan 2027 is a holiday (Friday) → Monday 4 Jan.
        assertEquals(LocalDate.of(2027, 1, 4), DueDates.dueDate(DueRule.DAY_OF_MONTH, 1, 4, 14, dec, dec, he))
        assertEquals(LocalDate.of(2027, 1, 12), DueDates.dueDate(DueRule.DAY_OF_MONTH, 12, 4, 14, dec, dec, he))
        // Day 31 in February = last day (28 Feb 2027 is a Sunday → Monday 1 March).
        assertEquals(LocalDate.of(2027, 3, 1), DueDates.dueDate(DueRule.DAY_OF_MONTH, 31, 4, 14, LocalDate.of(2027, 1, 31), dec, he))
        assertEquals(LocalDate.of(2027, 1, 14), DueDates.dueDate(DueRule.NTH_WEEKDAY, 2, 4, 14, dec, dec, he))
        assertEquals(LocalDate.of(2027, 1, 29), DueDates.dueDate(DueRule.NTH_WEEKDAY, 5, 5, 14, dec, dec, he))
        // 4th Thursday of May 2027 = Fronleichnam in Hessen → Friday; in Niedersachsen it stays.
        val april = LocalDate.of(2027, 4, 30)
        assertEquals(LocalDate.of(2027, 5, 28), DueDates.dueDate(DueRule.NTH_WEEKDAY, 4, 4, 14, april, april, he))
        assertEquals(LocalDate.of(2027, 5, 27), DueDates.dueDate(DueRule.NTH_WEEKDAY, 4, 4, 14, april, april, Holidays.Calendar("NI")))
        // Payment term: invoice date + days, no shift (unchanged 730 behaviour).
        assertEquals(LocalDate.of(2027, 1, 14), DueDates.dueDate(DueRule.PAYMENT_TERM, 1, 4, 14, dec, dec, he))
        assertEquals(LocalDate.of(2027, 1, 29), DueDates.nthWeekday(YearMonth.of(2027, 1), 5, java.time.DayOfWeek.FRIDAY))
        assertEquals("am 2. Donnerstag des Folgemonats", DueDates.describe(DueRule.NTH_WEEKDAY, 2, 4, 14))
        assertEquals("am 1. des Folgemonats", DueDates.describe(DueRule.DAY_OF_MONTH, 1, 4, 14))
    }
}

/** Generator: due dates follow the rule, past ones are reported for the warning, finalizing keeps the fixed date. */
@RunWith(AndroidJUnit4::class)
class RecurringDueDayTest {
    @Test fun dueDayAndPastWarning(): Unit = runBlocking {
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(federalState = "HE"))
        val id = plan(LocalDate.of(2026, 10, 1))
        val p = app.database.recurringInvoiceDao().getById(id)!!
        val today = LocalDate.of(2026, 12, 12)
        val now = RecurringInvoices.immediateDrafts(p, today, Holidays.Calendar("HE"))
        assertEquals("Oct and Nov at once", 2, now.size)
        // 1 Nov 2026 is a Sunday → Monday 2 Nov; 1 Dec 2026 is a Tuesday.
        assertEquals(listOf(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 12, 1)), now.map { it.second })
        RecurringInvoices.createDue(app, today)
        val d = drafts(id)
        assertEquals(listOf(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 12, 1)), d.map { it.firstDueDate })
        assertTrue(d.all { it.fixedDueDate })
        val issued = app.invoiceRepository.finalize(d[1].id, LocalDate.of(2026, 12, 20))
        assertEquals("fixed date kept on finalize", LocalDate.of(2026, 12, 1), app.database.invoiceDao().getById(issued.id)!!.firstDueDate)
        assertEquals(1, RecurringInvoices.upcoming(app.database.recurringInvoiceDao().getById(id)!!, 1).size)
    }
}

/** D5: a period that already has an invoice from the plan is never billed twice; restored data gets a check note. */
@RunWith(AndroidJUnit4::class)
class DoubleBillingGuardTest {
    @Test fun guardAndRestoreNote(): Unit = runBlocking {
        val id = plan(LocalDate.of(2027, 1, 1))
        assertEquals(2, RecurringInvoices.createDue(app, LocalDate.of(2027, 3, 5)).size)
        // As after an older backup: the plan's pointer is back at January although invoices exist.
        val dao = app.database.recurringInvoiceDao()
        dao.upsert(dao.getById(id)!!.copy(nextPeriodStart = LocalDate.of(2027, 1, 1)))
        assertTrue("no second invoice for Jan/Feb", RecurringInvoices.createDue(app, LocalDate.of(2027, 3, 5)).isEmpty())
        assertEquals(2, drafts(id).size)
        // After a restore on 10 April: March (ended before) gets the check note, April (ended after) does not.
        app.settingsRepository.setUiChoice(RecurringInvoices.RESTORED_ON_KEY, "2027-04-10")
        RecurringInvoices.createDue(app, LocalDate.of(2027, 5, 2))
        val all = drafts(id)
        assertEquals(4, all.size)
        assertEquals(RecurringInvoices.RESTORE_NOTE, all[2].internalNote)
        assertEquals("", all[3].internalNote)
    }
}

/** D6: gross prices stay exact to the cent in „Endpreise“ mode; the old net-first rounding shows the 1-cent drift. */
class EndPricesTest {
    private fun line(gross: String, rate: TaxRateType, qty: Double = 1.0, grossPricing: Boolean = true) = InvoiceLineItem(
        invoiceId = 0, position = 0, description = "TEST", quantity = qty, unit = "Stück",
        unitPriceNet = TaxCalculator.unitNetFromGross(BigDecimal(gross), rate, false).toDouble(), taxRateType = rate, grossPricing = grossPricing
    )

    @Test fun exactGross() {
        assertEquals(BigDecimal("45.01"), TaxCalculator.calculateInvoiceTotals(listOf(line("45.00", TaxRateType.STANDARD, grossPricing = false)), false).grossTotal)
        val t = TaxCalculator.calculateInvoiceTotals(listOf(line("45.00", TaxRateType.STANDARD)), false)
        assertEquals(BigDecimal("45.00"), t.grossTotal)
        assertEquals(BigDecimal("37.82"), t.netSubtotal)
        assertEquals(BigDecimal("7.18"), t.taxTotal)
        // Every whole-euro price from 10 to 150 € and the handover's examples, at 19 % and 7 %, also times 3.
        val prices = (10..150).map { "$it.00" } + listOf("24.90", "13.00", "12.99", "0.99")
        for (rate in listOf(TaxRateType.STANDARD, TaxRateType.REDUCED)) for (p in prices) for (q in listOf(1.0, 3.0)) {
            val got = TaxCalculator.calculateInvoiceTotals(listOf(line(p, rate, q)), false)
            assertEquals("$p × $q at ${rate.rate}", BigDecimal(p).multiply(BigDecimal.valueOf(q)).setScale(2), got.grossTotal)
            assertEquals(got.grossTotal, got.netSubtotal + got.taxTotal)
        }
        // Mixed rates and a discount: gross minus 10 %, net and VAT add up.
        val mixed = TaxCalculator.calculateInvoiceTotals(listOf(line("45.00", TaxRateType.STANDARD, 2.0), line("24.90", TaxRateType.REDUCED)), false, 10)
        assertEquals(BigDecimal("103.41"), mixed.grossTotal)
        assertEquals(mixed.grossTotal, mixed.netSubtotal + mixed.taxTotal)
        // Kleinunternehmer: the flag changes nothing.
        assertEquals(BigDecimal("37.82"), TaxCalculator.calculateInvoiceTotals(listOf(line("45.00", TaxRateType.STANDARD)), true).grossTotal)
    }
}
