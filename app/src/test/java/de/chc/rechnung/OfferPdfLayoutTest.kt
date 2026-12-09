package de.chc.rechnung

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.OfferPdfRenderer
import de.chc.rechnung.print.OfferRenderDataLoader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Draws an offer draft and a finalized offer into PNG files (build/guide-shots/pdf) and checks the assembled render data. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfferPdfLayoutTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun drawPages(): Unit = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val day = LocalDate.of(2027, 1, 5)
        val offer = app.offerRepository.newDraft(customerId, day).copy(notes = "Lieferung innerhalb von 14 Tagen nach Auftragseingang.")
        val lines = listOf(
            OfferLineItem(offerId = 0, position = 0, description = "Buche, ofenfertig (trocken), Lieferung", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED),
            OfferLineItem(offerId = 0, position = 1, description = "Anfahrt bis 20 km inklusive Abladen und Aufsetzen an der Hauswand, Zufahrt über Waldweg", quantity = 1.0, unit = "pauschal", unitPriceNet = 25.0, taxRateType = TaxRateType.REDUCED)
        )
        val id = app.offerRepository.saveDraft(offer, lines)
        val dir = File(System.getProperty("shots.dir") ?: "build/guide-shots", "pdf").apply { mkdirs() }

        fun draw(name: String): Unit = runBlocking {
            val data = OfferRenderDataLoader.load(app, id)!!
            val scale = 2f
            val bmp = Bitmap.createBitmap((595 * scale).toInt(), (842 * scale).toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp).apply { drawColor(Color.WHITE); scale(scale, scale) }
            OfferPdfRenderer.drawPage(canvas, data)
            File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Unit
        }
        draw("offer_1_entwurf")
        assertEquals("Angebotsentwurf", OfferRenderDataLoader.load(app, id)!!.title)

        app.offerRepository.finalize(id, day)
        draw("offer_2_angebot")
        val data = OfferRenderDataLoader.load(app, id)!!
        assertEquals("Angebot_AN-2027-001", data.fileBaseName)
        assertEquals(day.plusDays(30), data.validUntil)
        assertEquals(2, data.lineItems.size)
        assertTrue(File(dir, "offer_2_angebot.png").length() > 10_000)
    }
}
