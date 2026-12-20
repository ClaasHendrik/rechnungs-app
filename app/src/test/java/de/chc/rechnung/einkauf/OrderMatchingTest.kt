package de.chc.rechnung.einkauf

import de.chc.verbund.KontorEinkaufContract as C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** C4.3: Kontor suggests the open order of an arriving supplier invoice. TEST data only. */
class OrderMatchingTest {

    private fun line(i: Int, text: String, qty: String = "1", net: String = "10.00") = C.InvoiceLine(i, text, qty, "", net)
    private fun ol(id: Long, text: String, no: String = "", qty: String = "1", price: String = "10.00", unit: String = "Stück") =
        C.OrderLine(id = id, position = id.toInt(), description = text, quantity = qty, unit = unit, unitPriceNet = price, taxRate = "STANDARD", supplierItemNumber = no)
    private fun order(id: Long, number: String, date: String, status: String = "BESTELLT", vararg lines: C.OrderLine) =
        C.Order(id = id, number = number, supplierId = 7, orderDate = date, status = status, lines = lines.toList())

    @Test fun articleNumberWins() {
        val a = order(1, "B-2026-001", "2026-12-01", lines = arrayOf(ol(11, "TEST Schrauben", "SR-100")))
        val b = order(2, "B-2026-002", "2026-12-05", lines = arrayOf(ol(21, "TEST Dübel", "DU-8")))
        val s = OrderMatching.suggest(listOf(line(0, "Dübel 8 mm Art. DU-8")), listOf(a, b))!!
        assertEquals(2L, s.orderId)
        assertTrue(s.reason, s.reason.startsWith("Artikelnummern"))
        assertTrue(s.notes.isEmpty())
    }

    @Test fun articleNumberMustStandAlone() {
        // „DU-80“ is a different article than „DU-8“.
        val b = order(2, "B-2026-002", "2026-12-05", lines = arrayOf(ol(21, "TEST Dübel", "DU-8")))
        val other = order(3, "B-2026-003", "2026-12-06", lines = arrayOf(ol(31, "TEST Leim", "LE-1")))
        assertNull(OrderMatching.suggest(listOf(line(0, "Dübel DU-80")), listOf(b, other)))
    }

    @Test fun sameTextMatchesAndNewerOrderBreaksTies() {
        val a = order(1, "B-2026-001", "2026-12-01", lines = arrayOf(ol(11, "TEST Brennholz Buche")))
        val b = order(2, "B-2026-002", "2026-12-09", lines = arrayOf(ol(21, "TEST  brennholz buche")))
        val s = OrderMatching.suggest(listOf(line(0, "TEST Brennholz Buche")), listOf(a, b))!!
        assertEquals(2L, s.orderId)
        assertTrue(s.reason.startsWith("Gleiche Positionen"))
    }

    @Test fun onlyOpenOrdersCount() {
        val done = order(1, "B-2026-001", "2026-12-01", "GELIEFERT", ol(11, "TEST Schrauben", "SR-100"))
        assertNull(OrderMatching.suggest(listOf(line(0, "SR-100 Schrauben")), listOf(done)))
    }

    @Test fun singleOpenOrderWithoutMatchingLines() {
        val o = order(4, "B-2026-004", "2026-12-02", "TEILWEISE_GELIEFERT", ol(41, "TEST Leim"))
        val s = OrderMatching.suggest(listOf(line(0, "Fracht")), listOf(o))!!
        assertEquals(4L, s.orderId)
        assertEquals("Einzige offene Bestellung bei diesem Lieferanten.", s.reason)
    }

    @Test fun twoOpenOrdersWithoutMatchingLinesSuggestNothing() {
        val a = order(1, "B-2026-001", "2026-12-01", lines = arrayOf(ol(11, "TEST Leim")))
        val b = order(2, "B-2026-002", "2026-12-02", lines = arrayOf(ol(21, "TEST Lack")))
        assertNull(OrderMatching.suggest(listOf(line(0, "Fracht")), listOf(a, b)))
    }

    @Test fun differencesInQuantityAndPriceAreListedCalmly() {
        val o = order(1, "B-2026-001", "2026-12-01", lines = arrayOf(ol(11, "TEST Schrauben", "SR-100", qty = "10", price = "3.95", unit = "Pck")))
        val s = OrderMatching.suggest(listOf(line(0, "SR-100 Schrauben", qty = "12", net = "50.40")), listOf(o))!!
        assertEquals(2, s.notes.size)
        assertTrue(s.notes[0], s.notes[0].startsWith("TEST Schrauben: berechnet 12 Pck, bestellt 10 Pck"))
        assertTrue(s.notes[1], s.notes[1].contains("Preis 4,20") && s.notes[1].contains("bestellt zu 3,95"))
    }

    @Test fun noOpenOrdersNoSuggestion() {
        assertNull(OrderMatching.suggest(listOf(line(0, "x")), emptyList()))
    }
}
