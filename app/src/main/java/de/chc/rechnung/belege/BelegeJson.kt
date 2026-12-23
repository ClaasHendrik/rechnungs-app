package de.chc.rechnung.belege

import de.chc.rechnung.data.TaxRateType
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Belege rows as JSON for the Verbund (Claas 19.12.: Belege's data lives in Kontor's DB). Shared by Kontor's handler
 * and the Belege app's remote DAOs, so both sides read and write exactly the same fields. Dates ISO, amounts as
 * JSON numbers (the columns are REAL), enums by name. Change stamps (rev/changedAt/changedBy) travel read-only:
 * Kontor's triggers set them.
 */
object BelegeJson {
    private fun JSONObject.optStr(k: String): String? = if (isNull(k) || !has(k)) null else getString(k)
    private fun JSONObject.optLongOrNull(k: String): Long? = if (isNull(k) || !has(k)) null else getLong(k)

    fun expense(e: Expense) = JSONObject().apply {
        put("id", e.id); put("date", e.date.toString()); put("supplier", e.supplier); put("receiptNumber", e.receiptNumber)
        put("gross", e.gross); put("taxRate", e.taxRate.name); put("category", e.category); put("paidWith", e.paidWith)
        put("note", e.note); put("fileName", e.fileName ?: JSONObject.NULL); put("inputTaxDeductible", e.inputTaxDeductible)
        put("createdAt", e.createdAt); put("rev", e.rev); put("changedAt", e.changedAt); put("changedBy", e.changedBy)
        put("exportedAt", e.exportedAt ?: JSONObject.NULL)
    }
    fun expense(o: JSONObject) = Expense(
        id = o.optLong("id"), date = LocalDate.parse(o.getString("date")), supplier = o.getString("supplier"),
        receiptNumber = o.optString("receiptNumber"), gross = o.getDouble("gross"),
        taxRate = TaxRateType.valueOf(o.optString("taxRate", TaxRateType.STANDARD.name)),
        category = o.optString("category", ExpenseCategory.OTHER.name), paidWith = o.optString("paidWith", PaidWith.CASH.name),
        note = o.optString("note"), fileName = o.optStr("fileName"), inputTaxDeductible = o.optBoolean("inputTaxDeductible"),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()), rev = o.optInt("rev"), changedAt = o.optLong("changedAt"),
        changedBy = o.optString("changedBy"), exportedAt = o.optLongOrNull("exportedAt")
    )

    fun correction(c: ExpenseCorrection) = JSONObject().apply {
        put("id", c.id); put("expenseId", c.expenseId); put("field", c.field); put("oldValue", c.oldValue)
        put("newValue", c.newValue); put("at", c.at); put("device", c.device); put("reason", c.reason)
    }
    fun correction(o: JSONObject) = ExpenseCorrection(
        o.optLong("id"), o.getLong("expenseId"), o.getString("field"), o.getString("oldValue"), o.getString("newValue"),
        o.getLong("at"), o.optString("device"), o.optString("reason")
    )

    fun line(l: ExpenseLine) = JSONObject().apply {
        put("id", l.id); put("expenseId", l.expenseId); put("taxRate", l.taxRate.name); put("gross", l.gross); put("category", l.category)
    }
    fun line(o: JSONObject) = ExpenseLine(o.optLong("id"), o.getLong("expenseId"), TaxRateType.valueOf(o.getString("taxRate")), o.getDouble("gross"), o.getString("category"))

    fun statement(s: BankStatement) = JSONObject().apply {
        put("id", s.id); put("year", s.year); put("month", s.month); put("accountLabel", s.accountLabel); put("fileName", s.fileName); put("addedAt", s.addedAt)
    }
    fun statement(o: JSONObject) = BankStatement(o.optLong("id"), o.getInt("year"), o.getInt("month"), o.optString("accountLabel", "Geschäftskonto"), o.getString("fileName"), o.optLong("addedAt", System.currentTimeMillis()))

    fun bankLine(b: BankLine) = JSONObject().apply {
        put("id", b.id); put("bookingDate", b.bookingDate.toString()); put("amount", b.amount); put("counterparty", b.counterparty)
        put("iban", b.iban); put("reference", b.reference); put("dedupeKey", b.dedupeKey); put("source", b.source)
        put("status", b.status); put("invoiceId", b.invoiceId ?: JSONObject.NULL); put("importedAt", b.importedAt)
        put("expenseId", b.expenseId ?: JSONObject.NULL); put("receivedInvoiceId", b.receivedInvoiceId ?: JSONObject.NULL)
    }
    fun bankLine(o: JSONObject) = BankLine(
        o.optLong("id"), LocalDate.parse(o.getString("bookingDate")), o.getDouble("amount"), o.optString("counterparty"), o.optString("iban"),
        o.optString("reference"), o.getString("dedupeKey"), o.getString("source"), o.optString("status", BankLineStatus.NEW.name),
        o.optLongOrNull("invoiceId"), o.optLong("importedAt", System.currentTimeMillis()),
        o.optLongOrNull("expenseId"), o.optLongOrNull("receivedInvoiceId")
    )

    fun mapping(m: BankCsvMapping) = JSONObject().apply { put("signature", m.signature); put("mapping", m.mapping); put("savedAt", m.savedAt) }
    fun mapping(o: JSONObject) = BankCsvMapping(o.getString("signature"), o.getString("mapping"), o.optLong("savedAt", System.currentTimeMillis()))

    fun <T> array(items: List<T>, f: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(f(it)) } }
    fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> = if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }
    fun ids(a: JSONArray?): List<Long> = if (a == null) emptyList() else (0 until a.length()).map { a.getLong(it) }
}
