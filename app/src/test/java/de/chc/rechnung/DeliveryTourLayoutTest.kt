package de.chc.rechnung

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.DeliveryTourPdfRenderer
import de.chc.rechnung.print.DeliveryTourRenderData
import de.chc.rechnung.print.TourItem
import de.chc.rechnung.print.TourStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Tourenliste: one row per stop plus a loading summary. Same approach as [DeliveryNoteLayoutTest]
 * (recording canvas + PNGs in build/guide-shots/pdf); no database, so several tests per class are fine.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeliveryTourLayoutTest {

    private class RecordingCanvas(bitmap: Bitmap) : Canvas(bitmap) {
        val texts = mutableListOf<String>()
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            texts += text
            super.drawText(text, x, y, paint)
        }
    }

    private val outDir = File(System.getProperty("shots.dir") ?: "build/guide-shots", "pdf").apply { mkdirs() }

    private fun stop(n: Int, notes: String = "", items: List<TourItem> = listOf(TourItem("Buche, ofenfertig, 33 cm", 3.0, "Ster"))) = TourStop(
        deliveryNoteNumber = "L-%04d".format(n), customerName = "TEST Kunde $n",
        addressLines = listOf("Hauptstraße $n", "67471 Elmstein"), phone = "+49 123 4567$n", items = items, notes = notes
    )

    private fun data(stops: List<TourStop>) = DeliveryTourRenderData(LocalDate.of(2026, 11, 5), GuideSeed.COMPANY, stops)

    private fun draw(name: String?, data: DeliveryTourRenderData, page: Int = 0): List<String> {
        val scale = if (name == null) 0.1f else 2f
        val bmp = Bitmap.createBitmap((595 * scale).toInt(), (842 * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = RecordingCanvas(bmp).apply { drawColor(Color.WHITE); scale(scale, scale) }
        DeliveryTourPdfRenderer.drawPage(canvas, data, page)
        if (name != null) File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return canvas.texts
    }

    @Test fun loadSummaryAddsUpTheSameProductAcrossStops() {
        val d = data(listOf(
            stop(1, items = listOf(TourItem("Buche, ofenfertig, 33 cm", 3.0, "Ster"), TourItem("Anzündholz", 2.0, "Sack"))),
            stop(2, items = listOf(TourItem("buche, ofenfertig, 33 cm", 4.5, "Ster"))),
            stop(3, items = listOf(TourItem("Buche, ofenfertig, 33 cm", 1.0, "Schüttraummeter")))
        ))
        assertEquals(
            listOf(TourItem("Buche, ofenfertig, 33 cm", 7.5, "Ster"), TourItem("Anzündholz", 2.0, "Sack"), TourItem("Buche, ofenfertig, 33 cm", 1.0, "Schüttraummeter")),
            d.loadSummary
        )
    }

    @Test fun listsEveryStopInOrderWithAddressPhoneAndHints() {
        val texts = draw("tourenliste_1", data(listOf(stop(1, notes = "Hund im Hof, bitte hupen"), stop(2), stop(3))))

        assertTrue(texts.contains("Tourenliste"))
        assertTrue(texts.contains("Datum: 05.11.2026"))
        assertTrue(texts.any { it.startsWith("3 Stopps") })
        assertTrue(texts.contains("Beladung gesamt"))
        assertTrue(texts.contains("9 Ster Buche, ofenfertig, 33 cm"))
        assertEquals(listOf("TEST Kunde 1", "TEST Kunde 2", "TEST Kunde 3"), texts.filter { it.startsWith("TEST Kunde") })
        assertTrue(texts.contains("Tel.: +49 123 45671"))
        assertTrue(texts.contains("Liefer-Nr. L-0002"))
        assertTrue(texts.any { it.contains("Hund im Hof") })
    }

    @Test fun manyStopsFlowOntoFollowUpPagesWithoutLosingOrRepeatingAny() {
        for (count in listOf(1, 8, 15, 16, 30, 55)) {
            val d = data((1..count).map { stop(it, notes = "Hinweis zum Stopp $it mit etwas mehr Text, damit er umbricht") })
            val pages = DeliveryTourPdfRenderer.pageCount(d)
            val perPage = (0 until pages).map { draw(if (count == 55) "tourenliste_lang_${it + 1}" else null, d, it) }
            assertEquals("$count stops", (1..count).map { "TEST Kunde $it" }, perPage.flatten().filter { it.startsWith("TEST Kunde") })
            assertTrue("$count stops: every page has a stop", perPage.all { page -> page.any { it.startsWith("TEST Kunde") } })
            if (count == 55) assertTrue(pages > 1)
        }
    }
}
