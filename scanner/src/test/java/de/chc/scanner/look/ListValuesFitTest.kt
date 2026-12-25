package de.chc.scanner.look

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.text.TextLayoutResult
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.ui.FieldsScreen
import de.chc.verbund.ScannerHandover.Art
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Look finding 9: values of a read list wrap (up to three lines) instead of ending in „…“. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ListValuesFitTest {
    @get:Rule val rule = createMainThreadComposeRule()

    // Every word fits the column at 2× (a wider word would need a fourth line there and still end in „…“).
    private val long = "TEST Holzhandel Eichental"
    private val endless = "TEST Forstbetriebsgemeinschaft Musterwald und Beispieltal mit Holzhandel und Fuhrbetrieb"
    private val longList = "Name      Straße        PLZ Ort           Telefon\n" +
        "$long   TEST-Weg 3   12345 TEST-Dorf   0123 456789\nTEST Bernd   TEST-Allee 10b   23456 TEST-Stadt   0170 1234567\n" +
        "$endless   TEST-Weg 5   12345 TEST-Dorf   0123 456780"
    private val shortList = "Name      Straße        PLZ Ort           Telefon\nTEST Anna   TEST-Weg 3   12345 TEST-Dorf   0123 456789\n" +
        "TEST Bernd   TEST-Allee 10b   23456 TEST-Stadt   0170 1234567\nTEST Carla   TEST-Weg 7   12345 TEST-Dorf   0123 456781"

    private val priceList = "Artikel      Sonstiges      Einheit      Preis\nTEST Buche   TEST-Lager 3   Festmeter   95,00\n" +
        "TEST Eiche   TEST-Lager 4   Festmeter   99,00"

    private fun show(text: String, art: Art = Art.KUNDEN) {
        rule.setContent { RechnungTheme { FieldsScreen(text, 1, false, null, art, null, false, {}, {}) } }
        rule.waitForIdle()
    }
    private fun node(text: String): SemanticsNode = rule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().first()
    private fun layout(text: String): TextLayoutResult = mutableListOf<TextLayoutResult>().also {
        node(text).config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.invoke(it)
    }.first()
    private fun assertWhole(text: String) = layout(text).let { l ->
        assertFalse("„$text“ is cut", l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any { l.isLineEllipsized(it) })
    }
    private fun dp(px: Float) = px / rule.density.density
    /** Free space between the bottom of one text and the top of another, in dp. */
    private fun gap(above: String, below: String): Float {
        val a = node(above); val b = node(below)
        return dp(b.positionInRoot.y - (a.positionInRoot + Offset(0f, layout(above).size.height.toFloat())).y)
    }

    private fun longValues() {
        show(longList)
        listOf(long, "TEST Bernd", "TEST-Allee 10b", "23456 TEST-Stadt", "0170 1234567").forEach { assertWhole(it) }
        assertTrue("at most three lines", layout(endless).lineCount <= 3)
    }
    @Config(fontScale = 1f) @Test fun longPhone100() = longValues()
    @Config(fontScale = 1.5f) @Test fun longPhone150() = longValues()
    @Config(fontScale = 2f) @Test fun longPhone200() = longValues()
    @Config(qualifiers = TABLET, fontScale = 1f) @Test fun longTablet100() = longValues()
    @Config(qualifiers = "w1333dp-h2400dp-hdpi", fontScale = 2f) @Test fun longTablet200() = longValues()

    /** Next to a wrapped row the distance doubles, so it stays clear where a row ends. */
    @Config(fontScale = 1f) @Test fun moreRoomNextToWrappedRows() {
        show(longList)
        assertTrue("wraps", layout(long).lineCount > 1)
        assertEquals("below a wrapped row", 8f, gap(long, "TEST Bernd"), 0.6f)
        assertEquals("above a wrapped row", 8f, gap("TEST Bernd", endless), 0.6f)
    }

    /** A list whose values all fit looks as before: one line, 4 dp apart. */
    @Config(fontScale = 1f) @Test fun shortListUnchanged() {
        show(shortList)
        listOf("TEST Anna", "TEST Bernd", "TEST Carla").forEach { assertEquals(1, layout(it).lineCount) }
        assertEquals(4f, gap("TEST Anna", "TEST Bernd"), 0.6f)
        assertEquals(4f, gap("TEST Bernd", "TEST Carla"), 0.6f)
    }

    /** The buttons above the columns: whole labels on up to two lines, no word broken in the middle. */
    private fun buttons(vararg labels: String) {
        labels.forEach { assertWhole(it); assertTrue("„$it“ on up to two lines", layout(it).lineCount <= 2) }
        assertEquals("broken words", emptyList<String>(), rule.findings().filter { it.kind == "BREAK" && it.what in labels }.map { it.detail })
    }
    private fun columnButtons() { show(shortList); buttons("Name", "Straße", "PLZ und Ort", "Telefon") }
    private fun priceButtons() { show(priceList, Art.ARTIKEL); buttons("Bezeichnung", "nicht übernehmen", "Einheit", "Preis") }
    @Config(fontScale = 1f) @Test fun buttonsPhone100() = columnButtons()
    @Config(fontScale = 1.5f) @Test fun buttonsPhone150() = columnButtons()
    @Config(fontScale = 2f) @Test fun buttonsPhone200() = columnButtons()
    @Config(qualifiers = TABLET, fontScale = 1.5f) @Test fun buttonsTablet150() = columnButtons()
    @Config(qualifiers = "w1333dp-h2400dp-hdpi", fontScale = 2f) @Test fun buttonsTablet200() = columnButtons()
    @Config(fontScale = 1f) @Test fun priceButtonsPhone100() = priceButtons()
    @Config(fontScale = 1.5f) @Test fun priceButtonsPhone150() = priceButtons()
    @Config(fontScale = 2f) @Test fun priceButtonsPhone200() = priceButtons()
    @Config(qualifiers = "w1333dp-h2400dp-hdpi", fontScale = 2f) @Test fun priceButtonsTablet200() = priceButtons()
}
