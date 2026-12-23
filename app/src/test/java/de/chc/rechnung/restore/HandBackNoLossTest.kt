package de.chc.rechnung.restore

import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeBackupPart
import de.chc.rechnung.belege.BelegeJson as J
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ChangeStamps
import de.chc.rechnung.verbund.BelegeMirror
import de.chc.rechnung.verbund.BelegeMoved
import de.chc.rechnung.verbund.HandbackBatch
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.verbund.ZeitenMirror
import de.chc.rechnung.verbund.ZeitenMoved
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.rechnung.zeiten.ZeitenTransfer
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import de.chc.verbund.KontorBelegeContract as CB
import de.chc.verbund.KontorZeitenContract as CZ

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private fun sql() = app.database.openHelper.writableDatabase

/**
 * C5: an early test device whose receipts or hours were moved into the extra app hands everything back to Kontor.
 * [other] plays the extra app's own database (Robolectric runs one app per test). TEST data only.
 */
abstract class HandBackBase {
    protected val other = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
        .addCallback(ChangeStamps.callback(app)).allowMainThreadQueries().build()
    protected val otherFiles = File(app.cacheDir, "extra-app-files").apply { deleteRecursively(); mkdirs() }
    protected fun otherSql() = other.openHelper.writableDatabase

    @After fun reset() {
        other.close(); BelegeMoved.reset(app); ZeitenMoved.reset(app)
    }

    /** Rows of [tables] without the change stamps, which Kontor's triggers set themselves. */
    protected fun rows(db: androidx.sqlite.db.SupportSQLiteDatabase, tables: List<String>): Map<String, List<String>> =
        dumpTables(db, columnsByTable(db).filterKeys { it in tables }
            .mapValues { (_, c) -> c - setOf("rev", "changedAt", "changedBy") })

    protected fun answer(b: Bundle?): JSONObject {
        val o = JSONObject(b!!.getString(CB.KEY_JSON)!!)
        assertTrue(o.toString(), !o.has("error"))
        return o.getJSONObject("ok")
    }
    protected fun belege(req: JSONObject) = answer(KontorBelegeHandlers.call(app, CB.HANDBACK, req.toString(), null))
    protected fun zeiten(req: JSONObject) = answer(KontorZeitenHandlers.call(app, CZ.HANDBACK, req.toString()))

    /** The extra app holds two receipts with everything set, a correction, split lines, a statement and bank lines. */
    protected fun fillBelege(files: File) {
        seedEveryTable(otherSql())
        val dir = File(files, BelegeBackupPart.FILES_DIR).apply { mkdirs() }
        otherSql().query("SELECT fileName FROM expenses UNION SELECT fileName FROM bank_statements").use { c ->
            while (c.moveToNext()) File(dir, c.getString(0)).writeBytes(c.getString(0).toByteArray())
        }
    }

    /** The „rows“ request as the Belege app's KontorHandback builds it. */
    protected suspend fun rowsRequest(batch: String): JSONObject {
        val e = other.expenseDao().getAll()
        val names = e.mapNotNull { it.fileName } + other.bankStatementDao().getAll().map { it.fileName }
        for (n in names) { // pushFile: the app copies each file into Kontor first
            val f = File(File(otherFiles, BelegeBackupPart.FILES_DIR), n)
            val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
            KontorBelegeHandlers.call(app, CB.ADD_FILE, n, Bundle().apply { putParcelable(CB.KEY_FILE, pfd) })
        }
        return JSONObject().put("batchId", batch).put("mode", "rows")
            .put("expenses", J.array(e, J::expense))
            .put("corrections", J.array(other.expenseDao().allCorrections(), J::correction))
            .put("lines", J.array(other.expenseLineDao().forExpenses(e.map { it.id }), J::line))
            .put("statements", J.array(other.bankStatementDao().getAll(), J::statement))
            .put("bankLines", J.array(other.bankLineDao().getAll(), J::bankLine))
            .put("mappings", J.array(listOf(de.chc.rechnung.belege.BankCsvMapping("TEST-signature-1", "TEST-mapping-1", 20001L),
                de.chc.rechnung.belege.BankCsvMapping("TEST-signature-2", "TEST-mapping-2", 20002L)), J::mapping))
    }
}

