package de.chc.scanner.look

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import de.chc.rechnung.createMainThreadComposeRule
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

/**
 * Look finding 14 and its follow-up: „Rechnung / Beleg – Liste“ stands side by side and equally high, or one below the other
 * where a label no longer fits. Large text leaves room between check mark, label and edge. TEST data only.
 */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class KindChoiceHeightTest {
    @get:Rule val rule = createMainThreadComposeRule()

    private enum class Form { SIDE_BY_SIDE, BELOW }

    private fun check(form: Form, selected: Kind = Kind.DOKUMENT, heightDp: Int? = null, room: Boolean = true) {
        val pages = (1..2).map { File.createTempFile("seite$it", ".jpg") }
        val tapped = mutableListOf<Kind>()
        rule.setContent { RechnungTheme { PagesScreen(pages, selected, { tapped += it }, {}, {}, {}, {}, {}, {}, {}) } }
        rule.waitForIdle()
        val dp = rule.density.density
        val (a, b) = Kind.entries.map { rule.onNode(hasText(it.label) and hasClickAction()).fetchSemanticsNode() }
        when (form) {
            Form.SIDE_BY_SIDE -> {
                assertEquals("top and height of the two halves", a.topAndHeight(), b.topAndHeight())
                assertTrue("beside each other", b.positionInRoot.x > a.positionInRoot.x)
            }
            Form.BELOW -> {
                assertEquals("left edge and width", a.positionInRoot.x.toInt() to a.size.width, b.positionInRoot.x.toInt() to b.size.width)
                assertTrue("below each other", b.positionInRoot.y >= a.positionInRoot.y + a.size.height)
            }
        }
        if (heightDp != null) assertEquals("height in dp", heightDp, (a.size.height / dp).toInt())
        listOf(a, b).zip(Kind.entries).forEach { (half, k) ->
            val text = rule.onNode(hasText(k.label) and !hasClickAction(), useUnmergedTree = true).fetchSemanticsNode()
            // The label stays inside its half, so no line is cut at the top or bottom.
            assertTrue("„${k.label}“ is higher than its half", text.positionInRoot.y >= half.positionInRoot.y &&
                text.positionInRoot.y + text.size.height <= half.positionInRoot.y + half.size.height)
            if (room) {
                val lines = mutableListOf<TextLayoutResult>().also { text.config[SemanticsActions.GetTextLayoutResult].action!!(it) }.first()
                val mark = if (k == selected) 26 * dp else 0f // the check mark (18 dp) and its gap (8 dp) stand before the label
                val left = text.positionInRoot.x + (0 until lines.lineCount).minOf { lines.getLineLeft(it) } - mark - half.positionInRoot.x
                val right = half.positionInRoot.x + half.size.width - text.positionInRoot.x - (0 until lines.lineCount).maxOf { lines.getLineRight(it) }
                assertTrue("„${k.label}“: ${left / dp} dp left, ${right / dp} dp right", left >= 11.5f * dp && right >= 11.5f * dp)
            }
        }
        assertEquals("broken words", emptyList<String>(), rule.findings().filter { f -> f.kind == "BREAK" && Kind.entries.any { it.label == f.what } }.map { it.detail })
        val other = Kind.entries.first { it != selected }
        rule.onNode(hasText(other.label) and hasClickAction()).performClick()
        assertEquals("tapped", listOf(other), tapped)
    }

    private fun SemanticsNode.topAndHeight() = positionInRoot.y.toInt() to size.height

    @Config(fontScale = 1f) @Test fun phone100() = check(Form.SIDE_BY_SIDE, heightDp = 40) // Material's own height, unchanged
    // At normal text size „Liste“ with its check mark has no room to the edge; that look is kept on purpose.
    @Config(fontScale = 1f) @Test fun phone100List() = check(Form.SIDE_BY_SIDE, Kind.LISTE, heightDp = 40, room = false)
    @Config(fontScale = 1.15f) @Test fun phone115() = check(Form.BELOW)
    @Config(fontScale = 1.5f) @Test fun phone150() = check(Form.BELOW)
    @Config(fontScale = 2f) @Test fun phone200() = check(Form.BELOW)
    @Config(fontScale = 2f) @Test fun phone200List() = check(Form.BELOW, Kind.LISTE)
    @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f) @Test fun narrowPhone200List() = check(Form.BELOW, Kind.LISTE)
    @Config(qualifiers = TABLET, fontScale = 1f) @Test fun tablet100() = check(Form.SIDE_BY_SIDE, heightDp = 40)
    @Config(qualifiers = TABLET, fontScale = 2f) @Test fun tablet200() = check(Form.SIDE_BY_SIDE)
    @Config(qualifiers = TABLET, fontScale = 2f) @Test fun tablet200List() = check(Form.SIDE_BY_SIDE, Kind.LISTE)
}
