package de.chc.rechnung.safety

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.SilentWriteResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.einvoice.EInvoiceReader
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.DeliveryNotePdfRenderer
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoicePrintDocumentAdapter
import de.chc.rechnung.print.InvoicePrinting
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.print.OfferPdfRenderer
import de.chc.rechnung.print.OfferRenderDataLoader
import de.chc.rechnung.print.PurchaseOrderData
import de.chc.rechnung.print.PurchaseOrderPdfRenderer
import de.chc.rechnung.print.ReceivedInvoicePdfRenderer
import de.chc.rechnung.print.ReminderPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate

/** Counts the documents that are open. Only the native half is replaced: Android's own rules (no closing with an open page) stay. */
@Implements(PdfDocument::class)
class CountedPdf {
    @Implementation protected fun nativeCreateDocument(): Long = (++last).also { open += it }
    @Implementation protected fun nativeClose(document: Long) { open -= document }
    @Implementation protected fun nativeFinishPage(document: Long) {}
    @Implementation protected fun nativeWriteTo(document: Long, out: OutputStream, chunk: ByteArray) {
        if (writingFails) throw IOException("TEST write"); out.write("TEST".toByteArray())
    }
    companion object {
        private val kept = mutableListOf<Canvas>()
        val open = mutableSetOf<Long>(); var last = 0L; var pages = 0; var writingFails = false
        /** Drawing fails on this page, counted from 1; 0 = never. */
        var brokenPage = 0
        @JvmStatic @Implementation fun nativeStartPage(document: Long, w: Int, h: Int, l: Int, t: Int, r: Int, b: Int): Long {
            pages++
            val canvas = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)).also { kept += it }
            return Canvas::class.java.getMethod("getNativeCanvasWrapper").invoke(canvas) as Long // a real one: finishing the page releases it
        }
        fun reset() { open.clear(); pages = 0; writingFails = false; brokenPage = 0 }
    }
}

@Implements(PdfDocument.Page::class)
class CountedPdfPage {
    @Implementation protected fun getCanvas(): Canvas {
        if (CountedPdf.pages == CountedPdf.brokenPage) throw IllegalStateException("TEST draw")
        return Canvas(Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888))
    }
}

