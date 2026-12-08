package de.chc.kontor.desktop.changes

import org.json.JSONArray
import org.json.JSONObject
import de.chc.rechnung.domain.backup.BackupArchive
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import java.util.UUID

/*
 * Level B (D-W14): the PC's own changes that have not reached the tablet yet. Format of what goes to the tablet:
 * docs/desktop/change-file-format-v1.md. Values are kept in their JSON form (text, Boolean, null; dates ISO, money
 * as a decimal string) – exactly what the change file carries.
 */

enum class Entity(val json: String) {
    CUSTOMER("customer"), INVOICE("invoice"), OFFER("offer"), ORDER("order"), EXPENSE("expense"),
    /** Format v2 (Verwaltung): catalogue products. */
    PRODUCT("product"),
    /** Format v2: the business settings; one virtual record with id [ChangeSession.SETTINGS_ID], fields = settings keys. */
    SETTINGS("settings");

    companion object { fun of(json: String) = entries.first { it.json == json } }
}

/** One changed field: [old] = value in the Stand the user edited (absent for new records), [new] = the PC's value. */
data class FieldEdit(val old: Any?, val new: Any?)

/**
 * All PC changes to one record. [cid] identifies this content: it changes whenever the record is edited again after
 * it went into a change file, so the tablet never skips new content as "already applied" (format §6).
 */
data class RecordEdit(
    val cid: String,
    val entity: Entity,
    /** The tablet's row id, null for a record created on the PC. */
    val id: Long?,
    /** "pc-<n>" for a record created on the PC. */
    val tempId: String?,
    /** rev / internalNoteRev in the Stand when first edited; null for new records. */
    val baseRev: Int?,
    val fields: Map<String, FieldEdit>,
    val at: Long,
    /** Expense correction reason (receipt already exported, booking field changed). */
    val reason: String = "",
    /** File id of the change file this exact content went into; null = not saved for the tablet yet. */
    val sentIn: String? = null,
    /** Format v2 op "merge": these tablet customers are merged into [id] (kept). Empty for every other change. */
    val mergeIds: List<Long> = emptyList(),
) {
    val isNew: Boolean get() = tempId != null
    val isMerge: Boolean get() = mergeIds.isNotEmpty()
    val key: String get() = entity.json + ":" + (if (isMerge) "merge:" else "") + (tempId ?: id.toString())
}

/** Where the PC's changes were made: the Stand they refer to (format §3, "base"). */
data class Base(val createdAt: String, val tabletDeviceId: String, val deviceLabel: String, val dbVersion: Int)

data class Pending(
    val base: Base,
    val records: List<RecordEdit> = emptyList(),
    /** Receipts that went into a tax-advisor ZIP made on this PC (format §3.3 "exported"): ids and temp ids. */
    val exportedIds: Set<Long> = emptySet(),
    val exportedTempIds: Set<String> = emptySet(),
    val exportedAt: Long = 0,
    val exportedSentIn: String? = null,
    /** PC export-log lines not yet sent (format §3.3 "logLines"). */
    val logLines: List<String> = emptyList(),
    val logSentIn: String? = null,
    val nextTemp: Int = 1,
) {
    /** What the user sees as "N Änderungen": records plus a pending export mark. Log lines are bookkeeping. */
    val count: Int get() = records.size + (if (exportedIds.isNotEmpty() || exportedTempIds.isNotEmpty()) 1 else 0)
    val unsent: Int get() = records.count { it.sentIn == null } +
        (if ((exportedIds.isNotEmpty() || exportedTempIds.isNotEmpty()) && exportedSentIn == null) 1 else 0)
    val isEmpty: Boolean get() = count == 0 && logLines.isEmpty()

    fun record(entity: Entity, id: Long): RecordEdit? = records.firstOrNull { it.entity == entity && it.id == id && !it.isMerge }
    fun created(tempId: String): RecordEdit? = records.firstOrNull { it.tempId == tempId }
}

/** This PC's identity towards the tablet: "pc-" + 8 hex, kept in the PC's own folder (never in a Stand). */
object PcDevice {
    fun id(home: File): String {
        val f = File(home, "geraet.txt")
        f.takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.startsWith("pc-") }?.let { return it }
        val id = "pc-" + ByteArray(4).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        home.mkdirs(); f.writeText(id)
        return id
    }

    fun label(): String = runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull()?.takeIf { it.isNotBlank() } ?: "PC"
}

/**
 * Persists [Pending] per tablet under `<home>/Aenderungen/<tablet>/` (`offen.kpen` + `dateien/` for new receipt files).
 * One PC sends changes per tablet (decided 06.12.), so one pending set per tablet is enough.
 *
 * Encryption (0.3.0-pre2): with a [password] (the Stand's backup password) everything is AES-GCM encrypted with a random
 * data key per tablet folder; the key is stored wrapped with the password in `schluessel.bin` (RAPPBAK1 format, so the
 * slow PBKDF2 runs once per session, not on every edit). Without a password (unencrypted TEST Stand) files stay plain.
 * pre1 left plain `offen.json` / files behind: they are encrypted on the first load with a password.
 */
