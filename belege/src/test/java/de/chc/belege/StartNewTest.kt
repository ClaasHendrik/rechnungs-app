package de.chc.belege

import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Storyboard proposal 1 (Claas 19.12.2026): Kontor's „Beleg erfassen“ opens the new-receipt form; Back returns to Kontor. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class StartNewTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun kontorThere() { FakeKontor(compose.activity.application as RechnungApp).install(); KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED } }
    @After fun reset() { KontorStatus.probe = KontorStatus::check }

    @Test fun newReceiptFormFirstAndBackLeaves() {
        var exits = 0
        compose.setContent { RechnungTheme { BelegeAppRoot(onExit = { exits++ }, startNew = true) } }
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Lieferant", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(1, exits)
    }
}
