package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regression (found 29.10.2026 by the guide screenshot harness, fixed in 0.6.0-beta.2):
 * saving an *existing* draft again failed with a foreign-key error, because Room's
 * @Upsert returns -1 for an update and saveDraft() used that as the invoice id.
 * Affected: reopening a draft and tapping "Entwurf speichern" or "Abschließen".
 */
@RunWith(AndroidJUnit4::class)
class DraftSaveTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test
    fun savingAnExistingDraftAgainKeepsItsIdAndLines() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customerId, qty = 2.0)

        // Second save of the same draft with changed quantity (what the editor does).
        val (invoice, lines) = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        val again = app.invoiceRepository.saveDraft(invoice, lines.map { it.copy(id = 0, quantity = 3.0) })

        assertEquals(id, again)
        val reloaded = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        assertEquals(1, reloaded.lineItems.size)
        assertEquals(3.0, reloaded.lineItems.single().quantity, 0.0)
        assertEquals(1, app.database.invoiceDao().observeAll().first().size)

        // Finalizing right after the second save works and assigns the first number.
        val finalized = app.invoiceRepository.finalize(id)
        assertEquals(InvoiceStatus.FINALIZED, finalized.status)
        assertEquals("${java.time.LocalDate.now().year}-001", finalized.invoiceNumber)
    }
}
