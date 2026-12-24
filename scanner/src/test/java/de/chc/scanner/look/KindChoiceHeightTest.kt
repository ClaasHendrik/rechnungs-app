package de.chc.scanner.look

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.ui.Kind
import de.chc.scanner.ui.PagesScreen
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Look finding 14: both halves of „Rechnung / Beleg – Liste“ are equally high and hold their whole label. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class KindChoiceHeightTest {
    @get:Rule val rule = createComposeRule()

    private fun check(selected: Kind = Kind.DOKUMENT, heightDp: Int? = null) {
        val pages = (1..2).map { File.createTempFile("seite$it", ".jpg") }
        rule.setContent { RechnungTheme { PagesScreen(pages, selected, {}, {}, {}, {}, {}, {}, {}, {}) } }
        rule.waitForIdle()
        val halves = Kind.entries.map { rule.onNode(hasText(it.label) and hasClickAction()).fetchSemanticsNode() }
        assertEquals("top and height of the two halves", halves[0].topAndHeight(), halves[1].topAndHeight())
        if (heightDp != null) assertEquals("height in dp", heightDp, (halves[0].size.height / rule.density.density).toInt())
        // The label stays inside its half, so no line is cut at the top or bottom.
        Kind.entries.forEachIndexed { i, k ->
            val text = rule.onNode(hasText(k.label) and !hasClickAction(), useUnmergedTree = true).fetchSemanticsNode()
            val half = halves[i]
            assertTrue("„${k.label}“ is higher than its half", text.positionInRoot.y >= half.positionInRoot.y &&
                text.positionInRoot.y + text.size.height <= half.positionInRoot.y + half.size.height)
        }
    }

    private fun androidx.compose.ui.semantics.SemanticsNode.topAndHeight() = positionInRoot.y.toInt() to size.height

    @Config(fontScale = 1f) @Test fun phone100() = check(heightDp = 40) // Material's own height, unchanged
    @Config(fontScale = 1.5f) @Test fun phone150() = check()
    @Config(fontScale = 2f) @Test fun phone200() = check()
    @Config(fontScale = 2f) @Test fun phone200List() = check(Kind.LISTE)
    @Config(qualifiers = TABLET, fontScale = 1f) @Test fun tablet100() = check(heightDp = 40)
    @Config(qualifiers = TABLET, fontScale = 2f) @Test fun tablet200() = check()
}
