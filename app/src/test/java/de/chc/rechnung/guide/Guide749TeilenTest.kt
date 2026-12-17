package de.chc.rechnung.guide

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.IncomingFiles
import de.chc.rechnung.round749.Testdateien
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Stands in for another app's file provider: only the display name and size are asked. */
class TeilenTestProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(cols).apply {
            addRow(cols.map { if (it == OpenableColumns.DISPLAY_NAME) uri.lastPathSegment else null }.toTypedArray())
        }
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}

/**
 * 749 (module session, M #12): a file shared to Kontor („Teilen“) – Kontor guesses what it is, the chooser offers the
 * place, „Weiter“ opens the right screen with the file. One TEST file per kind, sent as a real ACTION_SEND intent.
 */
abstract class Guide749TeilenBase : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun teilen(name: String, bytes: ByteArray, mime: String) {
        Robolectric.setupContentProvider(TeilenTestProvider::class.java, AUTHORITY)
        val uri = Uri.parse("content://$AUTHORITY/$name")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { bytes.inputStream() }
        IncomingFiles.offer(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri))
        waitForText("Datei übernehmen")
    }

    @Test fun tabelleWirdZuKunden() {
        seedBase(); startApp()
        teilen("TEST-Kunden.csv", Testdateien.kundenCsv(), "text/csv")
        waitForText("Kontor erkennt eine Tabelle", substring = true)
        shot(n("N749_01_teilen_tabelle"), 1, text("Weiter"))
        tap(text("Weiter"))
        waitForText("Welche Spalte enthält was?")
        shot(n("N749_02_teilen_spalten"), 1, text("Weiter zur Vorschau"))
    }

    @Test fun kontoauszugWirdEingelesen() {
        seedBase(); startApp()
        teilen("TEST-Auszug.xml", Testdateien.camt(), "application/xml")
        waitForText("Als Kontoauszug einlesen")
        shot(n("N749_03_teilen_kontoauszug"), 1, text("Weiter"))
        tap(text("Weiter"))
        waitForText("Zahlungseingänge prüfen")
        waitForText("1 neue Buchung(en) eingelesen", substring = true)
        shot(n("N749_04_teilen_kontoauszug_pruefen"))
    }

    @Test fun pdfWirdBelegOderAlteRechnung() {
        seedBase(); startApp()
        teilen("TEST-Quittung.pdf", javaClass.classLoader!!.getResourceAsStream("einvoice/skia-sample.pdf")!!.readBytes(), "application/pdf")
        waitForText("Als Beleg (Ausgabe) erfassen")
        waitForText("Als alte Rechnung übernehmen")
        shot(n("N749_05_teilen_pdf"), 1, text("Weiter"))
        tap(text("Als alte Rechnung übernehmen")); tap(text("Weiter"))
        waitForText("Alte Rechnung importieren")
    }

    @Test fun eRechnungWieBisher() {
        seedBase(); startApp()
        teilen("TEST-Rechnung.xml", javaClass.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes(), "application/xml")
        waitForText("Als empfangene E-Rechnung speichern")
        tap(text("Weiter"))
        waitForText("E-Rechnung übernehmen?")
    }

    companion object { const val AUTHORITY = "de.chc.rechnung.test.teilen" }
}

/** With „Belege & Ausgaben“ switched off: no Belege targets; a statement gets a friendly note where to switch it on. */
abstract class Guide749OhneBelegeBase : GuideHarness() {
    override val belegeModule = false
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @Test fun ohneBelege() {
        seedBase(); startApp()
        Robolectric.setupContentProvider(TeilenTestProvider::class.java, Guide749TeilenBase.AUTHORITY)
        val pdf = Uri.parse("content://${Guide749TeilenBase.AUTHORITY}/TEST-Quittung.pdf")
        shadowOf(app.contentResolver).registerInputStreamSupplier(pdf) { "%PDF-1.4 TEST".toByteArray().inputStream() }
        IncomingFiles.offer(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, pdf))
        waitForText("Als alte Rechnung übernehmen")
        check(compose.onAllNodes(androidx.compose.ui.test.hasText("Als Beleg (Ausgabe) erfassen")).fetchSemanticsNodes().isEmpty())
        tap(text("Abbrechen"))
        val auszug = Uri.parse("content://${Guide749TeilenBase.AUTHORITY}/TEST-Umsaetze.csv")
        shadowOf(app.contentResolver).registerInputStreamSupplier(auszug) { Testdateien.bankCsv().inputStream() }
        IncomingFiles.offer(Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, auszug))
        waitForText("Zusatzbereiche", substring = true)
        shot(n("N749_06_teilen_ohne_belege"), 1, text("OK"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide749TeilenTabletTest : Guide749TeilenBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide749TeilenPhoneTest : Guide749TeilenBase() { override val phone = true }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide749OhneBelegeTabletTest : Guide749OhneBelegeBase() { override val phone = false }
