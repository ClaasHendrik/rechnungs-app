package de.chc.rechnung.domain.backup

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** What a backup says about itself — shown before restoring it. */
data class BackupManifest(
    val formatVersion: Int,
    val createdAt: String,
    val appVersion: String,
    val dbVersion: Int,
    val customers: Int,
    val invoices: Int,
    val finalizedInvoices: Int,
    val lastInvoiceNumber: String?,
    val nextInvoiceSequence: Int,
    /** Year the counter refers to (YYYY-NNN scheme, since 0.6.0); 0 in older backups. */
    val nextInvoiceYear: Int = 0
) {
    fun toJson(): JSONObject = JSONObject()
        .put("formatVersion", formatVersion)
        .put("createdAt", createdAt)
        .put("appVersion", appVersion)
        .put("dbVersion", dbVersion)
        .put("customers", customers)
        .put("invoices", invoices)
        .put("finalizedInvoices", finalizedInvoices)
        .put("lastInvoiceNumber", lastInvoiceNumber ?: JSONObject.NULL)
        .put("nextInvoiceSequence", nextInvoiceSequence)
        .put("nextInvoiceYear", nextInvoiceYear)

    companion object {
        fun fromJson(o: JSONObject) = BackupManifest(
            formatVersion = o.getInt("formatVersion"),
            createdAt = o.optString("createdAt"),
            appVersion = o.optString("appVersion"),
            dbVersion = o.getInt("dbVersion"),
            customers = o.optInt("customers"),
            invoices = o.optInt("invoices"),
            finalizedInvoices = o.optInt("finalizedInvoices"),
            lastInvoiceNumber = if (o.isNull("lastInvoiceNumber")) null else o.optString("lastInvoiceNumber"),
            nextInvoiceSequence = o.optInt("nextInvoiceSequence", 1),
            nextInvoiceYear = o.optInt("nextInvoiceYear", 0)
        )
    }
}

/** The complete content of one backup, independent of how it is stored. */
class BackupContents(
    val manifest: BackupManifest,
    /** The SQLite file itself (checkpointed) — restoring it lets Room migrate older backups automatically. */
    val database: ByteArray,
    /** All settings, see BusinessSettingsRepository.exportRaw. */
    val settingsJson: String,
    /** App-private files (scans of imported invoices, Vordruck photos), keyed by path relative to filesDir. */
    val files: Map<String, ByteArray>,
    /** Human-readable copy of the data (not used for restoring). */
    val readableJson: String? = null
)

/**
 * File format of a backup (format version 2, app 0.5.0+):
 *
 * - unencrypted: a normal ZIP (`.zip`) with `manifest.json`, `database/rechnungen.db`,
 *   `settings.json`, `daten_lesbar.json` and `files/…` — anyone can open it.
 * - with password (`.rabk`): the same ZIP, encrypted with AES-256-GCM; the key is
 *   derived from the password with PBKDF2-HMAC-SHA256. Header:
 *   magic "RAPPBAK1" | iterations (int) | salt (16) | IV (12) | ciphertext+tag.
 *   The header is authenticated as well, so a wrong password and a damaged
 *   file both fail cleanly instead of producing garbage.
 */
object BackupArchive {
    const val FORMAT_VERSION = 2
    private val MAGIC = "RAPPBAK1".toByteArray(Charsets.US_ASCII)
    // M1 (pre-launch audit): raised from 120,000 - OWASP's current PBKDF2-HMAC-SHA256
    // baseline - to make offline password-guessing against a stolen backup file slower.
    // Existing backups keep working either way: the iteration count actually used is
    // read from each file's own header (see decrypt()), never from this constant.
    private const val ITERATIONS = 600_000
    private const val SALT_LEN = 16
    private const val IV_LEN = 12

    const val ENTRY_MANIFEST = "manifest.json"
    const val ENTRY_DATABASE = "database/rechnungen.db"
    const val ENTRY_SETTINGS = "settings.json"
    const val ENTRY_READABLE = "daten_lesbar.json"
    const val FILES_PREFIX = "files/"

    class WrongPasswordException : Exception("Passwort falsch oder Datei beschädigt.")
    class InvalidBackupException(message: String) : Exception(message)

