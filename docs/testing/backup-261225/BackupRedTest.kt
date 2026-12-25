package de.chc.rechnung.safety

import android.net.Uri
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * What the plan for 772 has to turn green (plan.md, section 5). Red on 771, so it lies here and not in the source tree.
 * To run it: copy it to app/src/test/java/de/chc/rechnung/safety/ ([TestDocuments] is in BackupWrongClockTest.kt there).
 */
@RunWith(AndroidJUnit4::class)
class BackupRedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val config get() = BackupConfig(app)
    private val local get() = BackupService.localDir(app)

    @Before fun place() {
        AppDatabase.closeAndReset() // each test has its own files folder
        TestDocuments.newAddress = false
        TestDocuments.root = File(app.cacheDir, "place").apply { deleteRecursively(); mkdirs() }
        Robolectric.buildContentProvider(TestDocuments::class.java).create(TestDocuments.AUTHORITY)
        config.clearTarget()
        local.listFiles()!!.forEach { it.delete() }
        customer("TEST Erster")
    }

    private fun customer(name: String) = runBlocking { app.database.customerDao().upsert(Customer(name = name)) }
    private fun run(force: Boolean) = runBlocking { BackupService.run(app, force) }
    private fun done(r: BackupService.RunResult): String { assertTrue("$r", r is BackupService.RunResult.Done); return (r as BackupService.RunResult.Done).fileName }
    private fun hashes(f: File) = runCatching { BackupArchive.openFile(f, null).use { BackupArchive.hashes(it) } }.getOrNull()
    private fun realBackup(f: File) = runBlocking { BackupService.collect(app).use { BackupService.writeChecked(it, f, null) } }
    private fun minute() = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)

    /** For example one by hand and at once the one before „Übungsdaten löschen“: both states must be there. */
    @Test fun twoInTheSameMinuteAreTwoFiles() {
        while (true) {
            local.listFiles()!!.forEach { it.delete() }
            val start = minute()
            done(run(force = true)); val first = hashes(local.listFiles()!!.single())
            customer("TEST Zweiter")
            done(run(force = true))
            if (minute() != start) continue // the minute changed in between: this says nothing, once more
            val files = local.listFiles()!!
            assertEquals("files ${files.map { it.name }}", 2, files.size)
            assertEquals("the first one is still there", 1, files.count { hashes(it) == first })
            return
        }
    }

    @Test fun fiveByHandLeaveTheEveningsAlone() {
        val real = File(app.cacheDir, "real.zip").also(::realBackup)
        val now = LocalDateTime.now()
        val evenings = (2L..4L).map { BackupService.fileName(false, now.minusDays(it).withHour(21).withMinute(0), manual = false) }
        val byHand = (1L..4L).map { BackupService.fileName(false, now.minusMinutes(it), manual = true) }
        (evenings + byHand).forEach { real.copyTo(File(local, it)) }
        val fifth = done(run(force = true))
        assertEquals((evenings + byHand + fifth).sorted(), local.list()!!.sorted())
    }

    private fun secondRun(between: () -> Unit) {
        done(run(force = false)); val before = local.list()!!.sorted()
        between()
        assertEquals(BackupService.RunResult.Unchanged, run(force = false))
        assertEquals(before, local.list()!!.sorted())
    }
    @Test fun secondRunWithoutAChange() = secondRun { }
    @Test fun secondRunAfterTheAppWasClosed() = secondRun { AppDatabase.closeAndReset() }

    /**
     * The connection to the one file at the target breaks off once, half way. Where the good backup is kept meanwhile is open
     * (many clouds cannot rename); what counts here is that a whole backup lies at the target afterwards.
     */
    @Test fun writingToTheOneFileBreaksOff() {
        val target = File(TestDocuments.root, "Kontor_Backup.zip").also(::realBackup)
        val good = hashes(target)!!; val half = target.length() / 2
        val uri: Uri = DocumentsContract.buildDocumentUri(TestDocuments.AUTHORITY, target.name)
        config.setTarget(BackupConfig.TargetKind.FILE, uri, "TEST Datei")
        customer("TEST Zweiter")
        var broken = false
        shadowOf(app.contentResolver).registerOutputStreamSupplier(uri) {
            val out = FileOutputStream(target) // opened with "wt": emptied
            if (broken) out else object : OutputStream() {
                var left = half
                override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
                override fun write(b: ByteArray, off: Int, len: Int) {
                    val n = minOf(left, len.toLong()).toInt()
                    out.write(b, off, n); left -= n
                    if (n < len) { broken = true; throw IOException("TEST connection lost") }
                }
                override fun close() = out.close()
            }
        }
        val result = run(force = true)
        assertTrue("the connection did break off", broken)
        val now = hashes(target)
        assertTrue("$result; the target has ${target.length()} bytes and can${if (now == null) "not" else ""} be opened", now != null && (now == good || BackupArchive.ENTRY_DATABASE in now))
    }
}
