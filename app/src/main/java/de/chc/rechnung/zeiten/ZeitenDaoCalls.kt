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

    suspend fun run(p: ProjectDao, t: TimeEntryDao, r: JSONObject): JSONObject = when (r.getString("op")) {
        C.PROJECTS_ALL -> ok(J.array(p.getAll(), J::project))
        C.PROJECT_BY_ID -> ok(p.getById(r.getLong("id"))?.let(J::project))
        C.PROJECT_FOR_OFFER -> ok(p.forOffer(r.getLong("offerId"))?.let(J::project))
        C.PROJECT_FOR_ORDER -> ok(p.forOrder(r.getLong("orderId"))?.let(J::project))
        C.PROJECTS_FOR_CUSTOMER -> ok(J.array(p.forCustomer(r.getLong("customerId")), J::project))
        C.PROJECTS_COUNT_FOR_CUSTOMER -> ok(p.countForCustomer(r.getLong("customerId")))
        C.PROJECT_UPSERT -> r.getJSONObject("row").let { row -> ok(upserted(p.upsert(J.project(row)), row)) }
        C.PROJECT_DELETE -> { p.delete(r.getLong("id")); ok(true) }
        C.ENTRIES_ALL -> ok(J.array(t.getAll(), J::entry))
        C.ENTRIES_FOR_PROJECT -> ok(J.array(t.forProject(r.getLong("projectId")), J::entry))
        C.ENTRY_BY_ID -> ok(t.getById(r.getLong("id"))?.let(J::entry))
        C.ENTRIES_FOR_INVOICE -> ok(J.array(t.forInvoice(r.getLong("invoiceId")), J::entry))
        C.ENTRIES_RELEASE_INVOICE -> ok(t.releaseInvoice(r.getLong("invoiceId")))
        C.RECENT_WORKERS -> ok(JSONArray(t.recentWorkers()))
        C.ENTRY_UPSERT -> r.getJSONObject("row").let { row -> ok(upserted(t.upsert(J.entry(row)), row)) }
        C.ENTRIES_UPSERT_ALL -> r.getJSONArray("rows").let { rows ->
            val list = (0 until rows.length()).map { rows.getJSONObject(it) }
            val ids = t.upsertAll(list.map(J::entry))
            ok(JSONArray(list.indices.map { upserted(ids[it], list[it]) }))
        }
        C.ENTRIES_MARK_BILLED -> ok(t.markBilled(J.ids(r.getJSONArray("ids")), r.getLong("invoiceId")))
        C.ENTRY_DELETE -> { t.delete(r.getLong("id")); ok(true) }
        else -> error("Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor.")
    }
}
