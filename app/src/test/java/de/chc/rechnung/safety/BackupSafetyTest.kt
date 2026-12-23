package de.chc.rechnung.safety

import android.database.sqlite.SQLiteDatabase
import android.os.CancellationSignal
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupContents
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.FileBlob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.concurrent.thread

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

private fun count(file: File, dir: File): Int {
    val copy = File(dir, "count.db").also { file.copyTo(it, overwrite = true) }
    return SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
        db.rawQuery("SELECT COUNT(*) FROM customers", null).use { it.moveToFirst(); it.getInt(0) }
    }.also { SQLiteDatabase.deleteDatabase(copy) }
}

/** A read that is still running keeps SQLite from emptying the -wal: the backup must hold the newest data all the same. */
@RunWith(AndroidJUnit4::class)
class BackupDuringALongReadTest {
    @Test fun newestDataIsInTheBackup(): Unit = runBlocking {
        app.database.customerDao().upsert(Customer(name = "TEST Vorher"))
        app.database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val live = app.getDatabasePath(BackupService.DB_NAME)
        val before = app.database.customerDao().getAll().size
        val stop = CancellationSignal()
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING
        SQLiteDatabase.openDatabase(live.path, null, flags).use { other ->
            val read = thread {
                runCatching {
                    other.rawQuery("WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 4000000000) " +
                        "SELECT COUNT(*) + (SELECT COUNT(*) FROM customers) FROM n", null, stop).use { it.moveToFirst() }
                }
            }
            Thread.sleep(500) // the read has begun and keeps its view of the data
            repeat(8) { app.database.customerDao().upsert(Customer(name = "TEST Neu $it")) }
            BackupService.collect(app).use { c ->
                assertTrue("the read is still running", read.isAlive)
                assertTrue("the read held the log back", File(live.path + "-wal").length() > 0)
                assertEquals(before + 8, count((c.database as FileBlob).file, app.cacheDir))
                assertEquals(before + 8, c.manifest.customers)
            }
            stop.cancel()
            read.join()
        }
    }
}

/** A sound SQLite file that is not ours, or one the app can't update, is refused before anything changes. */
@RunWith(AndroidJUnit4::class)
class ForeignDatabaseRestoreTest {
    private suspend fun refused(prepare: (SQLiteDatabase) -> Unit): String {
        val file = File(app.cacheDir, "foreign.db").also { SQLiteDatabase.deleteDatabase(it) }
        SQLiteDatabase.openOrCreateDatabase(file, null).use(prepare)
        val real = BackupService.collect(app)
        val foreign = BackupContents(real.manifest, FileBlob(file), real.settingsJson, emptyMap(), null, null)
        val message = runCatching { BackupService.restore(app, foreign) }.exceptionOrNull()?.message.orEmpty()
        real.close()
        assertEquals(1, app.database.customerDao().getAll().count { it.name == "TEST Bleibt" })
        assertFalse(app.getDatabasePath(BackupService.DB_NAME).parentFile!!.list()!!.any { ".trial" in it || it.endsWith(".restore") })
        return message
    }

    @Test fun foreignFilesChangeNothing(): Unit = runBlocking {
        app.database.customerDao().upsert(Customer(name = "TEST Bleibt"))
        assertTrue(refused { it.execSQL("CREATE TABLE notes (id INTEGER)") }.contains("gehört nicht zu Kontor"))
        assertTrue(refused { it.execSQL("CREATE TABLE notes (id INTEGER)"); it.version = 20 }.contains("gehört nicht zu Kontor"))
        val tables = listOf("customers", "products", "invoices", "invoice_line_items")
        assertTrue(refused { db -> tables.forEach { db.execSQL("CREATE TABLE $it (id INTEGER)") }; db.version = 20 }.contains("lässt sich mit dieser App-Version nicht öffnen"))
    }
}
