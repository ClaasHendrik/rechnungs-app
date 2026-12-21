package de.chc.verbund

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Public example IBAN only. */
class IbanTest {
    @Test fun groupingAndCheck() {
        assertEquals("DE89 3704 0044 0532 0130 00", Iban.onType("", "de89370400440532013000"))
        assertEquals("DE893", Iban.onType("DE89", "DE893"))
        assertTrue(Iban.valid("DE89 3704 0044 0532 0130 00")); assertFalse(Iban.valid("DE88370400440532013000"))
        assertNull(Iban.feedback("DE89 3704"))
        assertEquals("Die IBAN sieht richtig aus.", Iban.feedback("DE89370400440532013000"))
        assertTrue(Iban.feedback("DE88370400440532013000")!!.startsWith("Die Prüfziffer stimmt nicht"))
    }
}
