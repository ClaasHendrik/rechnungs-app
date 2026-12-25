package de.chc.belege

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The notice around Kontor being missing or coming back. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class NoticeAfterReturnTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = compose.activity.application as RechnungApp
    private lateinit var kontor: FakeKontor

    @Before fun setUp() {
        kontor = FakeKontor(app).install()
        KontorConnection.retry()
        runBlocking { kontor.db.expenseDao().upsert(Expense(date = LocalDate.now(), supplier = "TEST Baumarkt", gross = 50.0)) }
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry() }

    private fun count(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size
    private fun comeBack() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    /** Starts without Kontor: reads get no answer. Returns how to make it answer again. */
    private fun startWithoutKontor(): () -> Unit {
        val answering = app.database.call
        app.database.call = { _, _, _ -> null }
        KontorStatus.probe = { KontorConnection.State.MISSING }
        compose.setContent { RechnungTheme { BelegeAppRoot(onExit = {}) } }
        compose.waitUntil(30_000) { count("Kontor installieren") >= 1 }
        KontorConnection.reportFailedRead() // what the screen's own unanswered reads do, without waiting for them
        compose.waitForIdle()
        return { app.database.call = answering }
    }

    @Test fun kontorInstalledLaterLeavesNoStaleNoticeAndTheReceiptsAreThere() {
        val answerAgain = startWithoutKontor()
        answerAgain()
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        comeBack()
        compose.waitUntil(30_000) { count("TEST Baumarkt") >= 1 }
        compose.waitForIdle()
        compose.onAllNodesWithText("Noch einmal versuchen").assertCountEquals(0)
        compose.onAllNodesWithText("Kontor installieren").assertCountEquals(0)
    }

    @Test fun withoutKontorOneCardSaysSoAndNothingSaysNotAnswered() {
        startWithoutKontor()
        compose.onAllNodesWithText("Kontor installieren").assertCountEquals(1)
        compose.onAllNodesWithText("nicht geantwortet", substring = true).assertCountEquals(0)
    }
}
