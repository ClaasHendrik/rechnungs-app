package de.chc.rechnung.belege

import de.chc.rechnung.belege.BelegeJson as J
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.VerbundPaging
import org.json.JSONObject
import java.time.LocalDate

/**
 * One Belege DAO call from the Verbund request (Z, 19.12.; contract [C.DAO]). Shared: Kontor runs it on its own DAOs;
 * the Belege app's tests run it on a scratch database as a stand-in Kontor. Answers {"ok": value} or {"error": text}.
 */
object BelegeDaoCalls {
    /** Where receipt files live (filesDir/belege) – for Kontor's file calls. */
    fun filesDir(context: android.content.Context): java.io.File = Belege.dir(context)

    private fun ok(v: Any?) = JSONObject().put("ok", v ?: JSONObject.NULL)
    private fun error(msg: String) = JSONObject().put("error", msg)

    /** The long lists in pages (VerbundPaging); null for every other call, which [run] answers in full. */
    suspend fun page(pages: BelegePageDao, r: JSONObject, p: VerbundPaging.Request): android.os.Bundle? = when (r.getString("op")) {
        C.EXPENSES_ALL -> paged(p, pages.expenses(p.after, p.limit + 1), { it.id }, J::expense)
        C.EXPENSES_BETWEEN -> paged(p, pages.expensesBetween(LocalDate.parse(r.getString("from")), LocalDate.parse(r.getString("to")), p.after, p.limit + 1), { it.id }, J::expense)
        C.BANK_ALL -> paged(p, pages.bankLines(p.after, p.limit + 1), { it.id }, J::bankLine)
        C.BANK_OPEN -> paged(p, pages.openBankLines(p.after, p.limit + 1), { it.id }, J::bankLine)
        C.BANK_OPEN_INCOMING -> paged(p, pages.openIncomingBankLines(p.after, p.limit + 1), { it.id }, J::bankLine)
        else -> null
    }

    private fun <T> paged(p: VerbundPaging.Request, rows: List<T>, id: (T) -> Long, json: (T) -> JSONObject) =
        VerbundPaging.page(p, rows, id, json) { JSONObject().put("ok", it).toString() }

    suspend fun run(e: ExpenseDao, s: BankStatementDao, l: ExpenseLineDao, b: BankLineDao, m: BankCsvMappingDao, r: JSONObject): JSONObject {
        return when (r.getString("op")) {
            C.EXPENSES_ALL -> ok(J.array(e.getAll(), J::expense))
            C.EXPENSES_BETWEEN -> ok(J.array(e.getBetween(LocalDate.parse(r.getString("from")), LocalDate.parse(r.getString("to"))), J::expense))
            C.EXPENSE_BY_ID -> ok(e.getById(r.getLong("id"))?.let(J::expense))
            C.EXPENSE_UPSERT -> ok(e.upsert(J.expense(r.getJSONObject("row"))).let { id -> if (id == -1L) r.getJSONObject("row").getLong("id") else id })
            C.EXPENSE_DELETE -> { e.delete(r.getLong("id")); ok(true) }
            C.EXPENSE_MARK_EXPORTED -> { e.markExported(J.ids(r.getJSONArray("ids")), r.getLong("at")); ok(true) }
            C.CORRECTIONS -> ok(J.array(e.corrections(r.getLong("expenseId")), J::correction))
            C.CORRECTIONS_ALL -> ok(J.array(e.allCorrections(), J::correction))
            C.CORRECTION_INSERT -> ok(e.insertCorrection(J.correction(r.getJSONObject("row"))))
            C.CORRECTIONS_DELETE -> { e.deleteCorrections(r.getLong("expenseId")); ok(true) }
            C.STATEMENTS_ALL -> ok(J.array(s.getAll(), J::statement))
            C.STATEMENT_BY_ID -> ok(s.getById(r.getLong("id"))?.let(J::statement))
            C.STATEMENT_UPSERT -> ok(s.upsert(J.statement(r.getJSONObject("row"))).let { id -> if (id == -1L) r.getJSONObject("row").getLong("id") else id })
            C.STATEMENT_DELETE -> { s.delete(r.getLong("id")); ok(true) }
            C.LINES_FOR -> ok(J.array(l.forExpense(r.getLong("expenseId")), J::line))
            C.LINES_FOR_MANY -> ok(J.array(l.forExpenses(J.ids(r.getJSONArray("ids"))), J::line))
            C.LINES_INSERT -> { l.insertAll(J.list(r.getJSONArray("rows"), J::line)); ok(true) }
            C.LINES_DELETE -> { l.deleteFor(r.getLong("expenseId")); ok(true) }
            C.BANK_ALL -> ok(J.array(b.getAll(), J::bankLine))
            C.BANK_OPEN -> ok(J.array(b.open(), J::bankLine))
            C.BANK_OPEN_INCOMING -> ok(J.array(b.openIncoming(), J::bankLine))
            C.BANK_BY_ID -> ok(b.getById(r.getLong("id"))?.let(J::bankLine))
            C.BANK_INSERT -> ok(b.insert(J.bankLine(r.getJSONObject("row"))))
            C.BANK_SET_STATUS -> { b.setStatus(r.getLong("id"), r.getString("status"), if (r.isNull("invoiceId")) null else r.getLong("invoiceId")); ok(true) }
            C.MAPPING_GET -> ok(m.get(r.getString("signature")))
            C.MAPPING_PUT -> { m.put(J.mapping(r.getJSONObject("row"))); ok(true) }
            else -> error("Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor.")
        }
    }
}
