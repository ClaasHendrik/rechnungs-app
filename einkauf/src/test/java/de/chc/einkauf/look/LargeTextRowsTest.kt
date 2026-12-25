package de.chc.einkauf.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import de.chc.einkauf.EinkaufApp
import de.chc.einkauf.EinkaufRoot
import de.chc.einkauf.FakeEinkaufSource
import de.chc.einkauf.KontorState
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rows of two on a 360 dp phone with large text: beside each other while no word breaks, otherwise below each other. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class LargeTextRowsTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val source = FakeEinkaufSource()

    private fun start(scale: Float) {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        app.source = source
        app.kontor = { KontorState.CONNECTED }
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                RechnungTheme { Box(Modifier.requiredWidth(360.dp)) { EinkaufRoot(onExit = {}) } }
            }
        }
        rule.waitForIdle()
    }
    private fun tap(text: String, part: Boolean = false, last: Boolean = false) = rule.tapAnywhere(text, part = part, last = last)
    private fun box(text: String, part: Boolean = false) = rule.onAllNodes(hasText(text, substring = part), useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot

    /** The texts among [of] that are cut or have a word broken over two lines. */
    private fun broken(vararg of: String): List<String> = rule.onAllNodes(SemanticsMatcher("a text") { it.config.getOrNull(SemanticsActions.GetTextLayoutResult) != null }, useUnmergedTree = true)
        .fetchSemanticsNodes().mapNotNull { n ->
            val r = mutableListOf<TextLayoutResult>().also { n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.firstOrNull() ?: return@mapNotNull null
            val text = r.layoutInput.text.text
            if (of.none { it == text }) return@mapNotNull null
            val inWord = (0 until r.lineCount - 1).any { l -> r.getLineEnd(l).let { e -> e in 1 until text.length && text[e - 1].isLetterOrDigit() && text[e].isLetterOrDigit() } }
            // One dp is rounding, as in the look walk.
            val dp = rule.density.density
            // What is typed has 16 dp less on each side than its field.
            val inside = if (n.config.getOrNull(SemanticsActions.SetText) != null) n.size.width - 32 * dp else n.size.width.toFloat()
            val wide = (0 until r.lineCount).maxOf { r.getLineRight(it) - r.getLineLeft(it) } > inside + dp
            val tall = r.getLineBottom(r.lineCount - 1) > n.size.height + dp
            val cut = (0 until r.lineCount).any { r.isLineEllipsized(it) }
            text.takeIf { inWord || wide || tall || cut }
        }

    private fun fits(scale: Float, vararg texts: String) {
        rule.waitForIdle()
        for (t in texts) assertTrue("$t is on the page", rule.onAllNodes(hasText(t), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertEquals("at $scale", emptyList<String>(), broken(*texts))
    }
    private fun beside(a: String, b: String) = box(a).let { x -> box(b).let { y -> y.left >= x.right - 1 && kotlin.math.abs(y.center.y - x.center.y) < 40 * rule.density.density } }

    private fun supplierFits(scale: Float) {
        source.suppliers[0] = source.suppliers[0].copy(postalCode = "44444", city = "Mönchengladbach")
        start(scale); tap(source.suppliers[0].name)
        fits(scale, "44444", "Mönchengladbach")
        assertEquals("postcode and town at $scale", scale < 1.5f, beside("44444", "Mönchengladbach"))
    }
    @Test fun supplierAt100() = supplierFits(1f)
    @Test fun supplierAt130() = supplierFits(1.3f)
    @Test fun supplierAt150() = supplierFits(1.5f)
    @Test fun supplierAt200() = supplierFits(2f)

    private fun priceFits(scale: Float) {
        start(scale); tap("Bestellungen"); tap("Neue Bestellung")
        // The price of a line stands alone: a long one is readable.
        tap("Freie Position")
        rule.onAllNodes(hasText("Preis netto €") and hasSetTextAction())[0].performTextReplacement("12.345,67")
        fits(scale, "12.345,67")
    }
    @Test fun priceAt100() = priceFits(1f)
    @Test fun priceAt150() = priceFits(1.5f)
    @Test fun priceAt200() = priceFits(2f)

    /** Cured by the shared choice row; held here for this app. */
    private fun splitFits(scale: Float) { start(scale); tap("Rechnungen"); tap("TEST Ölhandel"); fits(scale, "Ware/Material", "Betriebsausgabe") }
    @Test fun splitAt100() = splitFits(1f)
    @Test fun splitAt200() = splitFits(2f)
}
