package de.chc.rechnung.termine

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.verbund.KontorTermineHandlers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private fun call(method: String, arg: String? = null) = C.json(KontorTermineHandlers.call(app, method, arg))
private fun save(t: C.Termin) = C.answer(call(C.SAVE, C.terminJson(t)), C::termin)

private suspend fun seedOrder(customerId: Long): Long {
    val product = app.database.productDao().observeAll().first().first { it.name.startsWith("Buche · ofenfertig") && it.name.endsWith("Abholung") }
    val line = OrderLineItem(orderId = 0, position = 0, description = product.name, quantity = 2.0, unit = product.unit,
        unitPriceNet = product.defaultUnitPriceNet, taxRateType = product.defaultTaxRate, attributeValuesJson = product.attributeValuesJson, sourceProductId = product.id)
    return app.orderRepository.save(Order(customerId = customerId, deliveryAddressEnabled = true, deliveryStreet = "TEST-Hofweg",
        deliveryHouseNumber = "3", deliveryPostalCode = "00000", deliveryCity = "TEST-Dorf"), listOf(line))
}

/** The Termine app's calls on Kontor's tables (schema 41). One test per class: the database is a process singleton. TEST data only. */
@RunWith(AndroidJUnit4::class)
class KontorTermineHandlersTest {
    @Test fun saveListGetSkipDeleteAndPickers() = runBlocking {
        GuideSeed.base(app)
        val cid = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val orderId = seedOrder(cid)
        val customer = app.database.customerDao().getById(cid)!!

        // Pickers: the customer, and its open order with the delivery address.
        assertTrue(C.kunden(call(C.CUSTOMERS)).any { it.id == cid && it.name == customer.name })
        val links = C.links(call(C.LINKS, cid.toString()))!!
        assertEquals(orderId, links.orders.single().id)
        assertEquals("TEST-Hofweg 3, 00000 TEST-Dorf", links.orders.single().address)

        // Only title + date are needed; workers are trimmed and de-duplicated; unknown links are dropped, not refused.
        val bare = save(C.Termin(title = "TEST Büro", date = "2026-12-22", offerId = 4711, workers = listOf(" TEST Anna ", "TEST Anna", "")))
        assertTrue(bare.error, bare.ok)
        assertEquals(listOf("TEST Anna"), bare.value!!.workers)
        assertNull(bare.value!!.offerId)
        assertEquals("OTHER", bare.value!!.addressMode) // CUSTOMER without a customer → other place
        val job = save(C.Termin(title = "TEST Brennholz liefern", kind = "LIEFERUNG", date = "2026-12-21", startMinute = 480,
            customerId = cid, orderId = orderId, workers = listOf("TEST Ben"))).value!!
        assertEquals(customer.name, job.customerName)
        assertEquals("TEST-Hofweg 3, 00000 TEST-Dorf", job.place) // the order's delivery address wins
        assertTrue(job.linkLabel, job.linkLabel.startsWith("Auftrag vom "))
        val series = save(C.Termin(title = "TEST Wartung", date = "2026-12-07", repeatRule = "WEEKLY")).value!!
        assertEquals(listOf("TEST Anna", "TEST Ben"), C.workers(call(C.WORKERS)))

        // The week: everything that touches it, the series unexpanded, plus its skipped dates.
        assertTrue(C.answer(call(C.SKIP, C.skipJson(C.Skip(series.id, "2026-12-21"))), C::termin).ok)
        val week = C.week(call(C.LIST, C.rangeJson(C.Range("2026-12-21", "2026-12-27"))))!!
        assertEquals(setOf(bare.value!!.id, job.id, series.id), week.termine.map { it.id }.toSet())
        assertEquals(listOf(C.Skip(series.id, "2026-12-21")), week.skips)
        val days = C.occurrences(week.termine, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27), week.skips).map { it.termin.title }
        assertEquals(listOf("TEST Brennholz liefern", "TEST Büro"), days) // the series' 21st is cancelled

        // A change keeps id and status; the workers are replaced.
        val changed = save(job.copy(title = "TEST Holz liefern", workers = listOf("TEST Carla"))).value!!
        assertEquals(job.id, changed.id); assertEquals(listOf("TEST Carla"), changed.workers)
        assertEquals(1, app.database.appointmentDao().getAll().count { it.title == "TEST Holz liefern" })

