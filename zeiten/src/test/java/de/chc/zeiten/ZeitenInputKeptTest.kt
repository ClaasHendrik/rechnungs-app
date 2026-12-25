package de.chc.zeiten

import android.os.Bundle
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
import de.chc.verbund.KontorZeitenContract as C

/** Typed input survives a rebuilt activity (rotation, split screen, stopped in the background). TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ZeitenInputKeptTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private lateinit var kontor: FakeKontor

    @Before fun kontorThere() {
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        kontor = FakeKontor(ApplicationProvider.getApplicationContext()) { method, _ ->
            when (method) {
                C.CUSTOMERS, C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS -> C.bundle("[]")
                else -> null as Bundle?
            }
        }.install()
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall() }

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun rebuild() { compose.activityRule.scenario.recreate(); compose.waitForIdle() }

    private fun openNewEntry() {
        waitForText("Zeit erfassen")
        compose.onAllNodesWithText("Zeit erfassen", useUnmergedTree = true).onFirst().performClick()
        waitForText("Name hinzufügen")
    }

    @Test fun typedTimeSurvivesARebuild() {
        openNewEntry()
        field("Name hinzufügen").performScrollTo().performTextInput("TEST Carla")
        rebuild()
        waitForText("Name hinzufügen")
        field("Name hinzufügen").performScrollTo().assert(hasText("TEST Carla"))
    }

    /** The app was ended in the background: what was typed is on disk and offered again, as in Kontor. */
    @Test fun typedTimeIsOfferedAgainAfterTheAppWasEnded() {
        openNewEntry()
        field("Name hinzufügen").performScrollTo().performTextInput("TEST Carla")
        compose.mainClock.advanceTimeBy(3000); compose.waitForIdle()
        compose.activityRule.scenario.onActivity { it.viewModelStore.clear() }
        rebuild()
        waitForText("Weiter bearbeiten")
        compose.onAllNodesWithText("Weiter bearbeiten", useUnmergedTree = true).onFirst().performClick()
        waitForText("Name hinzufügen")
        field("Name hinzufügen").performScrollTo().assert(hasText("TEST Carla"))
    }
}
