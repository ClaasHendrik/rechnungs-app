package de.chc.rechnung.load

import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

/**
 * C7 load test: up to which amount of receipt photos and PDFs do backup and restore still work? Runs the real
 * [BackupService] with 200 and with 450 MB of free memory (a phone app usually has 256 to 512 MB in total) and grows
 * the files until it fails or the list ends; a restore counts as working only if records and files are all there again.
 * Not part of the normal suite; writes a few GB of temporary files and takes several minutes. To run it, remove the @Ignore line and call
 * `./gradlew :app:testGeneralDebugUnitTest --tests 'de.chc.rechnung.load.BackupSizeLoadTest'`;
 * the table is written to app/build/load/backup.md. A server JVM is not Android: read the limits as approximate.
 */
@Ignore("Load test (memory). Remove this line to run it; see the class comment.")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupSizeLoadTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val out = StringBuilder()
    private fun line(s: String) { out.appendLine(s); println(s) }

    @Before fun init() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    }

    /** Fills the heap until only [mb] are free. */
    private fun ballast(mb: Int): MutableList<ByteArray> {
        repeat(3) { System.gc() }
        val rt = Runtime.getRuntime()
        var fill = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory()) - mb * MB
        val held = mutableListOf<ByteArray>()
        // Small blocks: large ones could split the free memory and fake a shortage.
        while (fill >= CHUNK) { held += ByteArray(CHUNK); fill -= CHUNK + 16 }
        return held
    }

    /** Runs [block] with limited memory. True if it fit. */
    private fun fits(mb: Int, block: suspend () -> Unit): String {
        var held: MutableList<ByteArray>? = null
        return try {
            held = ballast(mb)
            runBlocking { block() }
            "works"
        } catch (e: OutOfMemoryError) {
            held?.clear()
            line("<!-- ${e.message}: " + e.stackTrace.filter { "chc" in it.className || "zip" in it.className || "ByteArray" in it.className }.take(4).joinToString(" < ") + " -->")
            "**out of memory**"
        } finally {
            held?.clear()
        }
    }

    /** Photos do not compress, so random bytes stand for them. */
    private fun receiptFiles(totalMb: Int) {
        val dir = File(app.filesDir, "belege").apply { deleteRecursively(); mkdirs() }
        val r = Random(totalMb)
        for (i in 0 until totalMb * 1024 / FILE_KB) File(dir, "beleg-$i.jpg").writeBytes(r.nextBytes(FILE_KB * 1024))
    }

    @Test fun backupAndRestore() {
        runBlocking { GuideSeed.base(app) }
        // Roughly: a phone with a 256 MB limit per app, and one with 512 MB.
        series("new business", 200, listOf(10, 40, 50, 140, 300, 600))
        series("new business", 450, listOf(100, 140, 600))
        runBlocking { TenYearData.fill(app) }
        series("ten years of records", 200, listOf(0, 30, 100, 300, 600))
        series("ten years of records", 450, listOf(80, 120, 600))
        // With a password: below 16 MB the file is encrypted as one block, above it in segments.
        BackupConfig(app).password = "TEST-geheim-123"
        series("ten years of records, with password", 200, listOf(0, 10, 100, 600))
        BackupConfig(app).password = null
        File("build/load").apply { mkdirs() }
        File("build/load/backup.md").writeText(out.toString())
    }

    private fun series(records: String, headroom: Int, sizes: List<Int>) {
        line(""); line("**$records, $headroom MB free memory**"); line("")
        line("| Files in the backup | = receipts of $FILE_KB KB | Backup | Restore onto this phone | Restore onto a new phone |"); line("|---|---|---|---|---|")
        for (mb in sizes) if (!oneSize(headroom, mb)) break
    }

    /** Records and files on the phone, to see whether a failed restore damaged anything. */
    private fun state(): List<Long> = runBlocking {
        val files = File(app.filesDir, "belege").listFiles().orEmpty()
        listOf(app.database.customerDao().getAll().size.toLong(), app.database.invoiceDao().getAll().size.toLong(),
            files.size.toLong(), files.sumOf { it.length() })
    }

    /** Empties database and files (keeping the backup file aside), runs [block], then puts the old database back. */
    private fun onNewPhone(backup: File, block: (File) -> String): String {
        val copy = backup.copyTo(File(app.cacheDir, "load-" + backup.name), overwrite = true)
        val keep = File(app.cacheDir, "load-db").apply { deleteRecursively(); mkdirs() }
        val dbDir = app.getDatabasePath("rechnungen.db").parentFile!!
        fun dbFiles() = dbDir.listFiles().orEmpty().filter { it.name.startsWith("rechnungen.db") }
        AppDatabase.closeAndReset()
        dbFiles().forEach { it.copyTo(File(keep, it.name)); it.delete() }
        File(app.filesDir, "belege").deleteRecursively()
        BackupService.localDir(app).deleteRecursively()
        try {
            return block(copy)
        } finally {
            copy.delete()
            AppDatabase.closeAndReset()
            dbFiles().forEach { it.delete() }
            keep.listFiles().orEmpty().forEach { it.copyTo(File(dbDir, it.name)) }
        }
    }

    private fun restoreFrom(file: File) = runBlocking {
        val password = BackupConfig(app).password
        when (val read = BackupService.inspect(app, file, password)) {
            is BackupService.Inspection.Ok -> read.contents.use { BackupService.restore(app, it) }
            else -> error("Backup not readable: $read")
        }
    }

    /** [outcome] of a restore, checked against what was there when the backup was made. */
    private fun checked(outcome: String, expected: List<Long>): String = when {
        outcome == "works" -> if (state() == expected) outcome else "**data missing after restore**"
        else -> outcome + if (state() == expected) ", data on the phone unchanged" else ", **data on the phone changed**"
    }

    private fun oneSize(headroom: Int, mb: Int): Boolean {
        receiptFiles(mb)
        BackupService.localDir(app).deleteRecursively()
        var failed: String? = null
        var saved: File? = null
        val backup = fits(headroom) {
            val r = BackupService.run(app, force = true, manual = true)
            if (r is BackupService.RunResult.Failed) failed = r.message
            saved = BackupService.listLocalBackups(app).firstOrNull()
        }.let { if (failed != null) "refused: $failed" else it }
        val before = state()
        val restore = saved?.let { f -> checked(fits(headroom) { restoreFrom(f) }, before) } ?: "–"
        val fresh = saved?.let { f ->
            onNewPhone(f) { copy ->
                val outcome = fits(headroom) { restoreFrom(copy) }
                if (outcome == "works" && state() != before) "**data missing after restore**" else outcome
            }
        } ?: "–"
        line("| $mb MB | ${mb * 1024 / FILE_KB} | $backup | $restore | $fresh |")
        return backup == "works"
    }

    private companion object {
        const val MB = 1024L * 1024
        const val FILE_KB = 400
        const val CHUNK = 64 * 1024 - 32
    }
}
