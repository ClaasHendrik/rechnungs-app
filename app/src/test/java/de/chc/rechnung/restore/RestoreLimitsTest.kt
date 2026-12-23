package de.chc.rechnung.restore

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.IncomingFiles
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Random

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private fun names() = app.database.openHelper.writableDatabase.query("SELECT name FROM customers ORDER BY name").use { c ->
    buildList { while (c.moveToNext()) add(c.getString(0)) }
}

private fun only(name: String) {
    val db = app.database.openHelper.writableDatabase
    db.execSQL("DELETE FROM customers")
    db.execSQL(
        "INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes) " +
            "VALUES (1, ?, '', '', '', '', '', '', '', '', ?, 1, '')", arrayOf(name, CustomerTaxStatus.values().first().name)
    )
}

private fun contentsOf(file: File) = (BackupService.inspect(file.readBytes(), null) as BackupService.Inspection.Ok).contents

@RunWith(AndroidJUnit4::class)
class SecondRestoreSafetyCopyTest {
    @Ignore("Bug: the safety copy's name has minute resolution; a second restore in the same minute overwrites it (BackupService.restore)")
    @Test fun secondRestoreInTheSameMinuteKeepsTheFirstSafetyCopy(): Unit = runBlocking {
        only("TEST Sicherung")
        val backup = (BackupService.inspect(BackupService.encode(BackupService.collect(app), null), null) as BackupService.Inspection.Ok).contents
        only("TEST Echte Daten") // what the user has now and must be able to get back
        // Wrong backup restored, then restored again at once (two taps, or „the other file“).
        val first = BackupService.restore(app, backup)
        val second = BackupService.restore(app, backup)
        assertNotEquals("two restores, two safety copies", first, second)
        val kept = BackupService.listLocalBackups(app).filter { it.name.startsWith(BackupService.SAFETY_PREFIX) }
        val withRealData = kept.firstOrNull { f -> BackupService.restore(app, contentsOf(f)); names() == listOf("TEST Echte Daten") }
        assertNotNull("the data from before the first restore is still in a safety copy", withRealData)
    }
}

@RunWith(AndroidJUnit4::class)
class LargeBackupRestoreTest {
    @Ignore("Bug: Kontor writes backups of any size but refuses to restore files over 200 MB (BackupScreen, IncomingFiles.MAX_BACKUP_BYTES).")
    @Test fun aBackupKontorWroteCanBeRestored(): Unit = runBlocking {
        val dir = File(app.filesDir, "belege").apply { mkdirs() }
        val random = Random(1) // photos do not compress
        repeat(21) { i -> File(dir, "TEST-foto-$i.jpg").writeBytes(ByteArray(10 * 1024 * 1024).also(random::nextBytes)) }
        val bytes = BackupService.encode(BackupService.collect(app), null)
        assertEquals("the app's own backup is readable by the restore screen",
            bytes.size, IncomingFiles.readCapped(bytes.inputStream(), IncomingFiles.MAX_BACKUP_BYTES)?.size)
    }
}
