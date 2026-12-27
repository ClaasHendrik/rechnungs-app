package de.chc.rechnung.safety

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.SilentWriteResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.*
import de.chc.rechnung.einvoice.EInvoiceReader
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.*
import org.robolectric.shadow.api.Shadow
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.LocalDate

/** Check of fd9fd4b0: writes what is drawn as the file (size and every pixel of every page) and counts each call of close(). Print it before and after. */
@Implements(PdfDocument::class)
class PagesPdf {
    @RealObject lateinit var real: PdfDocument
    @Implementation protected fun nativeCreateDocument(): Long = ++made
    @Implementation protected fun nativeClose(document: Long) { nativelyClosed++ }
    @Implementation protected fun nativeFinishPage(document: Long) { finished++ }
    @Implementation protected fun close() { closed++; Shadow.directlyOn(real, PdfDocument::class.java).close() }
    @Implementation protected fun nativeWriteTo(document: Long, out: OutputStream, chunk: ByteArray) {
        written++
        real.pages.forEachIndexed { i, p ->
            val b = pages[i]; val buf = ByteBuffer.allocate(b.byteCount); b.copyPixelsToBuffer(buf)
            val used = (0 until b.width * b.height).count { buf.getInt(it * 4) != 0 }
            out.write("page ${p.pageNumber} ${p.pageWidth}x${p.pageHeight} pixels $used ${MessageDigest.getInstance("SHA-256").digest(buf.array()).take(8).joinToString("") { x -> "%02x".format(x) }}\n".toByteArray())
        }
    }
    companion object {
        var made = 0L; var closed = 0; var nativelyClosed = 0; var finished = 0; var written = 0
        val pages = mutableListOf<Bitmap>(); private val kept = mutableListOf<Canvas>()
        fun reset() { made = 0; closed = 0; nativelyClosed = 0; finished = 0; written = 0; pages.clear() }
        @JvmStatic @Implementation fun nativeStartPage(document: Long, w: Int, h: Int, l: Int, t: Int, r: Int, b: Int): Long {
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); pages += bitmap
            val canvas = Canvas(bitmap).also { kept += it }
            return Canvas::class.java.getMethod("getNativeCanvasWrapper").invoke(canvas) as Long
        }
    }
}

@Implements(PdfDocument.Page::class)
class PagesPdfPage { @Implementation protected fun getCanvas(): Canvas = Canvas(PagesPdf.pages.last()) }

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], shadows = [PagesPdf::class, PagesPdfPage::class])
class PdfSameFileTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2027, 1, 5)

    private fun say(name: String, make: () -> ByteArray) {
        PagesPdf.reset()
        val text = String(make())
        println("ZZ $name: made ${PagesPdf.made} finished ${PagesPdf.finished}/${PagesPdf.pages.size} written ${PagesPdf.written} close() ${PagesPdf.closed} really ${PagesPdf.nativelyClosed}")
        text.trim().lines().forEach { println("ZZ    $it") }
    }
    private fun ways(name: String, render: () -> PdfDocument) {
        say("$name shared") { InvoicePrinting.exportToUri(app, "TEST-$name", render()); File(app.cacheDir, "invoices/TEST-$name.pdf").readBytes() }
        say("$name printed") {
            val f = File(app.cacheDir, "TEST-print").apply { writeText("") }
            InvoicePrintDocumentAdapter("TEST", render).onWrite(arrayOf(PageRange.ALL_PAGES), ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_WRITE), null, SilentWriteResult()); f.readBytes()
        }
        say("$name saved") {
            val out = java.io.ByteArrayOutputStream()
            for (n in 1..9) org.robolectric.Shadows.shadowOf(app.contentResolver).registerOutputStreamSupplier(android.net.Uri.parse("content://media/external/downloads/$n")) { out }
            InvoicePrinting.saveToDownloads(app, "TEST-$name", render()); out.toByteArray()
        }
    }

    @Test fun all(): Unit = runBlocking {
        GuideSeed.base(app)
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customer, qty = 2.0)
        val (inv, lines) = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.invoiceRepository.saveDraft(inv.copy(invoiceDate = day), List(60) { lines.first().copy(id = 0) })
        val (template, data) = InvoiceRenderDataLoader.load(app, id)!!
        for (mode in TemplateMode.entries) ways("invoice-$mode") { runBlocking { InvoicePdfRenderer.render(InvoiceRenderDataLoader.pdfTemplate(app, template).copy(mode = mode), data) } }
        say("invoice plain") { runBlocking { InvoiceRenderDataLoader.renderPlainPdf(app, id)!! } }
        val offer = app.offerRepository.saveDraft(app.offerRepository.newDraft(customer, day), List(60) { OfferLineItem(offerId = 0, position = it, description = "TEST Buche $it", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED) })
        ways("offer") { runBlocking { OfferPdfRenderer.render(OfferRenderDataLoader.load(app, offer)!!) } }
        val order = app.orderRepository.save(Order(customerId = customer, orderDate = day), List(60) { OrderLineItem(orderId = 0, position = it, description = "TEST Buche $it", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED) })
        ways("delivery") { runBlocking { DeliveryNotePdfRenderer.render(DeliveryNotePdfRenderer.load(app, order)!!) } }
        ways("reminder") { runBlocking { ReminderPdfRenderer.render(app, Reminder(invoiceId = id, level = 1, date = day, deadline = day.plusDays(10), openAmount = 20.0)) } }
        val purchase = PurchaseOrderData("TEST-1", day, null, false, Customer(name = "TEST Lieferant"), "", "", "", BusinessSettings(businessName = "TEST Betrieb"),
            List(60) { InvoiceLineItem(invoiceId = 0, position = it, description = "TEST Buche $it", quantity = 1.0, unit = "Ster", unitPriceNet = 5.0, taxRateType = TaxRateType.REDUCED) }, "")
        say("purchase") { PurchaseOrderPdfRenderer.renderBytes(purchase) }
        val line = EInvoiceReader.Line("1", "TEST Ware", 1.toBigDecimal(), "C62", 5.toBigDecimal(), 5.toBigDecimal(), 19.toBigDecimal())
        for (n in listOf(0, 1, 80)) say("received $n") { ReceivedInvoicePdfRenderer.renderBytes(EInvoiceReader.Invoice("CII", "XML", "", "TEST-1", "380", day, null, null, "EUR", "", EInvoiceReader.Party("TEST A"), EInvoiceReader.Party("TEST B"),
            List(n) { line }, emptyList(), null, null, null, null, null, null, null, null, "", "", "", "", "", emptyList()), "TEST.xml", emptyList()) }
    }
}
