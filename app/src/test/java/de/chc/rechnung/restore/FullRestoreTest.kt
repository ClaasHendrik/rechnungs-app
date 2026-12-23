package de.chc.rechnung.restore

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private fun sql() = app.database.openHelper.writableDatabase

/** Everything in Kontor: company settings, two rows in every table, files in every folder. */
private suspend fun fillKontor(tag: String) {
    app.settingsRepository.save(GuideSeed.COMPANY.copy(businessName = "TEST $tag"))
    app.settingsRepository.setUiChoice("TEST_choice", tag)
    seedEveryTable(sql())
    seedFiles(app, tag)
}

/** A new phone: no rows, no files, no settings. */
private suspend fun emptyKontor() {
    val db = sql()
    unguarded(db) { db.userTables().forEach { db.execSQL("DELETE FROM `$it`") } }
    app.filesDir.listFiles()?.filter { it.name != "datastore" }?.forEach { it.deleteRecursively() }
    app.settingsRepository.importRaw(JSONObject())
}

/** Settings as they were saved; a restore adds the day it ran (recurring invoices, 734). */
private suspend fun settings(): Map<String, String> {
    val raw = app.settingsRepository.exportRaw()
    return raw.keys().asSequence().filter { !it.contains("restored", ignoreCase = true) }
        .associateWith { raw.getJSONObject(it).toString() }
}

private fun inspect(bytes: ByteArray, password: String?) =
    (BackupService.inspect(bytes, password) as BackupService.Inspection.Ok).contents

/**
 * C5: a full backup restored into an empty Kontor brings back every table and every file with the same content.
 * One class per scenario: Robolectric gives each class its own process, and a restore re-opens the database.
 */
@RunWith(AndroidJUnit4::class)
class FullRestoreIntoEmptyKontorTest {
    @Test fun everyTableAndEveryFileComesBack(): Unit = runBlocking {
        fillKontor("full")
        val rows = dumpTables(sql())
        val files = dumpFiles(app)
        val saved = settings()
        assertTrue("every table must hold rows: ${rows.filterValues { it.size != 2 }.keys}", rows.values.all { it.size == 2 })
        assertTrue("schema has ${rows.size} tables", rows.size >= 40)
        val bytes = BackupService.encode(BackupService.collect(app), "TEST-passwort-123")

        emptyKontor()
        assertTrue(dumpTables(sql()).values.all { it.isEmpty() })
        assertTrue(dumpFiles(app).isEmpty())

        BackupService.restore(app, inspect(bytes, "TEST-passwort-123"))

        val after = dumpTables(sql())
        assertEquals(rows.keys, after.keys)
        rows.keys.forEach { assertEquals("table $it", rows[it], after[it]) }
        assertEquals(files.keys, dumpFiles(app).keys)
        files.keys.forEach { assertEquals("file $it", files[it], dumpFiles(app)[it]) }
        assertEquals(saved, settings())
    }
}

/** C5: restoring over existing data replaces it completely, and the safety copy brings the old state back. */
@RunWith(AndroidJUnit4::class)
class RestoreOverExistingDataTest {
    @Test fun replacesEverythingAndSafetyCopyUndoesIt(): Unit = runBlocking {
        fillKontor("old")
        val backup = BackupService.encode(BackupService.collect(app), null)
        // Life goes on: rows and files change after the backup.
        sql().execSQL("DELETE FROM expenses WHERE id = 2")
        sql().execSQL("UPDATE customers SET name = 'TEST neuer Name' WHERE id = 1")
        File(app.filesDir, "belege/TEST-neu.jpg").writeBytes(byteArrayOf(9))
        File(app.filesDir, "belege/TEST-beleg-1.jpg").writeBytes(byteArrayOf(8))
        val before = dumpTables(sql())
        val beforeFiles = dumpFiles(app)

        val safety = BackupService.restore(app, inspect(backup, null))
        assertTrue(!File(app.filesDir, "belege/TEST-neu.jpg").exists())
        assertEquals(2, dumpTables(sql())["expenses"]!!.size)

        BackupService.restore(app, inspect(File(BackupService.localDir(app), safety).readBytes(), null))
        val undone = dumpTables(sql())
        before.keys.forEach { assertEquals("table $it", before[it], undone[it]) }
        assertEquals(beforeFiles, dumpFiles(app))
    }
}
