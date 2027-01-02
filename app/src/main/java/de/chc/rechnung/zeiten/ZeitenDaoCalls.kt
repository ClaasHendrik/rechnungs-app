package de.chc.rechnung.zeiten

import de.chc.rechnung.zeiten.ZeitenJson as J
import de.chc.verbund.KontorZeitenContract as C
import de.chc.verbund.VerbundPaging
import org.json.JSONArray
import org.json.JSONObject

/**
 * One Zeiten DAO call from the Verbund request (M #41; contract [C.DAO], same pattern as Z's BelegeDaoCalls). Shared:
 * Kontor runs it on its own DAOs; the Zeiten app's tests run it on a scratch database as a stand-in Kontor.
 * Answers {"ok": value} or {"error": German text}.
 */
object ZeitenDaoCalls {
    private fun ok(v: Any?) = JSONObject().put("ok", v ?: JSONObject.NULL)
    private fun error(msg: String) = JSONObject().put("error", msg)
    /** @Upsert answers -1 for an update: the caller wants the row's id either way. */
    private fun upserted(id: Long, row: JSONObject) = if (id == -1L) row.getLong("id") else id

    /** The long lists in pages (VerbundPaging); null for every other call, which [run] answers in full. */
    suspend fun page(pages: ZeitenPageDao, r: JSONObject, p: VerbundPaging.Request): android.os.Bundle? = when (r.getString("op")) {
        C.PROJECTS_ALL -> paged(p, pages.projects(p.after, p.limit + 1), { it.id }, J::project)
        C.ENTRIES_ALL -> paged(p, pages.entries(p.after, p.limit + 1), { it.id }, J::entry)
        C.ENTRIES_FOR_PROJECT -> paged(p, pages.entriesOfProject(r.getLong("projectId"), p.after, p.limit + 1), { it.id }, J::entry)
        else -> null
    }

    private fun <T> paged(p: VerbundPaging.Request, rows: List<T>, id: (T) -> Long, json: (T) -> JSONObject) =
        VerbundPaging.page(p, rows, id, json) { JSONObject().put("ok", it).toString() }

    private const val ISSUED = "Diese Stunden stehen auf einer Rechnung, die schon ausgestellt ist. Sie bleiben, wie sie sind."

    /** Another version of the entry than the app has seen ([C.SEEN]): writing the app's copy over it would count split-off hours twice or open billed ones again. */
    private suspend fun outdated(t: TimeEntryDao, row: JSONObject): Boolean {
        val seen = row.optJSONObject(C.SEEN) ?: return false
        val now = t.getById(row.getLong("id")) ?: return true
        // 773: the whole entry; an app before that sends only the two below.
        seen.optJSONObject("row")?.let { return now != J.entry(it) }
        return now.minutes != seen.getInt("minutes") || now.invoiceId != (if (seen.isNull("invoiceId")) null else seen.getLong("invoiceId"))
    }
    /** Changed by an app, but deleted meanwhile: stored now it would be there again. A new entry has no id yet. */
    private suspend fun gone(t: TimeEntryDao, row: JSONObject) = row.getLong("id").let { it != 0L && t.getById(it) == null }
    private fun changed() = error(C.NOT_SAVED).put(C.CHANGED, true)

    /** [status]: the invoice's status name in Kontor, null when there is no such invoice. */
    suspend fun run(p: ProjectDao, t: TimeEntryDao, r: JSONObject, status: suspend (Long) -> String? = { null }): JSONObject {
        // 770: hours on an issued invoice are fixed here, not only in the screens of the app that asks.
        suspend fun fixed(e: TimeEntry?) = e?.invoiceId?.let { status(it) } == "FINALIZED"
        suspend fun changesFixed(row: TimeEntry) = row.id != 0L && t.getById(row.id).let { it != row && fixed(it) }
        return when (r.getString("op")) {
        C.PROJECTS_ALL -> ok(J.array(p.getAll(), J::project))
        C.PROJECT_BY_ID -> ok(p.getById(r.getLong("id"))?.let(J::project))
        C.PROJECT_FOR_OFFER -> ok(p.forOffer(r.getLong("offerId"))?.let(J::project))
        C.PROJECT_FOR_ORDER -> ok(p.forOrder(r.getLong("orderId"))?.let(J::project))
        C.PROJECTS_FOR_CUSTOMER -> ok(J.array(p.forCustomer(r.getLong("customerId")), J::project))
        C.PROJECTS_COUNT_FOR_CUSTOMER -> ok(p.countForCustomer(r.getLong("customerId")))
        // Changed by an app of any version, but deleted meanwhile: see [gone].
        C.PROJECT_UPSERT -> r.getJSONObject("row").let { row -> if (row.getLong("id").let { it != 0L && p.getById(it) == null }) error(Zeiten.PROJECT_DELETED)
            else if (row.optJSONObject(C.SEEN)?.optJSONObject("row")?.let { J.project(it) != p.getById(row.getLong("id")) } == true) changed()
            else ok(upserted(p.upsert(J.project(row)), row)) }
        C.PROJECT_DELETE -> if (t.forProject(r.getLong("id")).any { fixed(it) }) error(ISSUED) else { p.delete(r.getLong("id")); ok(true) }
        C.ENTRIES_ALL -> ok(J.array(t.getAll(), J::entry))
        C.ENTRIES_FOR_PROJECT -> ok(J.array(t.forProject(r.getLong("projectId")), J::entry))
        C.ENTRY_BY_ID -> ok(t.getById(r.getLong("id"))?.let(J::entry))
        C.ENTRIES_FOR_INVOICE -> ok(J.array(t.forInvoice(r.getLong("invoiceId")), J::entry))
        // Only a cancelled (or vanished) invoice gives its hours back.
        C.ENTRIES_RELEASE_INVOICE -> if (status(r.getLong("invoiceId")).let { it != null && it != "CANCELLED" }) error(ISSUED)
            else ok(t.releaseInvoice(r.getLong("invoiceId")))
        C.RECENT_WORKERS -> ok(JSONArray(t.recentWorkers()))
        C.ENTRY_UPSERT -> r.getJSONObject("row").let { row ->
            val entry = J.entry(row)
            if (outdated(t, row)) changed() else if (gone(t, row)) error(Zeiten.DELETED) else if (changesFixed(entry)) error(ISSUED) else ok(upserted(t.upsert(entry), row))
        }
        C.ENTRIES_UPSERT_ALL -> r.getJSONArray("rows").let { rows ->
            val list = (0 until rows.length()).map { rows.getJSONObject(it) }
            val entries = list.map(J::entry)
            // Hours the app shares out itself, no form: it reads them again.
            if (list.any { outdated(t, it) || gone(t, it) }) changed() else if (entries.any { changesFixed(it) }) error(ISSUED) else {
                val ids = t.upsertAll(entries)
                ok(JSONArray(list.indices.map { upserted(ids[it], list[it]) }))
            }
        }
        C.ENTRIES_MARK_BILLED -> ok(t.markBilled(J.ids(r.getJSONArray("ids")), r.getLong("invoiceId")))
        C.ENTRY_DELETE -> if (fixed(t.getById(r.getLong("id")))) error(ISSUED) else { t.delete(r.getLong("id")); ok(true) }
        else -> error("Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor.")
        }
    }
}
