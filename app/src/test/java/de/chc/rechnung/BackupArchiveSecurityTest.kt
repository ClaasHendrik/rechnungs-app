package de.chc.rechnung

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.backup.BackupArchive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** L3/M1 (pre-launch audit): encrypt/decrypt still round-trip, and both guards against a
 * maliciously crafted restore file actually reject what they're meant to reject. One class
 * (not per-test) since BackupArchive is stateless and touches neither AppDatabase nor
 * BusinessSettingsRepository. */
@RunWith(AndroidJUnit4::class)
class BackupArchiveSecurityTest {

    @Test fun encryptDecryptRoundTrips() {
        val plain = "geheime Kundendaten".toByteArray()
        val encrypted = BackupArchive.encrypt(plain, "ein-sicheres-passwort")
        assertTrue(BackupArchive.isEncrypted(encrypted))
        assertArrayEquals(plain, BackupArchive.decrypt(encrypted, "ein-sicheres-passwort"))
    }

    @Test fun wrongPasswordIsRejected() {
        val encrypted = BackupArchive.encrypt("x".toByteArray(), "richtiges-passwort")
        assertTrue(runCatching { BackupArchive.decrypt(encrypted, "falsches-passwort") }
            .exceptionOrNull() is BackupArchive.WrongPasswordException)
    }

    /** A real backup never has an iteration count above what BackupArchive itself writes
     * (600,000) - an absurd one claims an attempt to tie up the device deriving the key. */
    @Test fun decryptRejectsAnAbsurdIterationCount() {
        val encrypted = BackupArchive.encrypt("x".toByteArray(), "passwort123")
        // The header is MAGIC(8) | iterations(4) | salt(16) | iv(12) - overwrite the iterations field.
        val tampered = encrypted.copyOf()
        ByteBuffer.wrap(tampered, 8, 4).putInt(50_000_000)
        val error = runCatching { BackupArchive.decrypt(tampered, "passwort123") }.exceptionOrNull()
        assertTrue(error is BackupArchive.InvalidBackupException)
    }

    /** A crafted ZIP can claim one entry decompresses to far more than any real backup ever
     * does (a SQLite file, settings, a handful of scanned invoices) - read() must reject that
     * while still reading in bounded chunks, not after fully materializing the entry. */
    @Test fun readRejectsAnOversizedEntryWithoutFullyMaterializingIt() {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry("database/rechnungen.db"))
            // Highly compressible: ~600 MB of zeros compresses to a few KB, but read() must
            // still refuse it well before accumulating 600 MB in memory.
            val chunk = ByteArray(1 shl 20)
            repeat(600) { zip.write(chunk) }
            zip.closeEntry()
        }
        val error = runCatching { BackupArchive.read(bos.toByteArray()) }.exceptionOrNull()
        assertTrue(error is BackupArchive.InvalidBackupException)
        assertEquals("Die Backup-Datei ist zu groß (vermutlich beschädigt).", error!!.message)
    }

    /** 744 (external review 17.12.): entry names with "..", a leading "/" or a Windows backslash are refused. */
    @Test fun readRejectsTraversalNames() {
        for (bad in listOf("../evil.db", "/abs/evil.db", "database\\..\\..\\evil.db", "files\\x.txt")) {
            val bos = ByteArrayOutputStream()
            ZipOutputStream(bos).use { zip -> zip.putNextEntry(ZipEntry(bad)); zip.write(byteArrayOf(1)); zip.closeEntry() }
            val error = runCatching { BackupArchive.read(bos.toByteArray()) }.exceptionOrNull()
            assertTrue(bad, error is BackupArchive.InvalidBackupException)
        }
    }
}