        // Refusals are calm German sentences; a deleted appointment reads as „gone“.
        assertEquals("Bitte geben Sie dem Termin einen Titel.", save(C.Termin(title = " ", date = "2026-12-22")).error)
        assertTrue(C.answer(call(C.DELETE, bare.value!!.id.toString()), C::deleted).ok)
        assertNull(C.termin(call(C.GET, bare.value!!.id.toString())))
        assertEquals("Diesen Termin gibt es nicht mehr.", save(bare.value!!).error)
    }
}

/** „Erledigt“ with the order: geliefert (confirming it first, as Kontor's own order screen does) and the Leistungsdatum. */
@RunWith(AndroidJUnit4::class)
class KontorTermineDoneTest {
    @Test fun doneMarksOrderDeliveredAndTakesTheDateOnlyWhenAsked() = runBlocking {
        GuideSeed.base(app)
        val cid = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val orderId = seedOrder(cid)
        val t = save(C.Termin(title = "TEST Liefern", date = "2026-12-22", customerId = cid, orderId = orderId)).value!!
        val day = LocalDate.of(2026, 12, 22)

        // Only erledigt: the order stays as it is.
        val plain = C.answer(call(C.DONE, C.doneJson(C.Done(t.id, true, "2026-12-22"))), C::termin).value!!
        assertEquals("ERLEDIGT", plain.status); assertEquals("2026-12-22", plain.doneAt)
        assertEquals(OrderStatus.OFFEN, app.database.orderDao().getById(orderId)!!.status)
        assertEquals("GEPLANT", C.answer(call(C.DONE, C.doneJson(C.Done(t.id, false, "2026-12-22"))), C::termin).value!!.status)

        // Both questions answered with yes.
        val done = C.answer(call(C.DONE, C.doneJson(C.Done(t.id, true, "2026-12-22", orderDelivered = true, takeDateForInvoice = true))), C::termin)
        assertTrue(done.error, done.ok)
        val order = app.database.orderDao().getById(orderId)!!
        assertEquals(OrderStatus.GELIEFERT, order.status)
        assertEquals(day, order.geliefertAt); assertEquals(day, order.bestaetigtAt)
        val invoice = app.database.invoiceDao().getById(order.invoiceId!!)!!
        assertEquals(InvoiceStatus.DRAFT, invoice.status)
        assertEquals(day, invoice.performanceDate)
        // The delivered order is no longer offered as a link.
        assertEquals(emptyList<C.Link>(), C.links(call(C.LINKS, cid.toString()))!!.orders)
    }

    @Test fun aSeriesIsMarkedDonePerDate() = runBlocking {
        GuideSeed.base(app)
        val s = save(C.Termin(title = "TEST Wartung", date = "2026-12-07", repeatRule = "WEEKLY")).value!!
        val d = C.answer(call(C.DONE, C.doneJson(C.Done(s.id, true, "2026-12-14"))), C::termin).value!!
        assertEquals("GEPLANT", d.status); assertEquals(null, d.doneAt); assertEquals(listOf("2026-12-14"), d.doneDates)
        // The week read carries the done dates too.
        val week = C.week(call(C.LIST, C.rangeJson(C.Range("2026-12-14", "2026-12-20"))))!!
        assertEquals(listOf("2026-12-14"), week.termine.single { it.id == s.id }.doneDates)
        val occ = C.occurrences(week.termine, LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 21), week.skips)
        assertEquals(listOf(false, true, false), occ.map { it.isDone })
        // Undone again; a second „done“ on the same date is harmless.
        assertTrue(C.answer(call(C.DONE, C.doneJson(C.Done(s.id, true, "2026-12-21"))), C::termin).ok)
        assertTrue(C.answer(call(C.DONE, C.doneJson(C.Done(s.id, true, "2026-12-21"))), C::termin).ok)
        val back = C.answer(call(C.DONE, C.doneJson(C.Done(s.id, false, "2026-12-14"))), C::termin).value!!
        assertEquals(listOf("2026-12-21"), back.doneDates)
        // Deleting the series removes its done dates (CASCADE).
        assertTrue(C.answer(call(C.DELETE, s.id.toString()), C::deleted).ok)
        assertEquals(emptyList<Any>(), app.database.appointmentDao().dones(listOf(s.id)))
    }
}
