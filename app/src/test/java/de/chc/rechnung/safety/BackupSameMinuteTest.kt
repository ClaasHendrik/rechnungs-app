package de.chc.rechnung.safety

import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.BackupTidy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** 772: two backups in the same minute are two files, on the phone and in the folder, and every list knows „_2“. */
@RunWith(AndroidJUnit4::class)
class BackupSameMinuteTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val config get() = BackupConfig(app)
    private val local get() = BackupService.localDir(app)
    private val minuteName = BackupService.FILE_PREFIX + "2026-12-25_2104"

    @Before fun place() {
        AppDatabase.closeAndReset() // each test has its own files folder
        TestDocuments.newAddress = false; TestDocuments.size = { it.length() }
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
    private fun minute() = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
    private fun put(vararg names: String) = names.forEach { File(local, it).writeText("TEST") }
    private fun tidy(written: String, newest: Int) = BackupTidy.toDelete(local.listFiles()!!.toList().shuffled(), File(local, written), BackupService.FILE_PREFIX, newest, 5, null, { it.name }, { it.length() }).forEach { it.delete() }
    private fun names(dir: File) = dir.list()!!.sorted()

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

    @Test fun theFolderGetsBothUnderTheSameNamesAsThePhone() {
        config.setTarget(BackupConfig.TargetKind.FOLDER, DocumentsContract.buildTreeDocumentUri(TestDocuments.AUTHORITY, TestDocuments.ROOT), "TEST Ordner")
        while (true) {
            (local.listFiles()!! + TestDocuments.root.listFiles()!!).forEach { it.delete() }
            // A folder that is full with copies of an older Kontor: the two new ones push out its two oldest.
            val old = (1..10).map { BackupService.FILE_PREFIX + "2026-01-%02d_2100_auto.zip".format(it) }.onEach { File(TestDocuments.root, it).writeText("TEST") }
            val start = minute()
            val first = done(run(force = true)); customer("TEST Zweiter"); val second = done(run(force = true))
            if (minute() != start) continue
            assertEquals(first.removeSuffix(".zip") + "_2.zip", second)
            assertEquals(listOf(first, second).sorted(), names(local))
            assertEquals((old.drop(2) + first + second).sorted(), names(TestDocuments.root))
            // Both can be opened, and the list on the page has both, by hand as it says.
            listOf(first, second).forEach { n ->
                val opened = runBlocking { BackupService.inspect(app, File(TestDocuments.root, n), null) }
                assertTrue("$n: $opened", opened is BackupService.Inspection.Ok)
                (opened as BackupService.Inspection.Ok).contents.close()
                assertEquals(if (n == first) "Manuelle Sicherung" else "Manuelle Sicherung (2)", BackupService.label(n))
            }
            assertEquals(setOf(first, second), BackupService.listLocalBackups(app).map { it.name }.toSet())
            return
        }
    }

    @Test fun theNumberGoesAfterTheLastOne() {
        fun free(name: String) = BackupService.freeName(app, name)
        assertEquals("${minuteName}_manuell.zip", free("${minuteName}_manuell.zip"))
        put("${minuteName}_manuell.zip")
        assertEquals("${minuteName}_manuell_2.zip", free("${minuteName}_manuell.zip"))
        assertEquals("a password set in between", "${minuteName}_manuell_2.rabk", free("${minuteName}_manuell.rabk"))
        assertEquals("another kind of backup", "${minuteName}_auto.zip", free("${minuteName}_auto.zip"))
        put("${minuteName}_manuell_2.zip", "${minuteName}_manuell_3.zip"); File(local, "${minuteName}_manuell.zip").delete()
        assertEquals("the first one is gone: no going back into the gap", "${minuteName}_manuell_4.zip", free("${minuteName}_manuell.zip"))
        put(minuteName + ".zip") // as up to 720
        assertEquals(minuteName + "_2.zip", free(minuteName + ".zip"))
    }

    /** Twelve in one minute, next to older names. */
    @Test fun tidyingUpKnowsTheOrder() {
        val earlier = listOf(BackupService.FILE_PREFIX + "2026-12-24_2100_auto.zip", BackupService.FILE_PREFIX + "2026-12-25_2103.zip")
        val same = listOf("${minuteName}_manuell.zip") + (2..12).map { "${minuteName}_manuell_$it.zip" }
        val later = BackupService.FILE_PREFIX + "2026-12-25_2105_auto.zip"
        put(*(earlier + same + later).toTypedArray())
        tidy(later, 5)
        assertEquals((earlier.take(1) + same.takeLast(4) + later).sorted(), names(local))

        local.listFiles()!!.forEach { it.delete() }
        val few = earlier + same.take(2) + later
        put(*few.toTypedArray())
        tidy(later, 3)
        assertEquals((few.take(1) + few.takeLast(3)).sorted(), names(local))
        val old = few.sortedByDescending { it }.take(3)
        assertEquals("a Kontor before 772 sorts by the plain name and keeps the same ones", few.takeLast(3).sorted(), old.sorted())
    }
}