/** Data entered in the extra app on its own comes to an empty Kontor: same rows, same values, same files, once. */
@RunWith(AndroidJUnit4::class)
class BelegeRowsHandBackTest : HandBackBase() {
    @Test fun everyColumnAndFileArrivesOnce(): Unit = runBlocking {
        fillBelege(otherFiles)
        val req = rowsRequest("TEST-batch-rows")
        belege(req)
        // Kontor was empty, so the new ids are 1 and 2 again and the rows compare 1:1. Bank lines are numbered in
        // the order they are sent (newest first), and nothing refers to their id: compared without it.
        fun content(t: Map<String, List<String>>) =
            t + ("bank_lines" to t.getValue("bank_lines").map { it.substringAfter('|') }.sorted())
        assertEquals(content(rows(otherSql(), BelegeBackupPart.TABLES)), content(rows(sql(), BelegeBackupPart.TABLES)))
        val arrived = File(app.filesDir, BelegeBackupPart.FILES_DIR)
        File(otherFiles, BelegeBackupPart.FILES_DIR).listFiles()!!.forEach {
            assertTrue(it.name, File(arrived, it.name).readBytes().contentEquals(it.readBytes()))
        }
        val before = rows(sql(), BelegeBackupPart.TABLES)
        belege(req) // the answer was lost, the app tries again
        assertEquals(before, rows(sql(), BelegeBackupPart.TABLES))
    }
}

/** The same for hours: projects and entries keep their links to customer, order, offer, item and invoice. */
@RunWith(AndroidJUnit4::class)
class ZeitenRowsHandBackTest : HandBackBase() {
    @Test fun everyColumnAndLinkArrivesOnce(): Unit = runBlocking {
        seedEveryTable(sql()) // Kontor's customers, orders, invoices … with ids 1 and 2
        unguarded(sql()) {
            listOf("time_entries", "projects").forEach { sql().execSQL("DELETE FROM $it") }
            sql().execSQL("DELETE FROM sqlite_sequence WHERE name IN ('projects', 'time_entries')")
        }
        seedEveryTable(otherSql())
        val req = JSONObject().put("batchId", "TEST-batch-z").put("mode", "rows")
            .put("projects", ZeitenJson.array(other.projectDao().getAll(), ZeitenJson::project))
            .put("entries", ZeitenJson.array(other.timeEntryDao().getAll(), ZeitenJson::entry))
        zeiten(req)
        assertEquals(rows(otherSql(), ZeitenTransfer.TABLES), rows(sql(), ZeitenTransfer.TABLES))
        zeiten(req)
        assertEquals(2, rows(sql(), ZeitenTransfer.TABLES)["time_entries"]!!.size)
    }
}

/** Moved data (Kontor's copy is read-only): the hand-back refreshes the copy, frees it, and can run twice. */
abstract class MovedBase : HandBackBase() {
    protected val movedAt = 1_766_000_000_000L
    protected fun belegePart(at: Long = movedAt) =
        ByteArrayOutputStream().also { BelegeTransfer.write(otherSql(), otherFiles, it, at) }.toByteArray()

    protected fun belegeMovedToExtraApp() {
        fillBelege(otherFiles)
        BelegeMoved.confirm(app, movedAt)
        BelegeMirror.belegeApp = { "de.chc.belege" }
        BelegeMirror.openPart = { _, _ -> belegePart().inputStream() }
    }
    protected fun movedRequest(batch: String) = JSONObject().put("batchId", batch).put("mode", "moved").put("tookOverAt", movedAt)

    @After fun hooks() {
        val (open, find) = defaults
        BelegeMirror.openPart = open; BelegeMirror.belegeApp = find
    }
    private val defaults = BelegeMirror.openPart to BelegeMirror.belegeApp
}

