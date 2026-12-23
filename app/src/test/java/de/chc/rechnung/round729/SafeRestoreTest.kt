package de.chc.rechnung.round729

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** Review M1: a broken or edited backup database is refused before anything changes; planted triggers never survive. */
@RunWith(AndroidJUnit4::class)
class SafeRestoreTest {
    private suspend fun customerNames() = app.database.customerDao().observeAll().first().map { it.name }.toSet()

    private fun withDb(b: de.chc.rechnung.domain.backup.BackupContents, db: ByteArray) =
        de.chc.rechnung.domain.backup.BackupContents(b.manifest, db, b.settingsJson, b.files, b.readableJson)

    private fun edit(bytes: ByteArray, block: (SQLiteDatabase) -> Unit): ByteArray {
        val f = File(app.cacheDir, "edit.db").apply { delete(); writeBytes(bytes) }
        SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE).use(block)
        File(f.path + "-journal").delete()
        return f.readBytes().also { f.delete() }
    }

    @Test fun brokenOrNewerBackupChangesNothing(): Unit = runBlocking {
        GuideSeed.base(app)
        val backup = BackupService.collect(app)
        GuideSeed.addCustomer(app, Customer(customerNumber = "10901", name = "TEST Bleibt", street = "Weg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
        val before = customerNames()

        val garbage = withDb(backup, ByteArray(8192) { (it % 251).toByte() })
        val e1 = runCatching { BackupService.restore(app, garbage) }.exceptionOrNull()
        assertTrue(e1.toString(), e1 is BackupArchive.InvalidBackupException)
        assertEquals(before, customerNames())

        val newer = withDb(backup, edit(backup.database.bytes()) { it.version = 999 })
        val e2 = runCatching { BackupService.restore(app, newer) }.exceptionOrNull()
        assertTrue(e2.toString(), e2 is BackupArchive.InvalidBackupException && e2.message!!.contains("neueren"))
        assertEquals(before, customerNames())
    }

}

/** Separate class: Robolectric gives each test class its own process here, and a restore re-opens the database. */
@RunWith(AndroidJUnit4::class)
class PlantedTriggerRestoreTest {
    private fun withDb(b: de.chc.rechnung.domain.backup.BackupContents, db: ByteArray) =
        de.chc.rechnung.domain.backup.BackupContents(b.manifest, db, b.settingsJson, b.files, b.readableJson)

    private suspend fun customerNames() = app.database.customerDao().observeAll().first().map { it.name }.toSet()

    private fun edit(bytes: ByteArray, block: (SQLiteDatabase) -> Unit): ByteArray {
        val f = File(app.cacheDir, "edit.db").apply { delete(); writeBytes(bytes) }
        SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE).use(block)
        File(f.path + "-journal").delete()
        return f.readBytes().also { f.delete() }
    }

    @Test fun plantedTriggerAndViewAreGone(): Unit = runBlocking {
        GuideSeed.base(app)
        val backup = BackupService.collect(app)
        val edited = withDb(backup, edit(backup.database.bytes()) {
            it.execSQL("CREATE TRIGGER evil AFTER INSERT ON customers BEGIN UPDATE customers SET notes = 'x'; END")
            it.execSQL("CREATE VIEW spy AS SELECT name FROM customers")
        })
        BackupService.restore(app, edited)
        app.database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM sqlite_master WHERE name IN ('evil', 'spy')").use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
        // The app's own guards are back after the restore.
        app.database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name LIKE 'gobd_%'").use { c ->
            c.moveToFirst(); assertTrue(c.getInt(0) > 0)
        }
        assertTrue(customerNames().isNotEmpty())
    }
}
