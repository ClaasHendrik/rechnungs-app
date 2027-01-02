package de.chc.scanner

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.core.Fields
import de.chc.scanner.core.Matching
import de.chc.verbund.KontorKontakteContract as K
import de.chc.verbund.ScannerHandover
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** M #48.2 on the Scanner side: what identifies a supplier on a receipt, and the „Passt zu …“ card. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MatchingTest {
    @get:Rule val rule = createMainThreadComposeRule()

    private val receipt = "TEST Holzhandel Müller GmbH\nTEST-Hauptstraße 5 · 00001 TEST-Dorf\nTel.: 0123 / 456 789\ninfo@test-holz.example\n" +
        "USt-IdNr.: DE 123 456 789\nRechnung Nr. B-TEST-77\nDatum 03.11.2026\nGesamt 119,00 €\n" +
        "IBAN: DE89 3704 0044 0532 0130 00 · Kunden-Nr. DE12 3456 7890 1234 5678 99"

    @Test fun supplierIdsAreReadFromTheReceipt() {
        val p = Fields.document(receipt, ScannerHandover.Art.BELEG).party!!
        assertEquals("DE123456789", p.vatId)
        assertEquals("DE89370400440532013000", p.iban) // the one with correct check digits, not the customer number
        assertEquals("0123 / 456 789", p.phone)
        assertEquals("info@test-holz.example", p.email)
        assertTrue(Fields.ibanValid("DE89370400440532013000")); assertFalse(Fields.ibanValid("DE12345678901234567899"))
        assertEquals("12/345/67890", Fields.vatId(listOf("St.-Nr. 12/345/67890")))
    }

    private class FakeMatching : Matching {
        val queries = mutableListOf<K.Query>(); val supplements = mutableListOf<K.Supplement>()
        override suspend fun match(q: K.Query): List<K.Candidate> { queries += q
            return listOf(K.Candidate(7, "10007", "TEST Holzhandel Müller GmbH", "TEST-Hauptstraße 5, 00001 TEST-Dorf", "Lieferant", 100,
                listOf("USt-IdNr./Steuernummer stimmt überein"),
                listOf(K.Difference("PHONE", "Telefon", "", "0123 / 456 789"), K.Difference("EMAIL", "E-Mail", "alt@test.example", "info@test-holz.example"))))
        }
        override suspend fun supplement(s: K.Supplement): K.Answer<K.Candidate> { supplements += s; return K.Answer(K.Candidate(s.id, name = "x")) }
    }

    @Test fun cardSuggestsThenTheUserConfirmsAndTicks() {
        val fake = FakeMatching()
        var taken: ScannerHandover? = null
        rule.setContent { RechnungTheme { de.chc.scanner.ui.FieldsScreen(receipt, 1, false, null, ScannerHandover.Art.BELEG, null, true, { taken = it }, {}, matching = fake) } }
        rule.waitUntil(3000) { fake.queries.isNotEmpty() }; rule.waitForIdle()
        assertEquals("SUPPLIER", fake.queries.last().role); assertEquals("DE123456789", fake.queries.last().vatId)
        rule.onNodeWithText("Passt vielleicht zu diesem Kontakt in Kontor").assertExists()
        rule.onNodeWithText("USt-IdNr./Steuernummer stimmt überein").assertExists()
        assertTrue(fake.supplements.isEmpty()) // nothing by itself
        rule.onNodeWithText("Das ist es").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Zugeordnet: TEST Holzhandel Müller GmbH").assertExists()
        // The missing phone is pre-ticked, the different e-mail is not.
        rule.onNodeWithText("In Kontor ergänzen").performScrollTo().performClick(); rule.waitForIdle()
        rule.waitUntil(3000) { fake.supplements.isNotEmpty() }
        assertEquals(K.Supplement(7, "NONE", "", "", "", "", phone = "0123 / 456 789"), fake.supplements.single())
        // The answer comes back from a background thread, so the text follows a moment after the call.
        rule.waitUntil(3000) { rule.onAllNodesWithText("In Kontor ergänzt.").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Übernehmen").performClick()
        assertEquals(7L, taken?.party?.contactId)
    }

    /** Kontor restores a backup after a contact was chosen: its number may now be another's, so it is chosen again. */
    @Test fun afterARestoreTheContactIsChosenAgain() {
        de.chc.verbund.KontorMark.reset()
        fun answer(mark: String) {
            rule.runOnIdle { de.chc.verbund.KontorMark.receive(android.os.Bundle().apply { putString(de.chc.verbund.KontorMark.KEY_MARK, mark) }) }
            rule.waitForIdle()
        }
        val fake = FakeMatching()
        var taken: ScannerHandover? = null
        rule.setContent { RechnungTheme { de.chc.scanner.ui.FieldsScreen(receipt, 1, false, null, ScannerHandover.Art.BELEG, null, true, { taken = it }, {}, matching = fake) } }
        rule.waitUntil(3000) { fake.queries.isNotEmpty() }; rule.waitForIdle()
        answer("A")
        rule.onNodeWithText("Das ist es").performScrollTo().performClick(); rule.waitForIdle()
        val asked = fake.queries.size
        answer("B")
        rule.onNodeWithText("In Kontor wurde eine Sicherung wiederhergestellt. Bitte wählen Sie den Kontakt neu aus.").assertExists()
        rule.onNodeWithText("Zugeordnet: TEST Holzhandel Müller GmbH").assertDoesNotExist()
        rule.waitUntil(3000) { fake.queries.size > asked && rule.onAllNodesWithText("Das ist es").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Übernehmen").performClick()
        assertEquals(null, taken?.party?.contactId)
        assertTrue(fake.supplements.isEmpty())
        de.chc.verbund.KontorMark.reset()
    }

    @Test fun ownOldInvoiceSendsNoTaxIdOrIban() {
        val fake = FakeMatching()
        val text = "TEST Kunde Meier\nLindenstraße 12\n54321 TEST-Stadt\nUSt-IdNr.: DE 999 888 777\nRechnungsnummer: R-TEST-1\nGesamtbetrag 10,00 €"
        rule.setContent { RechnungTheme { de.chc.scanner.ui.FieldsScreen(text, 1, false, null, ScannerHandover.Art.RECHNUNG_ALT, null, true, {}, {}, matching = fake) } }
        rule.waitUntil(3000) { fake.queries.isNotEmpty() }
        val q = fake.queries.last()
        assertEquals("CUSTOMER", q.role); assertEquals("", q.vatId); assertEquals("54321", q.postalCode)
    }
}
