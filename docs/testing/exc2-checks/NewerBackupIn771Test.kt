package de.chc.rechnung.restore

import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * A backup of 772 (schema 45) offered to 771. Run once in today's source (it writes both kinds to build/from772), then with
 * these files in app/build/from772 inside the source of 771: nothing may change there, and it must say why.
 */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class NewerBackupIn771Test {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @Test fun newerBackup() = runBlocking<Unit> {
        GuideSeed.base(app); val day = java.time.LocalDate.of(2026, 9, 1)
        val i = app.invoiceRepository.finalize(GuideSeed.draft(app, app.database.customerDao().getAll().first().id), day); Reminders.create(app, i.id, day.plusDays(30), 10, 0.0)
        val out = File("build/from772").apply { mkdirs() }; val version = app.database.openHelper.readableDatabase.version
        if (version > 44) { backupFile(app, null).copyTo(File(out, "offen.zip"), true); backupFile(app, "TEST-Passwort").copyTo(File(out, "geschuetzt.rabk"), true); return@runBlocking }
        val rows = dumpTables(app.database.openHelper.writableDatabase); val files = dumpFiles(app)
        for ((name, password) in listOf("offen.zip" to null, "geschuetzt.rabk" to "TEST-Passwort")) {
            val b = opened(app, File(out, name), password); assertEquals(45, b.manifest.dbVersion); println("ZZ $name: compatible ${BackupService.isCompatible(app, b.manifest)}"); assertEquals(false, BackupService.isCompatible(app, b.manifest))
            // Even past the page's own question the restore itself refuses.
            val e = runCatching { BackupService.restore(app, b) }.exceptionOrNull(); println("ZZ $name: restore says ${e?.message}"); assertTrue(e != null)
            assertEquals(rows, dumpTables(app.database.openHelper.writableDatabase)); assertEquals(files, dumpFiles(app))
        }
    }
}
