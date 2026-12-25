package de.chc.scanner.look

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.ui.FieldsScreen
import de.chc.verbund.ScannerHandover.Art
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val TALL_TABLET = "w1333dp-h2400dp-hdpi" // tablet width, tall enough to measure the whole form

/** Look finding 7: short values are never cut in the form; pairs stand below each other when they no longer fit. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class FieldValuesFitTest {
    @get:Rule val rule = createMainThreadComposeRule()

    private val invoice = "TEST Kunde Meier\nTEST-Weg 12\n44444 TEST-Stadt\nRechnungsnummer: R-TEST-0469\nRechnungsdatum: 03.11.2026\n" +
        "2 rm Buche gespalten 95,00 190,00\nGesamtbetrag 190,00 €\nGemäß § 19 UStG keine Umsatzsteuer"
    private val receipt = "TEST Holzhandel\nTEST-Hauptstraße 5 · 00001 TEST-Dorf\nTel.: 0123 / 456 789\ninfo@test-holz.example\n" +
        "Rechnung Nr. B-TEST-77\nDatum 03.11.2026\nGesamt 119,00 €"

    private fun show(text: String, art: Art) {
        rule.setContent { RechnungTheme { FieldsScreen(text, 1, false, null, art, null, false, {}, {}) } }
        rule.waitForIdle()
    }
    private fun field(label: String): SemanticsNode = rule.onNode(hasText(label) and hasSetTextAction()).fetchSemanticsNode()

    private fun assertFit(vararg values: String) {
        val cut = rule.findings().filter { it.kind == "CUT" }
        values.forEach { v ->
            assertTrue("„$v“ is in the form", rule.onAllNodes(hasText(v) and hasSetTextAction()).fetchSemanticsNodes().isNotEmpty())
            assertEquals("„$v“ is cut", emptyList<String>(), cut.filter { it.what == v }.map { it.detail })
        }
    }
    private fun assertPair(left: String, right: String, sideBySide: Boolean) {
        val a = field(left); val b = field(right)
        if (sideBySide) assertTrue("$right beside $left", b.positionInRoot.x > a.positionInRoot.x + a.size.width)
        else assertTrue("$right below $left", b.positionInRoot.x == a.positionInRoot.x && b.positionInRoot.y >= a.positionInRoot.y + a.size.height)
    }

    private fun invoice(sideBySide: Boolean) {
        show(invoice, Art.RECHNUNG_ALT)
        assertFit("44444", "TEST-Stadt", "03.11.2026", "190,00")
        assertPair("PLZ", "Ort", sideBySide)
        assertPair("Datum (TT.MM.JJJJ)", "Fällig am", sideBySide)
        assertPair("Netto €", "Brutto €", sideBySide)
    }
    private fun receipt(sideBySide: Boolean) {
        show(receipt, Art.BELEG)
        assertFit("0123 / 456 789", "03.11.2026")
        assertPair("Telefon", "E-Mail", sideBySide)
    }

    @Config(fontScale = 1f) @Test fun invoicePhone100() = invoice(sideBySide = true)
    @Config(fontScale = 1.5f) @Test fun invoicePhone150() = invoice(sideBySide = false)
    @Config(fontScale = 2f) @Test fun invoicePhone200() = invoice(sideBySide = false)
    @Config(qualifiers = TALL_TABLET, fontScale = 1f) @Test fun invoiceTablet100() = invoice(sideBySide = true)
    @Config(qualifiers = TALL_TABLET, fontScale = 2f) @Test fun invoiceTablet200() = invoice(sideBySide = true)
    @Config(fontScale = 1f) @Test fun receiptPhone100() = receipt(sideBySide = true)
    @Config(fontScale = 1.5f) @Test fun receiptPhone150() = receipt(sideBySide = false)
    @Config(fontScale = 2f) @Test fun receiptPhone200() = receipt(sideBySide = false)
    @Config(qualifiers = TALL_TABLET, fontScale = 2f) @Test fun receiptTablet200() = receipt(sideBySide = true)
}
