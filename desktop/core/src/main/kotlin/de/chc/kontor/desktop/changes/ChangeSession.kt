package de.chc.kontor.desktop.changes

import de.chc.kontor.desktop.stand.Stand
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Product

/**
 * Level B (D-W14): the PC's changes against one opened Stand. Edits are stored at once (PendingStore), shown laid over
 * the Stand's data ([overlaid]) and leave the PC only as a change file (ChangeFile). The Stand itself is never written.
 */
class ChangeSession(
    /** The Stand as the tablet wrote it – never the overlaid one. */
    val original: Stand,
    private val store: PendingStore,
    val pcDeviceId: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val tabletKey: String = tabletKeyOf(original)

    private fun baseOf(s: Stand) = Base(s.manifest.createdAt, s.data.tabletDeviceId ?: "", s.deviceLabel, s.manifest.dbVersion)

    var pending: Pending = store.load(tabletKey) ?: Pending(baseOf(original)); private set

    /** Pending changes were made against another Stand of this tablet and are not acknowledged by this one (§7). */
    val needsDecision: Boolean get() = pending.count > 0 && pending.base.createdAt != original.manifest.createdAt

    private fun commit(p: Pending) { pending = p; store.save(tabletKey, p) }

    /**
     * Re-reads the open changes from disk. Büro and Verwaltung on the same PC share one store (one PC = one sender for
     * the tablet), so every change starts from what is on disk, never from a stale copy in memory.
     */
    fun reload() { pending = store.load(tabletKey) ?: Pending(baseOf(original), nextTemp = pending.nextTemp) }

    // ------------------------------------------------------------------------------------------- edits
    private fun originalOf(entity: Entity, id: Long): Any? = when (entity) {
        Entity.CUSTOMER -> original.data.customerById[id]
        Entity.INVOICE -> original.data.invoiceById[id]
        Entity.OFFER -> original.data.offers.firstOrNull { it.id == id }
        Entity.ORDER -> original.data.orders.firstOrNull { it.id == id }
        Entity.EXPENSE -> original.data.expenses.firstOrNull { it.id == id }
        Entity.PRODUCT -> original.data.products.firstOrNull { it.id == id }
        Entity.SETTINGS -> if (id == SETTINGS_ID) original.settingsValues else null
    }

    /** Products and settings carry no revision on the tablet: the tablet compares old values instead (format v2 §4). */
    private fun revOf(entity: Entity, row: Any): Int? = when (entity) {
        Entity.CUSTOMER, Entity.EXPENSE -> Values.get(row, "rev") as? Int ?: 0
        Entity.PRODUCT, Entity.SETTINGS -> null
        else -> Values.get(row, "internalNoteRev") as? Int ?: 0
    }

    /**
     * Sets [values] (field → JSON value) on the tablet record [entity]/[id]. A value equal to the Stand's drops that field
     * again; no field left drops the record. Returns false if the record is not in the Stand or a field is not editable.
     */
    fun edit(entity: Entity, id: Long, values: Map<String, Any?>, reason: String = ""): Boolean {
        reload()
        val row = originalOf(entity, id) ?: return false
        require(values.keys.all { it in editable(entity) }) { "not editable on the PC: ${values.keys - editable(entity)}" }
        val existing = pending.records.firstOrNull { it.entity == entity && it.id == id && !it.isMerge }
        val fields = existing?.fields.orEmpty().toMutableMap()
        for ((f, v) in values) {
            val old = fields[f]?.old ?: Values.get(row, f)
            if (same(old, v)) fields.remove(f) else fields[f] = FieldEdit(old, v)
        }
        val others = pending.records.filterNot { it === existing }
        val changed = existing == null || existing.fields != fields || (reason.isNotBlank() && reason != existing.reason)
        val rec = when {
            fields.isEmpty() -> null
            existing == null -> RecordEdit(PendingStore.newCid(), entity, id, null, revOf(entity, row), fields, clock(), reason)
            !changed -> existing
            else -> existing.copy(fields = fields, at = clock(), reason = reason.ifBlank { existing.reason },
                cid = if (existing.sentIn != null) PendingStore.newCid() else existing.cid, sentIn = null)
        }
        commit(pending.copy(records = if (rec == null) others else replace(existing, rec)))
        return true
    }

    private fun replace(old: RecordEdit?, new: RecordEdit) =
        if (old == null) pending.records + new else pending.records.map { if (it === old) new else it }

    private fun same(a: Any?, b: Any?) = (a ?: "") == (b ?: "")

    /** A new customer or receipt (all values JSON). Returns its temp id "pc-<n>". */
    fun create(entity: Entity, values: Map<String, Any?>): String {
        reload()
        require(entity == Entity.CUSTOMER || entity == Entity.EXPENSE || entity == Entity.PRODUCT)
        require(values.keys.all { it in editable(entity) })
        val tempId = "pc-${pending.nextTemp}"
        val fields = values.filterValues { it != null && it != "" }.mapValues { (_, v) -> FieldEdit(null, v) }
        commit(pending.copy(records = pending.records + RecordEdit(PendingStore.newCid(), entity, null, tempId, null, fields, clock()),
            nextTemp = pending.nextTemp + 1))
        return tempId
    }

    /** Changes a record created on the PC (it is still entirely the PC's, so no old values). */
    fun editCreated(tempId: String, values: Map<String, Any?>) {
        reload()
        val r = pending.created(tempId) ?: return
        val fields = r.fields.toMutableMap()
        for ((f, v) in values) if (v == null || v == "") fields.remove(f) else fields[f] = FieldEdit(null, v)
        val nr = r.copy(fields = fields, at = clock(), cid = if (r.sentIn != null) PendingStore.newCid() else r.cid, sentIn = null)
        commit(pending.copy(records = replace(r, nr)))
    }

    /**
     * Format v2 op "merge" (Verwaltung): the tablet customers [dropIds] are merged into [keepId]. Pending edits of the
     * dropped customers are given up (the tablet would discard them anyway); their descriptions are returned.
     * Returns null if a customer is not in the Stand. One merge per kept customer: a second one adds to it.
     */
    fun merge(keepId: Long, dropIds: Collection<Long>): List<String>? {
        reload()
        val d = original.data
        val keep = d.customerById[keepId] ?: return null
        val drops = dropIds.filter { it != keepId }.distinct()
        if (drops.isEmpty() || drops.any { d.customerById[it] == null }) return null
        val given = pending.records.filter { it.entity == Entity.CUSTOMER && it.id in drops }
        val existing = pending.records.firstOrNull { it.isMerge && it.id == keepId }
        val ids = ((existing?.mergeIds ?: emptyList()) + drops).distinct()
        val rec = RecordEdit(if (existing?.sentIn == null && existing != null) existing.cid else PendingStore.newCid(), Entity.CUSTOMER, keepId, null,
            keep.rev, emptyMap(), clock(), mergeIds = ids)
        val others = pending.records - given.toSet() - listOfNotNull(existing).toSet()
        commit(pending.copy(records = others + rec))
        return given.map { describe(it) }
    }

    /** Stores a receipt file for a new or changed receipt and returns the name to put into `fileName`. */
    fun storeFile(originalName: String, bytes: ByteArray): String {
        reload()
        val ext = originalName.substringAfterLast('.', "").lowercase().takeIf { it in FILE_TYPES } ?: "jpg"
        val name = "$pcDeviceId-${clock()}-${pending.nextTemp}.$ext"
        store.storeFile(tabletKey, name, bytes)
        return name
    }

    fun file(name: String): ByteArray? = store.file(tabletKey, name)

    /** Removes the PC's changes to one record (a PC-created record disappears – allowed until synced, decided 06.12.). */
    fun discard(key: String) {
        reload()
        val r = pending.records.firstOrNull { it.key == key } ?: return
        commit(pending.copy(records = pending.records - r, exportedTempIds = pending.exportedTempIds - listOfNotNull(r.tempId).toSet()))
    }

    fun discardAll() { reload(); commit(Pending(baseOf(original), nextTemp = pending.nextTemp)) }

    /** Receipts that went into a tax-advisor ZIP made on this PC (format §3.3). */
    fun markExported(ids: Collection<Long>) {
        reload()
        val real = ids.filter { it > 0 }.filter { id -> original.data.expenses.firstOrNull { it.id == id }?.exportedAt == null }
        val temps = ids.filter { it < 0 }.map { "pc-${-it}" }
        if (real.isEmpty() && temps.isEmpty()) return
        commit(pending.copy(exportedIds = pending.exportedIds + real, exportedTempIds = pending.exportedTempIds + temps,
            exportedAt = clock(), exportedSentIn = null))
    }

    fun addLogLines(lines: List<String>) {
        reload()
        if (lines.isEmpty()) return
        commit(pending.copy(logLines = pending.logLines + lines, logSentIn = null))
    }

    /** After a change file was written: everything in it is "saved for the tablet" (still pending until acknowledged). */
    fun markSent(fileId: String) {
        reload()
        commit(pending.copy(
            records = pending.records.map { if (it.sentIn == null) it.copy(sentIn = fileId) else it },
            exportedSentIn = if (pending.exportedIds.isNotEmpty() || pending.exportedTempIds.isNotEmpty()) (pending.exportedSentIn ?: fileId) else null,
            logSentIn = if (pending.logLines.isNotEmpty()) (pending.logSentIn ?: fileId) else null,
        ))
    }

    // ------------------------------------------------------------------------------------------- tablet answer (§6)
    /** [applied]: fully taken over; [keptTablet]: "Kunde X: Telefon" – fields where the tablet's value stands. */
    data class Reconciled(val applied: Int, val keptTablet: List<String>, val discarded: List<String>)

    /** Clears what the tablet confirmed in [stand]'s index (by change id). Returns what to tell the user. */
    fun reconcile(stand: Stand = original): Reconciled {
        reload()
        val files = stand.pcIndex?.applied.orEmpty().filter { it.pcDeviceId == pcDeviceId }
        if (files.isEmpty()) return Reconciled(0, emptyList(), emptyList())
        val byCid = files.flatMap { it.results }.associateBy { it.cid }
        val done = pending.records.filter { it.cid in byCid }
        val gone = done.filter { byCid[it.cid]!!.result == "discarded" }
        // Per field, not per record: a record can be partly taken (e-mail from the PC, phone kept on the tablet).
        val kept = done.filter { it !in gone && !it.isNew && !it.isMerge }.mapNotNull { r ->
            val row = originalOf(r.entity, r.id!!) ?: return@mapNotNull null
            val fields = r.fields.filter { (f, e) -> !same(Values.get(row, f), e.new) }.keys
            if (fields.isEmpty()) null else describe(r.copy(fields = r.fields.filterKeys { it in fields }))
        }
        val fileIds = files.map { it.id }.toSet()
        val exportedDone = pending.exportedSentIn != null && pending.exportedSentIn in fileIds
        val logDone = pending.logSentIn != null && pending.logSentIn in fileIds
        commit(pending.copy(
            records = pending.records - done.toSet(),
            exportedIds = if (exportedDone) emptySet() else pending.exportedIds,
            exportedTempIds = if (exportedDone) emptySet() else pending.exportedTempIds,
            exportedSentIn = if (exportedDone) null else pending.exportedSentIn,
            logLines = if (logDone) emptyList() else pending.logLines,
            logSentIn = if (logDone) null else pending.logSentIn,
        ))
        if (pending.count == 0) commit(pending.copy(base = baseOf(original)))
        return Reconciled(done.size - kept.size - gone.size, kept, gone.map { describe(it) })
    }

    // ------------------------------------------------------------------------------------------- newer Stand (§7)
    /**
     * „Behalten“: carry the pending changes over to [original] (the newly opened Stand). Old values and revisions are
     * taken from it; fields the tablet already set to the PC's value are dropped; records deleted on the tablet are
     * dropped and returned.
     */
    fun rebase(): List<String> {
        reload()
        val dropped = mutableListOf<String>()
        val recs = pending.records.mapNotNull { r ->
            if (r.isNew) return@mapNotNull r
            val row = originalOf(r.entity, r.id!!)
            if (row == null) { dropped += describe(r); return@mapNotNull null }
            if (r.isMerge) {
                val left = r.mergeIds.filter { original.data.customerById[it] != null }
                if (left.isEmpty()) return@mapNotNull null
                return@mapNotNull r.copy(mergeIds = left, baseRev = revOf(r.entity, row), cid = PendingStore.newCid(), sentIn = null)
            }
            val fields = r.fields.mapValues { (f, e) -> FieldEdit(Values.get(row, f), e.new) }.filterValues { !same(it.old, it.new) }
            if (fields.isEmpty()) null else r.copy(fields = fields, baseRev = revOf(r.entity, row), cid = PendingStore.newCid(), sentIn = null)
        }
        commit(pending.copy(base = baseOf(original), records = recs, exportedSentIn = null, logSentIn = null))
        return dropped
    }

    /** „Verwerfen“. */
    fun dropAll() = discardAll()

    // ------------------------------------------------------------------------------------------- view
    /** The Stand with the PC's changes applied – what the screens show. New records get negative ids (-n for "pc-n"). */
    fun overlaid(): Stand {
        val p = pending
        if (p.records.isEmpty()) return original
        val d = merged(original.data, p.records.filter { it.isMerge })
        fun edits(e: Entity) = p.records.filter { it.entity == e && it.id != null && !it.isMerge }.associateBy { it.id!! }
        fun created(e: Entity) = p.records.filter { it.entity == e && it.isNew }
        fun newValues(r: RecordEdit) = r.fields.mapValues { it.value.new }
        val ce = edits(Entity.CUSTOMER); val ee = edits(Entity.EXPENSE)
        val ie = edits(Entity.INVOICE); val oe = edits(Entity.OFFER); val re = edits(Entity.ORDER); val pe = edits(Entity.PRODUCT)
        val products = d.products.map { x -> pe[x.id]?.let { Values.copyWith(x, newValues(it)) } ?: x } +
            created(Entity.PRODUCT).mapNotNull { r -> runCatching { Values.create(Product::class, newValues(r) + ("id" to tempNumber(r))) }.getOrNull() }
        val settingsEdit = p.records.firstOrNull { it.entity == Entity.SETTINGS }
        val customers = d.customers.map { c -> ce[c.id]?.let { Values.copyWith(c, newValues(it)) } ?: c } +
            created(Entity.CUSTOMER).map { r -> Values.create(Customer::class, newValues(r) + ("id" to tempNumber(r)) + ("isDraft" to (newValues(r)["isDraft"] ?: false))) }
        val expenses = d.expenses.map { x -> ee[x.id]?.let { Values.copyWith(x, newValues(it)) } ?: x } +
            created(Entity.EXPENSE).mapNotNull { r -> runCatching { Values.create(Expense::class, newValues(r) + ("id" to tempNumber(r))) }.getOrNull() }
        return original.withData(d.with(
            customers = customers, expenses = expenses,
            invoices = d.invoices.map { i -> ie[i.id]?.let { Values.copyWith(i, newValues(it)) } ?: i },
            offers = d.offers.map { o -> oe[o.id]?.let { Values.copyWith(o, newValues(it)) } ?: o },
            orders = d.orders.map { o -> re[o.id]?.let { Values.copyWith(o, newValues(it)) } ?: o },
            products = products,
        ), p.records.mapNotNull { r -> (r.fields["fileName"]?.new as? String)?.let { n -> file(n)?.let { "belege/$n" to it } } }.toMap(),
            settingsEdit?.let { settingsWith(original.settingsJson, newValues(it)) } ?: original.settingsJson)
    }

    /**
     * The tablet's merge as proposed for format v2 (§3.4): offers, orders and draft invoices of the dropped customers move
     * to the kept one; issued invoices stay with the customer they were written to (their address must not change,
     * GoBD), so a dropped customer with issued invoices stays as well. Others disappear.
     */
    private fun merged(d: de.chc.kontor.desktop.data.StandData, merges: List<RecordEdit>): de.chc.kontor.desktop.data.StandData {
        if (merges.isEmpty()) return d
        val to = merges.flatMap { m -> m.mergeIds.map { it to m.id!! } }.toMap()
        val invoices = d.invoices.map { i -> to[i.customerId]?.takeIf { i.status == InvoiceStatus.DRAFT }?.let { i.copy(customerId = it) } ?: i }
        val stillUsed = invoices.map { it.customerId }.toSet()
        return d.with(
            customers = d.customers.filter { it.id !in to || it.id in stillUsed },
            invoices = invoices,
            offers = d.offers.map { o -> to[o.customerId]?.let { o.copy(customerId = it) } ?: o },
            orders = d.orders.map { o -> to[o.customerId]?.let { o.copy(customerId = it) } ?: o },
        )
    }

    private fun tempNumber(r: RecordEdit): Long = -(r.tempId!!.removePrefix("pc-").toLong())

    /** Pending state of one record as the screens see it (negative id = created on the PC). */
    fun recordFor(entity: Entity, id: Long): RecordEdit? =
        if (id < 0) pending.created("pc-${-id}") else pending.records.firstOrNull { it.entity == entity && it.id == id && !it.isMerge }

    /** Pending merge into customer [keepId], if any. */
    fun mergeFor(keepId: Long): RecordEdit? = pending.records.firstOrNull { it.isMerge && it.id == keepId }

    /** „Kunde TEST Maria Muster: E-Mail“ – for lists and messages. */
    fun describe(r: RecordEdit): String {
        val d = original.data
        val name = when (r.entity) {
            Entity.CUSTOMER -> "Kunde " + ((r.fields["name"]?.new as? String) ?: r.id?.let { d.customerById[it]?.name } ?: "?")
            Entity.EXPENSE -> "Beleg " + ((r.fields["supplier"]?.new as? String) ?: r.id?.let { id -> d.expenses.firstOrNull { it.id == id }?.supplier } ?: "?")
            Entity.INVOICE -> "Rechnung " + (r.id?.let { d.invoiceById[it]?.invoiceNumber } ?: "?")
            Entity.OFFER -> "Angebot " + (r.id?.let { id -> d.offers.firstOrNull { it.id == id }?.offerNumber } ?: "?")
            Entity.ORDER -> "Auftrag " + (r.id?.let { id -> d.orders.firstOrNull { it.id == id }?.let { o -> o.deliveryNoteNumber ?: "vom " + o.orderDate } } ?: "?")
            Entity.PRODUCT -> "Artikel " + ((r.fields["name"]?.new as? String) ?: r.id?.let { id -> d.products.firstOrNull { it.id == id }?.name } ?: "?")
            Entity.SETTINGS -> "Einstellungen"
        }
        if (r.isMerge) return "$name: zusammengeführt mit " + r.mergeIds.joinToString(", ") { id ->
            d.customerById[id]?.let { c -> c.name + (c.customerNumber?.let { " (Kd.-Nr. $it)" } ?: "") } ?: "Kunde $id" }
        return if (r.isNew) "$name (neu)" else name + ": " + r.fields.keys.joinToString(", ") { label(it) }
    }

    companion object {
        /** The one virtual settings record (format v2). */
        const val SETTINGS_ID = 1L

        /** [json] (tablet settings.json) with [values] set; new keys get the tablet's type tag ("s" text, "b" yes/no). */
        fun settingsWith(json: String, values: Map<String, Any?>): String {
            val o = runCatching { org.json.JSONObject(json) }.getOrElse { org.json.JSONObject() }
            for ((k, v) in values) {
                val e = o.optJSONObject(k) ?: org.json.JSONObject().put("t", if (v is Boolean) "b" else "s").also { o.put(k, it) }
                e.put("v", v ?: org.json.JSONObject.NULL)
            }
            return o.toString()
        }

        fun tabletKeyOf(s: Stand): String = s.data.tabletDeviceId ?: ("tablet-" + s.deviceLabel)

        val CUSTOMER_FIELDS = listOf("name", "street", "houseNumber", "noHouseNumber", "postalCode", "city", "country", "email",
            "phone", "vatId", "buyerReference", "notes", "isDraft", "postalConfirmed")
        val EXPENSE_FIELDS = listOf("date", "supplier", "receiptNumber", "gross", "taxRate", "category", "paidWith", "note", "fileName")
        /** Booking fields of a receipt (tablet Belege.bookingChanges + the file): need a reason once exported. */
        val BOOKING_FIELDS = setOf("date", "supplier", "gross", "taxRate", "category", "paidWith", "receiptNumber", "fileName")
        val FILE_TYPES = setOf("jpg", "jpeg", "png", "pdf")
        /** Format v2. unit and unitId go together (the tablet keeps the text label in step with the unit list). */
        val PRODUCT_FIELDS = listOf("name", "description", "unit", "unitId", "defaultUnitPriceNet", "defaultTaxRate", "catalogGroup")
        /**
         * Format v2: settings the PC may change. Not: number series and counters (the tablet owns numbering),
         * Kleinunternehmer (changes how invoices are taxed – the tablet's own dialog handles the switch), app options.
         */
        val SETTINGS_FIELDS = listOf("businessName", "ownerName", "street", "houseNumber", "postalCode", "city", "country", "email", "phone",
            "taxNumber", "vatId", "iban", "bic", "bankName",
            "datev_beraterNr", "datev_mandantNr", "datev_skr", "datev_fiscalYearStartMonth", "datev_accountLength")

        fun editable(e: Entity): List<String> = when (e) {
            Entity.CUSTOMER -> CUSTOMER_FIELDS
            Entity.EXPENSE -> EXPENSE_FIELDS
            Entity.PRODUCT -> PRODUCT_FIELDS
            Entity.SETTINGS -> SETTINGS_FIELDS
            else -> listOf("internalNote")
        }

        fun label(field: String) = when (field) {
            "name" -> "Name"; "street" -> "Straße"; "houseNumber" -> "Hausnummer"; "noHouseNumber" -> "Keine Hausnummer"
            "postalCode" -> "PLZ"; "city" -> "Ort"; "country" -> "Land"; "email" -> "E-Mail"; "phone" -> "Telefon"
            "vatId" -> "USt-IdNr."; "buyerReference" -> "Leitweg-ID/Referenz"; "notes" -> "Notizen"; "isDraft" -> "Entwurf"
            "postalConfirmed" -> "Adresse bestätigt"; "internalNote" -> "Interne Notiz"
            "date" -> "Datum"; "supplier" -> "Lieferant"; "receiptNumber" -> "Belegnummer"; "gross" -> "Betrag"
            "taxRate" -> "MwSt.-Satz"; "category" -> "Kategorie"; "paidWith" -> "Bezahlt mit"; "note" -> "Notiz"; "fileName" -> "Foto/Datei"
            "description" -> "Beschreibung"; "unit" -> "Einheit"; "unitId" -> "Einheit (Liste)"; "defaultUnitPriceNet" -> "Preis netto"
            "defaultTaxRate" -> "Steuersatz"; "catalogGroup" -> "Warengruppe"
            "businessName" -> "Firmenname"; "ownerName" -> "Inhaber"; "taxNumber" -> "Steuernummer"; "iban" -> "IBAN"; "bic" -> "BIC"
            "bankName" -> "Bank"; "datev_beraterNr" -> "DATEV Beraternummer"; "datev_mandantNr" -> "DATEV Mandantennummer"
            "datev_skr" -> "Kontenrahmen"; "datev_fiscalYearStartMonth" -> "Beginn Wirtschaftsjahr"; "datev_accountLength" -> "Sachkontenlänge"
            else -> field
        }
    }
}
