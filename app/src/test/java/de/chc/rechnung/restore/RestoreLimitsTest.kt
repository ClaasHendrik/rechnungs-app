package de.chc.rechnung.restore

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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

private fun contentsOf(file: File) = opened(app, file, null)

@RunWith(AndroidJUnit4::class)
class SecondRestoreSafetyCopyTest {
    @Test fun secondRestoreInTheSameMinuteKeepsTheFirstSafetyCopy(): Unit = runBlocking {
        only("TEST Sicherung")
        val backup = backupFile(app, null)
        only("TEST Echte Daten") // what the user has now and must be able to get back
        // Wrong backup restored, then restored again at once (two taps, or „the other file“).
        val first = BackupService.restore(app, contentsOf(backup))
        val second = BackupService.restore(app, contentsOf(backup))
        assertNotEquals("two restores, two safety copies", first, second)
        val kept = BackupService.listLocalBackups(app).filter { it.name.startsWith(BackupService.SAFETY_PREFIX) }
        val withRealData = kept.firstOrNull { f -> BackupService.restore(app, contentsOf(f)); names() == listOf("TEST Echte Daten") }
        assertNotNull("the data from before the first restore is still in a safety copy", withRealData)
    }
}

@RunWith(AndroidJUnit4::class)
class LargeBackupRestoreTest {
    @Test fun aBackupKontorWroteCanBeRestored(): Unit = runBlocking {
        val dir = File(app.filesDir, "belege").apply { mkdirs() }
        val random = Random(1) // photos do not compress
        repeat(21) { i -> File(dir, "TEST-foto-$i.jpg").writeBytes(ByteArray(10 * 1024 * 1024).also(random::nextBytes)) }
        val file = backupFile(app, "TEST-passwort").let { written -> BackupService.receive(app) { written.inputStream() } }!!
        assertTrue(file.length() > 200L * 1024 * 1024)
        opened(app, file, "TEST-passwort").use { c ->
            assertEquals(21, c.files.keys.count { it.startsWith("belege/TEST-foto-") })
            assertTrue(c.files.filterKeys { it.startsWith("belege/TEST-foto-") }.values.all { it.size == 10L * 1024 * 1024 })
        }
    }
}
