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
 * 0.9.3/0.9.4 gap closure: documents run over several pages instead of dropping lines; offers freeze
 * the § 19 status; delivery notes get a gap-free yearly series.
 */
@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class GapsClosedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun gaps(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)

        // --- Multi-page (0.9.4): 40 lines in every invoice layout → several pages, each line exactly once,
        // totals only on the last page; the invoice can be finalized; images of every page for a visual check.
        val id = GuideSeed.draft(app, c)
        val inv = app.database.invoiceDao().getById(id)!!
        val invLine = app.database.invoiceLineItemDao().getForInvoice(id).first()
        val many = (0 until 40).map { i -> invLine.copy(id = 0, position = i, description = "TEST Position ${i + 1} Buche ofenfertig mit etwas längerer Beschreibung") }
        app.invoiceRepository.saveDraft(inv, many)
        assertTrue(app.invoiceRepository.finalize(id).invoiceNumber != null)
        val data = de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, id)!!.second
        java.io.File("build/guide-shots/multipage").mkdirs()
        for (mode in de.chc.rechnung.data.TemplateMode.values()) {
            val base = app.database.invoiceTemplateDao().getById(inv.templateId)!!
            val t = de.chc.rechnung.print.InvoiceRenderDataLoader.pdfTemplate(app, base).copy(mode = mode, overlayOptionsJson = null)
            val pages = InvoicePdfRenderer.planPages(t, data)
            assertTrue("$mode pages", pages.size >= 2)
            assertEquals("$mode every line once", (0 until 40).toList(), pages.flatMap { (it.start until it.start + it.count).toList() })
            assertEquals("$mode only the last page is last", listOf(true), pages.filter { it.isLast }.map { it.isLast })
            assertTrue(pages.last().isLast)
            pages.indices.forEach { i ->
                val bmp = android.graphics.Bitmap.createBitmap(595, 842, android.graphics.Bitmap.Config.ARGB_8888)
                val cv = android.graphics.Canvas(bmp); cv.drawColor(android.graphics.Color.WHITE)
                InvoicePdfRenderer.drawPage(cv, t, data, i)
                java.io.FileOutputStream("build/guide-shots/multipage/${mode}_${i + 1}.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }

        // --- Offer: § 19 status frozen at finishing; 40 lines are allowed and run over several pages.
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = true))
        val draft = app.offerRepository.newDraft(c)
        val offerLine = OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "Ster", unitPriceNet = 100.0, taxRateType = TaxRateType.REDUCED)
        val offerId = app.offerRepository.saveDraft(draft, listOf(offerLine))
        val finished = app.offerRepository.finalize(offerId)
        assertEquals(true, finished.kleinunternehmerAtIssue)
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = false))
        assertTrue("offer keeps § 19 after the setting changed", OfferRenderDataLoader.load(app, offerId)!!.kleinunternehmer)

        val bigId = app.offerRepository.saveDraft(app.offerRepository.newDraft(c), (0 until 40).map { offerLine.copy(position = it) })
        app.offerRepository.finalize(bigId)
        assertTrue(OfferPdfRenderer.pageCount(OfferRenderDataLoader.load(app, bigId)!!) >= 2)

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
        val o3 = app.orderRepository.save(order(), (0 until 40).map { line.copy(position = it) })
        assertTrue(DeliveryNotePdfRenderer.pageCount(DeliveryNotePdfRenderer.load(app, o3)!!) >= 2)
    }
}
