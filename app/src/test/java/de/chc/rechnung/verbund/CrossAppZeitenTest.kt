package de.chc.rechnung.verbund

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ChangeStamps
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenHandoverContract as H
import de.chc.rechnung.zeiten.ZeitenTransfer
import de.chc.verbund.Verbund
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.ByteArrayOutputStream
import java.time.LocalDate

/**
 * Cross-app, end to end (S, M #34): moving Zeiten to the Zeiten app over Kontor's REAL provider and ContentResolver,
 * then Gesamtsicherung with the Zeiten app present and missing, and the restore. [zeitenDb] plays the Zeiten app's
 * database. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class CrossAppZeitenTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val zeitenDb = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).addCallback(ChangeStamps.callback(app)).allowMainThreadQueries().build()

    @After fun clean() {
        zeitenDb.close(); ZeitenMoved.reset(app)
        ZeitenMirror.openPart = { ctx, pkg -> ctx.contentResolver.openInputStream(Verbund.providerUri(pkg).buildUpon().appendEncodedPath(H.PATH_PART).build()) }
        ZeitenMirror.zeitenApp = { Verbund.findSibling(it, Verbund.ZEITEN_PACKAGES) }
    }

    private fun kontorMinutes() = ZeitenTransfer.summary(app.database.openHelper.readableDatabase).minutes

    @Test fun moveThenBackupWithAndWithoutTheZeitenAppThenRestore() = runBlocking {
        ZeitenTransfer.TABLES.reversed().forEach { app.database.openHelper.writableDatabase.execSQL("DELETE FROM $it") }
        val pid = app.database.projectDao().upsert(Project(name = "TEST Baustelle"))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 90))
        Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
        val kontorPkg = app.packageName

        // 1.–3. The Zeiten app asks, pulls the part through the ContentResolver, imports, and only then confirms.
        val offered = ZeitenTransfer.Summary.fromJson(JSONObject(Verbund.call(app, kontorPkg, H.METHOD_INFO)!!.getString(H.KEY_SUMMARY)!!))
        assertEquals(90L, offered.minutes)
        val part = app.contentResolver.openInputStream(Verbund.providerUri(kontorPkg).buildUpon().appendEncodedPath(H.PATH_PART).build())!!
        assertEquals(offered, part.use { ZeitenTransfer.read(zeitenDb.openHelper.writableDatabase, it) })
        val movedAt = Verbund.call(app, kontorPkg, H.METHOD_CONFIRM)!!.getLong(H.KEY_MOVED_AT)
        assertTrue(movedAt > 0)

        // 4. Hours go on in the Zeiten app.
        zeitenDb.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 3), minutes = 30))
        val zeitenPart = { ByteArrayOutputStream().also { ZeitenTransfer.write(zeitenDb.openHelper.readableDatabase, it, tookOverAt = movedAt) }.toByteArray() }

        // 5. Backup with the Zeiten app there: mirrored first → 120 minutes in the backup.
        ZeitenMirror.zeitenApp = { "de.chc.zeiten" }
        ZeitenMirror.openPart = { _, _ -> zeitenPart().inputStream() }
        val withApp = BackupService.collect(app)
        assertEquals(120L, kontorMinutes())

        // 6. Zeiten app missing: backup still works, the last mirror stays.
        ZeitenMirror.zeitenApp = { null }
        ZeitenMirror.openPart = { _, _ -> error("must not be asked") }
        BackupService.collect(app)
        assertEquals(120L, kontorMinutes())

        // 7. Restore brings back the Zeiten app's state; Zeiten stays moved.
        app.database.openHelper.writableDatabase.execSQL("DELETE FROM time_entries")
        BackupService.restore(app, withApp)
        assertEquals(120L, kontorMinutes())
        assertEquals(movedAt, ZeitenMoved.movedAt(app))
    }
}
