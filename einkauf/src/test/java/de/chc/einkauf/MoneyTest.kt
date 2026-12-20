package de.chc.einkauf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** M #51.4: [Money] – German input is read leniently, the wire stays a plain decimal, the screen shows „1.234,50 €“. */
class MoneyTest {
    @Test fun parsesGermanAndPlainNumbers() {
        assertEquals(BigDecimal("1234.50"), Money.parse("1.234,50"))
        assertEquals(BigDecimal("1234.5"), Money.parse("1234,5"))
        assertEquals(BigDecimal("1234.50"), Money.parse(" 1234.50 "))
        assertEquals(BigDecimal("1234.50"), Money.parse("1 234,50"))
        assertNull(Money.parse(""))
        assertNull(Money.parse(null))
        assertNull(Money.parse("zwölf"))
    }

    @Test fun wireRoundsToCentsAndQuantitiesStayShort() {
        assertEquals("62.50", Money.wire(BigDecimal("62.5")))
        assertEquals("0.13", Money.wire(BigDecimal("0.125")))
        assertNull(Money.wire(null))
        assertEquals("3", Money.wireQty(BigDecimal("3.000")))
        assertEquals("2.5", Money.wireQty(BigDecimal("2.50")))
    }

    @Test fun screenTexts() {
        assertEquals("1.234,50\u00A0€", Money.euro("1234.5"))
        assertEquals("–", Money.euro("kaputt"))
        assertEquals("62,50", Money.field("62.5"))
        assertEquals("1234,50", Money.field("1234.5"))   // no grouping in an input field
        assertEquals("", Money.field(null))
        assertEquals("2,5", Money.qtyField("2.50"))
    }

    @Test fun marginOnlyWhenItCanBeSaid() {
        assertEquals(BigDecimal("4.00") to 40, Money.margin("10.00", "6.00"))
        assertEquals(BigDecimal("-2.00") to -20, Money.margin("10.00", "12.00"))   // loss is shown, not hidden
        assertNull(Money.margin("0", "5"))
        assertNull(Money.margin(null, "5"))
        assertNull(Money.margin("10", ""))
    }
}
