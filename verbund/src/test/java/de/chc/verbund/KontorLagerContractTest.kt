package de.chc.verbund

import de.chc.verbund.KontorLagerContract as L
import de.chc.verbund.KontorEinkaufContract as C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** One JSON round trip per Lager type, partial/broken input, and answers through the Einkauf answer format. TEST data only. */
@RunWith(RobolectricTestRunner::class)
class KontorLagerContractTest {
    private val oil = L.Stock(32, "TEST Kettenöl", "Liter", true, "7.5", "10", below = true, trackedSince = "2026-12-19")
    private val wood = L.Stock(31, "TEST Rundholz Buche", "Festmeter", false)

    @Test fun stock() {
        assertEquals(listOf(oil, wood), L.stocks(L.stocksJson(listOf(oil, wood))))
        assertEquals(oil, L.stock(L.stockJson(oil)))
    }

    @Test fun movements() {
        val m = listOf(
            L.Movement(1, 32, "2026-12-19", "10", "WARENEINGANG", "po:7", "Bestellung B-2026-003", "", 5L),
            L.Movement(2, 32, "2026-12-20", "-2.5", "LIEFERUNG", "order:12", "Auftrag AU-2026-012"),
            L.Movement(3, 32, "2026-12-21", "0.5", "KORREKTUR", null, "", "TEST nachgezählt"),
        )
        assertEquals(m, L.movements(L.movementsJson(m)))
    }

    @Test fun writes() {
        listOf(L.Tracking(32, true, "10"), L.Tracking(31, false)).forEach { assertEquals(it, L.tracking(L.trackingJson(it))) }
        val c = L.Correction(32, "8", "TEST nachgezählt")
        assertEquals(c, L.correction(L.correctionJson(c)))
        val ok = C.answer(C.okJson(L.stockJson(oil)), L::stock)
        assertTrue(ok.ok); assertEquals(oil, ok.value)
        assertEquals("Der Artikel wurde in Kontor nicht gefunden.", C.answer(C.errorJson("Der Artikel wurde in Kontor nicht gefunden."), L::stock).error)
    }

    @Test fun reorder() {
        val r = listOf(
            L.ReorderLine(32, "TEST Kettenöl", "Liter", "7.5", "10", "2.5", 12, 3, "", "Kanister", "5", "18.90", "1"),
            L.ReorderLine(34, "TEST Schrauben", "Stück", "20", "100", "80"),
        )
        assertEquals(r, L.reorder(L.reorderJson(r)))
    }

    @Test fun partialAndBroken() {
        assertEquals(L.Stock(1, "TEST", "", false), L.stock("""{"productId":1,"name":"TEST"}"""))
        assertNull(L.stock("kaputt")); assertTrue(L.stocks("kaputt").isEmpty()); assertTrue(L.movements(null).isEmpty())
        assertEquals("1", L.reorder("""[{"productId":1}]""").single().packQuantity)
    }
}
