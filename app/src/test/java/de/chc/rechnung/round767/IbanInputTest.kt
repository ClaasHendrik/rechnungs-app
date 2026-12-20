package de.chc.rechnung.round767

import de.chc.rechnung.ui.screens.IbanInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Idea 4: IBAN help while typing (public example IBAN only). */
class IbanInputTest {
    @Test fun pasteIsGroupedTypingIsLeftAlone() {
        assertEquals("DE89 3704 0044 0532 0130 00", IbanInput.onType("", "de89370400440532013000"))
        assertEquals("DE893", IbanInput.onType("DE89", "DE893"))
    }

    @Test fun feedbackOnlyOnceComplete() {
        assertNull(IbanInput.feedback("DE89 3704"))
        assertEquals("Die IBAN sieht richtig aus.", IbanInput.feedback("DE89 3704 0044 0532 0130 00"))
        assertEquals("IBAN-Prüfziffer stimmt nicht – bitte Tippfehler prüfen", IbanInput.feedback("DE88 3704 0044 0532 0130 00"))
    }
}
