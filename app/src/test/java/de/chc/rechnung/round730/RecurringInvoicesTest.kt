/* 730 recurring invoices (M12, Claas 10.12.2026). TEST data only. One concern per class (forkEvery = 1). */
package de.chc.rechnung.round730

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.RecurringInvoice
import de.chc.rechnung.domain.BulkPriceChange
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

private fun mask(vararg months: Int) = months.fold(0) { m, i -> m or (1 shl (i - 1)) }

/** Seeds the base data, a TEST customer with a one-line draft, and a plan made from that draft. */
private suspend fun plan(
    interval: RecurringInterval = RecurringInterval.MONTHLY, start: LocalDate = LocalDate.of(2027, 1, 1),
    mask: Int = RecurringInvoice.ALL_MONTHS, end: LocalDate? = null
): Pair<Long, Long> {
    GuideSeed.base(app)
    val cust = GuideSeed.addCustomer(app, Customer(customerNumber = "10730", name = "TEST Wiederkehrend", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
    val source = GuideSeed.draft(app, cust)
    return source to RecurringInvoices.createFromInvoice(app, source, "TEST Brennholz-Abo", interval, start, mask, end)
}

private suspend fun recurringDrafts(planId: Long) =
    app.database.invoiceDao().observeAll().first().filter { it.recurringId == planId }.sortedBy { it.performanceDate }

/** Drafts only once a period has ended; missed periods caught up; a second run creates nothing twice. */
@RunWith(AndroidJUnit4::class)
class RecurringCatchUpTest {
    @Test fun catchesUpEndedPeriodsOnce(): Unit = runBlocking {
        val (_, id) = plan()
        assertTrue("January not over yet", RecurringInvoices.createDue(app, LocalDate.of(2027, 1, 30)).isEmpty())
        val created = RecurringInvoices.createDue(app, LocalDate.of(2027, 4, 10))
        assertEquals("Jan, Feb, Mar", 3, created.size)
        assertTrue("second run", RecurringInvoices.createDue(app, LocalDate.of(2027, 4, 10)).isEmpty())
        val drafts = recurringDrafts(id)
        assertEquals(3, drafts.size)
        assertTrue(drafts.all { it.status == InvoiceStatus.DRAFT && it.invoiceNumber == null })
        assertEquals(LocalDate.of(2027, 2, 1), drafts[1].performanceDate)
        assertEquals(LocalDate.of(2027, 2, 28), drafts[1].performanceEndDate)
        assertEquals(LocalDate.of(2027, 4, 10), drafts[1].invoiceDate)
        assertEquals("one line copied", 1, app.database.invoiceLineItemDao().getForInvoice(drafts[0].id).size)
        assertEquals(LocalDate.of(2027, 4, 1), app.database.recurringInvoiceDao().getById(id)!!.nextPeriodStart)
        assertEquals("März 2027", RecurringInvoices.periodLabel(drafts[2].performanceDate!!, drafts[2].performanceEndDate!!))
        // A recurring draft finalizes like any other; the period stays on it.
        val issued = app.invoiceRepository.finalize(drafts[0].id, LocalDate.of(2027, 4, 10))
        assertEquals(LocalDate.of(2027, 1, 31), app.database.invoiceDao().getById(issued.id)!!.performanceEndDate)
    }
}

/** Months outside the season are skipped; quarters count by their first month; the end date cuts the last period. */
@RunWith(AndroidJUnit4::class)
class RecurringSeasonAndEndTest {
    @Test fun seasonAndEndDate(): Unit = runBlocking {
        val (_, id) = plan(start = LocalDate.of(2027, 1, 1), mask = mask(4, 5, 6, 7, 8, 9, 10), end = LocalDate.of(2027, 6, 15))
        assertEquals("April–Oktober", RecurringInvoices.seasonLabel(mask(4, 5, 6, 7, 8, 9, 10)))
        assertEquals("Oktober–März", RecurringInvoices.seasonLabel(mask(10, 11, 12, 1, 2, 3)))
        assertEquals("Jan., Juli", RecurringInvoices.seasonLabel(mask(1, 7)))
        assertEquals(LocalDate.of(2027, 4, 1) to LocalDate.of(2027, 4, 30), RecurringInvoices.nextBilledPeriod(app.database.recurringInvoiceDao().getById(id)!!))
        RecurringInvoices.createDue(app, LocalDate.of(2028, 1, 1))
        val drafts = recurringDrafts(id)
        assertEquals("April, May, June (cut)", listOf(4, 5, 6), drafts.map { it.performanceDate!!.monthValue })
        assertEquals(LocalDate.of(2027, 6, 15), drafts.last().performanceEndDate)
        assertNull("ended", RecurringInvoices.nextBilledPeriod(app.database.recurringInvoiceDao().getById(id)!!))
    }
}

/** Quarterly periods. */
@RunWith(AndroidJUnit4::class)
class RecurringQuarterlyTest {
    @Test fun quarterly(): Unit = runBlocking {
        val (_, id) = plan(interval = RecurringInterval.QUARTERLY, start = LocalDate.of(2027, 1, 1))
        RecurringInvoices.createDue(app, LocalDate.of(2027, 7, 1))
        val drafts = recurringDrafts(id)
        assertEquals(2, drafts.size)
        assertEquals(LocalDate.of(2027, 6, 30), drafts[1].performanceEndDate)
        assertEquals("01.04.2027 – 30.06.2027", RecurringInvoices.periodLabel(drafts[1].performanceDate!!, drafts[1].performanceEndDate!!))
    }
}

/** Paused plans create nothing; deleting a plan keeps its drafts; a plan copies customer and lines. */
@RunWith(AndroidJUnit4::class)
class RecurringPauseDeleteTest {
    @Test fun pauseAndDelete(): Unit = runBlocking {
        val (source, id) = plan()
        val dao = app.database.recurringInvoiceDao()
        val p = dao.getById(id)!!
        assertEquals(app.database.invoiceDao().getById(source)!!.customerId, p.customerId)
        assertEquals(source, p.createdFromInvoiceId)
        assertEquals(1, dao.linesFor(id).size)
        dao.upsert(p.copy(active = false))
        assertTrue(RecurringInvoices.createDue(app, LocalDate.of(2027, 6, 1)).isEmpty())
        dao.upsert(p.copy(active = true))
        assertEquals(5, RecurringInvoices.createDue(app, LocalDate.of(2027, 6, 1)).size)
        RecurringInvoices.delete(app, dao.getById(id)!!)
        assertNull(dao.getById(id))
        assertEquals("drafts stay", 5, app.database.invoiceDao().observeAll().first().count { it.recurringId == id })
        val log = de.chc.rechnung.domain.ExportLog.entries(app).map { it.action }
        assertTrue(log.toString(), log.containsAll(listOf("Wiederkehrende Rechnung eingerichtet", "Wiederkehrende Entwürfe erstellt", "Wiederkehrende Rechnung gelöscht")))
    }
}

/** Bulk price change: a plan carrying the catalogue price is ticked and updated; a contract price starts unticked. */
@RunWith(AndroidJUnit4::class)
class RecurringBulkPriceTest {
    @Test fun impactAndApply(): Unit = runBlocking {
        val (_, catalogue) = plan()
        val dao = app.database.recurringInvoiceDao()
        val line = dao.linesFor(catalogue).single()
        val product = app.database.productDao().getById(line.sourceProductId!!)!!
        // Second plan with its own (contract) price for the same product.
        val contract = dao.upsert(dao.getById(catalogue)!!.copy(id = 0, name = "TEST Vertragspreis"))
        dao.upsertLines(listOf(line.copy(id = 0, recurringId = contract, unitPriceNet = product.defaultUnitPriceNet - 10)))

        val changes = BulkPriceChange.compute(listOf(product), BulkPriceChange.Mode.PERCENT, BigDecimal("10"), kleinunternehmer = true)
        val impact = BulkPriceChange.recurringImpact(app, changes)
        assertEquals(2, impact.size)
        val own = impact.associate { it.plan.id to it.ownPrice }
        assertFalse(own.getValue(catalogue)); assertTrue(own.getValue(contract))

        // Only the ticked (catalogue) plan is passed on, as the dialog does by default.
        BulkPriceChange.apply(app, changes, "TEST +10 %", impact.filter { !it.ownPrice })
        assertEquals(changes.single().newNet, dao.linesFor(catalogue).single().unitPriceNet, 0.0001)
        assertEquals(product.defaultUnitPriceNet - 10, dao.linesFor(contract).single().unitPriceNet, 0.0001)
    }
}

/** Leistungszeitraum: printed as a range; frozen like the service date once issued. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class RecurringPeriodPrintAndFrozenTest {
    @Test fun periodTextAndGobd(): Unit = runBlocking {
        de.chc.rechnung.domain.IssuedArchive.pdfRenderer = { a, id ->
            val (_, data) = de.chc.rechnung.print.InvoiceRenderDataLoader.load(a, id)!!
            de.chc.rechnung.einvoice.EInvoiceExport.Result(data, "%PDF-TEST".toByteArray(), false)
        }
        val (_, id) = plan()
        val draft = RecurringInvoices.createDue(app, LocalDate.of(2027, 2, 3)).single()
        val (_, data) = de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, draft)!!
        assertEquals("01.01.2027 – 31.01.2027", de.chc.rechnung.print.InvoicePdfRenderer.performanceText(data))
        val issued = app.invoiceRepository.finalize(draft, LocalDate.of(2027, 2, 3))
        try {
            app.database.openHelper.writableDatabase.execSQL("UPDATE invoices SET performanceEndDate = NULL WHERE id = ${issued.id}")
            fail("performanceEndDate must be frozen")
        } catch (e: Exception) {
            assertTrue(e.message, generateSequence<Throwable>(e) { it.cause }.any { it.message.orEmpty().contains("GoBD") })
        }
        // Storno copies the period but is not itself part of the plan.
        val storno = app.invoiceRepository.cancelWithStornoInvoice(issued.id, LocalDate.of(2027, 2, 4))
        val s = app.database.invoiceDao().getById(storno)!!
        assertEquals(LocalDate.of(2027, 1, 31), s.performanceEndDate)
        assertNull(s.recurringId)
        assertEquals(id, app.database.invoiceDao().getById(issued.id)!!.recurringId)
    }
}
