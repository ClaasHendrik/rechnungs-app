package de.chc.rechnung.look

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.ui.screens.SettingsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.InvoiceFromProjectDialog
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Dialogs whose content is higher than a small phone at twice the text size (25.12.2026): the last lines lost their
 * text. They scroll now: every text can be reached and is shown whole.
 */
abstract class DialogsLargeText : GuideHarness() {
    @Before fun largeText() = RuntimeEnvironment.setFontScale(2f)

    /** Scrolls to [text] in the dialog; it is on the screen and no line of it is cut. */
    protected fun shownWhole(text: String) {
        val m: SemanticsMatcher = hasText(text, substring = true) and hasAnyAncestor(isDialog())
        waitFor(m)
        val node = compose.onNode(m, useUnmergedTree = true)
        node.performScrollTo().assertIsDisplayed()
        val layout = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!(layout)
        val t = layout.single()
        val widest = (0 until t.lineCount).maxOf { t.getLineRight(it) }
        assertFalse("„$text“ is cut: ${t.size}, needs $widest x ${t.multiParagraph.height}", t.didOverflowHeight || widest > t.size.width + 1)
    }
}

/** „Rechnung erstellen“ from a project: which of the two ways the lines are made. The Zeiten app uses the same one. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ProjectInvoiceDialogLargeTextTest : DialogsLargeText() {
    @Test fun bothChoicesShowTheirText() {
        compose.setContent { RechnungTheme { InvoiceFromProjectDialog(projectId = 0, onDismiss = {}, onCreated = {}, onError = {}) } }
        shownWhole("Alle abrechenbaren")
        for (m in Zeiten.InvoiceMode.entries) { shownWhole(m.label); shownWhole(m.hint) }
        compose.onNode(hasText("Entwurf erstellen") and hasClickAction()).assertIsDisplayed()
    }
}

/** „Übungsdaten löschen“: what is deleted, and the tick without which nothing is. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class PracticeDataDialogLargeTextTest : DialogsLargeText() {
    @Test fun whatIsDeletedAndTheTickShowTheirText() {
        seedBase()
        compose.setContent { RechnungTheme { SettingsScreen(onBack = {}) } }
        waitForText("App")
        compose.onNode(hasText("App") and hasClickAction()).performClick()
        val open = hasText("Übungsdaten löschen …") and hasClickAction()
        waitFor(open)
        compose.onNode(open).performScrollTo().performClick()
        shownWhole("Gelöscht werden")
        shownWhole("Ich habe verstanden")
        compose.onNode(hasText("Jetzt löschen") and hasClickAction()).assertIsDisplayed()
    }
}
