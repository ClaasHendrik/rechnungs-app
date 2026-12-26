package de.chc.rechnung.safety

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.print.InvoicePrinting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.io.File

/** Stands in for Android's Downloads: keeps the entries, and hands out no file, or one that is full, when told to. */
class OddDownloads : ContentProvider() {
    override fun onCreate() = true
    override fun insert(uri: Uri, values: ContentValues?): Uri { val f = File(context!!.cacheDir, "TEST-download-${++last}"); files[last] = f; f.createNewFile(); return Uri.withAppendedPath(uri, "$last") }
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int { files.remove(uri.lastPathSegment!!.toLong())?.delete() ?: return 0; return 1 }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = when (state) {
        State.NO_FILE -> null
        State.FULL -> ParcelFileDescriptor.open(files[uri.lastPathSegment!!.toLong()], ParcelFileDescriptor.MODE_READ_ONLY)
        State.FINE -> ParcelFileDescriptor.open(files[uri.lastPathSegment!!.toLong()], ParcelFileDescriptor.MODE_READ_WRITE)
    }
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
    enum class State { FINE, NO_FILE, FULL }
    companion object { val files = mutableMapOf<Long, File>(); var last = 0L; var state = State.FINE }
}

/** 772: saved to Downloads means every byte is there. Otherwise the caller is told, no empty file stays behind, and the export log does not say saved. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], shadows = [CountedPdf::class, CountedPdfPage::class])
class DownloadsCompleteTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun pdf() = PdfDocument().apply { finishPage(startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())) }
    private val ways = mapOf<String, Pair<String, () -> Uri>>(
        "PDF" to ("TEST" to { InvoicePrinting.saveToDownloads(app, "TEST", pdf()) }),
        "PDF bytes" to ("%PDF TEST" to { InvoicePrinting.saveBytesToDownloads(app, "TEST", "%PDF TEST".toByteArray()) }),
        "e-invoice" to ("<TEST ä/>" to { InvoicePrinting.saveXmlToDownloads(app, "TEST", "<TEST ä/>") }),
        "data" to ("{\"TEST\":\"ä\"}" to { InvoicePrinting.saveJsonToDownloads(app, "TEST", "{\"TEST\":\"ä\"}") }),
    )
    private fun log() = ExportLog.file(app).takeIf { it.exists() }?.readText().orEmpty()
    private fun logged() = log().lines().count { "Downloads gespeichert" in it }

    @Before fun start() { CountedPdf.reset(); OddDownloads.files.clear(); OddDownloads.state = OddDownloads.State.FINE }

    @Test fun complete() {
        Robolectric.buildContentProvider(OddDownloads::class.java).create("media")
        for ((name, way) in ways) {
            val n = logged(); val uri = way.second()
            assertEquals(name, way.first, OddDownloads.files[uri.lastPathSegment!!.toLong()]!!.readText()); assertEquals("$name: in the log", n + 1, logged())
        }
        assertEquals(ways.size, OddDownloads.files.size); assertEquals(0, CountedPdf.open.size)
    }
    @Test fun noFileHandedOut() = refused(OddDownloads.State.NO_FILE)
    @Test fun storageFull() = refused(OddDownloads.State.FULL)
    private fun refused(state: OddDownloads.State) {
        Robolectric.buildContentProvider(OddDownloads::class.java).create("media"); OddDownloads.state = state
        val wrong = ways.mapNotNull { (name, way) ->
            val n = logged(); val told = runCatching { way.second() }.isFailure
            listOfNotNull("$name: not told".takeIf { !told }, "$name: a file stays".takeIf { OddDownloads.files.isNotEmpty() }, "$name: logged as saved".takeIf { logged() != n })
                .also { OddDownloads.files.clear() }.takeIf { it.isNotEmpty() }
        }.flatten()
        assertEquals(emptyList<String>(), wrong); assertEquals(0, CountedPdf.open.size)
    }

    /** Before Android 10 it is an ordinary folder. A copy saved earlier under the same name stays when the new one cannot be written. */
    @Test @Config(sdk = [28]) fun olderAndroid() {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(dir.parentFile!!.toPath()) // as on a phone: Download lies in it
        InvoicePrinting.saveBytesToDownloads(app, "TEST", "alt".toByteArray()); InvoicePrinting.saveXmlToDownloads(app, "TEST", "<TEST/>"); InvoicePrinting.saveJsonToDownloads(app, "TEST", "{}")
        assertEquals("<TEST/>", File(dir, "TEST.xml").readText()); assertEquals("{}", File(dir, "RechnungsApp_Backups/TEST.json").readText())
        val n = logged(); CountedPdf.writingFails = true
        assertTrue(runCatching { InvoicePrinting.saveToDownloads(app, "TEST", pdf()) }.isFailure)
        assertEquals("the earlier copy", "alt", File(dir, "TEST.pdf").readText()); assertEquals("nothing half written", setOf("TEST.pdf", "TEST.xml", "RechnungsApp_Backups"), dir.list()!!.toSet()); assertEquals(n, logged())
        CountedPdf.writingFails = false; InvoicePrinting.saveToDownloads(app, "TEST", pdf()); assertEquals("TEST", File(dir, "TEST.pdf").readText()); assertFalse(File(dir, "TEST.pdf.part").exists())
    }
}
