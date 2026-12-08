package de.chc.kontor.desktop.changes

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.UUID

/*
 * Level B (D-W14): the PC's own changes that have not reached the tablet yet. Format of what goes to the tablet:
 * docs/desktop/change-file-format-v1.md. Values are kept in their JSON form (text, Boolean, null; dates ISO, money
 * as a decimal string) – exactly what the change file carries.
 */

enum class Entity(val json: String) {
    CUSTOMER("customer"), INVOICE("invoice"), OFFER("offer"), ORDER("order"), EXPENSE("expense");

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
) {
    val isNew: Boolean get() = tempId != null
    val key: String get() = entity.json + ":" + (tempId ?: id.toString())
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

    fun record(entity: Entity, id: Long): RecordEdit? = records.firstOrNull { it.entity == entity && it.id == id }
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
 * Persists [Pending] per tablet under `<home>/Aenderungen/<tablet>/` (`offen.json` + `dateien/` for new receipt files).
 * One PC sends changes per tablet (decided 06.12.), so one pending set per tablet is enough.
 */
class PendingStore(val home: File) {
    private fun dir(tabletKey: String) = File(home, "Aenderungen/" + tabletKey.replace(Regex("[^A-Za-z0-9_.-]"), "_")).apply { mkdirs() }
    fun filesDir(tabletKey: String) = File(dir(tabletKey), "dateien").apply { mkdirs() }

    fun load(tabletKey: String): Pending? {
        val f = File(dir(tabletKey), "offen.json")
        if (!f.exists()) return null
        return runCatching { fromJson(JSONObject(f.readText())) }.getOrNull()
    }

    fun save(tabletKey: String, p: Pending) {
        val f = File(dir(tabletKey), "offen.json")
        if (p.isEmpty) { f.delete(); filesDir(tabletKey).listFiles()?.forEach { it.delete() }; return }
        val tmp = File(f.path + ".tmp"); tmp.writeText(toJson(p).toString(2)); tmp.renameTo(f).also { if (!it) { f.delete(); tmp.renameTo(f) } }
        // Files of receipts that are no longer pending.
        val used = p.records.mapNotNull { r -> (r.fields["fileName"]?.new as? String) }.toSet()
        filesDir(tabletKey).listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }

    fun storeFile(tabletKey: String, name: String, bytes: ByteArray): String {
        File(filesDir(tabletKey), name).writeBytes(bytes); return name
    }

    fun file(tabletKey: String, name: String): ByteArray? = File(filesDir(tabletKey), name).takeIf { it.exists() }?.readBytes()

    companion object {
        fun newCid() = UUID.randomUUID().toString()

        fun toJson(p: Pending): JSONObject = JSONObject()
            .put("base", JSONObject().put("createdAt", p.base.createdAt).put("tabletDeviceId", p.base.tabletDeviceId)
                .put("deviceLabel", p.base.deviceLabel).put("dbVersion", p.base.dbVersion))
            .put("records", JSONArray(p.records.map { r ->
                JSONObject().put("cid", r.cid).put("entity", r.entity.json).put("id", r.id ?: JSONObject.NULL).put("tempId", r.tempId ?: JSONObject.NULL)
                    .put("baseRev", r.baseRev ?: JSONObject.NULL).put("at", r.at).put("reason", r.reason).put("sentIn", r.sentIn ?: JSONObject.NULL)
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
