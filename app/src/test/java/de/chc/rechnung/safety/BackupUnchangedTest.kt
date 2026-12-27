package de.chc.rechnung.safety

import android.database.sqlite.SQLiteDatabase
import android.provider.DocumentsContract
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ChangeStamps
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.domain.HandoverCheck
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupCompare
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.FileBlob
import de.chc.rechnung.verbund.BelegeMirror
import de.chc.rechnung.verbund.BelegeMoved
import de.chc.rechnung.verbund.ZeitenMirror
import de.chc.rechnung.verbund.ZeitenMoved
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenTransfer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

/** 772: an evening without a change writes nothing, but only while the last backup is still there. */
@RunWith(AndroidJUnit4::class)
class BackupUnchangedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val config get() = BackupConfig(app)
    private val local get() = BackupService.localDir(app)
    private val place get() = TestDocuments.root
    private val folder get() = DocumentsContract.buildTreeDocumentUri(TestDocuments.AUTHORITY, TestDocuments.ROOT)
    private val oneFile get() = File(place, "Kontor_Backup.zip")
    private val now = System.currentTimeMillis()
    private val day = 24L * 60 * 60 * 1000
    private val belege = BelegeMirror.belegeApp to BelegeMirror.openPart
    private val zeiten = ZeitenMirror.zeitenApp to ZeitenMirror.openPart

    @Before fun place() {
        AppDatabase.closeAndReset() // each test has its own files folder
        TestDocuments.newAddress = false; TestDocuments.size = { it.length() }
        TestDocuments.root = File(app.cacheDir, "place").apply { deleteRecursively(); mkdirs() }
        Robolectric.buildContentProvider(TestDocuments::class.java).create(TestDocuments.AUTHORITY)
        config.clearTarget(); config.password = null
        local.listFiles()!!.forEach { it.delete() }
        customer("TEST Erster")
    }
    @After fun back() {
        BelegeMirror.belegeApp = belege.first; BelegeMirror.openPart = belege.second; BelegeMoved.reset(app)
        ZeitenMirror.zeitenApp = zeiten.first; ZeitenMirror.openPart = zeiten.second; ZeitenMoved.reset(app)
    }

    private fun customer(name: String) = runBlocking { app.database.customerDao().upsert(Customer(name = name)) }
    private fun run(force: Boolean = false, at: Long = now) = runBlocking { BackupService.run(app, force, manual = force, now = at) }
    private fun written(r: BackupService.RunResult = run()): String { assertTrue("$r", r is BackupService.RunResult.Done); return (r as BackupService.RunResult.Done).fileName }
    private fun unchanged(at: Long = now) {
        val before = local.list()!!.sorted() to place.list()!!.sorted()
        assertEquals(BackupService.RunResult.Unchanged, run(at = at))
        assertEquals(before, local.list()!!.sorted() to place.list()!!.sorted())
    }
    private fun toFolder() = config.setTarget(BackupConfig.TargetKind.FOLDER, folder, "TEST Ordner")
    private fun toOneFile() { oneFile.writeText(""); config.setTarget(BackupConfig.TargetKind.FILE, DocumentsContract.buildDocumentUri(TestDocuments.AUTHORITY, oneFile.name), "TEST Datei") }

    private fun whole(f: File) = assertTrue(BackupArchive.ENTRY_DATABASE in BackupArchive.openFile(f, null).use { BackupArchive.hashes(it) })

    // ---- nothing changed

    @Test fun nothingChanged() { written(); unchanged(); unchanged() }
    @Test fun appClosedAndOpened() { written(); AppDatabase.closeAndReset(); unchanged(); AppDatabase.closeAndReset(); unchanged() }
    @Test fun nothingChangedInTheFolder() { toFolder(); written(); unchanged() }
    @Test fun nothingChangedInOneFile() { toOneFile(); written(); unchanged() }
    @Test fun afterABackupByHand() { toFolder(); written(run(force = true)); unchanged() }
    @Test fun byHandAlwaysWrites() { written(); written(run(force = true)); assertEquals(2, local.list()!!.size) }
    /** In a folder the same address is enough, the name only together with the right size. */
    @Test fun sizeNotNamedOrNewAddress() {
        toFolder(); TestDocuments.size = { null }; written(); unchanged()
        TestDocuments.size = { it.length() }; TestDocuments.newAddress = true; customer("TEST Zweiter"); written(); unchanged()
        TestDocuments.size = { null }; unchanged() // the address it has now is the one remembered
    }
    /** One file can be written by another phone as well: without a size nobody knows whose data lies there. */
    @Test fun oneFileWithoutASize() { toOneFile(); TestDocuments.size = { null }; written(); written() }

    /** After the move to the extra apps, their data is fetched before every backup: the same rows, other bytes. */
    @Test fun refreshedFromTheExtraApps() = runBlocking {
        val other = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).addCallback(ChangeStamps.callback(app)).allowMainThreadQueries().build()
        val files = File(app.cacheDir, "other").apply { deleteRecursively(); mkdirs() }
        try {
            repeat(3) { other.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 3), supplier = "TEST $it", gross = 10.0 + it)) }
            val pid = other.projectDao().upsert(Project(name = "TEST Baustelle"))
            repeat(3) { other.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2 + it), minutes = 90)) }
            BelegeMoved.confirm(app, at = 777L); ZeitenMoved.confirm(app, at = 777L)
            var asked = 0
            BelegeMirror.belegeApp = { "test.belege" }; ZeitenMirror.zeitenApp = { "test.zeiten" }
            BelegeMirror.openPart = { _, _ -> asked++; ByteArrayOutputStream().also { BelegeTransfer.write(other.openHelper.readableDatabase, files, it, 777L) }.toByteArray().inputStream() }
            ZeitenMirror.openPart = { _, _ -> asked++; ByteArrayOutputStream().also { ZeitenTransfer.write(other.openHelper.readableDatabase, it, tookOverAt = 777L) }.toByteArray().inputStream() }
            written(); unchanged(); assertEquals(4, asked)
            assertEquals(3, app.database.timeEntryDao().getAll().size)
            other.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 9), minutes = 15)); written()
            other.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 9), supplier = "TEST Neu", gross = 5.0)); written(); unchanged()
        } finally { other.close() }
    }

    // ---- something changed

    /** Every column of every table, each by itself. The tables are read from the database, so one added later is tested as well. */
    @Test fun everyColumnOfEveryTable() = runBlocking {
        BackupService.collect(app).use { contents ->
            val file = (contents.database as FileBlob).file // changed here: made-up values are nothing the app could read
            fun names(sql: String, at: Int = 0) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db -> db.rawQuery(sql, null).use { c -> List(c.count) { c.moveToPosition(it); c.getString(at) } } }
            fun sql(vararg all: String) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db -> all.forEach(db::execSQL) }
            fun compare() = BackupCompare.valueOf(contents, contents.staging!!)!!
            val tables = names("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT IN ('android_metadata', 'sqlite_sequence')")
            sql(*names("SELECT name FROM sqlite_master WHERE type = 'trigger'").map { "DROP TRIGGER `$it`" }.toTypedArray())
            fun sample(type: String, n: Int) = when (type) { "TEXT" -> "'TEST$n'"; "BLOB" -> "x'0$n'"; "REAL" -> "$n.5"; else -> "$n" }
            var before = compare(); var columns = 0
            for (t in tables) {
                val cols = names("PRAGMA table_info(`$t`)", 1).zip(names("PRAGMA table_info(`$t`)", 2))
                sql("DELETE FROM `$t`", "INSERT INTO `$t` (${cols.joinToString { "`${it.first}`" }}) VALUES (${cols.joinToString { sample(it.second, 1) }})")
                val row = compare(); assertTrue("$t: a row", row != before)
                for ((c, type) in cols) {
                    sql("UPDATE `$t` SET `$c` = ${sample(type, 2)}"); assertTrue("$t.$c", compare() != row); columns++
                    sql("UPDATE `$t` SET `$c` = ${sample(type, 1)}")
                }
                assertEquals("$t: put back", row, compare()); before = row
            }
            println("ZZ ${tables.size} tables, $columns columns")
            assertTrue("invoices" in tables && "customers" in tables && "expenses" in tables && "time_entries" in tables)
            sql("PRAGMA user_version = 1"); assertTrue("version", compare() != before)
            sql("PRAGMA user_version = ${app.database.openHelper.readableDatabase.version}", "UPDATE android_metadata SET locale = 'xx'"); assertEquals("language", before, compare())
        }
    }
    private suspend fun compare(): String = BackupService.collect(app).use { BackupCompare.valueOf(it, it.staging!!) }!!

    /** Two equal rows and one of them deleted, 1 and „1“, nothing and empty, the same rows in another order. */
    @Test fun rowsThatLookAlike() = runBlocking {
        val db = app.database.openHelper.writableDatabase
        db.execSQL("CREATE TABLE test_rows (a, b)")
        suspend fun rows(vararg v: String): String { db.execSQL("DELETE FROM test_rows"); v.forEach { db.execSQL("INSERT INTO test_rows VALUES ($it)") }; return compare() }
        val all = listOf(rows(), rows("1, 2"), rows("1, 2", "1, 2"), rows("1, 2", "1, 2", "1, 2"), rows("'1', 2"), rows("1.0, 2"), rows("x'31', 2"), rows("NULL, 2"), rows("'', 2"), rows("2, 1"),
            rows("'ab', 'c'"), rows("'a', 'bc'"), rows("1, 1", "2, 2"), rows("1, 2", "2, 1"))
        assertEquals(all.size, all.toSet().size)
        assertEquals(rows("1, 2", "3, 4", "5, 6"), rows("5, 6", "1, 2", "3, 4"))
        db.execSQL("DROP TABLE test_rows"); AppDatabase.closeAndReset()
    }

    @Test fun oneSetting() { written(); runBlocking { app.settingsRepository.exportRaw().let { it.put("test_new", org.json.JSONObject().put("t", "i").put("v", 1)); app.settingsRepository.importRaw(it) } }; written(); unchanged() }
    @Test fun oneFileOfTheApp() {
        written(); val f = File(app.filesDir, "test-new/TEST.bin").apply { parentFile!!.mkdirs() }
        f.writeText("a"); written(); unchanged(); f.writeText("b"); written(); f.renameTo(File(f.path + "2")); written(); File(f.path + "2").delete(); written(); unchanged()
    }
    @Test fun otherLinesOfTheLog() { written(); ExportLog.record(app, "PDF", "TEST Datensicherung"); written(); unchanged() }

    /** The log is left out of the comparison only, not of the backup. */
    @Test fun theLogIsInTheBackup() {
        written(); customer("TEST Zweiter"); val name = written()
        BackupArchive.read(File(local, name).readBytes()).let { c ->
            val log = c.files.getValue("protokoll/export-protokoll.txt").open().bufferedReader().readLines()
            assertEquals(listOf("Datensicherung"), log.map { ExportLog.parse(it)!!.action })
        }
    }

    // ---- the last backup is no longer there

    @Test fun copyOnThePhoneGoneOrShort() {
        toFolder(); val a = File(local, written()); a.delete(); val b = File(local, written()); unchanged()
        b.writeBytes(b.readBytes().dropLast(1).toByteArray()); written(); unchanged()
    }
    @Test fun fileInTheFolderGoneOrShort() {
        toFolder(); File(place, written()).delete(); val b = File(place, written()); unchanged()
        b.writeText("TEST"); val c = File(place, written()); unchanged(); c.writeText(""); written(); unchanged()
    }
    @Test fun oneFileGoneOrShort() {
        toOneFile(); written(); oneFile.writeText("TEST"); written(); whole(oneFile); unchanged()
        oneFile.delete(); assertTrue(run() != BackupService.RunResult.Unchanged)
    }
    @Test fun folderNoLongerReachable() { toFolder(); written(); place.deleteRecursively(); val r = run(); assertTrue("$r", r != BackupService.RunResult.Unchanged) }

    @Test fun otherTargetOrPassword() {
        written(); toFolder(); written(); unchanged(); toOneFile(); written(); unchanged()
        config.password = "TEST-Passwort-1234"; assertTrue(written().endsWith(".rabk")); unchanged(); config.password = null; written()
    }

    /** Said every time, not hidden by „nothing has changed“. */
    @Test fun passwordUnreadable() {
        config.password = "TEST-Passwort-1234"; written()
        app.getSharedPreferences(BackupConfig.PREFS_NAME, 0).edit().putString("password_enc", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA").commit()
        repeat(2) { val r = run(); assertTrue("$r", r is BackupService.RunResult.Failed); assertNotNull(config.lastError) }
    }

    /** By hand, broken off half way, and the storage still names the size from before. */
    @Test fun brokenOffRun() {
        toOneFile(); written(); oneFile.length().let { n -> TestDocuments.size = { n } }; unchanged()
        val uri = config.targetUri!!; val resolver = org.robolectric.Shadows.shadowOf(app.contentResolver); var broken = true
        resolver.registerOutputStreamSupplier(uri) { val out = oneFile.outputStream(); if (!broken) out else object : java.io.OutputStream() {
            override fun write(b: Int) { out.write(b); throw java.io.IOException("TEST connection lost") }
            override fun close() = out.close()
        } }
        val r = run(force = true); assertTrue("$r", r is BackupService.RunResult.Failed)
        broken = false; written(); TestDocuments.size = { it.length() }; assertEquals(null, config.lastError); whole(oneFile); unchanged()
    }
    /** The app is closed while it writes: nobody notes a failure. */
    @Test fun appClosedWhileWriting() {
        toOneFile(); written()
        val resolver = org.robolectric.Shadows.shadowOf(app.contentResolver); var seen: String? = "?"
        resolver.registerOutputStreamSupplier(config.targetUri!!) { seen = config.lastHash; oneFile.outputStream() }
        run(force = true); assertEquals("forgotten before the target is touched", null, seen)
    }

    // ---- time

    @Test fun newAfterThirtyDays() {
        written(run(at = now)); for (d in 1..29) unchanged(now + d * day)
        written(run(at = now + 30 * day)); unchanged(now + 31 * day)
        written(run(at = now)) // the clock was ahead and is right again
    }
    @Test fun weeklyNotLaterThanThirtyDays() {
        config.frequency = BackupConfig.Frequency.WEEKLY
        written(run(at = now)); for (d in listOf(7, 14, 21)) unchanged(now + d * day); written(run(at = now + 28 * day))
        config.frequency = BackupConfig.Frequency.DAILY
    }

    /** Nine quiet days are no reason for the warning „älter als 7 Tage“, nine days without a run are. */
    @Test fun quietWeekWithoutAWarning() = runBlocking {
        toFolder(); written(run(at = now)); val today = LocalDate.now()
        suspend fun warned(on: LocalDate) = HandoverCheck.check(app, TaxAdvisorExport.Period(today.minusDays(30), today, "TEST"), on).count { "älter als 7 Tage" in it.text }
        for (d in 1..9) unchanged(now + d * day)
        assertEquals(0, warned(today.plusDays(9))); assertEquals(1, warned(today.plusDays(18)))
    }
}
