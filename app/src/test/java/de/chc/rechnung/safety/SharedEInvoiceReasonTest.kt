package de.chc.rechnung.safety

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentNameDictionary
import com.tom_roush.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.eingang.Eingang
import de.chc.rechnung.eingang.Eingang.Art
import de.chc.rechnung.eingang.ui.EingangAuswahl
import de.chc.rechnung.eingang.ui.eingangLesen
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** 770: a refused e-invoice shared with Kontor says why, in the words of „Empfangene E-Rechnungen“. TEST data only. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class SharedEInvoiceReasonTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private val sample = File("src/test/resources/einvoice/ubl-xrechnung-sample.xml").readBytes()
    private val huge = String(sample).replace("unitCode=\"MTQ\">10<", "unitCode=\"MTQ\">1E+2147483000<").toByteArray()
    private val old = "<rsm:CrossIndustryDocument xmlns:rsm=\"urn:TEST\"/>".toByteArray()
    private val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    private fun pdf(xml: ByteArray?): ByteArray = PDDocument().use { doc ->
        doc.addPage(PDPage())
        if (xml != null) {
            val spec = PDComplexFileSpecification().apply { file = "factur-x.xml"; embeddedFile = PDEmbeddedFile(doc, xml.inputStream()) }
            doc.documentCatalog.names = PDDocumentNameDictionary(doc.documentCatalog).apply {
                embeddedFiles = PDEmbeddedFilesNameTreeNode().apply { names = mapOf("factur-x.xml" to spec) }
            }
        }
        ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
    }
    private fun shared(bytes: ByteArray, name: String = "TEST.xml") = eingangLesen(Uri.EMPTY, name, bytes)
    /** What „Empfangene E-Rechnungen“ says to the same file. */
    private fun known(bytes: ByteArray) = (runBlocking { ReceivedInvoices.add(app, bytes, "TEST") } as ReceivedInvoices.AddResult.NotAnEInvoice).reason

    @Test fun theReasonIsTheKnownOne() {
        val number = "Die E-Rechnung enthält eine Zahl, die nicht stimmen kann (1E+2147483000). Bitte lassen Sie sich die Rechnung noch einmal schicken."
        fun check(art: Art, grund: String?, d: Eingang.Datei) = assertEquals(art to grund, d.art to d.grund)
        assertEquals(number, known(huge))
        check(Art.UNBEKANNT, number, shared(huge))
        check(Art.UNBEKANNT, number, shared(bom + huge))
        check(Art.PDF, number, shared(pdf(huge), "TEST.pdf"))
        check(Art.UNBEKANNT, known(old), shared(old))
        check(Art.PDF, known(pdf(old)), shared(pdf(old), "TEST.pdf"))
        // Nothing to explain: a readable e-invoice (also with a byte order mark) and an ordinary PDF or table.
        check(Art.E_RECHNUNG, null, shared(sample))
        check(Art.E_RECHNUNG, null, shared(bom + sample))
        check(Art.E_RECHNUNG, null, shared(pdf(sample), "TEST.pdf"))
        check(Art.PDF, null, shared(pdf(null), "TEST.pdf"))
        check(Art.PDF, null, shared("%PDF-1.7 TEST".toByteArray(), "TEST.pdf"))
        check(Art.TABELLE, null, shared("Name;Ort\nTEST;TEST\n".toByteArray(), "TEST.csv"))
    }

    @Test fun theDialogSaysIt() {
        var file by mutableStateOf(shared(huge))
        compose.setContent { RechnungTheme { EingangAuswahl(file, belege = true, onDismiss = {}, onChoose = {}) } }
        fun shows(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().size
        compose.waitForIdle()
        assertEquals(1, shows("Bitte lassen Sie sich die Rechnung noch einmal schicken."))
        captureScreenRoboImage("build/guide-shots/raw/770_teilen_grund_xml.png")
        file = shared(pdf(huge), "TEST.pdf")
        compose.waitForIdle()
        assertEquals(1, shows("Bitte lassen Sie sich die Rechnung noch einmal schicken."))
        assertEquals("the PDF can still go on", 1, shows("Als Beleg (Ausgabe) erfassen"))
        captureScreenRoboImage("build/guide-shots/raw/770_teilen_grund_pdf.png")
        file = shared(pdf(null), "TEST.pdf")
        compose.waitForIdle()
        assertEquals(0, shows("E-Rechnungsdaten"))
    }
}
