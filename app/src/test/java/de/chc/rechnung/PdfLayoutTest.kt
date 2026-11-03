package de.chc.rechnung

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws invoice pages into images (Robolectric has no PdfDocument, but the
 * same drawing code runs on a bitmap canvas) for checking D38 (row spacing
 * with long descriptions), D28 (draft marking) and D2 (Stornorechnung).
 * Output: PNG files in build/guide-shots/pdf
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfLayoutTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun drawPages(): Unit = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customerId, qty = 2.0)
        // A second, long line that wraps onto several lines (the case from T05).
        val (inv, lines) = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.invoiceRepository.saveDraft(inv, lines.map { it.copy(id = 0) } + InvoiceLineItem(
            invoiceId = id, position = 1, description = "Lieferung bis 20 km inklusive Abladen und Aufsetzen an der Hauswand, Anfahrt über Waldweg",
            quantity = 1.0, unit = "pauschal", unitPriceNet = 25.0, taxRateType = TaxRateType.REDUCED
        ) + lines.map { it.copy(id = 0, quantity = 1.5) })
        val dir = File(System.getProperty("shots.dir") ?: "build/guide-shots", "pdf").apply { mkdirs() }

        fun draw(name: String, invoiceId: Long): Unit = runBlocking {
            val (template, data) = InvoiceRenderDataLoader.load(app, invoiceId)!!
            val t = InvoiceRenderDataLoader.pdfTemplate(app, template)
            val scale = 2f
            val bmp = Bitmap.createBitmap((595 * scale).toInt(), (842 * scale).toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp).apply { drawColor(Color.WHITE); scale(scale, scale) }
            InvoicePdfRenderer.drawPage(canvas, t, data)
            File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Unit
        }
        draw("1_entwurf", id)
        app.invoiceRepository.finalize(id)
        draw("2_rechnung", id)
        val stornoId = app.invoiceRepository.cancelWithStornoInvoice(id)
        draw("3_stornorechnung", stornoId)
    }
}
