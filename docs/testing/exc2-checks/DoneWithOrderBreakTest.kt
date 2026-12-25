package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.einkauf.Lager
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.verbund.KontorTermineHandlers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.concurrent.thread
import de.chc.verbund.KontorTermineContract as C

/** For app/src/test/java/de/chc/rechnung/safety. „Erledigt“ in Termine with a delivered order (`eac4cf95`), against Kontor's real handlers: 3 pieces at 100 € from a stock of 50. TEST data only. */
@RunWith(AndroidJUnit4::class)
class DoneWithOrderBreakTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    private val db get() = app.database
    private val sql get() = db.openHelper.writableDatabase
    private val day = LocalDate.of(2026, 12, 22)
    private var product = 0L
    private var customer = 0L
    private var order = 0L

    @Before fun base(): Unit = runBlocking {
        if (db.invoiceTemplateDao().getDefault() == null) GuideSeed.base(app)
        customer = db.customerDao().upsert(de.chc.rechnung.data.Customer(customerNumber = "T${System.nanoTime()}", name = "TEST Anna ${System.nanoTime()}", street = "TEST-Weg", houseNumber = "1", postalCode = "12345", city = "TEST-Dorf"))
        product = db.productDao().upsert(de.chc.rechnung.data.Product(name = "TEST Holz ${System.nanoTime()}", unit = "Stück", defaultUnitPriceNet = 100.0))
        Lager.setTracked(db, product, true, null, today = LocalDate.of(2026, 1, 1)); Lager.correct(db, product, 50.0, "TEST")
        order = app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Holz", quantity = 3.0, unit = "Stück", unitPriceNet = 100.0,
            taxRateType = TaxRateType.STANDARD, sourceProductId = product)))
    }
    private fun ask(method: String, arg: String) = JSONObject(C.json(KontorTermineHandlers.call(app, method, arg))!!)
    private fun ok(o: JSONObject) = o.isNull("error") && o.optBoolean("ok", true)
    private fun appointment(orderId: Long? = order, rule: String? = null) =
        ask(C.SAVE, C.terminJson(C.Termin(title = "TEST Liefern", date = "$day", customerId = customer, orderId = orderId, repeatRule = rule))).getJSONObject("value").getLong("id")
    private fun done(id: Long, delivered: Boolean = true, take: Boolean = true, on: LocalDate = day, yes: Boolean = true) = ask(C.DONE, C.doneJson(C.Done(id, yes, "$on", delivered, take)))
    private fun drafts() = runBlocking { db.invoiceDao().getAll().filter { it.customerId == customer } }
    private fun sums() = runBlocking { drafts().map { TaxCalculator.totalsFor(it, db.invoiceLineItemDao().getForInvoice(it.id)).grossTotal.toPlainString() } }
    private fun stock() = runBlocking { Lager.sync(db); db.lagerDao().stock(product) }
    private fun theOrder() = runBlocking { db.orderDao().getById(order)!! }
    private fun status(id: Long) = runBlocking { db.appointmentDao().getById(id)!!.status }
    private fun all(): String = listOf("orders", "order_line_items", "invoices", "invoice_line_items", "payments", "appointments", "appointment_dones", "stock_movements").joinToString("\n") { t ->
        t + sql.query("SELECT * FROM `$t` ORDER BY rowid").use { c -> buildList { while (c.moveToNext()) add((0 until c.columnCount).joinToString("|") { "${c.getString(it)}" }) } } }
    /** One draft over the three pieces, dated [performed], the order delivered, 47 pieces left. */
    private fun assertOnce(performed: LocalDate? = day) {
        assertEquals("one invoice", listOf(InvoiceStatus.DRAFT), drafts().map { it.status }); assertEquals("its sum", expected, sums().single())
        assertEquals(drafts().single().id, theOrder().invoiceId); assertEquals(day, theOrder().geliefertAt)
        if (performed != null) assertEquals(performed, drafts().single().performanceDate)
        assertEquals("stock taken once", 47.0, stock(), 0.0001)
    }
    /** 300 € net; the TEST business of the base data is a Kleinunternehmer or not: asked once from an order confirmed in Kontor itself. */
    private val expected by lazy { "300.00" }

    @Test fun stoppedAtEveryWrite() {
        val id = appointment(); val before = all(); var at = 1
        val tables = listOf("orders", "order_line_items", "invoices", "invoice_line_items", "appointments", "appointment_dones")
        while (true) {
            sql.execSQL("CREATE TABLE w (n INTEGER)"); sql.execSQL("INSERT INTO w VALUES (0)")
            for (t in tables) for (w in listOf("INSERT", "UPDATE", "DELETE"))
                sql.execSQL("CREATE TRIGGER `x_${w}_$t` BEFORE $w ON `$t` BEGIN UPDATE w SET n = n + 1; SELECT CASE WHEN (SELECT n FROM w) = $at THEN RAISE(FAIL, 'TEST stop') END; END")
            val a = done(id)
            val n = sql.query("SELECT n FROM w").use { it.moveToFirst(); it.getInt(0) }
            for (t in tables) for (w in listOf("INSERT", "UPDATE", "DELETE")) sql.execSQL("DROP TRIGGER `x_${w}_$t`"); sql.execSQL("DROP TABLE w")
            if (ok(a)) { assertTrue("got through without a stop", n < at); break }
            assertEquals("write $at: nothing is different", before, all()); at++; check(at < 40)
        }
        println("DONE stopped at ${at - 1} writes"); assertTrue(at > 4); assertEquals("ERLEDIGT", status(id)); assertOnce()
    }
    /** Two taps, or the answer lost and tapped again: also six at the same moment. */
    @Test fun againAndAtOnce() {
        val id = appointment(); assertTrue(ok(done(id))); val once = all(); assertTrue(ok(done(id))); assertEquals("the second one changes nothing", once, all()); assertOnce()
        order = runBlocking { app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Holz", quantity = 3.0, unit = "Stück", unitPriceNet = 100.0, taxRateType = TaxRateType.STANDARD, sourceProductId = product))) }
        val two = appointment(); List(6) { thread { done(two) } }.forEach { it.join() }
        assertEquals("one more draft", 2, drafts().size); assertEquals(listOf(expected, expected), sums()); assertEquals(44.0, stock(), 0.0001)
    }
    /** Also when the order is confirmed in Kontor in the same moment. */
    @Test fun confirmedInKontorAtTheSameMoment() {
        val id = appointment()
        listOf(thread { done(id) }, thread { runBlocking { app.orderRepository.markStages(order, bestaetigtAt = day) } }, thread { done(id) }).forEach { it.join() }
        assertOnce()
    }
    @Test fun deliveredInKontorMeanwhile() {
        val id = appointment(); val earlier = day.minusDays(2)
        runBlocking { app.orderRepository.markStages(order, bestaetigtAt = earlier, geliefertAt = earlier) }
        assertTrue(ok(done(id))); assertEquals("Kontor's day stays", earlier, theOrder().geliefertAt); assertEquals(1, drafts().size); assertEquals(expected, sums().single())
        assertEquals(day, drafts().single().performanceDate); assertEquals(47.0, stock(), 0.0001); assertEquals("ERLEDIGT", status(id))
    }
    @Test fun issuedInKontorMeanwhile() {
        val id = appointment()
        val issued = runBlocking { app.orderRepository.markStages(order, bestaetigtAt = day.minusDays(2)); app.invoiceRepository.finalize(drafts().single().id, day.minusDays(1)) }
        assertTrue(ok(done(id))); assertEquals("the issued invoice is untouched", runBlocking { db.invoiceDao().getById(issued.id) }.toString(), drafts().single().toString())
        assertEquals(issued.performanceDate, drafts().single().performanceDate); assertEquals(InvoiceStatus.FINALIZED, drafts().single().status); assertEquals(day, theOrder().geliefertAt); assertEquals(47.0, stock(), 0.0001)
    }
    @Test fun orderDeletedOrCancelledMeanwhile() {
        val id = appointment(); runBlocking { db.orderDao().delete(theOrder()) }
        val a = done(id); println("DONE order deleted: $a"); assertFalse(ok(a)); assertEquals("GEPLANT", status(id)); assertEquals(0, drafts().size); assertEquals(50.0, stock(), 0.0001)
        assertTrue("without the order it can be done", ok(done(id, delivered = false, take = false))); assertEquals("ERLEDIGT", status(id))
        base(); val two = appointment(); runBlocking { app.orderRepository.markStages(order, cancelledAt = day) }
        val before = all(); val b = done(two); println("DONE order cancelled: $b"); assertFalse(ok(b)); assertEquals(before, all()); assertEquals(50.0, stock(), 0.0001)
    }
    @Test fun oneDayOfASeries() {
        val id = appointment(rule = "WEEKLY"); assertTrue(ok(done(id))); assertEquals("the series goes on", "GEPLANT", status(id)); assertOnce()
        assertTrue(ok(done(id, on = day.plusDays(7)))); assertEquals("delivered once", 1, drafts().size); assertEquals(day, theOrder().geliefertAt); assertEquals(47.0, stock(), 0.0001)
        println("DONE series, second day: draft dated ${drafts().single().performanceDate}")
        assertEquals(listOf("$day", "${day.plusDays(7)}"), runBlocking { db.appointmentDao().dones(listOf(id)) }.map { "${it.date}" }.sorted())
        assertTrue(ok(done(id, on = day.plusDays(7), delivered = false, take = false, yes = false))); assertEquals(1, runBlocking { db.appointmentDao().dones(listOf(id)) }.size)
    }
    @Test fun withoutAnOrder() {
        val id = appointment(orderId = null); assertTrue(ok(done(id, delivered = false, take = false))); assertEquals("ERLEDIGT", status(id)); assertEquals(0, drafts().size); assertEquals(50.0, stock(), 0.0001)
        val two = appointment(orderId = null); assertFalse(ok(done(two))); assertEquals("GEPLANT", status(two))
    }
    @Test fun onlyDoneThenBackToPlanned() {
        val id = appointment(); assertTrue(ok(done(id, delivered = false, take = false))); assertEquals(null, theOrder().geliefertAt); assertEquals(0, drafts().size); assertEquals(50.0, stock(), 0.0001)
        assertTrue(ok(done(id, delivered = false, take = false, yes = false))); assertTrue(ok(done(id, take = false))); assertOnce(performed = null)
        assertTrue(ok(done(id, delivered = false, take = false, yes = false))); assertEquals("GEPLANT", status(id)); assertOnce(performed = null)
    }
    /** An app that sends no key and only the fields it knows. */
    @Test fun olderTermineApp() {
        val id = appointment(); val a = ask(C.DONE, JSONObject().put("id", id).put("done", true).put("date", "$day").put("orderDelivered", true).toString())
        println("DONE older app: ${ok(a)}"); assertTrue(ok(a)); assertOnce(performed = null)
    }
}
