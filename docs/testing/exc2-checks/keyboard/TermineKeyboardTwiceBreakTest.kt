package de.chc.termine

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.keyboard
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A form that makes room for the keyboard itself, inside a theme that does it, too: only once, also with Android's own bar. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KeyboardTwiceBreakTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun check() {
        ApplicationProvider.getApplicationContext<TermineApp>().run { source = FakeTermineSource(); kontor = { KontorState.CONNECTED }; view = null; changes = { kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) } } }
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = java.time.LocalDate.of(2026, 12, 21)) } }; repeat(20) { Thread.sleep(10); rule.waitForIdle() }
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); repeat(10) { Thread.sleep(10); rule.waitForIdle() }
        val end = rule.onRoot().getUnclippedBoundsInRoot().bottom
        fun page() = rule.onAllNodes(hasScrollAction() and hasAnyDescendant(hasText("Speichern"))).fetchSemanticsNodes().single().let { with(it.layoutInfo.density) { it.boundsInRoot.bottom.toDp() } }
        rule.keyboard(0, barDp = 24); val closed = end - page()
        rule.onNode(hasSetTextAction() and hasText("Beginn", substring = true)).performScrollTo().performClick(); rule.keyboard(300, barDp = 24)
        val open = end - page(); val field = rule.onNode(hasSetTextAction() and hasText("Beginn", substring = true)).getUnclippedBoundsInRoot()
        val save = rule.onNode(hasText("Speichern") and hasClickAction()).performScrollTo().getUnclippedBoundsInRoot()
        println("ZZ de.chc.termine: page ends $closed above the lower edge, with a keyboard of 300 dp $open; field $field, save $save, height $end")
        assertEquals("room is made once", 300f, open.value, 1f); assertTrue("field", field.bottom <= end - 299.dp); assertTrue("save", save.bottom <= end - 299.dp)
        rule.keyboard(0, barDp = 24); assertEquals("as before", closed.value, (end - page()).value, 1f)
    }
    @Test fun once() = check()
}
