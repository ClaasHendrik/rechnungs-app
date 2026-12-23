package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.einkauf.Lager
import de.chc.rechnung.verbund.KontorEinkaufHandlers
import de.chc.verbund.KontorEinkaufContract as E
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

/** Changing a purchase order never loses what has already arrived. Every test brings its own supplier and article (TEST data). */
@RunWith(AndroidJUnit4::class)
class PurchaseOrderKeepsGoodsTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database

    private fun send(method: String, json: String) = E.answer(KontorEinkaufHandlers.call(app, method, json, null).let(E::json), E::order)
    private fun save(o: E.Order) = send(E.SAVE_ORDER, E.orderJson(o))
    private fun arrive(o: E.Order, vararg q: Pair<Int, String>) = send(E.RECEIVE, E.receiptJson(E.Receipt(o.id, q.associate { (i, n) -> o.lines[i].id to n })))
    private fun got(o: E.Order) = o.lines.map { it.description to it.receivedQuantity }

    private suspend fun article(name: String) = db.productDao().upsert(Product(name = name, unit = "Kanister", defaultUnitPriceNet = 1.0))
    private fun line(productId: Long?, text: String, quantity: String) = E.OrderLine(0, 0, productId, text, quantity, "Kanister", "18.90", TaxRateType.STANDARD.name)
    private suspend fun order(vararg lines: E.OrderLine): E.Order {
        val s = db.customerDao().upsert(Customer(name = "TEST Ölhandel", customerNumber = "7${numbers.incrementAndGet()}", contactRole = ContactRole.LIEFERANT))
        return save(E.Order(0, supplierId = s, orderDate = LocalDate.now().toString(), lines = lines.toList())).value!!
    }
    /** What the order form sends: its lines without a received quantity; older Einkauf apps also leave out the line ids. */
    private fun form(o: E.Order, ids: Boolean = true) = o.copy(lines = o.lines.map { it.copy(id = if (ids) it.id else 0, receivedQuantity = "0") })

    @Test fun changingTheNoteKeepsGoodsStatusAndStock(): Unit = runBlocking {
        val oil = article("TEST Kettenöl")
        Lager.setTracked(db, oil, true, null, today = LocalDate.of(2026, 1, 1))
        val o = arrive(order(line(oil, "TEST Kettenöl", "10")), 0 to "4").value!!
        Lager.sync(db)
        assertEquals(4.0, db.lagerDao().stock(oil), 0.0)

        val changed = save(form(o).copy(notes = "TEST bitte vormittags")).value!!
        Lager.sync(db)
        assertEquals("TEST bitte vormittags", changed.notes)
        assertEquals("TEILWEISE_GELIEFERT", changed.status)
        assertEquals("4", changed.lines.single().receivedQuantity)
        assertEquals("same line as before", o.lines.single().id, changed.lines.single().id)
        assertEquals(4.0, db.lagerDao().stock(oil), 0.0)
    }

    @Test fun anOlderEinkaufAppKeepsThemToo(): Unit = runBlocking {
        val o = arrive(order(line(article("TEST Sägekette"), "TEST Sägekette", "3"), line(null, "TEST Fracht", "1")), 0 to "2", 1 to "1").value!!
        val changed = save(form(o, ids = false).copy(notes = "TEST")).value!!
        assertEquals(listOf("TEST Sägekette" to "2", "TEST Fracht" to "1"), got(changed))
    }

    @Test fun aFormOpenedBeforeTheDeliveryKeepsThem(): Unit = runBlocking {
        val before = order(line(null, "TEST Handschuhe", "10"))
        arrive(before, 0 to "10")
        val changed = save(form(before).copy(notes = "TEST")).value!!
        assertEquals("10", changed.lines.single().receivedQuantity)
        assertEquals("GELIEFERT", changed.status)
    }

    @Test fun goodsStayWithTheirLineWhenTheOrderIsSorted(): Unit = runBlocking {
        val p = article("TEST Öl")
        val o = arrive(order(line(p, "TEST Öl", "5"), line(p, "TEST Öl", "8")), 1 to "3").value!!
        val changed = save(form(o).copy(lines = form(o).lines.reversed())).value!!
        assertEquals(listOf("8" to "3", "5" to "0"), changed.lines.map { it.quantity to it.receivedQuantity })
    }

    @Test fun aLineWithGoodsStaysInTheOrder(): Unit = runBlocking {
        val o = arrive(order(line(null, "TEST Kettenöl", "10"), line(null, "TEST Filter", "2")), 0 to "4").value!!
        val a = save(form(o).copy(notes = "TEST neu", lines = form(o).lines.drop(1)))
        assertNull(a.value)
        assertEquals("Von „TEST Kettenöl“ sind schon 4 Kanister angekommen. Bitte lassen Sie die Position in der Bestellung. " +
            "Wenn der Rest nicht mehr kommt, setzen Sie die Menge auf 4.", a.error)
        assertEquals("nothing of it is saved", "", db.einkaufDao().order(o.id)!!.notes)
        assertEquals(listOf(4.0, 0.0), db.einkaufDao().lines(o.id).map { it.receivedQuantity })

        val all = arrive(order(line(null, "TEST Seil", "3"), line(null, "TEST Filter", "2")), 0 to "3").value!!
        assertEquals("nothing left to come", "Von „TEST Seil“ sind schon 3 Kanister angekommen. Bitte lassen Sie die Position in der Bestellung.",
            save(form(all).copy(lines = form(all).lines.drop(1))).error)

        // The way out the message names: the order is then complete once the rest has arrived.
        val less = save(form(o).copy(lines = form(o).lines.mapIndexed { i, l -> if (i == 0) l.copy(quantity = "4") else l })).value!!
        assertEquals("TEILWEISE_GELIEFERT", less.status)
        assertEquals("GELIEFERT", arrive(less, 1 to "2").value!!.status)
    }

    @Test fun linesWithoutGoodsCanGoAndNewOnesStartEmpty(): Unit = runBlocking {
        val o = order(line(null, "TEST Filter", "2"), line(null, "TEST Schrauben", "50"))
        val changed = save(form(o).copy(lines = listOf(form(o).lines[1], line(null, "TEST Dübel", "20").copy(receivedQuantity = "9")))).value!!
        assertEquals(listOf("TEST Schrauben" to "0", "TEST Dübel" to "0"), got(changed))
        assertEquals("BESTELLT", changed.status)
    }

    @Test fun aDeliveryForARemovedLineIsNotLostSilently(): Unit = runBlocking {
        val o = order(line(null, "TEST Kettenöl", "10"), line(null, "TEST Filter", "2"))
        save(form(o).copy(lines = form(o).lines.take(1)))
        val a = arrive(o, 0 to "10", 1 to "2") // the delivery form was open the whole time
        assertNull(a.value)
        assertEquals("Die Bestellung wurde inzwischen geändert, die Lieferung ist noch nicht eingetragen. Bitte tragen Sie sie noch einmal ein.", a.error)
        assertEquals("both or nothing", listOf(0.0), db.einkaufDao().lines(o.id).map { it.receivedQuantity })
    }

    private companion object { val numbers = AtomicInteger(1000) }
}
