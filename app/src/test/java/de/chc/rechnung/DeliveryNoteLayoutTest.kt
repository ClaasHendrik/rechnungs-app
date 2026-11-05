package de.chc.rechnung

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.DeliveryNoteRenderData
import de.chc.rechnung.print.DeliveryNotePdfRenderer
import de.chc.rechnung.print.DeliveryNoteVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Lieferschein (customer variant) and Fahrerliste (internal variant). Draws the
 * pages onto a bitmap canvas that also records every string drawn (Robolectric has
 * no PdfDocument, but the same drawing code runs on any canvas) so the content
 * rules can be asserted, and writes PNGs to build/guide-shots/pdf for a visual check.
 * No database involved, so several tests per class are fine here.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeliveryNoteLayoutTest {

    private class RecordingCanvas(val bitmap: Bitmap) : Canvas(bitmap) {
        val texts = mutableListOf<String>()
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            texts += text
            super.drawText(text, x, y, paint)
        }
    }

    private val outDir = File(System.getProperty("shots.dir") ?: "build/guide-shots", "pdf").apply { mkdirs() }

    private fun line(position: Int, description: String, quantity: Double, unit: String = "Ster") = OrderLineItem(
        orderId = 1, position = position, description = description, quantity = quantity, unit = unit,
        unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED
    )

    private fun data(
        lines: List<OrderLineItem> = listOf(
            line(0, "Buche, ofenfertig, 33 cm, Lieferung", 3.0),
            line(1, "Anzündholz, 1 Sack", 2.0, "Sack")
        ),
        notes: String = "",
        delivery: Boolean = false,
        reference: String = ""
    ) = DeliveryNoteRenderData(
        customer = Customer(customerNumber = "10007", name = "TEST Maria Beispiel", street = "Hauptstraße", houseNumber = "1", postalCode = "67471", city = "Elmstein", phone = "+49 123 456789"),
        business = GuideSeed.COMPANY,
        orderDate = LocalDate.of(2026, 11, 2),
        deliveryDate = LocalDate.of(2026, 11, 5),
        lineItems = lines,
        deliveryNoteNumber = "L-0007",
        customerReference = reference,
        notes = notes,
        deliveryAddressEnabled = delivery,
        deliveryName = "TEST Hof Waldblick", deliveryStreet = "Am Bach", deliveryHouseNumber = "7", deliveryPostalCode = "67471", deliveryCity = "Elmstein",
        customerNumber = "10007"
    )

    private fun draw(name: String, data: DeliveryNoteRenderData, variant: DeliveryNoteVariant, page: Int = 0): List<String> {
        val scale = 2f
        val bmp = Bitmap.createBitmap((595 * scale).toInt(), (842 * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = RecordingCanvas(bmp).apply { drawColor(Color.WHITE); scale(scale, scale) }
        DeliveryNotePdfRenderer.drawPage(canvas, data, variant, page)
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return canvas.texts
    }

    @Test fun customerVariantListsQuantitiesWithoutPricesOrInternalNotes() {
        val texts = draw("lieferschein_1_kunde", data(notes = "INTERNE NOTIZ Hund im Hof"), DeliveryNoteVariant.CUSTOMER)

        assertTrue(texts.contains("Lieferschein"))
        assertTrue(texts.contains("Liefer-Nr.: L-0007"))
        assertTrue(texts.contains("Kunden-Nr.: 10007"))
        assertTrue(texts.contains("Auftrag vom: 02.11.2026"))
        assertTrue(texts.contains("Datum: 05.11.2026"))
        assertTrue("intro sentence", texts.any { it.startsWith("Wir bedanken uns") })
        assertTrue(texts.containsAll(listOf("3,00", "Ster", "2,00", "Sack")))
        assertTrue(texts.contains("Name in Druckbuchstaben und Unterschrift"))
        assertTrue("business footer", texts.any { it.contains("IBAN:") })
        assertFalse("no prices on the customer variant", texts.any { it.contains("€") || it.contains("Preis") || it.contains("110,00") })
        assertFalse("internal notes never reach the customer", texts.any { it.contains("INTERNE NOTIZ") })
        assertEquals(1, DeliveryNotePdfRenderer.pageCount(data(), DeliveryNoteVariant.CUSTOMER))
    }

    @Test fun customerReferenceIsPrintedOnlyWhenSet() {
        val without = draw("lieferschein_4_ohne_bestellnr", data(), DeliveryNoteVariant.CUSTOMER)
        val with = draw("lieferschein_5_mit_bestellnr", data(reference = "B-4711"), DeliveryNoteVariant.CUSTOMER)
        val driver = draw("fahrerliste_3_mit_bestellnr", data(reference = "B-4711"), DeliveryNoteVariant.INTERNAL)

        assertFalse(without.any { it.contains("Bestell-Nr.") })
        assertTrue(with.contains("Bestell-Nr.: B-4711"))
        assertTrue(driver.contains("Bestell-Nr.: B-4711"))
    }

    @Test fun customerVariantShowsDeliveryAddressOnlyWhenOverridden() {
        val same = draw("lieferschein_2_ohne_lieferadresse", data(), DeliveryNoteVariant.CUSTOMER)
        val other = draw("lieferschein_3_mit_lieferadresse", data(delivery = true), DeliveryNoteVariant.CUSTOMER)

        assertFalse(same.contains("Lieferadresse:"))
        assertTrue(other.contains("Lieferadresse:"))
        assertTrue(other.contains("TEST Hof Waldblick"))
    }

    @Test fun internalVariantShowsAddressPhoneNotesAndTickBoxes() {
        val texts = draw("fahrerliste_1", data(notes = "Hund im Hof, bitte hupen"), DeliveryNoteVariant.INTERNAL)

        assertTrue(texts.contains("Fahrerliste · intern"))
        assertTrue(texts.contains("Liefer-Nr.: L-0007"))
        assertTrue(texts.contains("TEST Maria Beispiel"))
        assertTrue(texts.contains("Tel.: +49 123 456789"))
        assertTrue(texts.contains("Hinweise zum Auftrag"))
        assertTrue(texts.any { it.contains("Hund im Hof") })
        assertTrue(texts.contains("Anmerkungen Fahrer"))
        assertFalse("no prices on the driver sheet either", texts.any { it.contains("€") || it.contains("110,00") })
        assertFalse("no signature block on the driver sheet", texts.contains("Name in Druckbuchstaben und Unterschrift"))
    }

    @Test fun internalVariantLeadsWithTheDeliveryAddressWhenOverridden() {
        val texts = draw("fahrerliste_2_lieferadresse", data(delivery = true), DeliveryNoteVariant.INTERNAL)

        assertTrue(texts.contains("TEST Hof Waldblick"))
        assertTrue(texts.contains("Am Bach 7"))
        assertTrue(texts.contains("Kunde: TEST Maria Beispiel"))
    }

    @Test fun noPageIsEverFooterOnlyAndNoPositionIsLostOrRepeated() {
        for (variant in DeliveryNoteVariant.values()) {
            for (count in 1..60) {
                val d = data(lines = (0 until count).map { line(it, "Position $it mit etwas längerer Beschreibung, damit auch Umbrüche vorkommen können", 1.0) })
                val pages = DeliveryNotePdfRenderer.pageCount(d, variant)
                val perPage = (0 until pages).map { page ->
                    val canvas = RecordingCanvas(Bitmap.createBitmap(60, 85, Bitmap.Config.ARGB_8888)).apply { scale(0.1f, 0.1f) }
                    DeliveryNotePdfRenderer.drawPage(canvas, d, variant, page)
                    canvas.texts
                }
                assertTrue("$variant with $count positions has an empty page", perPage.all { page -> page.any { it.startsWith("Position ") } })
                assertEquals("$variant with $count positions", count, perPage.flatten().count { it.startsWith("Position ") })
            }
        }
    }

    @Test fun longOrdersFlowOntoFollowUpPagesAndTheSignatureStaysOnTheLast() {
        val many = (0 until 45).map { line(it, "Position $it mit etwas längerer Beschreibung, damit auch Umbrüche vorkommen können", 1.0 + it) }
        for (variant in DeliveryNoteVariant.values()) {
            val d = data(lines = many)
            val pages = DeliveryNotePdfRenderer.pageCount(d, variant)
            assertTrue("$variant should need more than one page", pages > 1)

            val signatureLabel = if (variant == DeliveryNoteVariant.CUSTOMER) "Name in Druckbuchstaben und Unterschrift" else "Anmerkungen Fahrer"
            val perPage = (0 until pages).map { draw("lang_${variant.name.lowercase()}_${it + 1}", d, variant, it) }
            assertEquals("footer only on the last page", listOf(pages - 1), perPage.indices.filter { perPage[it].contains(signatureLabel) })
            assertTrue(perPage.first().contains("Seite 1 von $pages"))
            val drawnPositions = perPage.flatten().count { it.startsWith("Position ") }
            assertEquals("every position printed exactly once", 45, drawnPositions)
        }
    }
}
