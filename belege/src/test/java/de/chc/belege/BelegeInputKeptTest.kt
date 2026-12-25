package de.chc.belege

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.verbund.KontorConnection
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Typed input survives a rebuilt activity (rotation, split screen, stopped in the background). TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegeInputKeptTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun rebuild() { compose.activityRule.scenario.recreate(); compose.waitForIdle() }

    @Before fun kontorThere() {
        FakeKontor(ApplicationProvider.getApplicationContext()).install()
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        KontorConnection.retry()
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry() }

    private fun openNewReceipt() {
        waitForText("Beleg erfassen")
        compose.onAllNodesWithText("Beleg erfassen", useUnmergedTree = true).onFirst().performClick()
        waitForText("Lieferant / Geschäft")
    }

    @Test fun typedReceiptSurvivesARebuild() {
        openNewReceipt()
        field("Lieferant / Geschäft").performScrollTo().performTextInput("TEST Baumarkt")
        rebuild()
        waitForText("Lieferant / Geschäft")
        field("Lieferant / Geschäft").performScrollTo().assert(hasText("TEST Baumarkt"))
    }
}
