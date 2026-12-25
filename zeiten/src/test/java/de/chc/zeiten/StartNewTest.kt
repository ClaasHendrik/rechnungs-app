package de.chc.zeiten

import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Storyboard proposal 1 (Claas 19.12.2026): Kontor's „Zeit erfassen“ opens the new-entry form; Back returns to Kontor. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class StartNewTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private lateinit var kontor: FakeKontor

    @Before fun kontorThere() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        kontor = FakeKontor(ApplicationProvider.getApplicationContext()).install()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall() }

    @Test fun newEntryFormFirstAndBackLeaves() {
        var exits = 0
        compose.setContent { RechnungTheme { ZeitenAppRoot(onExit = { exits++ }, start = "new" to 0L) } }
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Zeit erfassen").fetchSemanticsNodes().isNotEmpty() }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(1, exits)
    }
}
