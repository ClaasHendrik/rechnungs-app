package de.chc.kontor.desktop.changes

import de.chc.kontor.desktop.stand.Stand
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.Customer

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
    }

    private fun revOf(entity: Entity, row: Any): Int = when (entity) {
        Entity.CUSTOMER, Entity.EXPENSE -> Values.get(row, "rev") as? Int ?: 0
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
        val existing = pending.record(entity, id)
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
        require(entity == Entity.CUSTOMER || entity == Entity.EXPENSE)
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
        val kept = done.filter { it !in gone && !it.isNew }.mapNotNull { r ->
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
        val d = original.data
        fun edits(e: Entity) = p.records.filter { it.entity == e && it.id != null }.associateBy { it.id!! }
        fun created(e: Entity) = p.records.filter { it.entity == e && it.isNew }
        fun newValues(r: RecordEdit) = r.fields.mapValues { it.value.new }
        val ce = edits(Entity.CUSTOMER); val ee = edits(Entity.EXPENSE)
        val ie = edits(Entity.INVOICE); val oe = edits(Entity.OFFER); val re = edits(Entity.ORDER)
        val customers = d.customers.map { c -> ce[c.id]?.let { Values.copyWith(c, newValues(it)) } ?: c } +
            created(Entity.CUSTOMER).map { r -> Values.create(Customer::class, newValues(r) + ("id" to tempNumber(r)) + ("isDraft" to (newValues(r)["isDraft"] ?: false))) }
        val expenses = d.expenses.map { x -> ee[x.id]?.let { Values.copyWith(x, newValues(it)) } ?: x } +
            created(Entity.EXPENSE).mapNotNull { r -> runCatching { Values.create(Expense::class, newValues(r) + ("id" to tempNumber(r))) }.getOrNull() }
        return original.withData(d.with(
            customers = customers, expenses = expenses,
            invoices = d.invoices.map { i -> ie[i.id]?.let { Values.copyWith(i, newValues(it)) } ?: i },
            offers = d.offers.map { o -> oe[o.id]?.let { Values.copyWith(o, newValues(it)) } ?: o },
            orders = d.orders.map { o -> re[o.id]?.let { Values.copyWith(o, newValues(it)) } ?: o },
        ), p.records.mapNotNull { r -> (r.fields["fileName"]?.new as? String)?.let { n -> file(n)?.let { "belege/$n" to it } } }.toMap())
    }

    private fun tempNumber(r: RecordEdit): Long = -(r.tempId!!.removePrefix("pc-").toLong())

    /** Pending state of one record as the screens see it (negative id = created on the PC). */
    fun recordFor(entity: Entity, id: Long): RecordEdit? =
        if (id < 0) pending.created("pc-${-id}") else pending.record(entity, id)

    /** „Kunde TEST Maria Muster: E-Mail“ – for lists and messages. */
    fun describe(r: RecordEdit): String {
        val d = original.data
        val name = when (r.entity) {
            Entity.CUSTOMER -> "Kunde " + ((r.fields["name"]?.new as? String) ?: r.id?.let { d.customerById[it]?.name } ?: "?")
            Entity.EXPENSE -> "Beleg " + ((r.fields["supplier"]?.new as? String) ?: r.id?.let { id -> d.expenses.firstOrNull { it.id == id }?.supplier } ?: "?")
            Entity.INVOICE -> "Rechnung " + (r.id?.let { d.invoiceById[it]?.invoiceNumber } ?: "?")
            Entity.OFFER -> "Angebot " + (r.id?.let { id -> d.offers.firstOrNull { it.id == id }?.offerNumber } ?: "?")
            Entity.ORDER -> "Auftrag " + (r.id?.let { id -> d.orders.firstOrNull { it.id == id }?.let { o -> o.deliveryNoteNumber ?: "vom " + o.orderDate } } ?: "?")
        }
        return if (r.isNew) "$name (neu)" else name + ": " + r.fields.keys.joinToString(", ") { label(it) }
    }

    companion object {
        fun tabletKeyOf(s: Stand): String = s.data.tabletDeviceId ?: ("tablet-" + s.deviceLabel)

        val CUSTOMER_FIELDS = listOf("name", "street", "houseNumber", "noHouseNumber", "postalCode", "city", "country", "email",
            "phone", "vatId", "buyerReference", "notes", "isDraft", "postalConfirmed")
        val EXPENSE_FIELDS = listOf("date", "supplier", "receiptNumber", "gross", "taxRate", "category", "paidWith", "note", "fileName")
        /** Booking fields of a receipt (tablet Belege.bookingChanges + the file): need a reason once exported. */
        val BOOKING_FIELDS = setOf("date", "supplier", "gross", "taxRate", "category", "paidWith", "receiptNumber", "fileName")
        val FILE_TYPES = setOf("jpg", "jpeg", "png", "pdf")

        fun editable(e: Entity): List<String> = when (e) {
            Entity.CUSTOMER -> CUSTOMER_FIELDS
            Entity.EXPENSE -> EXPENSE_FIELDS
            else -> listOf("internalNote")
        }

        fun label(field: String) = when (field) {
            "name" -> "Name"; "street" -> "Straße"; "houseNumber" -> "Hausnummer"; "noHouseNumber" -> "Keine Hausnummer"
            "postalCode" -> "PLZ"; "city" -> "Ort"; "country" -> "Land"; "email" -> "E-Mail"; "phone" -> "Telefon"
            "vatId" -> "USt-IdNr."; "buyerReference" -> "Leitweg-ID/Referenz"; "notes" -> "Notizen"; "isDraft" -> "Entwurf"
            "postalConfirmed" -> "Adresse bestätigt"; "internalNote" -> "Interne Notiz"
            "date" -> "Datum"; "supplier" -> "Lieferant"; "receiptNumber" -> "Belegnummer"; "gross" -> "Betrag"
            "taxRate" -> "MwSt.-Satz"; "category" -> "Kategorie"; "paidWith" -> "Bezahlt mit"; "note" -> "Notiz"; "fileName" -> "Foto/Datei"
            else -> field
        }
    }
}
