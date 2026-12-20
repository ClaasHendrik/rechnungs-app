package de.chc.verbund

import de.chc.verbund.KontorEinkaufContract as C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** One JSON round trip per Einkauf type and method, plus old/partial senders and answers. TEST data only. */
@RunWith(RobolectricTestRunner::class)
class KontorEinkaufContractTest {
    private val details = C.SupplierDetails("TEST-KD-4711", "bestellung@test.invalid", "0000 000000", "150.00", 3, 14, "TEST nur dienstags")
    private val holz = C.Supplier(11, "L-TEST-1", "TEST Sägewerk", "TEST-Weg", "1", "00000", "TEST-Stadt", vatId = "DE000000000",
        role = "LIEFERANT", details = details)
    private val oel = C.Supplier(12, "", "TEST Ölhandel", role = "BEIDES")
    private val src = C.Source(5, 21, 11, "RH-01", "62.50", "Festmeter", "1", preferred = true, priceDate = "2026-12-01", notes = "TEST")
    private val rundholz = C.Article(21, "TEST Rundholz Buche", "", "Festmeter", "95.00", "REDUCED", "BEIDES", "62.50",
        listOf(src, src.copy(id = 6, supplierId = 12, purchasePriceNet = "64.00", preferred = false, priceDate = null)))
    private val line = C.OrderLine(31, 0, 21, "TEST Rundholz Buche", "12", "Festmeter", "62.50", "REDUCED", "4")
    private val order = C.Order(41, "B-2026-003", 11, "2026-12-19", "2026-12-23", "TEILWEISE_GELIEFERT", "TEST",
        listOf(line, C.OrderLine(32, 1, null, "TEST Kettenöl 5 l", "2", "Kanister", "18.90", "STANDARD")), 1L, 2L)
    private val inv = C.ReceivedInvoice(51, "TEST Sägewerk", "DE000000000", "TEST-R-77", "2026-12-20", "2027-01-03", "773.30", "EUR",
        purchaseOrderId = 41, supplierId = 11,
        lines = listOf(C.InvoiceLine(0, "TEST Rundholz", "12", "Festmeter", "750.00", "7"), C.InvoiceLine(1, "TEST Kaffee", "", "", "8.40", "7")),
        splits = listOf(C.Split(0, "WARE", 41, suggested = true), C.Split(1, "BETRIEBSAUSGABE")))

    @Test fun suppliers() {
        assertEquals(listOf(holz, oel), C.suppliers(C.suppliersJson(listOf(holz, oel))))
        assertEquals(holz, C.supplier(C.supplierJson(holz)))
        // Details without any optional value stay null, not 0.
        val bare = holz.copy(details = C.SupplierDetails())
        assertEquals(bare, C.supplier(C.supplierJson(bare)))
    }

    @Test fun articlesAndSources() {
        assertEquals(listOf(rundholz), C.articles(C.articlesJson(listOf(rundholz))))
        assertEquals(src, C.source(C.sourceJson(src)))
        val noPrice = rundholz.copy(purchasePriceNet = null, sources = emptyList())
        assertEquals(noPrice, C.article(C.articleJson(noPrice)))
        val use = C.ArticleUse(0, "TEST Kaffee", "Packung", "REDUCED")
        assertEquals(use, C.articleUse(C.articleUseJson(use)))
    }

    @Test fun orders() {
        assertEquals(listOf(order), C.orders(C.ordersJson(listOf(order))))
        assertEquals(order, C.order(C.orderJson(order)))
        val fresh = C.Order(0, supplierId = 11, orderDate = "2026-12-19", lines = listOf(line.copy(id = 0, receivedQuantity = "0")))
        assertEquals(fresh, C.order(C.orderJson(fresh)))
        assertEquals(C.NextNumber(2027, "B-2027-001"), C.nextNumber(C.nextNumberJson(C.NextNumber(2027, "B-2027-001"))))
        val change = C.StatusChange(41, "STORNIERT")
        assertEquals(change, C.statusChange(C.statusChangeJson(change)))
        val receipt = C.Receipt(41, mapOf(31L to "12", 32L to "0.5"))
        assertEquals(receipt, C.receipt(C.receiptJson(receipt)))
    }

    @Test fun receivedInvoices() {
        assertEquals(listOf(inv), C.receivedInvoices(C.receivedInvoicesJson(listOf(inv))))
        val plain = C.ReceivedInvoice(52, "TEST Unbekannt", number = "1")
        assertEquals(plain, C.receivedInvoice(C.receivedInvoiceJson(plain)))
        val suggested = plain.copy(suggestion = C.OrderSuggestion(41, "B-2026-007", "Einzige offene Bestellung bei diesem Lieferanten.", listOf("TEST Schrauben: berechnet 12 Pck, bestellt 10 Pck.")))
        assertEquals(suggested, C.receivedInvoice(C.receivedInvoiceJson(suggested)))
        assertEquals(null, C.receivedInvoice("""{"id":53,"sellerName":"TEST Alt","number":"2"}""")?.suggestion)
        listOf(C.Assignment(51, 41), C.Assignment(51, null)).forEach { assertEquals(it, C.assignment(C.assignmentJson(it))) }
        val s = C.Splits(51, inv.splits)
        assertEquals(s, C.splits(C.splitsJson(s)))
    }

    /** An older sender that leaves out optional fields still reads (defaults), broken JSON reads as nothing. */
    @Test fun partialAndBrokenInput() {
        val old = C.supplier("""{"id":3,"name":"TEST Alt"}""")!!
        assertEquals(C.Supplier(3, name = "TEST Alt"), old)
        val o = C.order("""{"id":1,"supplierId":2,"orderDate":"2026-12-19"}""")!!
        assertEquals("BESTELLT", o.status); assertTrue(o.lines.isEmpty())
        assertEquals("1", C.source("""{"id":1,"productId":2,"supplierId":3,"purchasePriceNet":"1.00"}""")!!.packQuantity)
        assertNull(C.order("kaputt")); assertTrue(C.orders("kaputt").isEmpty()); assertTrue(C.suppliers(null).isEmpty())
    }

    @Test fun answers() {
        val ok = C.answer(C.okJson(C.orderJson(order)), C::order)
        assertTrue(ok.ok); assertEquals(order, ok.value)
        val refused = C.answer(C.errorJson("Diese Bestellung gibt es nicht mehr."), C::order)
        assertFalse(refused.ok); assertEquals("Diese Bestellung gibt es nicht mehr.", refused.error)
        assertEquals(C.NO_ANSWER, C.answer(null, C::order).error)
        assertEquals(C.UNCLEAR, C.answer("kaputt", C::order).error)
        assertEquals(C.UNCLEAR, C.answer(C.okJson("""{"x":1}"""), C::order).error)
        assertEquals(6L, C.answer(C.okJson(C.deletedJson(6)), C::deleted).value)
        assertEquals("""{"x":"y"}""", C.json(C.bundle("""{"x":"y"}""")))
    }
}
