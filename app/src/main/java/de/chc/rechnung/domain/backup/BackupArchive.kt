package de.chc.rechnung.domain.backup

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.OutputStream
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

/**
 * The complete content of one backup, independent of how it is stored. Large pieces stay on disk ([BackupBlob]);
 * [staging] is the folder that belongs to this object alone and is deleted by [close].
 */
class BackupContents(
    val manifest: BackupManifest,
    /** The SQLite file itself (checkpointed) — restoring it lets Room migrate older backups automatically. */
    val database: BackupBlob,
    /** All settings, see BusinessSettingsRepository.exportRaw. */
    val settingsJson: String,
    /** App-private files (scans of imported invoices, Vordruck photos), keyed by path relative to filesDir. */
    val files: Map<String, BackupBlob>,
    /** Human-readable copy of the data (not used for restoring). */
    val readableJson: String? = null,
    val staging: File? = null
) : Closeable {
    constructor(manifest: BackupManifest, database: ByteArray, settingsJson: String, files: Map<String, BackupBlob>, readableJson: String? = null) :
        this(manifest, MemoryBlob(database), settingsJson, files, readableJson)

    /** Uncompressed size, the measure for free space. */
    val totalSize: Long get() = database.size + files.values.sumOf { it.size } + settingsJson.length + (readableJson?.length ?: 0)

    override fun close() { staging?.deleteRecursively() }
}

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
 * - with password and more than [WHOLE_LIMIT] of data (0.9.54+): the same ZIP in separately sealed segments, see
 *   [SegmentedCipher]. Small ones keep the first form, which older versions and the PC program can read.
 *
 * Everything is written and read as a stream; the ByteArray variants are for small content and tests.
 */
object BackupArchive {
    const val FORMAT_VERSION = 2
    private val MAGIC = "RAPPBAK1".toByteArray(Charsets.US_ASCII)
    // M1 (pre-launch audit): raised from 120,000 - OWASP's current PBKDF2-HMAC-SHA256
    // baseline - to make offline password-guessing against a stolen backup file slower.
    // Existing backups keep working either way: the iteration count actually used is
    // read from each file's own header (see decrypt()), never from this constant.
    internal const val ITERATIONS = 600_000
    private const val SALT_LEN = 16
    private const val IV_LEN = 12

    const val ENTRY_MANIFEST = "manifest.json"
    const val ENTRY_DATABASE = "database/rechnungen.db"
    const val ENTRY_SETTINGS = "settings.json"
    const val ENTRY_READABLE = "daten_lesbar.json"
    const val FILES_PREFIX = "files/"

    /** Up to this much data the whole file is encrypted in one go (first form). */
    const val WHOLE_LIMIT = 16L * 1024 * 1024

    class WrongPasswordException : Exception("Passwort falsch oder Datei beschädigt.")
    class InvalidBackupException(message: String) : Exception(message)

