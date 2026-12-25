package de.chc.rechnung.restore

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.ui.components.Unfinished
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Unfinished input is part of the backup. After a restore the records have the numbers from the backup, so the input must be the
 * one from the backup too: input typed later could meet another record with the same number. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class KeptInputAfterRestoreTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun inputAndRecordNumbersComeFromTheSameBackup(): Unit = runBlocking {
        val first = app.database.customerDao().upsert(Customer(name = "TEST Familie Kern"))
        Unfinished.write(app, Unfinished.Slot("customer", first, 1000, byteArrayOf(1)))
        val backup = backupFile(app, null)

        val later = app.database.customerDao().upsert(Customer(name = "TEST Familie Brandt"))
        Unfinished.write(app, Unfinished.Slot("customer", later, 2000, byteArrayOf(2)))
        val safety = BackupService.restore(app, opened(app, backup, null))

        assertEquals(null, app.database.customerDao().getById(later))
        val kept = Unfinished.read(app, "customer")!!
        assertEquals(first, kept.recordId); assertArrayEquals(byteArrayOf(1), kept.payload)
        assertTrue(File(app.filesDir, "unfinished").listFiles()!!.none { it.readBytes().contentEquals(byteArrayOf(2)) })
        // What was typed after the backup is in the safety copy, like everything else from after the backup.
        BackupService.restore(app, opened(app, File(BackupService.localDir(app), safety), null))
        assertEquals(later, Unfinished.read(app, "customer")!!.recordId)
        assertEquals("TEST Familie Brandt", app.database.customerDao().getById(later)!!.name)
    }
}
