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

    private const val LOCKED = "Dieser Beleg wurde schon an den Steuerberater gegeben. Ändern geht nur mit Begründung, löschen nicht."

    // 770: the locks of an exported receipt hold here, not only in the screens of the app that asks.
    private suspend fun exported(e: ExpenseDao, id: Long) = e.getById(id)?.takeIf { it.exportedAt != null }
    /** The latest correction of each field: what the receipt is allowed to say now. */
    private suspend fun corrected(e: ExpenseDao, id: Long) = e.corrections(id).associate { it.field to it.newValue }
    private fun split(lines: List<ExpenseLine>) = Belege.splitText(lines).ifBlank { "keine" }

    /** A booking field or the file differs and no correction says so. */
    private suspend fun uncorrected(e: ExpenseDao, stored: Expense, row: Expense): Boolean {
        val log = corrected(e, stored.id)
        return Belege.bookingChanges(stored, row).any { log[it.field] != it.new } ||
            (row.fileName != stored.fileName && (row.fileName == null || log["fileName"] != row.fileName))
    }

    /** Exported receipts and their corrections stay; only practice receipts (TEST) may go. */
    private suspend fun kept(e: ExpenseDao, id: Long): Boolean {
        val stored = exported(e, id) ?: return false
        return !BelegeExportSource.isPracticeSupplier(stored.supplier) || "supplier" in corrected(e, id)
    }

    private suspend fun linesLocked(e: ExpenseDao, l: ExpenseLineDao, rows: List<ExpenseLine>): Boolean =
        rows.groupBy { it.expenseId }.any { (id, add) ->
            exported(e, id) != null && (l.forExpense(id).isNotEmpty() || corrected(e, id)["lines"] != split(add))
        }

    /** Removing the split is only the first half of a corrected change. */
    private suspend fun removalLocked(e: ExpenseDao, l: ExpenseLineDao, id: Long): Boolean {
        if (exported(e, id) == null) return false
        val wanted = corrected(e, id)["lines"]
        return wanted == null || wanted == split(l.forExpense(id))
    }

    /** The long lists in pages (VerbundPaging); null for every other call, which [run] answers in full. */
    suspend fun page(pages: BelegePageDao, r: JSONObject, p: VerbundPaging.Request): android.os.Bundle? = when (r.getString("op")) {
        C.EXPENSES_ALL -> paged(p, pages.expenses(p.after, p.limit + 1), { it.id }, J::expense)
        C.EXPENSES_BETWEEN -> paged(p, pages.expensesBetween(LocalDate.parse(r.getString("from")), LocalDate.parse(r.getString("to")), p.after, p.limit + 1), { it.id }, J::expense)
        C.CORRECTIONS_ALL -> paged(p, pages.corrections(p.after, p.limit + 1), { it.id }, J::correction)
        C.STATEMENTS_ALL -> paged(p, pages.statements(p.after, p.limit + 1), { it.id }, J::statement)
        C.BANK_ALL -> paged(p, pages.bankLines(p.after, p.limit + 1), { it.id }, J::bankLine)
        C.BANK_OPEN -> paged(p, pages.openBankLines(p.after, p.limit + 1), { it.id }, J::bankLine)
        C.BANK_OPEN_INCOMING -> paged(p, pages.openIncomingBankLines(p.after, p.limit + 1), { it.id }, J::bankLine)
        else -> null
    }

    private fun <T> paged(p: VerbundPaging.Request, rows: List<T>, id: (T) -> Long, json: (T) -> JSONObject) =
        VerbundPaging.page(p, rows, id, json) { JSONObject().put("ok", it).toString() }

    /** Why a payment cannot be removed, or null. [matched]: linked to a receipt or supplier invoice (only Kontor shows that). */
    fun whyNotRemovable(line: BankLine, matched: Boolean, otherApp: Boolean = false): String? = when {
        !line.addedByHand -> "Entfernen geht nur bei Zahlungen, die Sie selbst hinzugefügt haben."
        line.statusEnum == BankLineStatus.BOOKED -> "Diese Zahlung ist auf eine Rechnung gebucht und bleibt deshalb hier."
        matched -> "Diese Zahlung ist zugeordnet. Bitte tippen Sie zuerst ${if (otherApp) "in Kontor " else ""}unter „Ausgaben aus dem Kontoauszug“ auf „Zuordnung lösen“."
        else -> null
    }

    /** Removes a payment added by hand, inside the caller's transaction. Returns the reason when it stays; gone already is fine. */
    suspend fun removeAdded(b: BankLineDao, id: Long, otherApp: Boolean = false, matched: suspend (Long) -> Boolean): String? {
        val line = b.getById(id) ?: return null
        whyNotRemovable(line, matched(id), otherApp)?.let { return it }
        b.deleteAdded(id)
        return null
    }

    suspend fun run(e: ExpenseDao, s: BankStatementDao, l: ExpenseLineDao, b: BankLineDao, m: BankCsvMappingDao, r: JSONObject,
                    matched: suspend (Long) -> Boolean = { false }): JSONObject {
        return when (r.getString("op")) {
            C.EXPENSES_ALL -> ok(J.array(e.getAll(), J::expense))
            C.EXPENSES_BETWEEN -> ok(J.array(e.getBetween(LocalDate.parse(r.getString("from")), LocalDate.parse(r.getString("to"))), J::expense))
            C.EXPENSE_BY_ID -> ok(e.getById(r.getLong("id"))?.let(J::expense))
            C.EXPENSE_UPSERT -> {
                val row = J.expense(r.getJSONObject("row"))
                val stored = if (row.id != 0L) exported(e, row.id) else null
                if (stored != null && uncorrected(e, stored, row)) error(LOCKED)
                // The export mark is never taken back.
                else ok(e.upsert(if (stored != null) row.copy(exportedAt = stored.exportedAt) else row).let { id -> if (id == -1L) row.id else id })
            }
            C.EXPENSE_DELETE -> if (kept(e, r.getLong("id"))) error(LOCKED) else { e.delete(r.getLong("id")); ok(true) }
            C.EXPENSE_MARK_EXPORTED -> { e.markExported(J.ids(r.getJSONArray("ids")), r.getLong("at")); ok(true) }
            C.CORRECTIONS -> ok(J.array(e.corrections(r.getLong("expenseId")), J::correction))
            C.CORRECTIONS_ALL -> ok(J.array(e.allCorrections(), J::correction))
            C.CORRECTION_INSERT -> J.correction(r.getJSONObject("row")).let { c ->
                if (c.reason.isBlank()) error(LOCKED) else ok(e.insertCorrection(c.copy(id = 0)))
            }
            C.CORRECTIONS_DELETE -> if (kept(e, r.getLong("expenseId"))) error(LOCKED) else { e.deleteCorrections(r.getLong("expenseId")); ok(true) }
            C.STATEMENTS_ALL -> ok(J.array(s.getAll(), J::statement))
            C.STATEMENT_BY_ID -> ok(s.getById(r.getLong("id"))?.let(J::statement))
            C.STATEMENT_UPSERT -> ok(s.upsert(J.statement(r.getJSONObject("row"))).let { id -> if (id == -1L) r.getJSONObject("row").getLong("id") else id })
            C.STATEMENT_DELETE -> { s.delete(r.getLong("id")); ok(true) }
            C.LINES_FOR -> ok(J.array(l.forExpense(r.getLong("expenseId")), J::line))
            C.LINES_FOR_MANY -> ok(J.array(l.forExpenses(J.ids(r.getJSONArray("ids"))), J::line))
            C.LINES_INSERT -> J.list(r.getJSONArray("rows"), J::line).let { rows ->
                if (linesLocked(e, l, rows)) error(LOCKED) else { l.insertAll(rows); ok(true) }
            }
            C.LINES_DELETE -> if (removalLocked(e, l, r.getLong("expenseId"))) error(LOCKED) else { l.deleteFor(r.getLong("expenseId")); ok(true) }
            C.BANK_ALL -> ok(J.array(b.getAll(), J::bankLine))
            C.BANK_OPEN -> ok(J.array(b.open(), J::bankLine))
            C.BANK_OPEN_INCOMING -> ok(J.array(b.openIncoming(), J::bankLine))
            C.BANK_BY_ID -> ok(b.getById(r.getLong("id"))?.let(J::bankLine))
            C.BANK_ADDED -> ok(J.array(b.added(), J::bankLine))
            C.BANK_DELETE_ADDED -> removeAdded(b, r.getLong("id"), otherApp = true, matched)?.let(::error) ?: ok(1)
            C.BANK_INSERT -> ok(b.insert(J.bankLine(r.getJSONObject("row"))))
            C.BANK_SET_STATUS -> if (BankLineStatus.entries.none { it.name == r.getString("status") }) error("Die Anfrage ist unvollständig.") else { b.setStatus(r.getLong("id"), r.getString("status"), if (r.isNull("invoiceId")) null else r.getLong("invoiceId")); ok(true) }
            C.MAPPING_GET -> ok(m.get(r.getString("signature")))
            C.MAPPING_PUT -> { m.put(J.mapping(r.getJSONObject("row"))); ok(true) }
            else -> error(C.UNKNOWN_CALL)
        }
    }
}
