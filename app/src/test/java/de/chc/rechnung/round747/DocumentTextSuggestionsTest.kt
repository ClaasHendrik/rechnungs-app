package de.chc.rechnung.round747

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.text.DocumentTextSuggestions
import de.chc.rechnung.belege.text.DocumentTextSuggestions.Source
import de.chc.rechnung.data.TaxRateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** Belege item 3: suggestions from a PDF receipt's text (no OCR). TEST texts only. */
class DocumentTextFromTextTest {
    private val today = LocalDate.of(2026, 12, 18)

    @Test fun diyStoreReceiptWithTwoRates() {
        val text = """
            TEST Baumarkt Sommer GmbH
            Hauptstraße 1, 68519 Viernheim
            Kassenbon
            Bon-Nr. 4711-22
            Datum: 03.12.2026 14:05
            Akkuschrauber            40,00
            Blumenerde                10,70
            MwSt 19 %  Netto 33,61  Steuer 6,39  Brutto 40,00
            MwSt 7 %   Netto 10,00  Steuer 0,70  Brutto 10,70
            SUMME EUR                50,70
            Vielen Dank für Ihren Einkauf
        """.trimIndent()
        val s = DocumentTextSuggestions.fromText(text, today)
        assertEquals("TEST Baumarkt Sommer GmbH", s.supplier)
        assertEquals(LocalDate.of(2026, 12, 3), s.date)
        assertEquals(50.70, s.gross!!, 0.001)
        assertEquals(mapOf(TaxRateType.STANDARD to 40.0, TaxRateType.REDUCED to 10.70), s.perRate)
        assertEquals("4711-22", s.receiptNumber)
        assertEquals(Source.PDF_TEXT, s.source)
    }

    @Test fun invoiceWithNetAndVatRowsPerRate() {
        val text = """
            TEST Gartenmarkt Weber
            Rechnung
            Rechnungsnummer: GW-26-1193
            Rechnungsdatum: 28.11.2026
            Nettobetrag 19 % 30,00
            zzgl. 19 % USt 5,70
            Nettobetrag 7 % 50,00
            zzgl. 7 % USt 3,50
            Gesamtbetrag 89,20 €
        """.trimIndent()
        val s = DocumentTextSuggestions.fromText(text, today)
        assertEquals(89.20, s.gross!!, 0.001)
        assertEquals(mapOf(TaxRateType.STANDARD to 35.70, TaxRateType.REDUCED to 53.50), s.perRate)
    }

    @Test fun invoiceWithOneRateAndThousands() {
        val text = """
            Rechnung
            TEST Holzhandel Beispiel
            Rechnungsnummer: RE-2026-0815
            Rechnungsdatum 01.11.2026
            Nettobetrag 1.050,42
            zzgl. 19 % USt 199,58
            Gesamtbetrag 1.250,00 €
        """.trimIndent()
        val s = DocumentTextSuggestions.fromText(text, today)
        assertEquals("TEST Holzhandel Beispiel", s.supplier)
        assertEquals(1250.0, s.gross!!, 0.001)
        assertTrue(s.perRate.isEmpty())
        assertEquals("RE-2026-0815", s.receiptNumber)
        assertEquals(LocalDate.of(2026, 11, 1), s.date)
    }

    @Test fun futureAndAncientDatesAreIgnored() {
        val s = DocumentTextSuggestions.fromText("TEST Laden\nGültig bis 31.12.2030\nGegründet 01.01.1990\nKauf am 02.12.26\nSumme 9,99", today)
        assertEquals(LocalDate.of(2026, 12, 2), s.date)
    }

    @Test fun emptyTextSuggestsNothing() {
        val s = DocumentTextSuggestions.fromText("   \n  ", today)
        assertTrue(s.isEmpty); assertEquals(Source.NOTHING, s.source); assertNull(s.gross)
    }
}

@RunWith(AndroidJUnit4::class)
class DocumentTextPdfTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun readsTextLayerOfAPdf() {
        PDFBoxResourceLoader.init(app)
        val f = File(app.cacheDir, "test_beleg.pdf")
        PDDocument().use { doc ->
            val page = PDPage(); doc.addPage(page)
            PDPageContentStream(doc, page).use { cs ->
                cs.beginText(); cs.setFont(PDType1Font.HELVETICA, 12f); cs.setLeading(16f); cs.newLineAtOffset(50f, 750f)
                listOf("TEST Tankstelle Nord", "Beleg-Nr. 99812", "Datum 05.12.2026", "Diesel 61,20", "Gesamt 61,20").forEach { cs.showText(it); cs.newLine() }
                cs.endText()
            }
            doc.save(f)
        }
        val s = DocumentTextSuggestions.suggest(app, f)
        assertEquals(Source.PDF_TEXT, s.source)
        assertEquals("TEST Tankstelle Nord", s.supplier)
        assertEquals(61.20, s.gross!!, 0.001)
        assertEquals("99812", s.receiptNumber)
        // A photo gives no suggestion (no OCR).
        val jpg = File(app.cacheDir, "foto.jpg").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00)) }
        assertTrue(DocumentTextSuggestions.suggest(app, jpg).isEmpty)
    }
}
