package de.chc.rechnung.safety
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.*
import de.chc.rechnung.data.*
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.*
import de.chc.rechnung.verbund.*
import de.chc.rechnung.zeiten.*
import de.chc.verbund.*
import kotlinx.coroutines.runBlocking
import org.json.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
/** Shows what list.md says, as it is on 771: prints lines beginning with „QQ“, checks nothing. To run it: copy to app/src/test/java/de/chc/rechnung/safety/. */
@RunWith(AndroidJUnit4::class)
class TwoPlacesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun q(s: String) = println("QQ $s")
    @Test fun look(): Unit = runBlocking {
        GuideSeed.base(app)
        val db = app.database; val T = KontorTermineContract; val E = KontorEinkaufContract; val Z = KontorZeitenContract; val B = KontorBelegeContract
        // customer: Kontor's form open, then the Einkauf app saves another phone, address and role
        val cid = db.customerDao().upsert(Customer(name = "TEST Zwei Orte", street = "TEST-Weg", houseNumber = "1", postalCode = "00000", city = "TEST-Ort", phone = "1", contactRole = ContactRole.BEIDES))
        val open = db.customerDao().getById(cid)!!
        val sup = E.supplier(E.supplierJson(KontorEinkaufHandlers.supplier(open, null)))!!
        q("einkauf saves: " + KontorEinkaufHandlers.call(app, E.SAVE_SUPPLIER, E.supplierJson(sup.copy(phone = "2", street = "TEST-Neu")), null)?.getString("json")?.take(60))
        q("address log after Einkauf: ${db.customerAddressDao().logOf(cid).size}")
        CustomerAddressesStore.save(db, open.copy(notes = "TEST Notiz aus Kontor"), CustomerAddressesStore.load(db, cid))
        db.customerDao().getById(cid)!!.let { q("customer after Kontor's older form: phone ${it.phone}, street ${it.street}, notes ${it.notes}, log ${db.customerAddressDao().logOf(cid).map { l -> l.oldAddress + " > " + l.newAddress }}") }
        KontorEinkaufHandlers.call(app, E.SAVE_SUPPLIER, E.supplierJson(sup.copy(phone = "3")), null)
        db.customerDao().getById(cid)!!.let { q("customer after Einkauf's older form: phone ${it.phone}, notes '${it.notes}'") }
        // order
        val oid = app.orderRepository.save(Order(customerId = cid, notes = "alt"), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST", quantity = 1.0, unit = "h", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD)))
        val opened = app.orderRepository.getOrderWithLineItems(oid)!!
        val t = T.answer(T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(KontorTermineContract.Termin(title = "TEST", date = "2026-12-25", customerId = cid, orderId = oid)))), T::termin).value!!
        val t1 = t.copy(title = "TEST A"); val t2 = t.copy(notes = "B")
        KontorTermineHandlers.call(app, T.SAVE, T.terminJson(t1)); KontorTermineHandlers.call(app, T.SAVE, T.terminJson(t2))
        db.appointmentDao().getById(t.id)!!.let { q("appointment after two older forms: title ${it.title}, notes ${it.notes}") }
        q("done: " + T.json(KontorTermineHandlers.call(app, T.DONE, T.doneJson(KontorTermineContract.Done(t.id, true, "2026-12-25", orderDelivered = true))))?.take(40))
        val r = runCatching { app.orderRepository.save(opened.order.copy(notes = "TEST neu"), opened.lineItems.map { it.copy(quantity = 5.0) }) }
        app.orderRepository.getOrderWithLineItems(oid)!!.let { q("order: save answered $r (id $oid); notes ${it.order.notes}, quantity ${it.lineItems.single().quantity}, delivered ${it.order.geliefertAt}") }
        KontorTermineHandlers.call(app, T.DELETE, t.id.toString()); q("deleted appointment saved: " + T.json(KontorTermineHandlers.call(app, T.SAVE, T.terminJson(t1))))
        // hours
        val pid = db.projectDao().upsert(Project(name = "TEST"))
        val eid = db.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.now(), minutes = 60, description = "alt"))
        val e = db.timeEntryDao().getById(eid)!!
        suspend fun z(x: TimeEntry) = KontorZeitenHandlers.call(app, Z.DAO, JSONObject().put("op", Z.ENTRY_UPSERT).put("row", ZeitenJson.entry(x)).toString())?.getString("json")
        Zeiten.saveEntries(app, e.copy(hourlyRateNet = 50.0), listOf(""), e)
        q("hours, app's older copy: ${z(e.copy(description = "neu"))}"); db.timeEntryDao().getById(eid)!!.let { q("hour: rate ${it.hourlyRateNet}, text ${it.description}") }
        Zeiten.deleteEntry(app, eid); q("deleted hour saved again: ${z(e)}; there: ${db.timeEntryDao().getById(eid) != null}")
        // receipt
        val x0 = Belege.saveExpense(app, Expense(date = LocalDate.now(), supplier = "TEST", gross = 10.0), null)
        val x = db.expenseDao().getById(x0)!!
        suspend fun b(v: Expense) = KontorBelegeHandlers.call(app, B.DAO, JSONObject().put("op", B.EXPENSE_SAVE).put("row", BelegeJson.expense(v)).put("corrections", JSONArray()).toString(), null)?.getString("json")
        Belege.saveExpense(app, x.copy(gross = 99.0), null)
        q("receipt, app's older copy: ${b(x.copy(note = "neu"))}"); db.expenseDao().getById(x0)!!.let { q("receipt: gross ${it.gross}, note ${it.note}, rev ${it.rev}") }
        Belege.deleteExpense(app, x0); q("deleted receipt saved again: ${b(x)}; there ${db.expenseDao().getById(x0) != null}")
    }
}
