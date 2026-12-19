package de.chc.rechnung.verbund

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeBackupPart
import de.chc.rechnung.belege.BelegeHandoverContract as H
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ChangeStamps
import de.chc.rechnung.domain.backup.BackupService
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
import java.io.File
import java.time.LocalDate

/**
 * Cross-app, end to end (S, M #34): moving Belege to the Belege app over Kontor's REAL provider and ContentResolver
 * (the calls the Belege app's KontorHandover makes), then Kontor's Gesamtsicherung with the Belege app present and
 * missing, and the restore. [belegeDb] plays the Belege app's database (Robolectric runs one app per test). TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class CrossAppBelegeTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val belegeDb = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).addCallback(ChangeStamps.callback(app)).allowMainThreadQueries().build()
    private val belegeFiles = File(app.cacheDir, "belege-app-files").apply { deleteRecursively(); mkdirs() }

    @After fun clean() {
        belegeDb.close(); BelegeMoved.reset(app)
        BelegeMirror.openPart = { ctx, pkg -> ctx.contentResolver.openInputStream(Verbund.providerUri(pkg).buildUpon().appendEncodedPath(H.PATH_PART).build()) }
        BelegeMirror.belegeApp = { Verbund.findSibling(it, Verbund.BELEGE_PACKAGES) }
    }

    private fun kontor() = BelegeTransfer.summary(app.database.openHelper.readableDatabase, app.filesDir)
    private fun belegeApp() = BelegeTransfer.summary(belegeDb.openHelper.readableDatabase, belegeFiles)

    @Test fun moveThenBackupWithAndWithoutTheBelegeAppThenRestore() = runBlocking {
        // Kontor holds one TEST receipt with its photo.
        BelegeBackupPart.TABLES.forEach { app.database.openHelper.writableDatabase.execSQL("DELETE FROM $it") }
        File(app.filesDir, BelegeBackupPart.FILES_DIR).apply { deleteRecursively(); mkdirs() }.resolve("TEST-beleg-1.jpg").writeBytes(byteArrayOf(1, 2, 3))
        app.database.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 119.5, fileName = "TEST-beleg-1.jpg"))
        Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
        val kontorPkg = app.packageName

        // 1. The Belege app asks Kontor what there is (KontorHandover.askKontor).
        val info = Verbund.call(app, kontorPkg, H.METHOD_INFO)!!
        val offered = BelegeTransfer.Summary.fromJson(JSONObject(info.getString(H.KEY_SUMMARY)!!))
        assertEquals(1, offered.receipts); assertEquals(11950L, offered.grossCents); assertEquals(0L, info.getLong(H.KEY_MOVED_AT))

        // 2. It pulls the part through the ContentResolver (KontorHandover.openPart) and imports it.
        val part = app.contentResolver.openInputStream(Verbund.providerUri(kontorPkg).buildUpon().appendEncodedPath(H.PATH_PART).build())!!
        val got = part.use { BelegeTransfer.read(belegeDb.openHelper.writableDatabase, belegeFiles, it) }
        assertEquals(offered, got)
        assertEquals(offered, belegeApp())

        // 3. Only then it confirms; Kontor keeps its copy read-only from now on.
        val movedAt = Verbund.call(app, kontorPkg, H.METHOD_CONFIRM)!!.getLong(H.KEY_MOVED_AT)
        assertTrue(movedAt > 0); assertEquals(movedAt, BelegeMoved.movedAt(app))
        assertEquals(movedAt, Verbund.call(app, kontorPkg, H.METHOD_INFO)!!.getLong(H.KEY_MOVED_AT))

        // 4. Work goes on in the Belege app: one more receipt.
        belegeDb.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 4), supplier = "TEST Tankstelle", gross = 50.0))
        val belegePart = { ByteArrayOutputStream().also { BelegeTransfer.write(belegeDb.openHelper.readableDatabase, belegeFiles, it, movedAt) }.toByteArray() }

        // 5. Gesamtsicherung with the Belege app there: Kontor mirrors first, so the backup holds both receipts.
        BelegeMirror.belegeApp = { "de.chc.belege" }
        BelegeMirror.openPart = { _, _ -> belegePart().inputStream() }
        val withApp = BackupService.collect(app)
        assertEquals(2, kontor().receipts); assertEquals(16950L, kontor().grossCents)

        // 6. Belege app missing (uninstalled / other phone): the backup still works and keeps the last mirror.
        BelegeMirror.belegeApp = { null }
        BelegeMirror.openPart = { _, _ -> error("must not be asked") }
        BackupService.collect(app)
        assertEquals(2, kontor().receipts)

        // 7. Something goes wrong in Kontor's copy; restoring the backup brings back the Belege app's state.
        app.database.openHelper.writableDatabase.execSQL("DELETE FROM expenses")
        assertEquals(0, kontor().receipts)
        BackupService.restore(app, withApp)
        assertEquals(2, kontor().receipts); assertEquals(16950L, kontor().grossCents)
        assertEquals(movedAt, BelegeMoved.movedAt(app)) // still moved: the restore does not hand the Belege back to Kontor
    }
}
