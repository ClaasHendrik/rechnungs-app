package de.chc.rechnung.restore

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupContents
import de.chc.rechnung.domain.backup.BackupManifest
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/**
 * C5: a backup made with an older app (schema 36, 40, 43, 44) restores into today's Kontor; every row and column the old
 * version had is still there with the same value after the migrations.
 */
abstract class OlderBackup(private val version: Int) {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun nothingIsLost(): Unit = runBlocking {
        val name = "old$version.db"
        lateinit var columns: Map<String, List<String>>
        lateinit var rows: Map<String, List<String>>
        helper.createDatabase(name, version).use { db ->
            seedEveryTable(db)
            columns = columnsByTable(db)
            rows = dumpTables(db)
        }
        assertTrue(rows.values.all { it.size == 2 })
        val contents = BackupContents(
            BackupManifest(BackupArchive.FORMAT_VERSION, "2026-12-01T10:00", "TEST", version, 2, 2, 0, null, 1),
            app.getDatabasePath(name).readBytes(), "{}", mapOf("belege/TEST-alt.jpg" to byteArrayOf(1, 2, 3))
        )
        BackupService.restore(app, (BackupService.inspect(BackupService.encode(contents, null), null) as BackupService.Inspection.Ok).contents)

        val db = app.database.openHelper.writableDatabase // runs the migrations and Room's schema check
        assertTrue(db.version >= 44)
        val after = dumpTables(db, columns)
        rows.keys.forEach { assertEquals("table $it (from schema $version)", rows[it], after[it]) }
        assertEquals(mapOf("belege/TEST-alt.jpg" to "010203"), dumpFiles(app))
    }
}

@RunWith(AndroidJUnit4::class) class Backup36RestoreTest : OlderBackup(36)
@RunWith(AndroidJUnit4::class) class Backup40RestoreTest : OlderBackup(40)
@RunWith(AndroidJUnit4::class) class Backup43RestoreTest : OlderBackup(43)
@RunWith(AndroidJUnit4::class) class Backup44RestoreTest : OlderBackup(44)
