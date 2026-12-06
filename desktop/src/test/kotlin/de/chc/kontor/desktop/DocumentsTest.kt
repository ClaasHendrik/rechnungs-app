package de.chc.kontor.desktop

import de.chc.kontor.desktop.documents.Documents
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DocumentsTest {
    private val original = TestStand.samplePdf("TEST Rechnung 2026-001")

    private fun text(b: ByteArray) = Loader.loadPDF(b).use { PDFTextStripper().getText(it) }

    @Test fun copyStampOnlyOnThePrintCopy() {
        val stamped = Documents.stampCopy(original)
        assertTrue(text(stamped).contains("Kopie"))
        assertFalse(text(original).contains("Kopie"), "the original must stay untouched")
        assertEquals(Documents.pageCount(original), Documents.pageCount(stamped))
    }

    @Test fun rendersPages() {
        val img = Documents.renderPage(original, 0, 72f)
        assertEquals(595, img.width)
        assertTrue(img.height in 841..842)
    }
}