class PendingStore(val home: File, private val password: String? = null) {
    /** The open changes are locked with another password (the backup password was changed on the tablet). */
    class Locked : Exception("Die offenen Änderungen sind mit einem anderen Passwort gesichert.")

    /**
     * The open changes exist but cannot be read (written by a newer Kontor, or damaged). Never treated as "nothing
     * pending": that would let the next save overwrite them (an older Büro next to a newer Verwaltung, D-W16).
     */
    class Unreadable : Exception("Die offenen Änderungen stammen aus einer neueren Kontor-Version oder sind beschädigt. " +
        "Bitte aktualisieren Sie Kontor Büro und Kontor Verwaltung auf diesem PC.")

    private fun dir(tabletKey: String) = File(home, "Aenderungen/" + tabletKey.replace(Regex("[^A-Za-z0-9_.-]"), "_")).apply { mkdirs() }
    fun filesDir(tabletKey: String) = File(dir(tabletKey), "dateien").apply { mkdirs() }

    private val keys = HashMap<String, SecretKeySpec>()

    /** Data key of [tabletKey]'s folder; created on first use. Throws [Locked] if [password] does not open it. */
    private fun key(tabletKey: String): SecretKeySpec? {
        val pw = password ?: return null
        keys[tabletKey]?.let { return it }
        val f = File(dir(tabletKey), KEY_FILE)
        val raw = if (f.exists()) {
            try { BackupArchive.decrypt(f.readBytes(), pw) } catch (e: BackupArchive.WrongPasswordException) { throw Locked() }
        } else ByteArray(32).also { SecureRandom().nextBytes(it); f.writeBytes(BackupArchive.encrypt(it, pw)) }
        return SecretKeySpec(raw, "AES").also { keys[tabletKey] = it }
    }

    /** Re-wraps the data key with this store's password, given the [old] one. False if [old] is wrong. */
    fun unlock(tabletKey: String, old: String): Boolean {
        val pw = password ?: return false
        val f = File(dir(tabletKey), KEY_FILE)
        val raw = try { BackupArchive.decrypt(f.readBytes(), old) } catch (e: Exception) { return false }
        f.writeBytes(BackupArchive.encrypt(raw, pw)); keys.remove(tabletKey)
        return true
    }

    /** Throws away everything pending for [tabletKey] (used when the old password is unknown). */
    fun wipe(tabletKey: String) { dir(tabletKey).deleteRecursively(); keys.remove(tabletKey) }

