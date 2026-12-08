package de.chc.kontor.desktop.stand

import de.chc.kontor.desktop.data.DesktopSettings
import de.chc.kontor.desktop.data.StandData
import de.chc.rechnung.domain.backup.BackupManifest
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * An opened Stand: the tablet's data as of [createdAt], read-only (D-W5). Everything is held in memory;
 * the decrypted database exists on disk only while it is being loaded (see [open]).
 */
class Stand(
    val manifest: BackupManifest,
    val settings: DesktopSettings,
    val data: StandData,
    /** Files of the tablet's filesDir (receipts, received e-invoices, scans), by relative path. */
    val files: Map<String, ByteArray>,
    val pcIndex: PcIndex?,
    private val pcFiles: Map<String, ByteArray>,
    /** The tablet's settings.json as written (`{key: {"t": type, "v": value}}`); format v2 edits work on its keys. */
    val settingsJson: String = "",
) {
    /** settings key → JSON value ("v"), for the PC's settings edits. */
    val settingsValues: Map<String, Any?> by lazy {
        val o = runCatching { org.json.JSONObject(settingsJson) }.getOrElse { org.json.JSONObject() }
        o.keySet().associateWith { k -> o.optJSONObject(k)?.opt("v")?.takeIf { it != org.json.JSONObject.NULL } }
    }

    /** Creation time as written by the tablet (local time, "2026-12-05T18:40:00"). */
    val createdAt: LocalDateTime? = runCatching { LocalDateTime.parse(manifest.createdAt) }.getOrNull()

    val deviceLabel: String get() = pcIndex?.deviceLabel?.takeIf { it.isNotBlank() } ?: settings.deviceLabel

    fun ageDays(now: LocalDateTime = LocalDateTime.now()): Long? = createdAt?.let { Duration.between(it, now).toDays() }

    fun isOld(now: LocalDateTime = LocalDateTime.now()): Boolean = (ageDays(now) ?: 0) > OLD_AFTER_DAYS

    /** "Stand vom 05.12.2026, 18:40 – vom Tablet „Hauptgerät“" */
    fun bandText(): String {
        val time = createdAt?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")) ?: manifest.createdAt
        return "Stand vom $time – vom Tablet „$deviceLabel“"
    }

    /** True when the tablet sent document PDFs (the "Für den PC" export, R1). */
    val hasDocuments: Boolean get() = pcIndex != null

    /** The tablet's PDF of a document, verified against the index hash when one is given. */
    fun document(type: String, id: Long): ByteArray? {
        val doc = pcIndex?.documents?.firstOrNull { it.type == type && it.id == id } ?: return null
        // R1 asked for the full entry path ("pc/pdf/invoice-1.pdf"); tablet build 720 writes the bare name
        // ("invoice-1.pdf"). Both are accepted.
        val bytes = pcFiles[doc.file] ?: pcFiles["pc/pdf/" + doc.file.substringAfterLast('/')] ?: return null
        if (doc.sha256 != null && sha256(bytes) != doc.sha256.lowercase()) return null
        return bytes
    }

    /** Level B: the same Stand with the PC's pending changes laid over its data (see changes.Overlay). */
    fun withData(newData: StandData, extraFiles: Map<String, ByteArray> = emptyMap(), newSettingsJson: String = settingsJson) =
        Stand(manifest, if (newSettingsJson == settingsJson) settings else DesktopSettings.parse(newSettingsJson), newData,
            if (extraFiles.isEmpty()) files else files + extraFiles, pcIndex, pcFiles, newSettingsJson)

    /** Everything below `pc/` except the index (for the TEST tablet simulator, which writes a new Stand). */
    val pcEntries: Map<String, ByteArray> get() = pcFiles

    fun documentInfo(type: String, id: Long): PcDocument? = pcIndex?.documents?.firstOrNull { it.type == type && it.id == id }

    /**
     * A file the database refers to. Tablet rows store either a name relative to filesDir or an absolute
     * path on the tablet (e.g. Invoice.attachmentPath "/data/user/0/…/files/imported/x.jpg"); both map
     * into the backup's `files/` part the same way the tablet's restore does (fixFilePaths).
     */
    fun file(pathOrRelative: String): ByteArray? {
        files[pathOrRelative]?.let { return it }
        val rel = pathOrRelative.substringAfter("/files/", "")
        return if (rel.isNotEmpty()) files[rel] else null
    }

    companion object {
        const val OLD_AFTER_DAYS = 7L

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        /**
         * Builds a [Stand] from a decrypted file. The database is written to [tmpDir], loaded, and deleted
         * again before this returns (also on failure).
         */
        fun open(contents: StandFileContents, tmpDir: File): Stand {
            tmpDir.mkdirs()
            val dbFile = Files.createTempFile(tmpDir.toPath(), "stand-", ".db").toFile()
            try {
                dbFile.writeBytes(contents.backup.database)
                checkIntegrity(dbFile)
                val data = try {
                    StandData.load(dbFile)
                } catch (e: Exception) {
                    throw StandException("Die Daten im Stand konnten nicht gelesen werden (${e.message}).", StandException.Kind.DAMAGED)
                }
                return Stand(
                    manifest = contents.backup.manifest,
                    settings = DesktopSettings.parse(contents.backup.settingsJson),
                    data = data,
                    files = contents.backup.files,
                    pcIndex = contents.pcIndex,
                    pcFiles = contents.pcFiles,
                    settingsJson = contents.backup.settingsJson,
                )
            } finally {
                dbFile.delete()
                File(dbFile.path + "-journal").delete()
            }
        }

        private fun checkIntegrity(dbFile: File) {
            Class.forName("org.sqlite.JDBC")
            val ok = runCatching {
                java.sql.DriverManager.getConnection("jdbc:sqlite:file:${dbFile.absolutePath.replace('\\', '/')}?mode=ro&immutable=1").use { c ->
                    c.createStatement().use { st -> st.executeQuery("PRAGMA integrity_check").use { rs -> rs.next() && rs.getString(1) == "ok" } }
                }
            }.getOrDefault(false)
            if (!ok) throw StandException("Die Datenbank im Stand ist beschädigt. Bitte stellen Sie den Stand am Tablet neu bereit.", StandException.Kind.DAMAGED)
        }
    }
}
