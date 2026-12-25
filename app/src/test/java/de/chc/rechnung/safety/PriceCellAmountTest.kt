package de.chc.rechnung.safety

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Product
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.PriceCell
import de.chc.rechnung.ui.screens.ProductPriceEntryMode
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast

/** 771: the quick price cell of a price table says when a number cannot be right; the price stays as it was. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class PriceCellAmountTest : GuideHarness() {
    private val stored = mutableListOf<Double>()

    private fun type(value: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(value)
        compose.waitForIdle(); ShadowLooper.idleMainLooper()
    }
    private fun marked() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)).fetchSemanticsNodes().size
    private fun toast(): String? = ShadowToast.getTextOfLatestToast().also { ShadowToast.reset() }

    @Test fun saysItOnceAndKeepsTheOldPrice() {
        val p = Product(id = 1, name = "TEST Buche", defaultUnitPriceNet = 80.0)
        compose.setContent { RechnungTheme { PriceCell(p, ProductPriceEntryMode.NET, true, { _, net -> stored += net }, null, { null }, { null }) } }
        compose.waitForIdle()
        assertEquals(0, marked())
        type("2000000000")
        assertEquals("Der Preis kann nicht stimmen. Bitte prüfen Sie die Zahl.", toast())
        assertEquals(1, marked())
        type("20000000000")
        assertNull("said once, not on every key", toast())
        assertEquals("only the price from before", listOf(80.0, 80.0), stored)
        stored.clear()
        type("85,50")
        assertEquals(0, marked())
        assertEquals(listOf(85.5), stored)
    }

    /** Typed digit by digit, the beginnings are plausible and saved; the impossible end brings the old price back. Each cell its own. */
    @Test fun typingDigitByDigitLeavesTheOldPrice() {
        val cells = listOf(Product(id = 1, name = "TEST Buche", defaultUnitPriceNet = 80.0), Product(id = 2, name = "TEST Eiche", defaultUnitPriceNet = 90.0))
        val prices = mutableMapOf(1L to 80.0, 2L to 90.0)
        compose.setContent {
            RechnungTheme { androidx.compose.foundation.layout.Column {
                cells.forEach { PriceCell(it, ProductPriceEntryMode.NET, true, { p, net -> prices[p.id] = net }, null, { null }, { null }) }
            } }
        }
        compose.waitForIdle()
        fun typeInto(i: Int, value: String) {
            val field = compose.onAllNodes(hasSetTextAction())[i]
            field.performClick()
            for (n in 1..value.length) { field.performTextReplacement(value.take(n)); compose.waitForIdle(); ShadowLooper.idleMainLooper() }
        }
        typeInto(1, "95")
        typeInto(0, "9999999999")
        assertEquals(mapOf(1L to 80.0, 2L to 95.0), prices.toMap())
    }
}