@RunWith(AndroidJUnit4::class)
class BelegeMovedHandBackTest : MovedBase() {
    @Test fun everythingComesBackAlsoTheSecondTime(): Unit = runBlocking {
        belegeMovedToExtraApp()
        // First try: the Belege app does not answer → nothing changes, still moved, can be retried.
        BelegeMirror.openPart = { _, _ -> null }
        val refused = KontorBelegeHandlers.call(app, CB.HANDBACK, movedRequest("TEST-b").toString(), null)
        assertTrue(refused!!.getString(CB.KEY_JSON)!!.contains("error"))
        assertEquals(movedAt, BelegeMoved.movedAt(app))
        assertTrue(rows(sql(), BelegeBackupPart.TABLES).values.all { it.isEmpty() })

        BelegeMirror.openPart = { _, _ -> belegePart().inputStream() }
        val first = belege(movedRequest("TEST-b"))
        assertEquals(0L, BelegeMoved.movedAt(app))
        assertEquals(rows(otherSql(), BelegeBackupPart.TABLES), rows(sql(), BelegeBackupPart.TABLES))
        val files = File(otherFiles, BelegeBackupPart.FILES_DIR).listFiles()!!
        files.forEach { assertTrue(it.name, File(File(app.filesDir, BelegeBackupPart.FILES_DIR), it.name).readBytes().contentEquals(it.readBytes())) }

        val before = rows(sql(), BelegeBackupPart.TABLES)
        assertEquals(first.toString(), belege(movedRequest("TEST-b")).toString())
        assertEquals(before, rows(sql(), BelegeBackupPart.TABLES))
    }

}

/** One class per case: Robolectric gives each class its own process, so no rows of another case are left over. */
@RunWith(AndroidJUnit4::class)
class BelegeInterruptedHandBackTest : MovedBase() {
    @Test fun interruptedHandBackIsFinishedByTheRetry(): Unit = runBlocking {
        belegeMovedToExtraApp()
        BelegeMirror.refresh(app)
        val summary = BelegeTransfer.summary(sql(), app.filesDir).toJson().toString()
        // The process died right after this line of movedBack; BelegeMoved.reset never ran.
        app.database.handbackDao().insert(HandbackBatch("TEST-b", "belege", summary, 1L))
        belege(movedRequest("TEST-b"))
        assertEquals("Kontor is writable again", 0L, BelegeMoved.movedAt(app))
    }

}

@RunWith(AndroidJUnit4::class)
class BelegeLostTakeOverHandBackTest : MovedBase() {
    /** The take-over reached Kontor, but its answer was lost: the Belege app holds a copy and does not know it moved. */
    @Test fun lostTakeOverAnswerDoesNotDoubleTheReceipts(): Unit = runBlocking {
        fillBelege(otherFiles)
        BelegeTransfer.read(sql(), app.filesDir, belegePart(0).inputStream()) // Kontor's own data = what the app copied
        BelegeMoved.confirm(app, movedAt)
        belege(rowsRequest("TEST-lost"))
        assertEquals(2, app.database.expenseDao().getAll().size)
        assertEquals(0L, BelegeMoved.movedAt(app))
    }
}

@RunWith(AndroidJUnit4::class)
class ZeitenMovedHandBackTest : HandBackBase() {
    private val movedAt = 1_766_000_000_000L
    private val defaults = ZeitenMirror.openPart to ZeitenMirror.zeitenApp

    @After fun hooks() { ZeitenMirror.openPart = defaults.first; ZeitenMirror.zeitenApp = defaults.second }

    @Test fun everythingComesBackAlsoTheSecondTime(): Unit = runBlocking {
        seedEveryTable(sql())
        seedEveryTable(otherSql())
        otherSql().execSQL("UPDATE time_entries SET description = 'TEST only in the extra app' WHERE id = 2")
        ZeitenMoved.confirm(app, movedAt)
        ZeitenMirror.zeitenApp = { "de.chc.zeiten" }
        ZeitenMirror.openPart = { _, _ ->
            ByteArrayOutputStream().also { ZeitenTransfer.write(otherSql(), it, movedAt) }.toByteArray().inputStream()
        }
        val req = JSONObject().put("batchId", "TEST-z").put("mode", "moved").put("tookOverAt", movedAt)
        val first = zeiten(req)
        assertEquals(0L, ZeitenMoved.movedAt(app))
        assertEquals(rows(otherSql(), ZeitenTransfer.TABLES), rows(sql(), ZeitenTransfer.TABLES))
        assertEquals(first.toString(), zeiten(req).toString())
        assertEquals(rows(otherSql(), ZeitenTransfer.TABLES), rows(sql(), ZeitenTransfer.TABLES))
    }
}

