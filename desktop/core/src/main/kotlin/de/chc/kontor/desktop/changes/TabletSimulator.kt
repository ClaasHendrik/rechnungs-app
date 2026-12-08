package de.chc.kontor.desktop.changes

import de.chc.kontor.desktop.data.RowMapper
import de.chc.kontor.desktop.stand.StandFile
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.Product
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupContents
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.sql.Connection
import java.sql.DriverManager
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.reflect.KClass
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

/**
 * TEST ONLY (D-W14, Claas 08.12.2026): plays the tablet's „Änderungen vom PC übernehmen“ on a TEST Stand, so the round
 * trip PC → tablet → PC can be tried before the Android import exists. Follows change-file format §4/§6. It is a test
 * aid, not the reference – the tablet's import is. Refuses anything but a TEST Stand (business name starts with "TEST").
 *
 * Two steps, like the tablet: [analyze] finds what applies automatically and what needs a decision; [apply] writes a new
 * Stand file with the decisions and the acknowledgement for the PC.
 */
class TabletSimulator(private val standBytes: ByteArray, private val password: String?, private val tmpDir: File) {

    enum class Kind { APPLY, SAME, CONFLICT, DELETED, CREATE, EXPORTED, LOG, MERGE }

    /** One field (or one whole change for create/exported/log) and what the tablet would do with it. */
    data class Step(val seq: Int, val cid: String, val kind: Kind, val title: String, val field: String? = null,
                    val tabletValue: Any? = null, val pcValue: Any? = null)

    class Result(val standBytes: ByteArray, val fileName: String, val summary: List<String>)

    private val contents = StandFile.read(standBytes, password)
    private val settings = de.chc.kontor.desktop.data.DesktopSettings.parse(contents.backup.settingsJson)
    private fun ku() = settings.isKleinunternehmer

    init {
        require(isTest(settings.businessName)) { "Der Tablet-Simulator arbeitet nur mit TEST-Ständen." }
    }

    private fun <T> withDb(write: Boolean, block: (Connection, File) -> T): T {
        tmpDir.mkdirs()
        val f = Files.createTempFile(tmpDir.toPath(), "sim-", ".db").toFile()
        try {
            f.writeBytes(contents.backup.database)
            Class.forName("org.sqlite.JDBC")
            return DriverManager.getConnection("jdbc:sqlite:" + f.absolutePath.replace('\\', '/')).use { c ->
                c.autoCommit = !write
                val r = block(c, f)
                if (write) c.commit()
                r
            }
        } finally { f.delete(); File(f.path + "-journal").delete() }
    }

    private fun tableOf(entity: String): KClass<*> = when (entity) {
        "customer" -> Customer::class; "expense" -> Expense::class; "invoice" -> Invoice::class
        "offer" -> Offer::class; "order" -> Order::class; "product" -> Product::class; else -> error(entity)
    }

    /** Settings as the simulator changes them while applying (format v2). */
    private var settingsJson: String = contents.backup.settingsJson
    private fun settingsValues(): Map<String, Any?> {
        val o = runCatching { JSONObject(settingsJson) }.getOrElse { JSONObject() }
        return o.keySet().associateWith { k -> o.optJSONObject(k)?.opt("v")?.takeIf { it != JSONObject.NULL } }
    }

    private fun row(c: Connection, entity: String, id: Long): Any? =
        if (entity == "settings") settingsValues().takeIf { id == ChangeSession.SETTINGS_ID }
        else RowMapper.readAll(c, tableOf(entity)).firstOrNull { Values.get(it, "id") == id }

    /** Products and settings have no revision: the old values decide (format v2 §4). */
    private fun revField(entity: String) = when (entity) {
        "customer", "expense" -> "rev"; "product", "settings" -> null; else -> "internalNoteRev"
    }

