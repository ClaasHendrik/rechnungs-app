/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.HandoverCheck
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 0.9.4 completeness check before the tax-advisor hand-over: drafts, overdue, unpaid received invoices, backup. */
@RunWith(AndroidJUnit4::class)
class HandoverCheckTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun findings(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val today = LocalDate.now()
        val period = TaxAdvisorExport.Period(today.withDayOfMonth(1).minusMonths(1), today.plusDays(1), "test")

        val draft = GuideSeed.draft(app, c)
        val issued = GuideSeed.draft(app, c)
        app.invoiceRepository.finalize(issued)
        ReceivedInvoices.add(app, javaClass.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes(), "re.xml")

        val f = HandoverCheck.check(app, period, today.plusDays(60))
        val texts = f.joinToString("\n") { it.text }
        assertTrue(texts, f.any { it.invoiceId == draft && it.text.contains("noch nicht abgeschlossen") })
        assertTrue(texts, f.any { it.invoiceId == issued && it.text.contains("überfällig") })
        assertTrue(texts, f.any { it.aboutBackup && it.text.contains("keine Datensicherung") })
        // Warnings come first.
        assertTrue(f.first().level == HandoverCheck.Level.WARNING)
        // The sample received invoice is dated 20.11.2026 — only listed if that lies in the period.
        val received = f.any { it.receivedId != null }
        assertTrue(received == !LocalDate.of(2026, 11, 20).isBefore(period.from))
    }
}
