package de.chc.rechnung.scanner

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.IncomingFiles
import de.chc.rechnung.belege.ScannedReceipt
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.TeilenTestProvider
import de.chc.rechnung.verbund.ScannerHandoverActivity
import de.chc.verbund.ScannerHandover
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Map job 17, on screen: the receipt form opens with what was confirmed in the Scanner; nothing is saved by itself. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class ScannedReceiptFormTest : GuideHarness() {

    @Test fun formIsPrefilledAndNothingIsSaved() {
        seedBase(); startApp()
        val authority = "de.chc.rechnung.test.scanned"
        Robolectric.setupContentProvider(TeilenTestProvider::class.java, authority)
        val bytes = javaClass.classLoader!!.getResourceAsStream("einvoice/skia-sample.pdf")!!.readBytes()
        val uri = Uri.parse("content://$authority/Beleg_Scanner.pdf")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { bytes.inputStream() }
        ScannedReceipt.remember(bytes, ScannerHandover(ScannerHandover.Art.BELEG,
            party = ScannerHandover.Party("TEST Baumarkt"), date = "2026-12-20", number = "TEST-17", gross = "42.50"))
        IncomingFiles.offer(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri))
        waitForText("Als Beleg (Ausgabe) erfassen")
        tap(text("Als Beleg (Ausgabe) erfassen")); tap(text("Weiter"))
        waitForText("Beleg erfassen")
        waitForText("TEST Baumarkt", substring = true)
        for (value in listOf("TEST Baumarkt", "42,50", "TEST-17"))
            assertEquals(value, 1, compose.onAllNodes(hasText(value) and hasSetTextAction()).fetchSemanticsNodes().size)
        waitForText("20.12.2026", substring = true)
        shot("scanned_receipt_form")
        assertEquals(0, kotlinx.coroutines.runBlocking { app.database.expenseDao().getAll().size })
    }

    @Test fun handOverActivityStoresTheValuesForTheStagedPdf() {
        val context = app
        val bytes = "%PDF-1.4 TEST".toByteArray()
        val uri = Uri.parse("content://de.chc.scanner.test/TEST.pdf")
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) { bytes.inputStream() }
        val intent = Intent(ScannerHandover.ACTION).setDataAndType(uri, "application/pdf")
            .putExtra(ScannerHandover.EXTRA_JSON, ScannerHandover(ScannerHandover.Art.BELEG, party = ScannerHandover.Party("TEST Baumarkt")).toJson())
        Robolectric.buildActivity(ScannerHandoverActivity::class.java, intent).create()
        assertEquals("TEST Baumarkt", ScannedReceipt.take(bytes)!!.supplier)
    }
}
