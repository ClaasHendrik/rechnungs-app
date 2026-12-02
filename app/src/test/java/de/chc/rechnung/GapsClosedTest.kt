/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.DeliveryNotePdfRenderer
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.OfferPdfRenderer
import de.chc.rechnung.print.OfferRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 0.9.3 gap closure: no document may silently drop lines (finalize refuses when the page is full);
 * offers freeze the § 19 status; delivery notes get a gap-free yearly series.
 */
@RunWith(AndroidJUnit4::class)
class GapsClosedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun gaps(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)

        // --- Invoice: more lines than the template's page holds → refused with a clear message, no number used.
        val id = GuideSeed.draft(app, c)
        val inv = app.database.invoiceDao().getById(id)!!
        val template = app.database.invoiceTemplateDao().getById(inv.templateId)!!
        val capacity = InvoicePdfRenderer.lineCapacity(template)
        if (capacity != null) {
            val line = app.database.invoiceLineItemDao().getForInvoice(id).first()
            val many = (0..capacity).map { i -> line.copy(id = 0, position = i, description = "TEST Position ${i + 1}") }
            app.invoiceRepository.saveDraft(inv, many)
            val problem = runCatching { app.invoiceRepository.finalize(id) }.exceptionOrNull()?.message.orEmpty()
            assertTrue(problem, problem.contains("Zu viele Positionen"))
            assertNull(app.database.invoiceDao().getById(id)!!.invoiceNumber)
            // Exactly at capacity it goes through.
            app.invoiceRepository.saveDraft(app.database.invoiceDao().getById(id)!!, many.take(capacity))
            assertTrue(app.invoiceRepository.finalize(id).invoiceNumber != null)
        }

        // --- Offer: § 19 status frozen at finishing; too many lines refused.
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = true))
        val draft = app.offerRepository.newDraft(c)
        val offerLine = OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "Ster", unitPriceNet = 100.0, taxRateType = TaxRateType.REDUCED)
        val offerId = app.offerRepository.saveDraft(draft, listOf(offerLine))
        val finished = app.offerRepository.finalize(offerId)
        assertEquals(true, finished.kleinunternehmerAtIssue)
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = false))
        assertTrue("offer keeps § 19 after the setting changed", OfferRenderDataLoader.load(app, offerId)!!.kleinunternehmer)

        val bigDraft = app.offerRepository.newDraft(c)
        val bigId = app.offerRepository.saveDraft(bigDraft, (0..OfferPdfRenderer.MAX_LINES).map { offerLine.copy(position = it) })
        val offerProblem = runCatching { app.offerRepository.finalize(bigId) }.exceptionOrNull()?.message.orEmpty()
        assertTrue(offerProblem, offerProblem.contains("Zu viele Positionen"))

        // --- Delivery notes: LS-YYYY-NNN, gap-free in order of creation, stable on reprint, kept on order save.
        fun order() = Order(customerId = c, orderDate = LocalDate.of(2026, 11, 20))
        val line = OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 1.0, unit = "Ster", unitPriceNet = 90.0, taxRateType = TaxRateType.REDUCED)
        val o1 = app.orderRepository.save(order(), listOf(line))
        val o2 = app.orderRepository.save(order(), listOf(line))
        val year = LocalDate.now().year
        assertEquals("LS-$year-001", DeliveryNotePdfRenderer.load(app, o2)!!.number)
        assertEquals("LS-$year-002", DeliveryNotePdfRenderer.load(app, o1)!!.number)
        assertEquals("LS-$year-001", DeliveryNotePdfRenderer.load(app, o2)!!.number)
        // The editor saves a rebuilt Order without the number: it must survive.
        app.orderRepository.save(order().copy(id = o2, notes = "geändert"), listOf(line))
        assertEquals("LS-$year-001", app.database.orderDao().getById(o2)!!.deliveryNoteNumber)
    }
}
