package de.chc.rechnung.look

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Product
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.ui.screens.ProductsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * „Alle Preise ändern“ at twice the text size on a small phone (25.12.2026): its content is higher than the screen. It
 * was pressed together, so that „um %“ lay over the field below; now it scrolls.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class BulkPriceDialogLargeTextTest : GuideHarness() {
    @Before fun largeText() = RuntimeEnvironment.setFontScale(2f)

    @Test fun nothingOverlapsAndEverythingCanBeReached() {
        seedBase()
        // A category of its own gives a third choice under „Welche Preise?“.
        runBlocking { app.database.productDao().upsert(Product(name = "TEST Holzspalten vor Ort", unit = "Stunde", defaultUnitPriceNet = 55.0, catalogGroup = "Arbeitszeit")) }
        compose.setContent { RechnungTheme { ProductsScreen(onOpenProduct = {}, onOpenCategories = {}, onBack = {}) } }
        val open = hasText("Alle Preise ändern") and hasClickAction()
        waitForText("Preistabellen")
        compose.waitUntil(UI_TIMEOUT_MS) { runCatching { compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(open) }.isSuccess }
        compose.onNode(open).performClick()

        val field = hasSetTextAction() and hasText("Änderung in", substring = true)
        waitFor(field)
        notOver(field)
        compose.onNode(hasText("auf Cent gerundet", substring = true) and !hasSetTextAction(), useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        // The preview below appears with a number, and makes the content longer still.
        compose.onNode(field).performScrollTo().performTextReplacement("5")
        waitForText("Vorschau:", substring = true)
        notOver(hasSetTextAction() and hasText("5"))
        compose.onNode(hasText("Vorschau:", substring = true)).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Bereits geschriebene Rechnungen", substring = true)).performScrollTo().assertIsDisplayed()
        compose.onAllNodes(hasText("Preise ändern", substring = true) and hasClickAction()).onLast().assertIsDisplayed()
    }

    /** The two buttons end above the field. */
    private fun notOver(field: androidx.compose.ui.test.SemanticsMatcher) {
        val top = compose.onNode(field).fetchSemanticsNode().positionInRoot.y
        for (label in listOf("um %", "um € je Einheit")) {
            val b = compose.onNode(hasText(label) and hasClickAction()).fetchSemanticsNode()
            val bottom = b.positionInRoot.y + b.size.height
            assertTrue("„$label“ ends at $bottom, the field starts at $top", bottom <= top)
        }
    }
}
