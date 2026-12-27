package de.chc.belege

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Belege app ships PdfBox and the shared fonts; its licence notice must name them (Apache 2.0 + OFL texts). */
class BelegeLicensesTest {
    @Test fun noticeNamesEverythingShipped() {
        val text = File("src/main/assets/licenses/NOTICE.txt").readText()
        listOf("PdfBox-Android", "Apache PDFBox", "AndroidX", "Apache License", "Yellowtail", "SIL OPEN FONT LICENSE", "Atkinson Hyperlegible", "Roboto",
            // Carried inside DataStore and PdfBox-Android: their licences ask for the text in the app.
            "Protocol Buffers – Google LLC", "Copyright 2008 Google Inc.", "Neither the name of Google Inc.",
            "Legion of the Bouncy Castle", "the Software without restriction")
            .forEach { assertTrue("missing: $it", text.contains(it)) }
        assertTrue("no Scanner-only parts", !text.contains("Tesseract") && !text.contains("CameraX"))
    }
}
