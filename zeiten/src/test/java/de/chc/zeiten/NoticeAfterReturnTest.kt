package de.chc.zeiten

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
import de.chc.verbund.KontorZeitenContract as C
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Kontor installed or updated while the app was in the background: coming back leaves no old „nicht geantwortet“. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class NoticeAfterReturnTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = compose.activity.application as RechnungApp
    private lateinit var kontor: FakeKontor

    @Before fun setUp() {
        kontor = FakeKontor(app) { _, _ -> C.bundle("[]") }.install()
        KontorConnection.retry()
    }
    @After fun reset() { kontor.uninstall(); KontorStatus.probe = KontorStatus::check; KontorConnection.retry() }

    private fun count(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size

    @Test fun kontorInstalledLaterLeavesNoStaleNotice() {
        val answering = app.database.call
        app.database.call = { _, _, _ -> null }
        KontorStatus.probe = { KontorConnection.State.MISSING }
        compose.setContent { RechnungTheme { ZeitenAppRoot(onExit = {}) } }
        compose.waitUntil(30_000) { count("Kontor installieren") == 1 }
        app.database.call = answering
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(30_000) { count("Open-Source-Lizenzen") == 1 }
        compose.waitForIdle()
        compose.onAllNodesWithText("Noch einmal versuchen").assertCountEquals(0)
    }
}
