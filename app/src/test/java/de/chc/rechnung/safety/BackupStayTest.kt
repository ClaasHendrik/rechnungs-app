package de.chc.rechnung.safety

import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File
import java.time.LocalDateTime

/** 772: the rule of [BackupTidyTest] with a real backup, on the phone and in a folder of another app. */
@RunWith(AndroidJUnit4::class)
class BackupStayTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val config get() = BackupConfig(app)
    private val local get() = BackupService.localDir(app)
    private val place get() = TestDocuments.root

    @Before fun place() {
        AppDatabase.closeAndReset() // each test has its own files folder
        TestDocuments.newAddress = false; TestDocuments.size = { it.length() }
        TestDocuments.root = File(app.cacheDir, "place").apply { deleteRecursively(); mkdirs() }
        Robolectric.buildContentProvider(TestDocuments::class.java).create(TestDocuments.AUTHORITY)
        config.setTarget(BackupConfig.TargetKind.FOLDER, DocumentsContract.buildTreeDocumentUri(TestDocuments.AUTHORITY, TestDocuments.ROOT), "TEST Ordner")
        local.listFiles()!!.forEach { it.delete() }
        runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Erster")) }
    }

    private fun realBackup(f: File) = runBlocking { BackupService.collect(app).use { BackupService.writeChecked(it, f, null) } }
    private fun run(force: Boolean) = runBlocking { BackupService.run(app, force) }
    private fun done(r: BackupService.RunResult): String { assertTrue("$r", r is BackupService.RunResult.Done); return (r as BackupService.RunResult.Done).fileName }
    private fun evenings(range: IntRange) = range.map { BackupService.fileName(false, LocalDateTime.now().minusDays(it.toLong()).withHour(21).withMinute(0), manual = false) }
    private fun put(dir: File, names: List<String>, text: String = "TEST") = names.onEach { File(dir, it).writeText(text) }
    private fun names(dir: File) = dir.list()!!.sorted()

    @Test fun fiveByHandLeaveTheEveningsAlone() {
        val real = File(app.cacheDir, "real.zip").also(::realBackup)
        val now = LocalDateTime.now()
        val evenings = (2L..4L).map { BackupService.fileName(false, now.minusDays(it).withHour(21).withMinute(0), manual = false) }
        val byHand = (1L..4L).map { BackupService.fileName(false, now.minusMinutes(it), manual = true) }
        (evenings + byHand).forEach { real.copyTo(File(local, it)) }
        val fifth = done(run(force = true))
        assertEquals((evenings + byHand + fifth).sorted(), local.list()!!.sorted())
    }

    @Test fun byHandLeavesTheEveningsInTheFolderAlone() {
        val now = LocalDateTime.now().withHour(12)
        val evenings = put(place, evenings(2..5))
        val byHand = put(place, (1..11).map { BackupService.fileName(false, now.minusDays(1).minusMinutes(it.toLong()), manual = true) })
        val new = done(run(force = true))
        // Ten newest, and with today and yesterday the evenings of three more days.
        assertEquals((evenings.take(3) + byHand.take(9) + new).sorted(), names(place))
    }

    /** What the storage says about sizes: nothing at all, or 0 for a copy with nothing in it. */
    @Test fun folderWithoutSizes() {
        TestDocuments.size = { null }
        val old = put(place, evenings(1..12))
        assertEquals((old.take(9) + done(run(force = true))).sorted(), names(place))
    }
    @Test fun emptyCopyInTheFolderTakesNoPlace() {
        val old = put(place, evenings(1..12)); File(place, old[2]).writeText("")
        assertEquals((old.take(10) + done(run(force = true))).sorted(), names(place))
    }

    /** The storage keeps only a part of the new copy: no older one goes for it. A size of 0 is one it does not know yet. */
    @Test fun onlyAPartArrived() {
        val old = put(place, evenings(1..12)); val fresh = { f: File -> f.name !in old }
        TestDocuments.size = { if (fresh(it)) it.length() - 1 else it.length() }
        assertEquals((old + done(run(force = true))).sorted(), names(place))
    }
    @Test fun sizeNotKnownYet() {
        val old = put(place, evenings(1..12)); val fresh = { f: File -> f.name !in old }
        TestDocuments.size = { if (fresh(it)) 0 else it.length() }
        assertEquals((old.take(9) + done(run(force = true))).sorted(), names(place))
    }

    @Test fun filesOfTheUserStay() {
        val mine = put(place, listOf("Urlaub.zip", BackupService.FILE_PREFIX + "2020-01-01_2100 wichtig.zip", BackupService.FILE_PREFIX + "alt.zip"))
        val old = put(place, evenings(1..11)); val again = put(place, listOf(old.last().replace(".zip", " (1).zip")))
        assertEquals("a copy the storage gave a number is ours", 1, again.size)
        assertEquals((mine + old.take(9) + done(run(force = true))).sorted(), names(place))
    }
}