    /**
     * [extra] adds entries outside the backup's own layout (e.g. `pc/…` for the "Für den PC" file).
     * [read] ignores every entry it does not know, so a restore never sees them.
     */
    fun write(contents: BackupContents, extra: Map<String, ByteArray> = emptyMap()): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            fun put(name: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry()
            }
            put(ENTRY_MANIFEST, contents.manifest.toJson().toString(2).toByteArray())
            put(ENTRY_DATABASE, contents.database)
            put(ENTRY_SETTINGS, contents.settingsJson.toByteArray())
            contents.readableJson?.let { put(ENTRY_READABLE, it.toByteArray()) }
            for ((path, data) in contents.files.toSortedMap()) put(FILES_PREFIX + path, data)
            for ((name, data) in extra) put(name, data)
        }
        return bos.toByteArray()
    }

    // L3 (pre-launch audit): a crafted backup file could otherwise decompress to an
    // essentially unlimited size in memory (zip bomb) before any of the checks below ever
    // run. 500 MB is far beyond anything a real backup (one SQLite file, settings, a handful
    // of scanned invoices) reaches, so restoring never hits this in practice.
    private const val MAX_TOTAL_UNCOMPRESSED_BYTES = 500L * 1024 * 1024

    fun read(zipBytes: ByteArray): BackupContents {
        var manifest: BackupManifest? = null
        var database: ByteArray? = null
        var settings: String? = null
        var readable: String? = null
        val files = sortedMapOf<String, ByteArray>()
        var totalBytes = 0L
        try {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    if (entry.isDirectory) continue
                    if (name.startsWith("/") || name.contains('\\') || name.split('/').any { it == ".." }) { // 744: also reject Windows separators (review 17.12.)
                        throw InvalidBackupException("Ungültiger Dateipfad im Backup: $name")
                    }
                    val (data, newTotal) = readEntryCapped(zip, totalBytes)
                    totalBytes = newTotal
                    when {
                        name == ENTRY_MANIFEST -> manifest = BackupManifest.fromJson(JSONObject(String(data)))
                        name == ENTRY_DATABASE -> database = data
                        name == ENTRY_SETTINGS -> settings = String(data)
                        name == ENTRY_READABLE -> readable = String(data)
                        name.startsWith(FILES_PREFIX) -> files[name.removePrefix(FILES_PREFIX)] = data
                    }
                }
            }
        } catch (e: InvalidBackupException) {
            throw e
        } catch (e: Exception) {
            throw InvalidBackupException("Die Datei ist kein lesbares Backup der Rechnungs-App.")
        }
        val m = manifest ?: throw InvalidBackupException("Die Datei ist kein Backup der Rechnungs-App (manifest.json fehlt).")
        if (m.formatVersion > FORMAT_VERSION) {
            throw InvalidBackupException("Dieses Backup stammt aus einer neueren App-Version. Bitte zuerst die App aktualisieren.")
        }
        return BackupContents(
            manifest = m,
            database = database ?: throw InvalidBackupException("Backup unvollständig: Datenbank fehlt."),
            settingsJson = settings ?: "{}",
            files = files,
            readableJson = readable
        )
    }

    /** Reads one ZIP entry in bounded chunks, enforcing [MAX_TOTAL_UNCOMPRESSED_BYTES] across
     * the whole archive as it goes - never materializing an entry past the cap. */
    private fun readEntryCapped(zip: ZipInputStream, totalSoFar: Long): Pair<ByteArray, Long> {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = totalSoFar
        while (true) {
            val n = zip.read(chunk)
            if (n < 0) break
            total += n
            if (total > MAX_TOTAL_UNCOMPRESSED_BYTES) throw InvalidBackupException("Die Backup-Datei ist zu groß (vermutlich beschädigt).")
            out.write(chunk, 0, n)
        }
        return out.toByteArray() to total
    }

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size > MAGIC.size && bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    /** Older app versions (up to 0.4.0) wrote plain JSON files. */
    fun looksLikeLegacyJson(bytes: ByteArray): Boolean {
        val start = bytes.take(64).map { (it.toInt() and 0xFF).toChar() }.firstOrNull { !it.isWhitespace() && it.code in 1..127 }
        return start == '{'
    }

    fun encrypt(plain: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
        val header = ByteBuffer.allocate(MAGIC.size + 4 + SALT_LEN + IV_LEN)
            .put(MAGIC).putInt(ITERATIONS).put(salt).put(iv).array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, ITERATIONS), GCMParameterSpec(128, iv))
        cipher.updateAAD(header)
        return header + cipher.doFinal(plain)
    }

    fun decrypt(data: ByteArray, password: String): ByteArray {
        val headerLen = MAGIC.size + 4 + SALT_LEN + IV_LEN
        if (!isEncrypted(data) || data.size <= headerLen) throw InvalidBackupException("Keine verschlüsselte Backup-Datei.")
        val buf = ByteBuffer.wrap(data, MAGIC.size, 4 + SALT_LEN + IV_LEN)
        val iterations = buf.int
        // L3 (pre-launch audit): a crafted backup file could otherwise claim an absurd
        // iteration count to tie up the device for minutes trying to derive the key (DoS).
        // 2,000,000 is well above anything this app itself ever writes (see ITERATIONS above).
        if (iterations !in 10_000..2_000_000) throw InvalidBackupException("Backup-Datei beschädigt.")
        val salt = ByteArray(SALT_LEN).also { buf.get(it) }
        val iv = ByteArray(IV_LEN).also { buf.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(128, iv))
        cipher.updateAAD(data, 0, headerLen)
        return try {
            cipher.doFinal(data, headerLen, data.size - headerLen)
        } catch (e: AEADBadTagException) {
            throw WrongPasswordException()
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(key, "AES")
    }

    /**
     * Fingerprint of the actual data (database, settings, files) — NOT of the
     * manifest, which contains the creation time. Same data → same value, so
     * the daily backup can skip days without changes.
     */
    fun fingerprint(contents: BackupContents): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(contents.database)
        md.update(0.toByte())
        md.update(contents.settingsJson.toByteArray())
        for ((path, data) in contents.files.toSortedMap()) {
            md.update(0.toByte()); md.update(path.toByteArray()); md.update(0.toByte()); md.update(data)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
