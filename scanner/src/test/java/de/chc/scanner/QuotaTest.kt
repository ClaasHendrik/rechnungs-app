package de.chc.scanner

import de.chc.scanner.core.Quota
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuotaTest {
    private val dec = LocalDate.of(2026, 12, 18)

    @Test fun fiveAMonthAndCosts() {
        val q = Quota.fresh(dec)
        assertEquals(5, q.left)
        assertEquals(1, Quota.cost(list = false, pages = 4))   // invoice with 4 pages = one document
        assertEquals(3, Quota.cost(list = true, pages = 3))    // list per page
        assertEquals(2, q.take(3).left)
    }

    @Test fun unusedCarryOverOneMonthOnly() {
        val jan = Quota.fresh(dec).take(2).rollTo(LocalDate.of(2027, 1, 3))
        assertEquals(3, jan.carry); assertEquals(8, jan.left)
        // February: only January's unused base scans carry (max 5), December's are gone; balance ≤ 10.
        val feb = jan.take(1).rollTo(LocalDate.of(2027, 2, 1))
        assertEquals(5, feb.carry); assertEquals(10, feb.left)
        // Skipping a month: nothing carries.
        assertEquals(0, Quota.fresh(dec).rollTo(LocalDate.of(2027, 2, 1)).carry)
    }

    @Test fun sameMonthDoesNotReset() {
        val q = Quota.fresh(dec).take(4)
        assertEquals(q, q.rollTo(dec.plusDays(5)))
    }

    @Test fun windowIsSevenDaysFromTheChosenStart() {
        val q = Quota.fresh(dec).copy(windowStart = "2026-12-20")
        assertFalse(q.inWindow(dec))
        assertTrue(q.inWindow(LocalDate.of(2026, 12, 20)))
        assertTrue(q.inWindow(LocalDate.of(2026, 12, 26)))
        assertFalse(q.inWindow(LocalDate.of(2026, 12, 27)))
        // The window survives the month change.
        assertEquals("2026-12-20", q.rollTo(LocalDate.of(2027, 1, 1)).windowStart)
    }
}
