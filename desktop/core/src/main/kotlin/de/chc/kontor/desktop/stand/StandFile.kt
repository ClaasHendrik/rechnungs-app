package de.chc.kontor.desktop.stand

import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupContents
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * Highest backup format and database schema this build of Kontor für Windows understands.
 * Raise [MAX_DB_VERSION] only together with the row mappers / schema contract test, after the
 * main session logged a schema change in docs/decisions-log.md.
 */
object StandVersions {
    const val MAX_FORMAT_VERSION = BackupArchive.FORMAT_VERSION
    const val MIN_DB_VERSION = 22
    const val MAX_DB_VERSION = 27
    /** Highest "Für den PC" index version understood (see technical spec §9, R1). */
    const val MAX_PC_EXPORT_VERSION = 1
}

/** Why a Stand cannot be opened – the message is shown to the user as it is (German, "Sie"). */
class StandException(message: String, val kind: Kind) : Exception(message) {
    enum class Kind { WRONG_PASSWORD, DAMAGED, TOO_NEW, TOO_OLD, NOT_A_BACKUP }
}

/** One document PDF the tablet put into the PC export (pc/index.json, technical spec §9). */
data class PcDocument(
    val type: String,
    val id: Long,
    val number: String,
    val file: String,
    val sha256: String?,
    val zugferd: Boolean,
) {
    companion object {
        const val INVOICE = "INVOICE"
        const val STORNO = "STORNO"
        const val OFFER = "OFFER"
        const val DELIVERY_NOTE = "DELIVERY_NOTE"
        const val REMINDER = "REMINDER"
        const val IMPORTED_SCAN = "IMPORTED_SCAN"
    }
}

data class PcIndex(
    val version: Int,
    val createdAt: String,
    val deviceLabel: String,
    val seriesCode: String,
    val appVersion: String,
    val documents: List<PcDocument>,
    /** Level B (change-file format §6): what the tablet did with the PC's change files. Optional; empty before. */
    val applied: List<AppliedChangeFile> = emptyList(),
    /** The index as written, for the TEST tablet simulator that adds to it. */
    val raw: String = "",
    /** Format v2 (Verwaltung): every device the tablet knows – itself, other tablets, PCs that sent change files. */
    val devices: List<KnownDevice> = emptyList(),
    /** Format v2: main device per area ("customers" → deviceId or "tablet"). Empty = the tablet for everything. */
    val owners: Map<String, String> = emptyMap(),
)

/** One device in the tablet's list (format v2 §6.2). [kind] "tablet" or "pc"; [lastSeen] ISO time of the last contact. */
data class KnownDevice(val deviceId: String, val label: String, val kind: String, val app: String, val lastSeen: String, val seriesCode: String)

data class AppliedChangeFile(val id: String, val pcDeviceId: String, val appliedAt: String, val results: List<AppliedResult>)
data class AppliedResult(val cid: String, val seq: Int, val result: String, val newId: Long?, val customerNumber: String?, val why: String?)

/** A decrypted, checked backup file: the tablet's own [BackupContents] plus the optional PC part. */
class StandFileContents(
    val backup: BackupContents,
    val pcIndex: PcIndex?,
    /** Entries below `pc/`, keyed by their full path (e.g. "pc/pdf/invoice-12.pdf"). */
    val pcFiles: Map<String, ByteArray>,
)

/**
 * Reads a Stand file exactly as the tablet reads a backup: [BackupArchive] (shared from app/, D-W2) does
 * the decryption (AES-256-GCM, PBKDF2-HMAC-SHA256, authenticated header) and the ZIP checks (path
 * traversal, 500 MB cap). The desktop only adds the version gate and the `pc/` part.
 */
object StandFile {

    fun isEncrypted(bytes: ByteArray) = BackupArchive.isEncrypted(bytes)