    /**
     * Writes the ZIP into [out] (and closes it). [extra] adds entries outside the backup's own layout (e.g. `pc/…` for the
     * "Für den PC" file); [read] ignores every entry it does not know, so a restore never sees them.
     * Returns the SHA-256 of every entry, so the finished file can be checked against it.
     */
    fun write(contents: BackupContents, out: OutputStream, extra: Map<String, BackupBlob> = emptyMap()): Map<String, String> {
        val hashes = linkedMapOf<String, String>()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, blob: BackupBlob) {
                // Deleted by the user while the backup is running: then it is not part of it.
                if (blob is FileBlob && !blob.file.exists()) return
                val md = MessageDigest.getInstance("SHA-256")
                blob.open().use { input ->
                    zip.putNextEntry(ZipEntry(name))
                    input.forEachChunk { b, n -> md.update(b, 0, n); zip.write(b, 0, n) }
                    zip.closeEntry()
                }
                hashes[name] = md.digest().hex()
            }
            put(ENTRY_MANIFEST, MemoryBlob(contents.manifest.toJson().toString(2).toByteArray()))
            put(ENTRY_DATABASE, contents.database)
            put(ENTRY_SETTINGS, MemoryBlob(contents.settingsJson.toByteArray()))
            contents.readableJson?.let { put(ENTRY_READABLE, MemoryBlob(it.toByteArray())) }
            for ((path, data) in contents.files.toSortedMap()) put(FILES_PREFIX + path, data)
            for ((name, data) in extra) put(name, data)
        }
        return hashes
    }

    fun write(contents: BackupContents): ByteArray = ByteArrayOutputStream().also { write(contents, it) }.toByteArray()

    /** Writes the finished backup file, encrypted if there is a password. Returns the hashes as [write] does. */
    fun writeFile(contents: BackupContents, file: File, password: String?, extra: Map<String, BackupBlob> = emptyMap(), wholeLimit: Long = WHOLE_LIMIT): Map<String, String> {
        val out = file.outputStream().buffered()
        if (password.isNullOrEmpty()) return write(contents, out, extra)
        if (contents.totalSize + extra.values.sumOf { it.size } > wholeLimit) return write(contents, SegmentedCipher.encrypting(out, password), extra)
        return out.use {
            val zip = ByteArrayOutputStream()
            write(contents, zip, extra).also { _ -> out.write(encrypt(zip.toByteArray(), password)) }
        }
    }

    /** The plain ZIP inside a backup file, whichever form it has. */
    fun openFile(file: File, password: String?): InputStream = when (formOf(file)) {
        Form.PLAIN -> file.inputStream().buffered()
        Form.WHOLE -> ByteArrayInputStream(decrypt(file.readBytes(), password.orEmpty()))
        Form.SEGMENTED -> file.inputStream().buffered().let { s -> try { SegmentedCipher.decrypting(s, password.orEmpty()) } catch (e: Throwable) { s.close(); throw e } }
    }

    enum class Form { PLAIN, WHOLE, SEGMENTED }

    fun formOf(file: File): Form {
        val start = head(file, MAGIC.size)
        return when {
            start.contentEquals(MAGIC) -> Form.WHOLE
            start.contentEquals(SegmentedCipher.MAGIC) -> Form.SEGMENTED
            else -> Form.PLAIN
        }
    }

    fun head(file: File, count: Int): ByteArray = file.inputStream().use { s ->
        val b = ByteArray(count)
        var n = 0
        while (n < count) { val r = s.read(b, n, count - n); if (r < 0) break; n += r }
        b.copyOf(n)
    }

    // L3 (pre-launch audit): a crafted backup file could otherwise decompress to an
    // essentially unlimited size (zip bomb) before any of the checks below ever run.
    // In memory: 500 MB. On disk: what is free, with a reserve, because years of receipt photos are a real backup.
    private const val MAX_IN_MEMORY = 500L * 1024 * 1024
    private const val DISK_RESERVE = 50L * 1024 * 1024
    private const val MAX_TEXT = 50L * 1024 * 1024

    fun read(zipBytes: ByteArray): BackupContents = read(ByteArrayInputStream(zipBytes), null)

    /**
     * Reads a ZIP to its end. With a [staging] folder the database and the files are put there under neutral names (never
     * under a name from the archive) and the readable copy is left out; without one everything is kept in memory.
     */
    fun read(source: InputStream, staging: File?): BackupContents {
        var manifest: BackupManifest? = null
        var database: BackupBlob? = null
        var settings: String? = null
        var readable: String? = null
        val files = sortedMapOf<String, BackupBlob>()
        val limit = if (staging == null) MAX_IN_MEMORY else staging.usableSpace - DISK_RESERVE
        var totalBytes = 0L
        fun copy(zip: ZipInputStream, out: OutputStream, max: Long = Long.MAX_VALUE) {
            var size = 0L
            zip.forEachChunk { b, n ->
                totalBytes += n; size += n
                if (size > max) throw InvalidBackupException("Die Backup-Datei ist zu groß (vermutlich beschädigt).")
                if (totalBytes > limit) throw InvalidBackupException(
                    if (staging == null) "Die Backup-Datei ist zu groß (vermutlich beschädigt)."
                    else "Auf dem Gerät ist zu wenig Speicher frei, um die Sicherung zu öffnen. Bitte schaffen Sie Platz und versuchen Sie es erneut.")
                out.write(b, 0, n)
            }
        }
        fun text(zip: ZipInputStream): String = String(ByteArrayOutputStream().also { copy(zip, it, MAX_TEXT) }.toByteArray())
        var laidOut = 0 // own counter: the same entry name twice must not reuse a file
        fun blob(zip: ZipInputStream): BackupBlob =
            if (staging == null) MemoryBlob(ByteArrayOutputStream().also { copy(zip, it) }.toByteArray())
            else FileBlob(File(staging, "${laidOut++}.part").also { f -> f.outputStream().buffered().use { copy(zip, it) } })
        try {
            staging?.mkdirs()
            val tail = TailInputStream(source)
            ZipInputStream(tail).use { zip ->
                var entries = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    val name = entry.name
                    if (entry.isDirectory) continue
                    if (name.startsWith("/") || name.contains('\\') || name.split('/').any { it == ".." }) { // 744: also reject Windows separators (review 17.12.)
                        throw InvalidBackupException("Ungültiger Dateipfad im Backup: $name")
                    }
                    when {
                        name == ENTRY_MANIFEST -> manifest = BackupManifest.fromJson(JSONObject(text(zip)))
                        name == ENTRY_DATABASE -> database = blob(zip)
                        name == ENTRY_SETTINGS -> settings = text(zip)
                        name == ENTRY_READABLE && staging == null -> readable = text(zip)
                        name.startsWith(FILES_PREFIX) -> files[name.removePrefix(FILES_PREFIX)] = blob(zip)
                    }
                }
                // To the very end: only there a cut-off file shows (last segment, table of contents of the ZIP).
                tail.forEachChunk { _, _ -> }
                if (!tail.endsAsZipWith(entries)) throw InvalidBackupException("Die Sicherung ist unvollständig (das Ende der Datei fehlt).")
            }
        } catch (e: Throwable) {
            staging?.deleteRecursively()
            throw when (e) {
                is InvalidBackupException, is WrongPasswordException, is Error -> e
                else -> InvalidBackupException("Die Datei ist kein lesbares Backup der Rechnungs-App.")
            }
        }
        fun invalid(message: String): Nothing { staging?.deleteRecursively(); throw InvalidBackupException(message) }
        val m = manifest ?: invalid("Die Datei ist kein Backup der Rechnungs-App (manifest.json fehlt).")
        if (m.formatVersion > FORMAT_VERSION) {
            invalid("Dieses Backup stammt aus einer neueren App-Version. Bitte zuerst die App aktualisieren.")
        }
        return BackupContents(
            manifest = m,
            database = database ?: invalid("Backup unvollständig: Datenbank fehlt."),
            settingsJson = settings ?: "{}",
            files = files,
            readableJson = readable,
            staging = staging
        )
    }

    /** SHA-256 of every entry of a ZIP, read to its end. */
    fun hashes(source: InputStream): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val tail = TailInputStream(source)
        ZipInputStream(tail).use { zip ->
            while (true) { val e = zip.nextEntry ?: break; out[e.name] = zip.sha256Hex() }
            tail.forEachChunk { _, _ -> }
            if (!tail.endsAsZipWith(out.size)) throw InvalidBackupException("Die Sicherung ist unvollständig (das Ende der Datei fehlt).")
        }
        return out
    }

    /** Remembers the last bytes, where a complete ZIP has its end record with the number of entries. */
    private class TailInputStream(private val source: InputStream) : InputStream() {
        private val last = ByteArray(END_RECORD)
        private var seen = 0L
        override fun read(): Int { val b = ByteArray(1); return if (read(b, 0, 1) < 0) -1 else b[0].toInt() and 0xFF }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = source.read(b, off, len)
            if (n > 0) {
                seen += n
                val keep = minOf(n, END_RECORD)
                System.arraycopy(last, keep, last, 0, END_RECORD - keep)
                System.arraycopy(b, off + n - keep, last, END_RECORD - keep, keep)
            }
            return n
        }
        override fun close() = source.close()
        fun endsAsZipWith(entries: Int): Boolean {
            if (seen < END_RECORD || last[0] != 'P'.code.toByte() || last[1] != 'K'.code.toByte() || last[2] != 5.toByte() || last[3] != 6.toByte()) return false
            val count = (last[10].toInt() and 0xFF) or ((last[11].toInt() and 0xFF) shl 8)
            return count == 0xFFFF || count == entries // 0xFFFF: more entries than fit here (ZIP64)
        }
        private companion object { const val END_RECORD = 22 }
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

    internal fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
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
        fun add(blob: BackupBlob) = blob.open().use { it.forEachChunk { b, n -> md.update(b, 0, n) } }
        add(contents.database)
        md.update(0.toByte())
        md.update(contents.settingsJson.toByteArray())
        for ((path, data) in contents.files.toSortedMap()) {
            if (data is FileBlob && !data.file.exists()) continue
            md.update(0.toByte()); md.update(path.toByteArray()); md.update(0.toByte()); add(data)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
