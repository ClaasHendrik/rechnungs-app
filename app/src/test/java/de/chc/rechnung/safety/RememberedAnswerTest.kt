package de.chc.rechnung.safety

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorEinkaufHandlers
import de.chc.rechnung.verbund.KontorTermineHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.verbund.KontorBelegeContract as B
import de.chc.verbund.KontorEinkaufContract as E
import de.chc.verbund.KontorTermineContract as T
import de.chc.verbund.KontorZeitenContract as Z
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The answer to a save got lost, the user sees the record in the list, deletes it and saves the kept input again: it is stored anew,
 * never closed as saved with nothing there. As long as anything of the first save exists, the repeated save makes nothing. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class RememberedAnswerTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    private val db get() = app.database
    private val day = LocalDate.of(2026, 12, 2)
    private fun key(k: String) = Bundle().apply { putString(PendingRequests.EXTRA, k) }
    private fun sql(s: String) = runBlocking { db.openHelper.writableDatabase.execSQL(s) }
    private fun ids(table: String): List<Long> = db.query("SELECT id FROM $table ORDER BY id", null).use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }

    /** [save] with one key: twice makes one; after [delete] it is there again, once, however often it is sent. */
    private fun check(table: String, delete: (Long) -> Unit, save: () -> String?) {
        val before = ids(table).toSet()
        fun new() = ids(table) - before
        val first = save(); assertEquals("answered twice the same", first, save())
        val made = new(); assertEquals("$table: once", 1, made.size)
        delete(made.single()); assertEquals("$table: deleted", emptyList<Long>(), new())
        val again = save(); assertEquals("$table: stored anew", 1, new().size)
        assertNotEquals("the new record is answered", first, again)
        assertEquals("and from then on the new answer", again, save()); assertEquals("$table: still once", 1, new().size)
    }

    private fun zeiten(method: String, arg: String, k: String) = Z.json(KontorZeitenHandlers.call(app, method, arg, key(k)))
    private fun belege(k: String, op: String, build: JSONObject.() -> Unit) = KontorBelegeHandlers.call(app, B.DAO, JSONObject().put("op", op).apply(build).toString(), key(k))!!.getString(B.KEY_JSON)
    private fun einkauf(method: String, arg: String, k: String) = E.json(KontorEinkaufHandlers.call(app, method, arg, key(k)))
    private fun project() = runBlocking { db.projectDao().upsert(Project(name = "TEST Baustelle")) }
    private fun entries(pid: Long, vararg workers: String, id: Long = 0) = JSONObject().put("op", Z.ENTRIES_UPSERT_ALL).put("rows", JSONArray().apply {
        workers.forEach { put(ZeitenJson.entry(TimeEntry(id = id, projectId = pid, date = day, minutes = 120, hourlyRateNet = 45.0, worker = it))) } }).toString()

    @Test fun hours() { val pid = project(); check("time_entries", { zeiten(Z.DAO, JSONObject().put("op", Z.ENTRY_DELETE).put("id", it).toString(), "del$it") }) { zeiten(Z.DAO, entries(pid, "TEST A"), "h") } }
    @Test fun oneHour() { val pid = project(); check("time_entries", { sql("DELETE FROM time_entries WHERE id = $it") }) {
        zeiten(Z.DAO, JSONObject().put("op", Z.ENTRY_UPSERT).put("row", ZeitenJson.entry(TimeEntry(projectId = pid, date = day, minutes = 60))).toString(), "h1") } }

    @Test fun aCrewOfFour() {
        val pid = project(); val arg = entries(pid, "TEST A", "TEST B", "TEST C", "TEST D")
        fun now() = runBlocking { db.timeEntryDao().forProject(pid) }
        val first = zeiten(Z.DAO, arg, "crew"); val made = now().map { it.id }; assertEquals(4, made.size)
        for ((n, id) in made.withIndex()) {
            sql("DELETE FROM time_entries WHERE id = $id"); val answer = zeiten(Z.DAO, arg, "crew")
            if (n < 3) { assertEquals("one deleted on purpose is not brought back", 3 - n, now().size); assertEquals(first, answer) }
            else { assertEquals("all gone: the whole crew again", 4, now().size); assertEquals(480, now().sumOf { it.minutes }) }
        }
        zeiten(Z.DAO, arg, "crew"); assertEquals(4, now().size)
    }

    @Test fun aProject() = check("projects", { sql("DELETE FROM projects WHERE id = $it") }) {
        zeiten(Z.DAO, JSONObject().put("op", Z.PROJECT_UPSERT).put("row", ZeitenJson.project(Project(name = "TEST Neu"))).toString(), "p") }

    @Test fun aDraftFromAProject() {
        runBlocking { de.chc.rechnung.round742.ensureTestTemplate(db) }
        val cid = runBlocking { db.customerDao().upsert(Customer(name = "TEST Anna", city = "TEST-Dorf")) }
        val pid = runBlocking { db.projectDao().upsert(Project(name = "TEST Baustelle", customerId = cid)) }
        val e = runBlocking { db.timeEntryDao().upsert(TimeEntry(projectId = pid, date = day, minutes = 240, hourlyRateNet = 45.0)) }
        val arg = Z.draftRequestJson(Z.DraftRequest(pid, "TEST Baustelle", cid, "2026-12-02", "2026-12-02", 0, listOf(Z.Line(1, "TEST Arbeitszeit", "4", "Std.", "45.00", "STANDARD", null)), entryIds = listOf(e)))
        check("invoices", { id -> runBlocking { app.invoiceRepository.deleteDraft(db.invoiceDao().getById(id)!!) } }) { zeiten(Z.DRAFT_FROM_PROJECT, arg, "d") }
        assertEquals("the hours are on the new draft", ids("invoices").last(), runBlocking { db.timeEntryDao().getById(e) }!!.invoiceId)
    }

    @Test fun anAppointment() = check("appointments", { KontorTermineHandlers.call(app, T.DELETE, "$it", null) }) {
        T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(T.Termin(title = "TEST Aufmaß", date = "2026-12-28", workers = listOf("TEST A"))), key("t"))) }

    @Test fun supplierArticleSourceOrder() {
        check("customers", { sql("DELETE FROM customers WHERE id = $it") }) { einkauf(E.SAVE_SUPPLIER, E.supplierJson(E.Supplier(id = 0, name = "TEST Holzhandel", role = "LIEFERANT")), "s") }
        val supplier = ids("customers").last()
        check("products", { sql("DELETE FROM products WHERE id = $it") }) { einkauf(E.SAVE_ARTICLE, E.articleUseJson(E.ArticleUse(0, "TEST Palette", "Stück", "STANDARD")), "a") }
        val article = ids("products").last()
        check("product_sources", { KontorEinkaufHandlers.call(app, E.DELETE_SOURCE, "$it", null) }) {
            einkauf(E.SAVE_SOURCE, E.sourceJson(E.Source(0, article, supplier, "TEST-1", "5.00", "Stück", "1", false, null, "")), "q") }
        check("purchase_orders", { sql("DELETE FROM purchase_order_lines WHERE orderId = $it"); sql("DELETE FROM purchase_orders WHERE id = $it") }) {
            einkauf(E.SAVE_ORDER, E.orderJson(E.Order(0, "", supplier, "2026-12-02", null, "BESTELLT", "", listOf(E.OrderLine(0, 0, article, "TEST Palette", "2", "Stück", "5.00", "STANDARD", "0")), 0, 0)), "o") }
    }

    /** Cancelled is not gone. */
    @Test fun aCancelledOrderStays() {
        einkauf(E.SAVE_SUPPLIER, E.supplierJson(E.Supplier(id = 0, name = "TEST Säge", role = "LIEFERANT")), "s2"); val supplier = ids("customers").last(); val before = ids("purchase_orders").size
        fun save() = einkauf(E.SAVE_ORDER, E.orderJson(E.Order(0, "", supplier, "2026-12-02", null, "BESTELLT", "", listOf(E.OrderLine(0, 0, null, "TEST Holz", "2", "Stück", "5.00", "STANDARD", "0")), 0, 0)), "o2")
        val first = save(); sql("UPDATE purchase_orders SET status = 'STORNIERT'")
        assertEquals(first, save()); assertEquals(before + 1, ids("purchase_orders").size)
    }

    private val receipt = BelegeJson.expense(Expense(date = day, supplier = "TEST Baumarkt", gross = 50.0))
    @Test fun aReceiptWithItsParts() {
        val lines = JSONArray().put(BelegeJson.line(ExpenseLine(expenseId = 0, taxRate = TaxRateType.STANDARD, gross = 30.0, category = "OTHER"))).put(BelegeJson.line(ExpenseLine(expenseId = 0, taxRate = TaxRateType.REDUCED, gross = 20.0, category = "OTHER")))
        check("expenses", { id -> belege("x$id", B.EXPENSE_DELETE) { put("id", id) } }) { belege("r", B.EXPENSE_SAVE) { put("row", receipt).put("lines", lines).put("corrections", JSONArray()) } }
        assertEquals(listOf(30.0, 20.0), runBlocking { db.expenseLineDao().forExpense(ids("expenses").last()) }.map { it.gross })
    }
    @Test fun aReceiptOfAnOlderApp() = check("expenses", { sql("DELETE FROM expenses WHERE id = $it") }) { belege("r2", B.EXPENSE_UPSERT) { put("row", receipt) } }
    @Test fun aPaymentAddedByHand() {
        val line = BelegeJson.bankLine(BankLine(bookingDate = day, amount = 50.0, counterparty = "TEST Bernd", iban = "", reference = "TEST-RE 1", source = "CSV/HAND", dedupeKey = "CSV:TEST:1", importedAt = 1))
        check("bank_lines", { sql("DELETE FROM bank_lines WHERE id = $it") }) { belege("b", B.BANK_INSERT) { put("row", line) } }
    }

    /** A change of a stored record, not a new one: deleted on purpose afterwards, it is not brought back. */
    @Test fun aChangeBringsNothingBack() {
        val pid = project(); val id = runBlocking { db.timeEntryDao().upsert(TimeEntry(projectId = pid, date = day, minutes = 60)) }
        val arg = entries(pid, "TEST A", id = id)
        val first = zeiten(Z.DAO, arg, "c"); sql("DELETE FROM time_entries WHERE id = $id")
        assertEquals(first, zeiten(Z.DAO, arg, "c")); assertTrue(runBlocking { db.timeEntryDao().forProject(pid) }.isEmpty())
    }
}
