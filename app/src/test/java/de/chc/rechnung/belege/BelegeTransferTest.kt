package de.chc.rechnung.belege

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ChangeStamps
import de.chc.rechnung.verbund.BelegeMoved
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.verbund.Verbund
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Moving Belege from Kontor to the separate Belege app (Z 18.12.2026, design §8): Kontor's side and the shared part format. */
@RunWith(AndroidJUnit4::class)
class BelegeTransferTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    private val target = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).addCallback(ChangeStamps.callback(app)).allowMainThreadQueries().build()
    private val targetFiles = File(app.cacheDir, "target-files").apply { deleteRecursively(); mkdirs() }

    @After fun close() {
        target.close(); BelegeMoved.reset(app)
        de.chc.rechnung.verbund.BelegeMirror.openPart = { _, _ -> null }
        de.chc.rechnung.verbund.BelegeMirror.belegeApp = { null }
        de.chc.rechnung.verbund.BelegeMirror.callBelege = { _, _, _, _ -> null }
    }

    /** The Belege app's part (here: [target] plays the Belege app's database) with its take-over record. */
    private fun belegePart(tookOverAt: Long): ByteArray =
        ByteArrayOutputStream().also { BelegeTransfer.write(target.openHelper.readableDatabase, targetFiles, it, tookOverAt) }.toByteArray()

    @Test fun afterTheMoveKontorMirrorsThePairedBelegeApp() = runBlocking {
        seed()
        BelegeTransfer.read(target.openHelper.writableDatabase, targetFiles, ByteArrayInputStream(part()))
        BelegeMoved.confirm(app, at = 777L)
        // In the Belege app: one new receipt, the statement deleted.
        target.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 3), supplier = "TEST Neu", gross = 10.0))
        target.openHelper.writableDatabase.execSQL("DELETE FROM bank_statements")
        de.chc.rechnung.verbund.BelegeMirror.belegeApp = { "de.chc.belege.unterwegs" }
        de.chc.rechnung.verbund.BelegeMirror.openPart = { _, _ -> ByteArrayInputStream(belegePart(777L)) }
        assertTrue(de.chc.rechnung.verbund.BelegeMirror.refresh(app))
        val k = BelegeTransfer.summary(app.database.openHelper.readableDatabase, app.filesDir)
        assertEquals(2, k.receipts); assertEquals(0, k.statements); assertEquals(12950L, k.grossCents)
    }

    @Test fun anotherBelegeAppNeverOverwritesKontorsCopy() = runBlocking {
        seed()
        BelegeMoved.confirm(app, at = 777L)
        // e.g. the Belege app reinstalled: empty, no record of this take-over.
        de.chc.rechnung.verbund.BelegeMirror.belegeApp = { "de.chc.belege.unterwegs" }
        de.chc.rechnung.verbund.BelegeMirror.openPart = { _, _ -> ByteArrayInputStream(belegePart(0L)) }
        assertEquals(false, de.chc.rechnung.verbund.BelegeMirror.refresh(app))
        val k = BelegeTransfer.summary(app.database.openHelper.readableDatabase, app.filesDir)
        assertEquals(1, k.receipts); assertEquals(1, k.statements); assertEquals(1, k.files)
    }

    @Test fun beforeTheMoveNothingIsMirrored() = runBlocking {
        seed()
        de.chc.rechnung.verbund.BelegeMirror.belegeApp = { "de.chc.belege.unterwegs" }
        de.chc.rechnung.verbund.BelegeMirror.openPart = { _, _ -> error("must not be asked") }
        assertEquals(false, de.chc.rechnung.verbund.BelegeMirror.refresh(app))
    }

    private fun seed(): Long = runBlocking {
        // The app database is a process-wide singleton: start every test from empty Belege tables and folder.
        BelegeBackupPart.TABLES.forEach { app.database.openHelper.writableDatabase.execSQL("DELETE FROM $it") }
        File(app.filesDir, BelegeBackupPart.FILES_DIR).deleteRecursively()
        File(app.filesDir, BelegeBackupPart.FILES_DIR).apply { mkdirs() }.resolve("TEST-beleg-1.jpg").writeBytes(byteArrayOf(1, 2, 3, 4))
        val id = app.database.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 119.5, fileName = "TEST-beleg-1.jpg"))
        app.database.expenseDao().upsert(app.database.expenseDao().getById(id)!!.copy(note = "TEST geändert")) // rev 2
        app.database.bankStatementDao().upsert(BankStatement(year = 2026, month = 11, fileName = "TEST-auszug.pdf"))
        id
    }

    private fun part(): ByteArray = ByteArrayOutputStream().also { BelegeTransfer.write(app.database.openHelper.readableDatabase, app.filesDir, it) }.toByteArray()

    @Test fun rowsFilesAndStampsArriveUnchanged() = runBlocking {
        val id = seed()
        val before = app.database.expenseDao().getById(id)!!
        assertEquals(2, before.rev)
        val got = BelegeTransfer.read(target.openHelper.writableDatabase, targetFiles, ByteArrayInputStream(part()))
        assertEquals(1, got.receipts); assertEquals(1, got.statements); assertEquals(11950L, got.grossCents)
        val after = target.expenseDao().getById(id)!!
        assertEquals(before, after) // same id, same stamps (rev, changedAt, changedBy): a move is not a change
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), File(targetFiles, "belege/TEST-beleg-1.jpg").readBytes())
        // The stamp triggers are back after the copy: a real change counts again.
        target.expenseDao().upsert(after.copy(note = "TEST danach"))
        assertEquals(3, target.expenseDao().getById(id)!!.rev)
    }

    @Test fun takingOverTwiceKeepsOneCopy() {
        seed()
        val p = part()
        BelegeTransfer.read(target.openHelper.writableDatabase, targetFiles, ByteArrayInputStream(p))
        val second = BelegeTransfer.read(target.openHelper.writableDatabase, targetFiles, ByteArrayInputStream(p))
        assertEquals(1, BelegeTransfer.summary(target.openHelper.readableDatabase, targetFiles).receipts)
        assertEquals(1, second.receipts)
    }

    @Test fun incompletePartIsRefused() {
        seed()
        // A part that promises more than it carries (as after a broken copy).
        val zin = ZipInputStream(ByteArrayInputStream(part()))
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zout ->
            while (true) {
                val e = zin.nextEntry ?: break
                var bytes = zin.readBytes()
                if (e.name == "part.json") {
                    val o = JSONObject(String(bytes)); o.getJSONObject("summary").getJSONObject("counts").put("expenses", 5)
                    bytes = o.toString().toByteArray()
                }
                zout.putNextEntry(java.util.zip.ZipEntry(e.name)); zout.write(bytes); zout.closeEntry()
            }
        }
        try {
            BelegeTransfer.read(target.openHelper.writableDatabase, targetFiles, ByteArrayInputStream(out.toByteArray()))
            fail("expected Mismatch")
        } catch (e: BelegeTransfer.Mismatch) {
            assertEquals(5, e.expected.receipts); assertEquals(1, e.actual.receipts)
        }
    }

    @Test fun kontorProviderOffersPartAndTakesConfirmation() {
        seed()
        val p = Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
        val info = p.call(BelegeHandoverContract.METHOD_INFO, null, null)!!
        assertEquals(0L, info.getLong(BelegeHandoverContract.KEY_MOVED_AT))
        assertEquals(1, BelegeTransfer.Summary.fromJson(JSONObject(info.getString(BelegeHandoverContract.KEY_SUMMARY)!!)).receipts)
        val uri = Verbund.providerUri(app.packageName).buildUpon().appendEncodedPath(BelegeHandoverContract.PATH_PART).build()
        val zip = p.openFile(uri, "r")!!.let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes() }
        assertEquals(1, BelegeTransfer.read(target.openHelper.writableDatabase, targetFiles, ByteArrayInputStream(zip)).receipts)
        assertEquals(null, p.openFile(uri, "w"))
        assertTrue(p.call(BelegeHandoverContract.METHOD_CONFIRM, null, null)!!.getLong(BelegeHandoverContract.KEY_MOVED_AT) > 0L)
        assertTrue(BelegeMoved.movedAt(app) > 0L)
    }

    /** M #36: „Übungsdaten löschen“ asks the paired Belege app to delete its practice receipts – only after the move. */
    @Test fun practiceDeleteReachesTheBelegeAppAfterTheMove() = runBlocking {
        val calls = mutableListOf<String>()
        de.chc.rechnung.verbund.BelegeMirror.belegeApp = { "de.chc.belege.unterwegs" }
        de.chc.rechnung.verbund.BelegeMirror.callBelege = { _, pkg, method, _ ->
            calls += "$pkg $method"; android.os.Bundle().apply { putInt(BelegeHandoverContract.KEY_IDS, 3) }
        }
        assertEquals(null, de.chc.rechnung.verbund.BelegeMirror.deletePractice(app))
        assertEquals(emptyList<String>(), calls)
        BelegeMoved.confirm(app, at = 777L)
        assertEquals(3, de.chc.rechnung.verbund.BelegeMirror.deletePractice(app))
        assertEquals(listOf("de.chc.belege.unterwegs " + BelegeHandoverContract.METHOD_DELETE_PRACTICE), calls)
        // The Kontor side really calls it (one line in PracticeData.delete, before its own receipts go).
        val src = File("src/main/java/de/chc/rechnung/domain/PracticeData.kt").readText()
        assertTrue(src.indexOf("BelegeMirror.deletePractice(app)") in 1 until src.indexOf("deletePracticeReceipts(app)"))
    }
}
