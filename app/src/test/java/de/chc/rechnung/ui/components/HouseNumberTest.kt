package de.chc.rechnung.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class HouseNumberTest {
    @Test fun splitsNumberAndExtra() {
        assertEquals("12" to "a", HouseNumber.split("12a"))
        assertEquals("12" to "a", HouseNumber.split("12 a"))
        assertEquals("3" to "-5", HouseNumber.split("3-5"))
        assertEquals("" to "N6", HouseNumber.split("N6"))
        assertEquals("" to "", HouseNumber.split(""))
    }

    @Test fun joinKeepsDigitsOnlyInNumber() {
        assertEquals("12a", HouseNumber.join("12", "a"))
        assertEquals("12", HouseNumber.join("1x2", ""))
        assertEquals("7", HouseNumber.join("7", "  "))
    }

    @Test fun roundTrip() {
        listOf("4", "22", "12a", "3-5", "7 b").forEach { v ->
            val (n, e) = HouseNumber.split(v); assertEquals(v.replace(" ", ""), HouseNumber.join(n, e).replace(" ", ""))
        }
    }
}
