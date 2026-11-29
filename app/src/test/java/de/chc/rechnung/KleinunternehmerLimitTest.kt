/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.KleinunternehmerLimit
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class KleinunternehmerLimitTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun countsIssuedInvoicesPerYearStornoOffsetsDraftsIgnored() = runBlocking {
        GuideSeed.base(app)
        val today = LocalDate.now()
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        // 2 × 110 € = 220 € each (Buche ofenfertig, Abholung; Kleinunternehmer).
        app.invoiceRepository.finalize(GuideSeed.draft(app, customerId, qty = 2.0), today)
        val cancelled = GuideSeed.draft(app, customerId, qty = 2.0)
        app.invoiceRepository.finalize(cancelled, today)
        app.invoiceRepository.cancelWithStornoInvoice(cancelled)
        GuideSeed.draft(app, customerId, qty = 10.0) // draft: not counted
        // Imported pre-app invoice from last year.
        app.database.invoiceDao().upsert(
            Invoice(customerId = customerId, templateId = 1, invoiceNumber = "ALT-1", invoiceDate = today.minusYears(1), status = InvoiceStatus.FINALIZED,
                kleinunternehmerAtIssue = true, isImported = true, importedGrossTotal = 26000.0)
        )

        val s = KleinunternehmerLimit.compute(app.database, today)
        assertEquals(0, BigDecimal("220.00").compareTo(s.thisYear))
        assertEquals(0, BigDecimal("26000.00").compareTo(s.lastYear))
        assertFalse(s.nextYearAtRisk)
        assertTrue(s.lastYearExceeded)
        assertTrue(s.warn)
    }
}
