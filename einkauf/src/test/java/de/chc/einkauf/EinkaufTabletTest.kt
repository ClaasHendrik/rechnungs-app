package de.chc.einkauf

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** M #41.4: on a tablet the list stays on the left and the opened entry shows on the right; another tap replaces it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class EinkaufTabletTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<EinkaufApp>()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }

    @Test fun listAndDetailSideBySide() {
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
        rule.onNodeWithText("Wählen Sie links einen Eintrag", substring = true).assertExists()
        rule.onAllNodesWithText("TEST Sägewerk").onFirst().performClick(); rule.waitForIdle()
        // Right: the supplier's page; left: the list is still there.
        rule.onNodeWithText("TEST-KD-4711").assertExists()
        rule.onNodeWithText("Wählen Sie links einen Eintrag", substring = true).assertDoesNotExist()
        rule.onAllNodesWithText("TEST Ölhandel").onFirst().performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST-KD-4711").assertDoesNotExist()
        assertEquals("the left list stays", true, rule.onAllNodesWithText("TEST Sägewerk").fetchSemanticsNodes().isNotEmpty())
    }
}