/** 772: a PDF document is closed when drawing or writing it fails, and the reason is not hidden by the closing. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], shadows = [CountedPdf::class, CountedPdfPage::class])
class PdfAlwaysClosedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2027, 1, 5)

    @Before fun start() = CountedPdf.reset()

    /** Handed out open when all is well; closed, with the real reason, when a page cannot be drawn. */
    private fun check(name: String, brokenPage: Int = 1, render: () -> PdfDocument) {
        CountedPdf.reset()
        val document = render()
        assertEquals("$name: handed out open", 1, CountedPdf.open.size)
        assertTrue("$name: ${document.pages.size} pages", document.pages.size >= brokenPage)
        document.close()
        assertEquals("$name: closed by the one who has it", 0, CountedPdf.open.size)
        CountedPdf.pages = 0; CountedPdf.brokenPage = brokenPage
        assertEquals("$name: the reason", "TEST draw", runCatching { render() }.exceptionOrNull()?.message)
        assertEquals("$name: closed after the failure", 0, CountedPdf.open.size)
    }

    /** In one test: the first data of Kontor can be made only once per process. */
    @Test fun invoiceOfferDeliveryNoteAndReminder(): Unit = runBlocking {
        GuideSeed.base(app)
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customer, qty = 2.0)
        invoice(id); offer(customer); deliveryNote(customer); reminder(id)
    }

    private suspend fun invoice(id: Long) {
        val (inv, lines) = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.invoiceRepository.saveDraft(inv, List(60) { lines.first().copy(id = 0) })
        val (template, data) = InvoiceRenderDataLoader.load(app, id)!!
        val whole = InvoiceRenderDataLoader.pdfTemplate(app, template)
        check("invoice") { InvoicePdfRenderer.render(whole, data) }
        check("invoice, second page", brokenPage = 2) { InvoicePdfRenderer.render(whole, data) }
        CountedPdf.reset(); CountedPdf.writingFails = true
        assertEquals("TEST write", runCatching { InvoiceRenderDataLoader.renderPlainPdf(app, id) }.exceptionOrNull()?.message)
        assertEquals("plain PDF", 0, CountedPdf.open.size)
    }

    private suspend fun offer(customer: Long) {
        val id = app.offerRepository.saveDraft(app.offerRepository.newDraft(customer, day),
            listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED)))
        val data = OfferRenderDataLoader.load(app, id)!!
        check("offer") { OfferPdfRenderer.render(data) }
    }

    private suspend fun deliveryNote(customer: Long) {
        val id = app.orderRepository.save(Order(customerId = customer, orderDate = day),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED)))
        val data = DeliveryNotePdfRenderer.load(app, id)!!
        check("delivery note") { DeliveryNotePdfRenderer.render(data) }
    }

    private fun reminder(id: Long) {
        val reminder = Reminder(invoiceId = id, level = 1, date = day, deadline = day.plusDays(10), openAmount = 20.0)
        check("reminder") { runBlocking { ReminderPdfRenderer.render(app, reminder) } }
    }

    @Test fun purchaseOrder() {
        val data = PurchaseOrderData("TEST-1", day, null, false, Customer(name = "TEST Lieferant"), "", "", "", BusinessSettings(businessName = "TEST Betrieb"),
            listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Buche", quantity = 1.0, unit = "Ster", unitPriceNet = 5.0, taxRateType = TaxRateType.REDUCED)), "")
        check("purchase order") { PurchaseOrderPdfRenderer.render(data) }
        CountedPdf.reset(); CountedPdf.writingFails = true
        assertEquals("TEST write", runCatching { PurchaseOrderPdfRenderer.renderBytes(data) }.exceptionOrNull()?.message)
        assertEquals(0, CountedPdf.open.size)
    }

    @Test fun receivedInvoice() {
        val line = EInvoiceReader.Line("1", "TEST Ware", 1.toBigDecimal(), "C62", 5.toBigDecimal(), 5.toBigDecimal(), 19.toBigDecimal())
        val inv = EInvoiceReader.Invoice("CII", "XML", "", "TEST-1", "380", day, null, null, "EUR", "", EInvoiceReader.Party("TEST A"), EInvoiceReader.Party("TEST B"),
            List(80) { line }, emptyList(), null, null, null, null, null, null, null, null, "", "", "", "", "", emptyList())
        check("received invoice") { ReceivedInvoicePdfRenderer.render(inv, "TEST.xml", emptyList()) }
        check("received invoice, second page", brokenPage = 2) { ReceivedInvoicePdfRenderer.render(inv, "TEST.xml", emptyList()) }
        CountedPdf.reset(); CountedPdf.writingFails = true
        assertEquals("TEST write", runCatching { ReceivedInvoicePdfRenderer.renderBytes(inv, "TEST.xml", emptyList()) }.exceptionOrNull()?.message)
        assertEquals(0, CountedPdf.open.size)
    }

    /** Sharing, saving to Downloads and printing get an open document and close it, whether writing works or not. */
    @Test fun sharingSavingAndPrinting() {
        fun one() = PdfDocument().apply { finishPage(startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())) }
        val ways = mapOf<String, (Context) -> Unit>(
            "share" to { InvoicePrinting.exportToUri(it, "TEST", one()) },
            "Downloads" to { InvoicePrinting.saveToDownloads(it, "TEST", one()) },
        )
        for (fails in listOf(false, true)) {
            for ((name, way) in ways) {
                CountedPdf.reset(); CountedPdf.writingFails = fails
                assertEquals("$name, fails $fails", if (fails) "TEST write" else null, runCatching { way(app) }.exceptionOrNull()?.message)
                assertEquals("$name, fails $fails", 0, CountedPdf.open.size)
            }
            CountedPdf.reset(); CountedPdf.writingFails = fails
            val target = ParcelFileDescriptor.open(File(app.cacheDir, "TEST-print"), ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE)
            val made = CountedPdf.last
            InvoicePrintDocumentAdapter("TEST") { one() }.onWrite(arrayOf(PageRange.ALL_PAGES), target, null, SilentWriteResult())
            assertEquals("print: the document was made", made + 1, CountedPdf.last)
            assertEquals("print, fails $fails", 0, CountedPdf.open.size)
        }
    }
}