    private fun seal(k: SecretKeySpec?, plain: ByteArray): ByteArray {
        if (k == null) return plain
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, k, GCMParameterSpec(128, iv)) }
        return MAGIC + iv + c.doFinal(plain)
    }

    private fun sealed(b: ByteArray) = b.size > MAGIC.size + 12 && b.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    private fun open(k: SecretKeySpec?, data: ByteArray): ByteArray {
        if (!sealed(data)) return data
        k ?: throw Locked()
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, data, MAGIC.size, 12)) }
        return c.doFinal(data, MAGIC.size + 12, data.size - MAGIC.size - 12)
    }

    private fun writeAtomic(f: File, bytes: ByteArray) {
        val tmp = File(f.path + ".tmp"); tmp.writeBytes(bytes)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    fun load(tabletKey: String): Pending? {
        val k = key(tabletKey)
        val enc = File(dir(tabletKey), PENDING_FILE)
        val plain = File(dir(tabletKey), LEGACY_FILE)
        if (enc.exists() && k == null) throw Locked()   // never overwrite sealed changes from an unencrypted Stand
        val p = when {
            enc.exists() -> runCatching { fromJson(JSONObject(String(open(k, enc.readBytes()), Charsets.UTF_8))) }
                .getOrElse { if (it is Locked) throw it; throw Unreadable() }
            plain.exists() -> runCatching { fromJson(JSONObject(plain.readText())) }.getOrElse { throw Unreadable() }
            else -> null
        } ?: return null
        if (k != null && plain.exists()) {   // migrate pre1 plain files
            save(tabletKey, p)
            plain.delete()
            filesDir(tabletKey).listFiles()?.filter { it.isFile && !sealed(it.readBytes()) }?.forEach { writeAtomic(it, seal(k, it.readBytes())) }
        }
        return p
    }

    fun save(tabletKey: String, p: Pending) {
        val k = key(tabletKey)
        // Encrypted → offen.kpen; without a password (unencrypted TEST Stand) → plain offen.json.
        val f = File(dir(tabletKey), if (k != null) PENDING_FILE else LEGACY_FILE)
        if (p.isEmpty) {
            File(dir(tabletKey), PENDING_FILE).delete(); File(dir(tabletKey), LEGACY_FILE).delete()
            filesDir(tabletKey).listFiles()?.forEach { it.delete() }; return
        }
        writeAtomic(f, seal(k, toJson(p).toString(2).toByteArray(Charsets.UTF_8)))
        // Files of receipts that are no longer pending.
        val used = p.records.mapNotNull { r -> (r.fields["fileName"]?.new as? String) }.toSet()
        filesDir(tabletKey).listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }

    fun storeFile(tabletKey: String, name: String, bytes: ByteArray): String {
        writeAtomic(File(filesDir(tabletKey), name), seal(key(tabletKey), bytes)); return name
    }

    fun file(tabletKey: String, name: String): ByteArray? =
        File(filesDir(tabletKey), name).takeIf { it.exists() }?.let { runCatching { open(key(tabletKey), it.readBytes()) }.getOrNull() }

    companion object {
        const val PENDING_FILE = "offen.kpen"
        const val LEGACY_FILE = "offen.json"
        const val KEY_FILE = "schluessel.bin"
        private val MAGIC = "KPEN1".toByteArray(Charsets.US_ASCII)

        fun newCid() = UUID.randomUUID().toString()

        /** 2 = format-v2 entities (product, settings) and merges. A reader refuses a higher one ([Unreadable]). */
        const val STORE_VERSION = 2

        fun toJson(p: Pending): JSONObject = JSONObject().put("storeVersion", STORE_VERSION)
            .put("base", JSONObject().put("createdAt", p.base.createdAt).put("tabletDeviceId", p.base.tabletDeviceId)
                .put("deviceLabel", p.base.deviceLabel).put("dbVersion", p.base.dbVersion))
            .put("records", JSONArray(p.records.map { r ->
                JSONObject().put("cid", r.cid).put("entity", r.entity.json).put("id", r.id ?: JSONObject.NULL).put("tempId", r.tempId ?: JSONObject.NULL)
                    .put("baseRev", r.baseRev ?: JSONObject.NULL).put("at", r.at).put("reason", r.reason).put("sentIn", r.sentIn ?: JSONObject.NULL)
                    .put("mergeIds", JSONArray(r.mergeIds))
                    .put("fields", JSONObject().apply {
                        r.fields.forEach { (k, v) -> put(k, JSONObject().put("old", v.old ?: JSONObject.NULL).put("new", v.new ?: JSONObject.NULL)) }
                    })
            }))
            .put("exportedIds", JSONArray(p.exportedIds.toList())).put("exportedTempIds", JSONArray(p.exportedTempIds.toList()))
            .put("exportedAt", p.exportedAt).put("exportedSentIn", p.exportedSentIn ?: JSONObject.NULL)
            .put("logLines", JSONArray(p.logLines)).put("logSentIn", p.logSentIn ?: JSONObject.NULL)
            .put("nextTemp", p.nextTemp)

        private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k)
        private fun JSONObject.value(k: String): Any? = if (!has(k) || isNull(k)) null else get(k)

        fun fromJson(o: JSONObject): Pending {
            if (o.optInt("storeVersion", 1) > STORE_VERSION) throw Unreadable()
            val b = o.getJSONObject("base")
            val recs = o.optJSONArray("records") ?: JSONArray()
            return Pending(
                base = Base(b.optString("createdAt"), b.optString("tabletDeviceId"), b.optString("deviceLabel"), b.optInt("dbVersion")),
                records = (0 until recs.length()).map { i ->
                    val r = recs.getJSONObject(i)
                    val f = r.getJSONObject("fields")
                    RecordEdit(
                        cid = r.getString("cid"), entity = Entity.of(r.getString("entity")),
                        id = if (r.isNull("id")) null else r.getLong("id"), tempId = r.str("tempId"),
                        baseRev = if (r.isNull("baseRev")) null else r.getInt("baseRev"),
                        fields = f.keySet().associateWith { k -> f.getJSONObject(k).let { FieldEdit(it.value("old"), it.value("new")) } },
                        at = r.optLong("at"), reason = r.optString("reason"), sentIn = r.str("sentIn"),
                        mergeIds = r.optJSONArray("mergeIds")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
                    )
                },
                exportedIds = o.optJSONArray("exportedIds")?.let { a -> (0 until a.length()).map { a.getLong(it) }.toSet() } ?: emptySet(),
                exportedTempIds = o.optJSONArray("exportedTempIds")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
                exportedAt = o.optLong("exportedAt"), exportedSentIn = o.str("exportedSentIn"),
                logLines = o.optJSONArray("logLines")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
                logSentIn = o.str("logSentIn"), nextTemp = o.optInt("nextTemp", 1),
            )
        }
    }
}