/** The confirmation never reached Kontor: the copy is handed back into a Kontor that still works with the originals. */
@RunWith(AndroidJUnit4::class)
class BelegeUnconfirmedCopyHandBackTest : MovedBase() {
    @Test fun nothingDoubledAndTheLaterVersionWins(): Unit = runBlocking {
        fillBelege(otherFiles)
        BelegeTransfer.read(sql(), app.filesDir, belegePart(0).inputStream())
        unguarded(otherSql()) {
            otherSql().execSQL("UPDATE expenses SET note = 'TEST changed in the app', changedAt = changedAt + 1000 WHERE id = 1")
        }
        unguarded(sql()) { sql().execSQL("UPDATE expenses SET note = 'TEST changed in Kontor', changedAt = changedAt + 1000 WHERE id = 2") }
        belege(rowsRequest("TEST-unconfirmed"))
        assertEquals(listOf("TEST changed in the app", "TEST changed in Kontor"),
            app.database.expenseDao().getAll().sortedBy { it.id }.map { it.note })
        assertEquals(2, rows(sql(), BelegeBackupPart.TABLES)["expense_corrections"]!!.size)
        assertEquals(2, rows(sql(), BelegeBackupPart.TABLES)["expense_lines"]!!.size)
        assertEquals(2, rows(sql(), BelegeBackupPart.TABLES)["bank_statements"]!!.size)
    }
}

/** A bank line both sides know: the booking made in the Belege app is not forgotten. */
@RunWith(AndroidJUnit4::class)
class BelegeBookedLineHandBackTest : HandBackBase() {
    @Test fun openLineInKontorTakesTheBooking(): Unit = runBlocking {
        fillBelege(otherFiles)
        otherSql().execSQL("UPDATE bank_lines SET status = 'BOOKED'")
        val line = other.bankLineDao().getAll().first { it.dedupeKey == "TEST-dedupeKey-1" }
        app.database.bankLineDao().insert(line.copy(id = 0, status = "NEW", invoiceId = null))
        belege(rowsRequest("TEST-booked"))
        val kontor = app.database.bankLineDao().getAll().first { it.dedupeKey == line.dedupeKey }
        assertEquals("BOOKED", kontor.status)
        assertEquals(line.invoiceId, kontor.invoiceId)
    }
}

/** The same for hours: lost take-over answer, and a stop between saving the batch and freeing Kontor. */
@RunWith(AndroidJUnit4::class)
class ZeitenLostTakeOverHandBackTest : HandBackBase() {
    @Test fun noHourTwiceAndKontorIsWritable(): Unit = runBlocking {
        seedEveryTable(sql())
        seedEveryTable(otherSql()) // the copy the Zeiten app took over
        unguarded(sql()) { sql().execSQL("UPDATE time_entries SET invoiceId = 1 WHERE id = 1") }
        unguarded(otherSql()) { otherSql().execSQL("UPDATE time_entries SET invoiceId = NULL WHERE id = 1") }
        ZeitenMoved.confirm(app, 1_766_000_000_000L)
        val req = JSONObject().put("batchId", "TEST-z-lost").put("mode", "rows")
            .put("projects", ZeitenJson.array(other.projectDao().getAll(), ZeitenJson::project))
            .put("entries", ZeitenJson.array(other.timeEntryDao().getAll(), ZeitenJson::entry))
        zeiten(req)
        assertEquals(2, app.database.projectDao().getAll().size)
        assertEquals(2, app.database.timeEntryDao().getAll().size)
        assertEquals("billed stays billed", 1L, app.database.timeEntryDao().getById(1)!!.invoiceId)
        assertEquals(0L, ZeitenMoved.movedAt(app))
    }
}

@RunWith(AndroidJUnit4::class)
class ZeitenInterruptedHandBackTest : HandBackBase() {
    @Test fun retryFreesKontor(): Unit = runBlocking {
        val movedAt = 1_766_000_000_000L
        ZeitenMoved.confirm(app, movedAt)
        app.database.handbackDao().insert(HandbackBatch("TEST-z", "zeiten", "{}", 1L))
        zeiten(JSONObject().put("batchId", "TEST-z").put("mode", "moved").put("tookOverAt", movedAt))
        assertEquals(0L, ZeitenMoved.movedAt(app))
    }
}
