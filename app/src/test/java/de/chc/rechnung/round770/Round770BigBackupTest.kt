package de.chc.rechnung.round770

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.BackupTidy
import de.chc.rechnung.domain.backup.SegmentedCipher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** The encryption in segments: every kind of damage is noticed. */
class SegmentedCipherTest {
    private val pw = "TEST-passwort"
    private val seg = 64

    private fun seal(plain: ByteArray): ByteArray = ByteArrayOutputStream().also { o -> SegmentedCipher.encrypting(o, pw, seg).use { it.write(plain) } }.toByteArray()
    private fun open(data: ByteArray, password: String = pw): ByteArray = SegmentedCipher.decrypting(data.inputStream(), password).readBytes()
    private fun problem(data: ByteArray, password: String = pw) = runCatching { open(data, password) }.exceptionOrNull()

    @Test fun roundTripAtEveryEdge() {
        for (n in listOf(0, 1, seg - 1, seg, seg + 1, 3 * seg, 3 * seg + 5)) {
            val plain = ByteArray(n).also { Random(n.toLong()).nextBytes(it) }
            assertArrayEquals("$n", plain, open(seal(plain)))
        }
    }

    @Test fun damageIsNoticed() {
        val head = 8 + 4 + 16 + 7 + 4
        val whole = seg + 16
        val good = seal(ByteArray(3 * seg + 5) { it.toByte() })
        assertTrue(problem(good, "falsch") is BackupArchive.WrongPasswordException)
        // Cut off exactly after a segment: only the mark of the last segment shows it.
        assertTrue(problem(good.copyOf(head + 2 * whole)) is BackupArchive.InvalidBackupException)
        assertTrue(problem(good.copyOf(good.size - 3)) is BackupArchive.InvalidBackupException)
        assertTrue(problem(good.clone().also { it[head + whole + 4] = (it[head + whole + 4] + 1).toByte() }) is BackupArchive.InvalidBackupException)
        // Two segments exchanged.
        val swapped = good.copyOfRange(0, head) + good.copyOfRange(head, head + whole) + good.copyOfRange(head + 2 * whole, head + 3 * whole) +
            good.copyOfRange(head + whole, head + 2 * whole) + good.copyOfRange(head + 3 * whole, good.size)
        assertTrue(problem(swapped) is BackupArchive.InvalidBackupException)
        // Something appended, and a changed header.
        assertTrue(problem(good + ByteArray(40)) != null)
        assertTrue(problem(good.clone().also { it[30] = (it[30] + 1).toByte() }) != null)
    }
}

/** A backup with many photos goes out and comes back through files, never as a whole through memory. */
@RunWith(AndroidJUnit4::class)
class Round770BigBackupTest {

    private fun photo(i: Int): ByteArray = ByteArray(1_000_000).also { Random(i.toLong()).nextBytes(it) }

    @Test fun largeEncryptedBackupComesBackComplete(): Unit = runBlocking {
        val dir = File(app.filesDir, "belege/2026").apply { mkdirs() }
        repeat(30) { File(dir, "TEST-$it.jpg").writeBytes(photo(it)) }
        val out = File(app.cacheDir, "big.rabk")
        BackupService.collect(app).use { BackupService.writeChecked(it, out, "TEST-passwort") }
        assertEquals(BackupArchive.Form.SEGMENTED, BackupArchive.formOf(out))
        assertFalse(File(out.path + ".part").exists())

        assertEquals(BackupService.Inspection.NeedsPassword, BackupService.inspect(app, out, null))
        assertEquals(BackupService.Inspection.WrongPassword, BackupService.inspect(app, out, "falsch"))
        val copy = BackupService.receive(app) { out.inputStream() }!!
        val ok = BackupService.inspect(app, copy, "TEST-passwort") as BackupService.Inspection.Ok
        BackupService.discard(app, copy)
        assertFalse(copy.exists())

        // Changed since: one photo gone, one new.
        File(dir, "TEST-3.jpg").delete(); File(dir, "TEST-neu.jpg").writeBytes(ByteArray(10))
        val safety = BackupService.restore(app, ok.contents)
        repeat(30) { assertArrayEquals("$it", photo(it), File(dir, "TEST-$it.jpg").readBytes()) }
        assertFalse(File(dir, "TEST-neu.jpg").exists())
        assertTrue("work folder is empty", File(app.filesDir, BackupService.STAGING_DIR).list().orEmpty().isEmpty())
        // The safety copy holds the state before.
        val before = BackupArchive.read(File(BackupService.localDir(app), safety).readBytes())
        assertTrue("belege/2026/TEST-neu.jpg" in before.files && "belege/2026/TEST-3.jpg" !in before.files)
    }

}

