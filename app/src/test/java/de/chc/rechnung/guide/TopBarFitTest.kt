package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 745 (Claas, Galaxy A13 screenshot of 743): on a phone a bit wider than the old fixed 480 dp threshold, the labelled
 * actions of „Rechnungen“ overflowed over the back arrow and the title vanished. The bar must keep arrow, title and
 * actions apart at any width.
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w500dp-h1000dp-xhdpi")
class TopBarFitTest : GuideHarness() {
    @Test fun invoicesBarKeepsArrowTitleAndActionsApart() {
        seedBase()
        startApp()
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung"))
        shot("TopBar_745_rechnungen_500dp")
        val back = compose.onAllNodes(hasContentDescription("Zurück")).fetchSemanticsNodes().first().boundsInRoot
        val title = compose.onAllNodes(hasText("Rechnungen")).fetchSemanticsNodes().first { it.boundsInRoot.top < back.bottom }.boundsInRoot
        assertTrue("title has no room: $title", title.width > 50f)
        assertTrue("title overlaps arrow: $title / $back", title.left >= back.right - 1f)
        for (d in listOf("Wiederkehrende Rechnungen", "Alte importieren")) {
            val a = compose.onAllNodes(hasContentDescription(d) or hasText(d)).fetchSemanticsNodes().first().boundsInRoot
            assertTrue("$d overlaps the title: $a / $title", a.left >= title.right - 1f)
        }
    }
}
