package de.chc.rechnung.restore

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.backup.BackupManifest
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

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
        // The file as that version wrote it, built by hand: the test then only depends on the format, not on classes.
        val manifest = BackupManifest(2, "2026-12-01T10:00", "TEST", version, 2, 2, 0, null, 1)
        val zip = zipOf(
            "manifest.json" to manifest.toJson().toString().toByteArray(),
            "database/rechnungen.db" to app.getDatabasePath(name).readBytes(),
            "settings.json" to "{}".toByteArray(),
            "files/belege/TEST-alt.jpg" to byteArrayOf(1, 2, 3)
        )
        BackupService.restore(app, opened(app, java.io.File(app.cacheDir, "alt-$version.zip").apply { writeBytes(zip) }, null))

        val db = app.database.openHelper.writableDatabase // runs the migrations and Room's schema check
        assertTrue(db.version >= 44)
        val after = dumpTables(db, columns)
        rows.keys.forEach { assertEquals("table $it (from schema $version)", rows[it], after[it]) }
        assertEquals(mapOf("belege/TEST-alt.jpg" to "010203"), dumpFiles(app))
    }
}

private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip -> entries.forEach { (n, d) -> zip.putNextEntry(ZipEntry(n)); zip.write(d); zip.closeEntry() } }
    return out.toByteArray()
}

@RunWith(AndroidJUnit4::class) class Backup36RestoreTest : OlderBackup(36)
@RunWith(AndroidJUnit4::class) class Backup40RestoreTest : OlderBackup(40)
@RunWith(AndroidJUnit4::class) class Backup43RestoreTest : OlderBackup(43)
@RunWith(AndroidJUnit4::class) class Backup44RestoreTest : OlderBackup(44)