/** Own class: each gets its own process, and the database belongs to the first test in it. */
@RunWith(AndroidJUnit4::class)
class Round770SmallBackupTest {
    @Test fun smallEncryptedBackupKeepsTheOldForm(): Unit = runBlocking {
        val r = BackupService.collect(app).use { val f = File(app.cacheDir, "small.rabk"); BackupService.writeChecked(it, f, "TEST-passwort"); f }
        assertEquals(BackupArchive.Form.WHOLE, BackupArchive.formOf(r))
        assertTrue(BackupService.inspect(app, r, "TEST-passwort") is BackupService.Inspection.Ok)
    }

}

/** Own class: each gets its own process, and the database belongs to the first test in it. */
@RunWith(AndroidJUnit4::class)
class Round770CutOffBackupTest {
    @Test fun cutOffZipIsRefused(): Unit = runBlocking {
        val f = File(app.cacheDir, "cut.zip")
        BackupService.collect(app).use { BackupService.writeChecked(it, f, null) }
        f.writeBytes(f.readBytes().let { it.copyOf(it.size - 30) })
        assertTrue(BackupService.inspect(app, f, null) is BackupService.Inspection.Invalid)
    }

}

/** Own class: each gets its own process, and the database belongs to the first test in it. */
@RunWith(AndroidJUnit4::class)
class Round770InterruptedRestoreTest {
    /** The phone dies in the middle of a restore: the next start puts the old files back. */
    @Test fun interruptedRestoreIsUndoneAtTheNextStart() {
        val root = app.filesDir
        val work = File(root, BackupService.STAGING_DIR + "/x").apply { mkdirs() }
        // First half: one folder already set aside, the other still in place.
        File(work, "old/issued").mkdirs(); File(work, "old/issued/1.pdf").writeText("alt")
        File(root, "belege").mkdirs(); File(root, "belege/b.jpg").writeText("alt")
        BackupService.clearStaging(app)
        assertEquals("alt", File(root, "issued/1.pdf").readText())
        assertEquals("alt", File(root, "belege/b.jpg").readText())
        // Second half: everything set aside, files of the backup in place.
        File(work, "old/issued").mkdirs(); File(work, "old/issued/1.pdf").writeText("alt"); File(work, "placing").createNewFile()
        val waiting = File(app.getDatabasePath(BackupService.DB_NAME).path + ".restore").apply { parentFile!!.mkdirs(); writeText("wartet") }
        kotlinx.coroutines.runBlocking {
            app.settingsRepository.setUiChoice("test", "alt")
            File(work, "settings.json").writeText(app.settingsRepository.exportRaw().toString())
            app.settingsRepository.setUiChoice("test", "neu")
        }
        File(root, "issued/1.pdf").writeText("neu"); File(root, "vordruck").mkdirs()
        BackupService.clearStaging(app)
        assertEquals("alt", File(root, "issued/1.pdf").readText())
        assertFalse(File(root, "vordruck").exists())
        assertFalse(work.exists())
        assertFalse(waiting.exists())
        assertTrue("alt" in kotlinx.coroutines.runBlocking { app.settingsRepository.exportRaw().toString() })
        // The database was exchanged already, only the clean-up was cut off: the restored files stay.
        File(work, "old/issued").mkdirs(); File(work, "old/issued/1.pdf").writeText("alt"); File(work, "placing").createNewFile()
        File(root, "issued/1.pdf").writeText("neu")
        BackupService.clearStaging(app)
        assertEquals("neu", File(root, "issued/1.pdf").readText())
        assertFalse(work.exists())
    }

    @Test fun oldCopiesMakeRoom() {
        val dir = File(app.cacheDir, "prune").apply { mkdirs() }
        fun files() = (1..6).map { File(dir, "${BackupService.FILE_PREFIX}2026-12-25_210$it.zip").apply { writeBytes(ByteArray(100)) } }
        fun tidy(budget: Long) = files().let { f -> BackupTidy.toDelete(f, f.last(), BackupService.FILE_PREFIX, 5, 5, budget, { it.name }, { it.length() }) }.forEach { it.delete() }
        fun left() = dir.list()!!.map { it.removeSuffix(".zip").last().digitToInt() }.sorted()
        tidy(budget = 1_000)
        assertEquals(listOf(2, 3, 4, 5, 6), left())
        tidy(budget = 50) // the newest two always stay
        assertEquals(listOf(5, 6), left())
    }
}