    private fun title(c: Connection, ch: ChangeFile.Change): String {
        val r = ch.id?.let { row(c, ch.entity, it) }
        return when (ch.entity) {
            "customer" -> "Kunde " + ((ch.fields["name"]?.new as? String) ?: r?.let { Values.get(it, "name") } ?: "?")
            "expense" -> "Beleg " + ((ch.fields["supplier"]?.new as? String) ?: r?.let { Values.get(it, "supplier") } ?: "?")
            "invoice" -> "Rechnung " + (r?.let { Values.get(it, "invoiceNumber") } ?: "?")
            "offer" -> "Angebot " + (r?.let { Values.get(it, "offerNumber") } ?: "?")
            "order" -> "Auftrag " + (r?.let { Values.get(it, "deliveryNoteNumber") ?: ("vom " + Values.get(it, "orderDate")) } ?: "?")
            "product" -> "Artikel " + ((ch.fields["name"]?.new as? String) ?: r?.let { Values.get(it, "name") } ?: "?")
            "settings" -> "Einstellungen"
            else -> ch.entity
        }
    }

    /** The tablet's check (format §4) without changing anything. */
    fun analyze(change: ChangeFile.Content): List<Step> {
        require(change.owners.all { (area, o) -> o == (owners()[area] ?: "tablet") }) { "Diese Änderungsdatei erwartet ein anderes Hauptgerät." }
        return withDb(false) { c, _ ->
            change.changes.flatMap { ch ->
                when {
                    ch.op == "logLines" -> listOf(Step(ch.seq, ch.cid, Kind.LOG, "${ch.lines.size} Protokollzeilen vom PC"))
                    ch.op == "exported" -> listOf(Step(ch.seq, ch.cid, Kind.EXPORTED, "${ch.ids.size + ch.tempIds.size} Beleg(e) am PC an den Steuerberater gegeben"))
                    ch.op == "create" -> listOf(Step(ch.seq, ch.cid, Kind.CREATE, title(c, ch) + " (neu)"))
                    ch.op == "merge" -> {
                        val keep = row(c, "customer", ch.id!!)
                        val left = ch.mergeIds.filter { row(c, "customer", it) != null }
                        if (keep == null || left.isEmpty()) listOf(Step(ch.seq, ch.cid, Kind.DELETED, title(c, ch) + " (Zusammenführen)"))
                        else listOf(Step(ch.seq, ch.cid, Kind.MERGE, title(c, ch) + ": " + left.size + " Kunde(n) zusammenführen"))
                    }
                    else -> {
                        val r = row(c, ch.entity, ch.id!!)
                        if (r == null) listOf(Step(ch.seq, ch.cid, Kind.DELETED, title(c, ch)))
                        else {
                            val untouched = revField(ch.entity)?.let { (Values.get(r, it) as? Int ?: 0) == (ch.baseRev ?: -1) } ?: false
                            ch.fields.map { (f, e) ->
                                val cur = Values.get(r, f)
                                val kind = when {
                                    norm(cur) == norm(e.new) -> Kind.SAME
                                    untouched || norm(cur) == norm(e.old) -> Kind.APPLY
                                    else -> Kind.CONFLICT
                                }
                                Step(ch.seq, ch.cid, kind, title(c, ch), f, cur, e.new)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun norm(v: Any?) = v?.toString() ?: ""

    /**
     * Applies [change]. [takePc] holds "seq:field" of every conflict where the user chose the PC's value; all other
     * conflicts keep the tablet's value. Returns a new TEST Stand file with `appliedChangeFiles` for the PC.
     */
    fun apply(change: ChangeFile.Content, takePc: Set<String>, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault()): Result {
        val steps = analyze(change).groupBy { it.seq }
        val pcId = change.pcDeviceId
        val nowMs = now.atZone(zone).toInstant().toEpochMilli()
        val newFiles = contents.backup.files.toMutableMap()
        val results = JSONArray()
        val summary = mutableListOf<String>()
        val tempToId = mutableMapOf<String, Long>()
        val db: ByteArray = withDb(true) { c, f ->
            val triggers = c.createStatement().use { st -> st.executeQuery("SELECT count(*) FROM sqlite_master WHERE type='trigger' AND name LIKE 'stamp_%'").use { it.next(); it.getInt(1) } } > 0
            val hasDeviceInfo = RowMapper.columnsIn(c, "device_info").isNotEmpty()
            if (hasDeviceInfo) c.prepareStatement("UPDATE device_info SET writingAs = ? WHERE id = 1").use { it.setString(1, pcId); it.executeUpdate() }
            for (ch in change.changes) {
                val ack = JSONObject().put("cid", ch.cid).put("seq", ch.seq)
                val s = steps[ch.seq].orEmpty()
                when (ch.op) {
                    "create" -> {
                        val id = create(c, ch, nowMs, newFiles, change)
                        tempToId[ch.tempId!!] = id
                        ack.put("result", "applied").put("newId", id)
                        if (ch.entity == "customer") row(c, "customer", id)?.let { r -> ack.put("customerNumber", Values.get(r, "customerNumber") ?: JSONObject.NULL) }
                        summary += s.first().title + " angelegt"
                    }
                    "exported" -> {
                        val ids = ch.ids + ch.tempIds.mapNotNull { tempToId[it] }
                        ids.forEach { id -> c.prepareStatement("UPDATE expenses SET exportedAt = ? WHERE id = ? AND exportedAt IS NULL").use { it.setLong(1, ch.exportedAt.takeIf { e -> e > 0 } ?: nowMs); it.setLong(2, id); it.executeUpdate() } }
                        ack.put("result", "applied"); summary += s.first().title + " – jetzt gesperrt"
                    }
                    "merge" -> {
                        if (s.first().kind == Kind.DELETED) { ack.put("result", "discarded").put("why", "deleted"); summary += s.first().title + ": Kunde am Tablet gelöscht – verworfen" }
                        else {
                            val stay = merge(c, ch.id!!, ch.mergeIds.filter { row(c, "customer", it) != null })
                            ack.put("result", if (stay.isEmpty()) "applied" else "partial")
                            if (stay.isNotEmpty()) ack.put("why", "issuedInvoices").put("keptIds", JSONArray(stay))
                            summary += s.first().title + if (stay.isEmpty()) " – erledigt" else " – ${stay.size} Kunde(n) bleiben wegen geschriebener Rechnungen bestehen"
                        }
                    }
                    "logLines" -> { ack.put("result", "applied"); summary += s.first().title + " (Simulator: nicht ins Tablet-Protokoll übernommen)" }
                    else -> {
                        if (s.any { it.kind == Kind.DELETED }) { ack.put("result", "discarded").put("why", "deleted"); summary += s.first().title + ": am Tablet gelöscht – verworfen" }
                        else {
                            val apply = s.filter { it.kind == Kind.APPLY || (it.kind == Kind.CONFLICT && "${ch.seq}:${it.field}" in takePc) }
                            val conflicts = s.filter { it.kind == Kind.CONFLICT }
                            val keptAll = conflicts.isNotEmpty() && apply.isEmpty() && s.none { it.kind == Kind.SAME }
                            if (apply.isNotEmpty()) update(c, ch, apply.associate { it.field!! to it.pcValue }, triggers, pcId, nowMs, newFiles, change)
                            ack.put("result", when {
                                keptAll -> "keptTablet"
                                conflicts.any { "${ch.seq}:${it.field}" in takePc } -> "tookPc"
                                conflicts.isNotEmpty() -> "keptTablet"
                                else -> "applied"
                            })
                            summary += s.first().title + ": " + s.joinToString(", ") { st ->
                                ChangeSession.label(st.field ?: "") + when (st.kind) {
                                    Kind.APPLY -> " übernommen"; Kind.SAME -> " schon gleich"
                                    else -> if ("${ch.seq}:${st.field}" in takePc) " – PC-Wert gewählt" else " – Tablet-Wert behalten"
                                }
                            }
                        }
                    }
                }
                results.put(ack)
            }
            if (hasDeviceInfo) c.createStatement().use { it.executeUpdate("UPDATE device_info SET writingAs = NULL WHERE id = 1") }
            c.commit()
            f.readBytes()
        }

        val stamp = now.withNano(0)
        val customers = withDbCount(db, "customers")
        val manifest = contents.backup.manifest.copy(createdAt = stamp.toString(), customers = customers)
        val index = (contents.pcIndex?.raw?.takeIf { it.isNotBlank() }?.let { JSONObject(it) }
            ?: JSONObject().put("pcExportVersion", 1).put("deviceLabel", "TEST-Tablet (Simulator)").put("documents", JSONArray()))
            .put("createdAt", stamp.atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
        val applied = index.optJSONArray("appliedChangeFiles") ?: JSONArray()
        applied.put(JSONObject().put("id", change.id).put("pcDeviceId", pcId)
            .put("appliedAt", stamp.atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)).put("results", results))
        while (applied.length() > 20) applied.remove(0)
        index.put("appliedChangeFiles", applied)
        // Format v2 §6.2: the tablet's device list – itself plus every PC that sent a change file.
        val iso = stamp.atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        val devices = index.optJSONArray("devices") ?: JSONArray().put(JSONObject().put("deviceId", tabletId() ?: "tablet")
            .put("label", index.optString("deviceLabel").ifBlank { "TEST-Tablet" }).put("kind", "tablet").put("app", "Kontor (Tablet, Simulator)")
            .put("seriesCode", index.optString("seriesCode").ifBlank { "A" }).put("lastSeen", iso))
        val known = (0 until devices.length()).map { devices.getJSONObject(it) }
        if (change.pcApp != SIM_APP) (known.firstOrNull { it.optString("deviceId") == pcId } ?: JSONObject().put("deviceId", pcId).put("kind", "pc").also { devices.put(it) })
            .put("label", change.pcLabel).put("app", change.pcApp).put("lastSeen", iso).put("seriesCode", "")
        known.firstOrNull { it.optString("kind") == "tablet" }?.put("lastSeen", iso)
        index.put("devices", devices)
        if (!index.has("owners")) index.put("owners", JSONObject(DEFAULT_OWNERS))
        val extra = contents.pcFiles + ("pc/index.json" to index.toString(2).toByteArray(Charsets.UTF_8))
        val zip = BackupArchive.write(BackupContents(manifest, db, settingsJson, newFiles, contents.backup.readableJson), extra)
        val bytes = if (password != null) BackupArchive.encrypt(zip, password) else zip
        val name = "Kontor_fuer_PC_TEST_Simulator_" + stamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")) + if (password != null) ".rabk" else ".zip"
        return Result(bytes, name, summary)
    }

    private fun owners(): Map<String, String> = contents.pcIndex?.owners.orEmpty()

    private fun tabletId(): String? = runCatching {
        withDb(false) { c, _ -> if (RowMapper.columnsIn(c, "device_info").isEmpty()) null
            else c.createStatement().use { st -> st.executeQuery("SELECT deviceId FROM device_info WHERE id = 1").use { if (it.next()) it.getString(1) else null } } }
    }.getOrNull()

    /**
     * Merge as proposed for format v2 §3.4: offers, orders and draft invoices move to [keepId] (every table with a
     * customerId column, invoices only while DRAFT); dropped customers without issued invoices are deleted. Returns the
     * dropped ids that stay because issued invoices point at them (their address must not change).
     */
    private fun merge(c: Connection, keepId: Long, dropIds: List<Long>): List<Long> {
        val tables = c.createStatement().use { st -> st.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rs ->
            generateSequence { if (rs.next()) rs.getString(1) else null }.toList() } }
            .filter { "customerId" in RowMapper.columnsIn(c, it) }
        val invoices = RowMapper.tableOf(Invoice::class)
        val q = dropIds.joinToString(",")
        for (t in tables) {
            val extra = if (t == invoices) " AND status = 'DRAFT'" else ""
            c.createStatement().use { it.executeUpdate("UPDATE $t SET customerId = $keepId WHERE customerId IN ($q)$extra") }
        }
        val stay = c.createStatement().use { st -> st.executeQuery("SELECT DISTINCT customerId FROM $invoices WHERE customerId IN ($q)").use { rs ->
            generateSequence { if (rs.next()) rs.getLong(1) else null }.toList() } }
        val gone = dropIds - stay.toSet()
        if (gone.isNotEmpty()) c.createStatement().use { it.executeUpdate("DELETE FROM ${RowMapper.tableOf(Customer::class)} WHERE id IN (${gone.joinToString(",")})") }
        return stay
    }

    private fun withDbCount(db: ByteArray, table: String): Int {
        val f = Files.createTempFile(tmpDir.toPath(), "simc-", ".db").toFile()
        return try {
            f.writeBytes(db)
            DriverManager.getConnection("jdbc:sqlite:" + f.absolutePath.replace('\\', '/')).use { c ->
                c.createStatement().use { st -> st.executeQuery("SELECT count(*) FROM $table").use { it.next(); it.getInt(1) } }
            }
        } finally { f.delete() }
    }

    private fun dbValue(v: Any?): Any? = when (v) {
        null -> null
        is LocalDate -> v.toEpochDay()
        is Boolean -> if (v) 1 else 0
        is Enum<*> -> v.name
        else -> v
    }

    private fun tableName(entity: String) = RowMapper.tableOf(tableOf(entity))

    private fun fileField(fields: Map<String, Any?>, newFiles: MutableMap<String, ByteArray>, change: ChangeFile.Content) {
        (fields["fileName"] as? String)?.let { n -> change.files[ChangeFile.FILES_PREFIX + n]?.let { newFiles["belege/$n"] = it } }
    }

    private fun update(c: Connection, ch: ChangeFile.Change, values: Map<String, Any?>, triggers: Boolean, pcId: String, nowMs: Long,
                       newFiles: MutableMap<String, ByteArray>, change: ChangeFile.Content) {
        if (ch.entity == "settings") { settingsJson = ChangeSession.settingsWith(settingsJson, values); return }
        val k = tableOf(ch.entity)
        val before = row(c, ch.entity, ch.id!!)!!
        val typed = Values.copyWith(before, values)
        val props = k.memberProperties.associateBy { it.name }
        val cols = values.keys.toMutableList()
        val vals = cols.map { dbValue(props[it]!!.getter.call(typed)) }.toMutableList()
        if (!triggers) {
            val (rev, at, by) = if (ch.entity == "customer" || ch.entity == "expense") Triple("rev", "changedAt", "changedBy")
                else Triple("internalNoteRev", "internalNoteChangedAt", "internalNoteChangedBy")
            if (ch.entity != "product" && RowMapper.columnsIn(c, tableName(ch.entity)).contains(rev)) {
                cols.addAll(listOf(rev, at, by)); vals.addAll(listOf((Values.get(before, rev) as? Int ?: 0) + 1, nowMs, pcId))
            }
        }
        c.prepareStatement("UPDATE ${tableName(ch.entity)} SET ${cols.joinToString { "$it = ?" }} WHERE id = ?").use { st ->
            vals.forEachIndexed { i, v -> st.setObject(i + 1, v) }; st.setLong(cols.size + 1, ch.id); st.executeUpdate()
        }
        fileField(values, newFiles, change)
        // Receipt lock (tablet Belege.saveExpense): an exported receipt's booking fields change only as a correction.
        if (ch.entity == "expense" && Values.get(before, "exportedAt") != null && RowMapper.columnsIn(c, "expense_corrections").isNotEmpty()) {
            for (f in values.keys.filter { it in ChangeSession.BOOKING_FIELDS }) {
                c.prepareStatement("INSERT INTO expense_corrections (expenseId, field, oldValue, newValue, at, device, reason) VALUES (?,?,?,?,?,?,?)").use { st ->
                    st.setLong(1, ch.id); st.setString(2, f); st.setString(3, norm(Values.get(before, f))); st.setString(4, norm(values[f]))
                    st.setLong(5, nowMs); st.setString(6, pcId); st.setString(7, ch.reason.ifBlank { "(vom PC ohne Begründung)" }); st.executeUpdate()
                }
            }
        }
    }

    private fun create(c: Connection, ch: ChangeFile.Change, nowMs: Long, newFiles: MutableMap<String, ByteArray>, change: ChangeFile.Content): Long {
        val values = ch.fields.mapValues { it.value.new }.toMutableMap()
        val entity: Any = if (ch.entity == "customer") {
            val numbers = RowMapper.readAll(c, Customer::class).mapNotNull { it.customerNumber?.toLongOrNull() }
            values["customerNumber"] = ((numbers.maxOrNull() ?: 10000L) + 1).toString()
            Values.create(Customer::class, values)
        } else if (ch.entity == "product") {
            Values.create(Product::class, values)
        } else {
            values["inputTaxDeductible"] = !ku(); values["createdAt"] = nowMs
            Values.create(Expense::class, values).also { fileField(values, newFiles, change) }
        }
        val k = entity::class
        val existing = RowMapper.columnsIn(c, RowMapper.tableOf(k))
        val props = k.memberProperties.associateBy { it.name }
        val params = k.primaryConstructor!!.parameters.filter { RowMapper.columnOf(it) in existing && it.name != "id" }
        c.prepareStatement("INSERT INTO ${RowMapper.tableOf(k)} (${params.joinToString { RowMapper.columnOf(it) }}) VALUES (${params.joinToString { "?" }})").use { st ->
            params.forEachIndexed { i, p -> st.setObject(i + 1, dbValue(props[p.name]!!.getter.call(entity))) }
            st.executeUpdate()
        }
        return c.createStatement().use { st -> st.executeQuery("SELECT last_insert_rowid()").use { it.next(); it.getLong(1) } }
    }

    /** A run ready for the dialog: the simulator (on the possibly pre-changed Stand), the file and the tablet's check. */
    class Prepared(val sim: TabletSimulator, val content: ChangeFile.Content, val steps: List<Step>)

    class NoConflictPossible : Exception("In dieser Änderungsdatei gibt es kein Textfeld eines vorhandenen Eintrags – dafür lässt sich kein Konflikt nachstellen.")

    companion object {
        /** pc.app of the simulated tablet's own edits (conflict) – not a device of the business. */
        const val SIM_APP = "Simulator"

        fun isTest(businessName: String) = businessName.trim().uppercase().startsWith("TEST")

        /**
         * Reads [fileBytes] and prepares a run on [standBytes]. With [conflict] the simulated tablet first changes every
         * text field of the file's updates itself ("TEST Tablet-Änderung"), so the PC's values meet a conflict.
         */
        fun prepare(standBytes: ByteArray, password: String?, tmpDir: File, original: de.chc.kontor.desktop.stand.Stand,
                    fileBytes: ByteArray, conflict: Boolean): Prepared {
            val content = ChangeFile.read(fileBytes, password)
            var bytes = standBytes
            if (conflict) {
                val dir = File(tmpDir, "sim-tablet-" + System.nanoTime())
                try {
                    val tablet = ChangeSession(original, PendingStore(dir), "tablet-sim")
                    var any = false
                    val notText = setOf("date", "gross", "category", "paidWith", "taxRate", "postalConfirmed", "fileName", "postalCode",
                        "defaultUnitPriceNet", "defaultTaxRate", "unitId", "datev_skr", "datev_fiscalYearStartMonth", "datev_accountLength", "iban", "bic")
                    for (ch in content.changes.filter { it.op == "update" }) {
                        val entity = Entity.of(ch.entity)
                        val texts = ch.fields.keys.filter { k -> k !in notText && (ch.fields[k]?.old is String || ch.fields[k]?.new is String) }
                        if (texts.isNotEmpty()) any = tablet.edit(entity, ch.id!!, texts.associateWith { "TEST Tablet-Änderung" }) || any
                    }
                    if (!any) throw NoConflictPossible()
                    val w = ChangeFile.write(tablet, "TEST-Tablet", SIM_APP, password)
                    bytes = TabletSimulator(standBytes, password, tmpDir).apply(ChangeFile.read(w.bytes, password), emptySet()).standBytes
                } finally { dir.deleteRecursively() }
            }
            val sim = TabletSimulator(bytes, password, tmpDir)
            return Prepared(sim, content, sim.analyze(content))
        }

        /** Areas and their main device (format v2 §6.2); "tablet" = the tablet that writes the Stand. */
        val DEFAULT_OWNERS = mapOf("customers" to "tablet", "receipts" to "tablet", "notes" to "tablet", "products" to "tablet", "settings" to "tablet")
    }
}