    fun read(bytes: ByteArray, password: String?): StandFileContents {
        val zip = if (BackupArchive.isEncrypted(bytes)) {
            if (password.isNullOrEmpty()) throw StandException("Bitte geben Sie das Passwort der Datensicherung ein.", StandException.Kind.WRONG_PASSWORD)
            try {
                BackupArchive.decrypt(bytes, password)
            } catch (e: BackupArchive.WrongPasswordException) {
                throw StandException("Passwort falsch oder Datei beschädigt.", StandException.Kind.WRONG_PASSWORD)
            } catch (e: BackupArchive.InvalidBackupException) {
                throw StandException("Die Datei ist beschädigt oder keine Datensicherung von Kontor.", StandException.Kind.DAMAGED)
            }
        } else bytes

        // Version gate first, from the manifest alone, so a newer file gets the right message
        // even if its content would not parse.
        val manifestJson = peekManifest(zip)
        val format = manifestJson?.optInt("formatVersion", -1) ?: -1
        val db = manifestJson?.optInt("dbVersion", -1) ?: -1
        if (manifestJson == null) throw StandException("Die Datei ist keine Datensicherung von Kontor.", StandException.Kind.NOT_A_BACKUP)
        if (format > StandVersions.MAX_FORMAT_VERSION || db > StandVersions.MAX_DB_VERSION) throw StandException(
            "Dieser Stand ist neuer als dieses Programm. Bitte aktualisieren Sie Kontor auf diesem Computer.", StandException.Kind.TOO_NEW
        )
        if (db < StandVersions.MIN_DB_VERSION) throw StandException(
            "Dieser Stand stammt aus einer älteren Version der Tablet-App. Bitte aktualisieren Sie die Tablet-App und stellen Sie den Stand neu bereit.",
            StandException.Kind.TOO_OLD
        )

        val backup = try {
            BackupArchive.read(zip)
        } catch (e: BackupArchive.InvalidBackupException) {
            throw StandException("Die Datei ist beschädigt oder unvollständig: ${e.message}", StandException.Kind.DAMAGED)
        }
        val pcFiles = readPcEntries(zip)
        val index = pcFiles["pc/index.json"]?.let { parseIndex(String(it, Charsets.UTF_8)) }
        if (index != null && index.version > StandVersions.MAX_PC_EXPORT_VERSION) throw StandException(
            "Dieser Stand ist neuer als dieses Programm. Bitte aktualisieren Sie Kontor auf diesem Computer.", StandException.Kind.TOO_NEW
        )
        return StandFileContents(backup, index, pcFiles - "pc/index.json")
    }

    private fun peekManifest(zip: ByteArray): JSONObject? = try {
        ZipInputStream(ByteArrayInputStream(zip)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.name == BackupArchive.ENTRY_MANIFEST) return JSONObject(String(z.readNBytes(1 shl 20), Charsets.UTF_8))
            }
            null
        }
    } catch (e: Exception) { null }

    /** The `pc/` entries that [BackupArchive.read] skips. Same safety limits as there. */
    private fun readPcEntries(zip: ByteArray): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(zip)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val name = e.name
                if (e.isDirectory || !name.startsWith("pc/")) continue
                if (name.split('/').any { it == ".." }) throw StandException("Ungültiger Dateipfad im Stand: $name", StandException.Kind.DAMAGED)
                val buf = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                while (true) {
                    val n = z.read(chunk); if (n < 0) break
                    total += n
                    if (total > MAX_PC_BYTES) throw StandException("Die Datei ist zu groß (vermutlich beschädigt).", StandException.Kind.DAMAGED)
                    buf.write(chunk, 0, n)
                }
                out[name] = buf.toByteArray()
            }
        }
        return out
    }

    private const val MAX_PC_BYTES = 1000L * 1024 * 1024

    fun parseIndex(json: String): PcIndex {
        val o = JSONObject(json)
        val docs = o.optJSONArray("documents")
        val list = (0 until (docs?.length() ?: 0)).map { i ->
            val d = docs!!.getJSONObject(i)
            PcDocument(
                type = d.optString("type"), id = d.optLong("id"), number = d.optString("number"),
                file = d.optString("file"), sha256 = d.optString("sha256").ifBlank { null }, zugferd = d.optBoolean("zugferd", false),
            )
        }
        val acks = o.optJSONArray("appliedChangeFiles")
        val applied = (0 until (acks?.length() ?: 0)).map { i ->
            val a = acks!!.getJSONObject(i)
            val rs = a.optJSONArray("results")
            AppliedChangeFile(a.optString("id"), a.optString("pcDeviceId"), a.optString("appliedAt"),
                (0 until (rs?.length() ?: 0)).map { j ->
                    val r = rs!!.getJSONObject(j)
                    AppliedResult(r.optString("cid"), r.optInt("seq"), r.optString("result"),
                        if (r.has("newId")) r.optLong("newId") else null, r.optString("customerNumber").ifBlank { null }, r.optString("why").ifBlank { null })
                })
        }
        return PcIndex(
            version = o.optInt("pcExportVersion", 1), createdAt = o.optString("createdAt"),
            deviceLabel = o.optString("deviceLabel"), seriesCode = o.optString("seriesCode"),
            appVersion = o.optString("appVersion"), documents = list, applied = applied, raw = json,
            devices = o.optJSONArray("devices")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { d ->
                KnownDevice(d.optString("deviceId"), d.optString("label"), d.optString("kind"), d.optString("app"), d.optString("lastSeen"), d.optString("seriesCode"))
            } } } ?: emptyList(),
            owners = o.optJSONObject("owners")?.let { w -> w.keySet().associateWith { w.optString(it) } } ?: emptyMap(),
        )
    }
}
