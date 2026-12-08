package de.chc.kontor.desktop.changes

import de.chc.rechnung.domain.backup.BackupArchive
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** The change file „Änderungen vom PC“ – docs/desktop/change-file-format-v1.md (v2 additions: products, settings, merge). Writer and reader (reader: TEST simulator, tests). */
object ChangeFile {
    /** 2 = Verwaltung (products, settings, merge). A file with none of those is still written as 1 (Büro, tablet v1 import). */
    const val FORMAT_VERSION = 2
    const val KIND = "kontor-aenderungen"
    const val EXTENSION = "kaen"
    const val ENTRY_JSON = "aenderungen.json"
    const val FILES_PREFIX = "files/belege/"

    class Written(val id: String, val fileName: String, val bytes: ByteArray, val changes: Int)

    /** Builds the file for everything in [session]'s pending set. [password] null = plain ZIP (Stand without password). */
    fun write(session: ChangeSession, pcLabel: String, appLabel: String, password: String?, now: Long = System.currentTimeMillis(),
              zone: ZoneId = ZoneId.systemDefault()): Written {
        val p = session.pending
        val id = UUID.randomUUID().toString()
        val stamp = Instant.ofEpochMilli(now).atZone(zone)
        val changes = JSONArray()
        val files = linkedMapOf<String, ByteArray>()
        var seq = 0
        for (r in p.records.sortedBy { it.at }) {
            val o = JSONObject().put("seq", ++seq).put("cid", r.cid).put("at", r.at).put("entity", r.entity.json)
            when {
                r.isMerge -> o.put("op", "merge").put("id", r.id).put("baseRev", r.baseRev ?: 0).put("mergeIds", JSONArray(r.mergeIds))
                r.isNew -> o.put("op", "create").put("tempId", r.tempId)
                else -> o.put("op", "update").put("id", r.id).apply { r.baseRev?.let { put("baseRev", it) } }
            }
            o.put("fields", JSONObject().apply {
                r.fields.forEach { (k, e) ->
                    val f = JSONObject().put("new", e.new ?: JSONObject.NULL)
                    if (!r.isNew) f.put("old", e.old ?: JSONObject.NULL)
                    put(k, f)
                }
            })
            if (r.reason.isNotBlank()) o.put("reason", r.reason.trim())
            (r.fields["fileName"]?.new as? String)?.let { name -> session.file(name)?.let { files[FILES_PREFIX + name] = it } }
            changes.put(o)
        }
        if (p.exportedIds.isNotEmpty() || p.exportedTempIds.isNotEmpty()) changes.put(JSONObject().put("seq", ++seq).put("cid", "exported-$id")
            .put("at", p.exportedAt).put("entity", "expense").put("op", "exported")
            .put("ids", JSONArray(p.exportedIds.sorted())).put("tempIds", JSONArray(p.exportedTempIds.sorted())).put("exportedAt", p.exportedAt))
        if (p.logLines.isNotEmpty()) changes.put(JSONObject().put("seq", ++seq).put("cid", "log-$id").put("at", now).put("op", "logLines")
            .put("lines", JSONArray(p.logLines)))

        val v2 = p.records.any { it.isMerge || it.entity == Entity.PRODUCT || it.entity == Entity.SETTINGS }
        val json = JSONObject()
            .put("kind", KIND).put("formatVersion", if (v2) 2 else 1).put("id", id)
            .put("createdAt", stamp.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
            .put("pc", JSONObject().put("deviceId", session.pcDeviceId).put("label", pcLabel).put("app", appLabel))
            .put("base", JSONObject().put("createdAt", p.base.createdAt).put("tabletDeviceId", p.base.tabletDeviceId)
                .put("deviceLabel", p.base.deviceLabel).put("dbVersion", p.base.dbVersion))
            .put("owners", JSONObject().put("customers", "tablet").put("receipts", "tablet").put("notes", "tablet").apply {
                if (v2) put("products", "tablet").put("settings", "tablet")
            })
            .put("changes", changes)

        val zip = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z ->
                z.putNextEntry(ZipEntry(ENTRY_JSON)); z.write(json.toString(2).toByteArray(Charsets.UTF_8)); z.closeEntry()
                files.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() }
            }
        }.toByteArray()
        val bytes = if (password != null) BackupArchive.encrypt(zip, password) else zip
        val name = "Kontor_Aenderungen_vom_PC_" + stamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")) + ".$EXTENSION"
        return Written(id, name, bytes, seq)
    }

    // ------------------------------------------------------------------------------------------- reading
    data class Change(val seq: Int, val cid: String, val at: Long, val entity: String, val op: String, val id: Long?, val tempId: String?,
                      val baseRev: Int?, val fields: Map<String, FieldEdit>, val reason: String,
                      val ids: List<Long>, val tempIds: List<String>, val exportedAt: Long, val lines: List<String>,
                      val mergeIds: List<Long> = emptyList())

    class Content(val json: JSONObject, val files: Map<String, ByteArray>) {
        val id: String get() = json.getString("id")
        val pcDeviceId: String get() = json.getJSONObject("pc").getString("deviceId")
        val pcLabel: String get() = json.getJSONObject("pc").optString("label")
        val pcApp: String get() = json.getJSONObject("pc").optString("app")
        val formatVersion: Int get() = json.optInt("formatVersion", 1)
        val baseCreatedAt: String get() = json.getJSONObject("base").optString("createdAt")
        val owners: Map<String, String> get() = json.optJSONObject("owners")?.let { o -> o.keySet().associateWith { o.getString(it) } } ?: emptyMap()
        val changes: List<Change> get() {
            val a = json.getJSONArray("changes")
            return (0 until a.length()).map { i ->
                val c = a.getJSONObject(i)
                val f = c.optJSONObject("fields")
                fun vals(o: JSONObject, k: String): Any? = if (!o.has(k) || o.isNull(k)) null else o.get(k)
                Change(
                    seq = c.getInt("seq"), cid = c.optString("cid"), at = c.optLong("at"), entity = c.optString("entity"), op = c.getString("op"),
                    id = if (c.has("id")) c.getLong("id") else null, tempId = c.optString("tempId").ifBlank { null },
                    baseRev = if (c.has("baseRev")) c.getInt("baseRev") else null,
                    fields = f?.keySet()?.associateWith { k -> f.getJSONObject(k).let { FieldEdit(vals(it, "old"), vals(it, "new")) } } ?: emptyMap(),
                    reason = c.optString("reason"),
                    ids = c.optJSONArray("ids")?.let { x -> (0 until x.length()).map { x.getLong(it) } } ?: emptyList(),
                    tempIds = c.optJSONArray("tempIds")?.let { x -> (0 until x.length()).map { x.getString(it) } } ?: emptyList(),
                    exportedAt = c.optLong("exportedAt"),
                    lines = c.optJSONArray("lines")?.let { x -> (0 until x.length()).map { x.getString(it) } } ?: emptyList(),
                    mergeIds = c.optJSONArray("mergeIds")?.let { x -> (0 until x.length()).map { x.getLong(it) } } ?: emptyList(),
                )
            }
        }
    }

    class NotAChangeFile(msg: String) : Exception(msg)

    fun read(bytes: ByteArray, password: String?): Content {
        val zip = if (BackupArchive.isEncrypted(bytes)) BackupArchive.decrypt(bytes, password ?: throw NotAChangeFile("Passwort fehlt.")) else bytes
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zip)).use { z ->
            while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory && e.name.split('/').none { it == ".." }) entries[e.name] = z.readBytes() }
        }
        val json = entries[ENTRY_JSON]?.let { JSONObject(String(it, Charsets.UTF_8)) }
            ?: throw NotAChangeFile("Das ist keine Änderungsdatei vom PC.")
        if (json.optString("kind") != KIND) throw NotAChangeFile("Das ist keine Änderungsdatei vom PC.")
        if (json.optInt("formatVersion") > FORMAT_VERSION) throw NotAChangeFile("Diese Änderungsdatei ist neuer als dieses Programm.")
        return Content(json, entries.filterKeys { it.startsWith(FILES_PREFIX) })
    }
}
