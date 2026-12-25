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

import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.zeiten.Zeiten

/** For app/src/test/java/de/chc/rechnung/safety, on d285794e. Red there: splitOnePartDeleted. Attempts against Kontor's real handlers. TEST data only. */
@RunWith(AndroidJUnit4::class)
class RememberedAnswerBreakTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    private val db get() = app.database
    private val day = LocalDate.of(2026, 12, 2)
    private fun key(k: String) = Bundle().apply { putString(PendingRequests.EXTRA, k) }
    private fun sql(s: String) = runBlocking { db.openHelper.writableDatabase.execSQL(s) }
    private fun z(method: String, arg: String, k: String?) = Z.json(KontorZeitenHandlers.call(app, method, arg, k?.let(::key)))
    private fun b(k: String?, op: String, build: JSONObject.() -> Unit) = KontorBelegeHandlers.call(app, B.DAO, JSONObject().put("op", op).apply(build).toString(), k?.let(::key))!!.getString(B.KEY_JSON)
    private fun rows(pid: Long, minutes: Int, vararg workers: String) = JSONObject().put("op", Z.ENTRIES_UPSERT_ALL).put("rows", JSONArray().apply {
        workers.forEach { put(ZeitenJson.entry(TimeEntry(projectId = pid, date = day, minutes = minutes, hourlyRateNet = 45.0, worker = it))) } }).toString()
    private fun of(pid: Long) = runBlocking { db.timeEntryDao().forProject(pid) }
    private fun total(pid: Long) = of(pid).sumOf { it.minutes }
    private fun del(id: Long) = z(Z.DAO, JSONObject().put("op", Z.ENTRY_DELETE).put("id", id).toString(), null)
    private fun say(t: String) = println("KEYS $t")
    private fun customer() = runBlocking { de.chc.rechnung.round742.ensureTestTemplate(db); db.customerDao().upsert(Customer(name = "TEST Anna", city = "TEST-Dorf")) }
    private fun plain() = runBlocking { db.projectDao().upsert(Project(name = "TEST Baustelle", customerId = customer())) }
    /** A project whose order pays 8 hours and has its draft invoice. */
    private fun ordered(): Long = runBlocking {
        val order = app.orderRepository.save(Order(customerId = customer()), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Montage", quantity = 8.0, unit = "Stunde", unitPriceNet = 45.0, taxRateType = TaxRateType.STANDARD)))
        Zeiten.projectFromOrder(app, order).also { pid -> app.orderRepository.markStages(order, bestaetigtAt = day)
            if (db.orderDao().getById(order)!!.invoiceId == null) { val inv = db.invoiceDao().let { app.draftInvoiceFromProject.create(db.projectDao().getById(pid)!!, db.projectDao().getById(pid)!!.customerId!!,
                listOf(de.chc.rechnung.data.InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Montage", quantity = 8.0, unit = "Stunde", unitPriceNet = 45.0, taxRateType = TaxRateType.STANDARD)), day, day, db.invoiceTemplateDao().getDefault()!!.id, emptyList()) }
                sql("UPDATE orders SET invoiceId = $inv WHERE id = $order") } }
    }
    private fun cover(pid: Long) = runBlocking { Zeiten.applyOrderCover(app, pid) }

    @Test fun myOwnCase() { val pid = plain(); val a = rows(pid, 120, "TEST A"); z(Z.DAO, a, "o"); of(pid).forEach { del(it.id) }; assertEquals(0, total(pid)); repeat(3) { z(Z.DAO, a, "o") }; say("deleted, saved 3 times: ${total(pid)}"); assertEquals(120, total(pid)) }

    @Test fun splitThenSavedAgain() { val pid = ordered(); val a = rows(pid, 600, "TEST A"); z(Z.DAO, a, "s"); cover(pid)
        assertEquals("split", listOf(120, 480), of(pid).map { it.minutes }.sorted()); repeat(2) { z(Z.DAO, a, "s"); cover(pid) }; say("split, saved again: ${of(pid).map { it.minutes }}"); assertEquals(600, total(pid)) }
    /** The part with the order is deleted, the rest is still there. */
    @Test fun splitOnePartDeleted() { val pid = ordered(); val a = rows(pid, 600, "TEST A"); z(Z.DAO, a, "s1"); cover(pid)
        del(of(pid).single { it.minutes == 480 }.id); assertEquals(120, total(pid)); z(Z.DAO, a, "s1"); cover(pid); say("split, order part deleted, saved again: ${of(pid).map { it.minutes }} = ${total(pid)}")
        assertEquals("never more than was typed", true, total(pid) <= 600) }
    @Test fun splitRestDeleted() { val pid = ordered(); val a = rows(pid, 600, "TEST A"); z(Z.DAO, a, "s2"); cover(pid)
        del(of(pid).single { it.minutes == 120 }.id); z(Z.DAO, a, "s2"); say("split, rest deleted, saved again: ${total(pid)}"); assertEquals(480, total(pid)) }
    @Test fun splitBothDeleted() { val pid = ordered(); val a = rows(pid, 600, "TEST A"); z(Z.DAO, a, "s3"); cover(pid)
        of(pid).forEach { del(it.id) }; assertEquals(0, total(pid)); repeat(2) { z(Z.DAO, a, "s3"); cover(pid) }; say("split, both deleted, saved again: ${of(pid).map { it.minutes }}"); assertEquals(600, total(pid)) }

    @Test fun projectGone() { val pid = plain(); val a = rows(pid, 120, "TEST A", "TEST B"); z(Z.DAO, a, "g"); z(Z.DAO, JSONObject().put("op", Z.PROJECT_DELETE).put("id", pid).toString(), null)
        assertEquals(0, total(pid)); val said = z(Z.DAO, a, "g"); say("project gone: $said"); assertEquals("must not count as saved", true, JSONObject(said!!).has("error")); assertEquals(0, total(pid)) }
    @Test fun broughtBack() { val pid = plain(); val a = rows(pid, 120, "TEST A"); z(Z.DAO, a, "r"); val e = of(pid).single(); del(e.id); runBlocking { db.timeEntryDao().upsert(e) }; z(Z.DAO, a, "r"); say("deleted, brought back, saved again: ${total(pid)}"); assertEquals(120, total(pid)) }

    @Test fun draftDeletedAndBilledAnew() { val pid = plain(); val cid = runBlocking { db.projectDao().getById(pid)!!.customerId!! }; z(Z.DAO, rows(pid, 120, "TEST A", "TEST B"), "d0"); val ids = of(pid).map { it.id }
        val arg = Z.draftRequestJson(Z.DraftRequest(pid, "TEST Baustelle", cid, "2026-12-02", "2026-12-02", 0, listOf(Z.Line(1, "TEST Arbeitszeit", "4", "Std.", "45.00", "STANDARD", null)), entryIds = ids))
        val before = runBlocking { db.invoiceDao().getAll() }.map { it.id }.toSet(); fun new() = runBlocking { db.invoiceDao().getAll() }.filter { it.id !in before }
        z(Z.DRAFT_FROM_PROJECT, arg, "d1"); runBlocking { app.invoiceRepository.deleteDraft(new().single()) }; assertEquals("free again", listOf(null, null), of(pid).map { it.invoiceId })
        z(Z.DRAFT_FROM_PROJECT, arg, "d2"); val second = new().single().id
        val late = z(Z.DRAFT_FROM_PROJECT, arg, "d1"); say("draft deleted, billed anew, the first call again: $late, drafts ${new().size}")
        assertEquals(1, new().size); assertEquals(listOf(second, second), of(pid).map { it.invoiceId }) }

    @Test fun paymentByHand() { val row = { n: String -> BelegeJson.bankLine(BankLine(bookingDate = day, amount = 50.0, counterparty = "TEST Bernd $n", reference = "TEST-RE", source = "CSV/HAND", dedupeKey = "CSV:TEST:$n", importedAt = 1)) }
        fun have(n: String) = runBlocking { db.bankLineDao().getAll() }.filter { it.counterparty == "TEST Bernd $n" }
        fun add(n: String, k: String?) = b(k, B.BANK_INSERT) { put("row", row(n)) }
        for ((n, k) in listOf("key" to "p", "none" to null)) {
            add(n, k); add(n, k); val old = have(n).single(); b(null, B.BANK_DELETE_ADDED) { put("id", old.id) }; assertEquals(0, have(n).size)
            repeat(2) { add(n, k) }; assertEquals("$n: added again", listOf(50.0), have(n).map { it.amount })
            val now = have(n).single(); b(null, B.BANK_DELETE_ADDED) { put("id", now.id) }; b(null, B.BANK_INSERT) { put("row", BelegeJson.bankLine(now)) }; add(n, k); say("payment $n: undone, added again: ${have(n).map { it.amount }}"); assertEquals(1, have(n).size) } }

    /** Two pages send the same save at once after the record was deleted. */
    @Test fun atOnce() { val pid = plain(); val a = rows(pid, 60, "TEST A", "TEST B"); z(Z.DAO, a, "t"); of(pid).forEach { del(it.id) }
        List(6) { kotlin.concurrent.thread { z(Z.DAO, a, "t") } }.forEach { it.join() }; say("six at once: ${total(pid)}"); assertEquals(120, total(pid)) }
}
