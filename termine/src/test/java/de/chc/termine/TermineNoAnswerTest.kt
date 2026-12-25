package de.chc.termine

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/**
 * Kontor gives no answer: week and form say so and offer „Noch einmal versuchen“; nothing looks empty, typed input
 * stays, and what is truly empty still looks empty. TEST data only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class TermineNoAnswerTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()
    private val app: TermineApp get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 21)

    @Before fun setUp() {
        KontorConnection.retry()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
        app.view = null
        app.changes = { kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) } }
    }

    @After fun clean() = KontorConnection.retry()

    private fun start(opened: String? = null) {
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = today, opened = opened) } }; settle()
    }
    /** The check of Kontor runs off the main thread, which „idle“ does not wait for; without this a tap can miss. */
    private fun settle() = repeat(20) { Thread.sleep(10); rule.waitForIdle() }
    private fun tap(text: String) { rule.onNodeWithText(text, useUnmergedTree = true).performClick(); settle() }
    private fun shows(text: String) = rule.onNodeWithText(text, substring = true).assertExists()
    private fun hides(text: String) = rule.onNodeWithText(text, substring = true).assertDoesNotExist()
    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))
    private val card = "Deshalb fehlt hier vielleicht etwas"
    private fun answerAndRetry() {
        fake.answering = true
        fake.silent.clear()
        tap("Noch einmal versuchen")
        hides(card)
    }

    @Test fun theWeekSaysItAndComesBack() {
        fake.answering = false
        start()
        shows(card); hides("TEST Brennholz liefern")
        answerAndRetry(); shows("TEST Brennholz liefern")
    }

    @Test fun theCustomerListNeverLooksEmptyAndTheTypedTitleStays() {
        fake.silent += "customers"
        start()
        tap("Neuer Termin")
        shows(card); shows("Ihre Kunden erscheinen hier")
        field("Titel").performTextInput("TEST Ofen abnehmen")
        answerAndRetry()
        field("Titel").performScrollTo().assert(hasText("TEST Ofen abnehmen"))
        hides("Ihre Kunden erscheinen hier")
        field("Kunde suchen").performScrollTo().performTextInput("Muster"); rule.waitForIdle()
        shows("TEST Familie Muster")
    }

    @Test fun aChosenCustomerStaysChosen() {
        fake.silent += "customers"
        start("edit:1:${LocalDate.of(2026, 12, 22).toEpochDay()}")
        rule.onNodeWithText("Kunde entfernen").performScrollTo().assertExists()
        shows("TEST Kunde Holzbau")
        rule.onNode(hasSetTextAction() and hasText("Kunde suchen")).assertDoesNotExist()
        answerAndRetry(); shows("TEST-Weg 1")
    }

    @Test fun anAppointmentToChangeIsNeverAnEmptyForm() {
        fake.silent += "get"
        start("edit:1:${LocalDate.of(2026, 12, 22).toEpochDay()}")
        shows(card); shows("oder Kontor hat gerade nicht geantwortet"); hides("Speichern")
        answerAndRetry()
        field("Titel").assert(hasText("TEST Brennholz liefern"))
    }

    @Test fun aGoneAppointmentIsNotAMissingAnswer() {
        start("edit:999:${today.toEpochDay()}")
        shows("Diesen Termin gibt es nicht mehr"); hides(card); hides("Speichern")
    }

    /** Cancelled days that could not be read are not „none“: the page says so, and they come with the next answer. */
    @Test fun theCancelledDaysSayItTooAndComeBack() {
        fake.skips += C.Skip(3, "2026-12-28")
        fake.silent += "week"
        start("termin:3:${today.toEpochDay()}")
        shows("TEST Kaminholz stapeln"); shows("Die ausgefallenen Tage erscheinen hier, sobald Kontor antwortet.")
        answerAndRetry()
        shows("28.12.2026"); shows("Findet doch statt"); hides("Die ausgefallenen Tage erscheinen")
        // Known days stay when a later answer is missing.
        fake.silent += "week"
        rule.runOnUiThread { KontorConnection.retry() }; settle()
        shows("28.12.2026")
    }

    /** Brought back, but the list could not be read again: the day is no longer offered. */
    @Test fun aDayBroughtBackIsGoneAlsoWithoutASecondAnswer() {
        fake.skips += listOf(C.Skip(3, "2026-12-28"), C.Skip(3, "2027-01-04"))
        start("termin:3:${today.toEpochDay()}")
        fake.silent += "week"
        rule.onNode(androidx.compose.ui.test.hasContentDescription("28.12.2026: findet doch statt", substring = true)).performScrollTo().performClick(); settle()
        hides("28.12.2026"); shows("04.01.2027")
        assertTrue(fake.skips.none { it.date == "2026-12-28" && it.skipped })
    }

    @Test fun aSeriesWithoutCancelledDaysAndASingleOneSayNothing() {
        fake.silent += "week" // a single appointment has no cancelled days to wait for
        start("termin:1:${LocalDate.of(2026, 12, 22).toEpochDay()}")
        shows("TEST Brennholz liefern"); hides("ausgefallenen Tage")
    }

    @Test fun ordersAndKnownNamesSayItTooAndComeBack() {
        fake.silent += setOf("links", "workers")
        start("edit:0:${today.toEpochDay()}:1:7")
        shows("Aufträge und Angebote dieses Kunden erscheinen"); shows("Die bekannten Namen erscheinen")
        answerAndRetry()
        shows("AU-2026-012"); shows("TEST Anna")
        hides("erscheinen, sobald Kontor antwortet")
    }

    @Test fun whatIsTrulyEmptyStillLooksEmpty() {
        fake.kunden.clear(); fake.termine.clear()
        start()
        hides(card); hides("Kontor hat gerade nicht geantwortet")
        tap("Neuer Termin")
        hides("erscheinen"); hides(card)
    }

    /** The real source: without Kontor every read is „no answer“ and says so. */
    @Test fun everyReadOfTheRealSourceReportsNoAnswer() = runBlocking {
        val real = KontorTermineSource(app)
        val reads: List<suspend () -> Any?> = listOf(
            { real.week(today, today.plusDays(6)) }, { real.get(1) }, { real.customers() }, { real.links(1) }, { real.workers() },
        )
        for (read in reads) {
            KontorConnection.retry()
            assertNull(read())
            assertTrue(KontorConnection.readFailed.value)
        }
    }

    // ---- M3: the notice itself --------------------------------------------------------------------------------------

    private fun comeBack() {
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.waitForIdle()
    }

    @Test fun onAPhonePageTheNoticeStaysWhileKontorStaysSilent() {
        fake.silent += "get"
        start("edit:1:${today.toEpochDay()}")
        shows(card)
        app.kontor = { KontorState.SILENT }
        tap("Noch einmal versuchen")
        shows(card)
        app.kontor = { KontorState.CONNECTED }
        answerAndRetry()
        field("Titel").assert(hasText("TEST Brennholz liefern", substring = true))
    }

    @Test fun kontorInstalledLaterLeavesNoStaleNotice() {
        fake.answering = false
        app.kontor = { KontorState.MISSING }
        start()
        KontorConnection.reportFailedRead() // as an open page or a reminder that found no Kontor leaves it
        app.kontor = { KontorState.CONNECTED }
        fake.answering = true
        comeBack()
        // The check of Kontor runs off the main thread, which „idle“ does not wait for.
        rule.waitUntil(5_000) { rule.onAllNodesWithText("TEST Brennholz liefern", substring = true).fetchSemanticsNodes().isNotEmpty() }
        hides(card); hides("Bitte installieren Sie Kontor")
    }

    @Test fun theButtonAboveLeavesNoStaleNotice() {
        fake.answering = false
        app.kontor = { KontorState.SILENT }
        start()
        app.kontor = { KontorState.CONNECTED }
        fake.answering = true
        tap("Noch einmal versuchen")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("TEST Brennholz liefern", substring = true).fetchSemanticsNodes().isNotEmpty() }
        hides(card)
    }

    @Config(sdk = [34], qualifiers = "w1000dp-h700dp-xhdpi")
    @Test fun onATabletTheButtonAboveAlsoLoadsTheOpenForm() {
        fake.silent += "get"
        start("edit:1:${today.toEpochDay()}")
        app.kontor = { KontorState.SILENT }
        tap("Noch einmal versuchen")
        app.kontor = { KontorState.CONNECTED }
        fake.silent.clear()
        tap("Noch einmal versuchen")
        field("Titel").assert(hasText("TEST Brennholz liefern", substring = true)); hides(card)
    }

    @Test fun aPhonePageSaysKontorIsMissing() {
        fake.silent += "get"
        start("edit:1:${today.toEpochDay()}")
        shows(card)
        app.kontor = { KontorState.MISSING }
        tap("Noch einmal versuchen")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Kontor installieren").fetchSemanticsNodes().isNotEmpty() }
        shows("Bitte installieren Sie Kontor"); rule.onNodeWithText("Kontor hat gerade nicht geantwortet").assertDoesNotExist()
    }
}
