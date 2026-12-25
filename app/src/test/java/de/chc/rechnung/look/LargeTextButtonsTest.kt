package de.chc.rechnung.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.components.AttributeSummaryRow
import de.chc.rechnung.ui.components.CannotBeUndone
import de.chc.rechnung.ui.components.LoudConfirmDialog
import de.chc.rechnung.ui.components.PositionsHeader
import de.chc.rechnung.ui.components.Text
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * C6, findings 1–3 of the look check (23.12.2026): at twice the text size on a 360 dp phone, „Abbrechen“, „Frei“
 * and „Merkmale“ were squeezed to almost nothing.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class LargeTextButtonsTest {
    // Before the screen starts, so that dialogs get the large text too.
    @get:Rule(order = 0) val largeText = object : ExternalResource() {
        override fun before() = RuntimeEnvironment.setFontScale(2f)
    }
    @get:Rule(order = 1) val compose = createMainThreadComposeRule()

    @Test fun cancelStaysReadableInTheLoudWarning() {
        show {
            LoudConfirmDialog(title = "Rechnung stornieren?", confirmLabel = "Stornorechnung erstellen", onConfirm = {}, onDismiss = {}) {
                CannotBeUndone()
                repeat(4) { Text("• Beide bleiben gespeichert und zählen nicht mehr zu den offenen Posten.") }
            }
        }
        compose.onNodeWithText("Abbrechen").assertIsDisplayed().assertHeightIsAtLeast(40.dp)
        assertNotCut("Stornorechnung erstellen")
    }

    @Test fun freeLineButtonStaysUsable() {
        show { Box(Modifier.width(328.dp)) { PositionsHeader(canAdd = true, hasCatalog = true, onFromCatalog = {}, onFree = {}) } }
        compose.onNodeWithText("Frei").assertIsDisplayed().assertWidthIsAtLeast(80.dp)
        assertNotCut("Frei")
        assertNotCut("Aus Katalog")
    }

    @Test fun attributeButtonStaysUsable() {
        show { Box(Modifier.width(300.dp)) { AttributeSummaryRow("Buche, ofenfertig (trocken), Abholung", editing = false, canEdit = true, onToggle = {}) } }
        compose.onNodeWithText("Merkmale").assertIsDisplayed().assertWidthIsAtLeast(80.dp)
        assertNotCut("Merkmale")
    }

    private fun show(content: @Composable () -> Unit) = compose.setContent { RechnungTheme { content() } }

    /** Every letter of this label is inside the space its text got. */
    private fun assertNotCut(label: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val r = results.first()
        val widest = (0 until r.lineCount).maxOf { r.getLineRight(it) - r.getLineLeft(it) }
        assertTrue(
            "„$label“ is cut: needs ${widest.toInt()} px, got ${r.size.width} px",
            !r.multiParagraph.didExceedMaxLines && widest <= r.size.width + 1 && r.getLineBottom(r.lineCount - 1) <= r.size.height + 1
        )
    }
}
