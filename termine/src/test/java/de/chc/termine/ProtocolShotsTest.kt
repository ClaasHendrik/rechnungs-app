package de.chc.termine

import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/**
 * Screenshots for the web test protocol (app chip „Termine“, TF 156–165), phone and tablet:
 * `build/protocol-shots/<device>/TE_*.png`. Kontor stand-in with TEST data only; „today“ is Monday 21.12.2026.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class TermineShotsBase(private val device: String) {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()
    private lateinit var app: TermineApp
    private val today = LocalDate.of(2026, 12, 21)
    private val changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        de.chc.verbund.KontorConnection.retry() // as at every start of the app: no notice left over from another test
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
        app.view = null
        app.changes = { changes }
        app.calendarMode = PhoneCalendar.OFF
        app.reminderMode = Reminders.OFF
        // A fuller week: a delivery for Anna on Wednesday, a whole-day job on Thursday, an office appointment on Friday.
        fake.termine += C.Termin(4, "TEST Anhänger zum TÜV", "SONSTIGES", "2026-12-23", startMinute = 9 * 60 + 30, endMinute = 11 * 60,
            addressMode = "OTHER", street = "TEST-Werkstattweg", houseNumber = "3", postalCode = "00000", city = "TEST-Dorf", workers = listOf("TEST Anna"))
        fake.termine += C.Termin(5, "TEST Hecke schneiden", "EINSATZ", "2026-12-24", customerId = 2, workers = listOf("TEST Ben", "TEST Anna"))
        fake.termine += C.Termin(6, "TEST Steuerberater", "SONSTIGES", "2026-12-25", startMinute = 14 * 60, endMinute = 15 * 60, addressMode = "OWN")
        fake.skips += C.Skip(3, "2026-12-14")
    }

    private fun start() { rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = today) } }; rule.waitForIdle() }
    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(50); rule.waitForIdle()
        captureScreenRoboImage("build/protocol-shots/$device/$name.png")
    }
    private fun click(text: String) {
        val n = rule.onAllNodesWithText(text, useUnmergedTree = true).onFirst()
        runCatching { n.performScrollTo() } // not everything sits in a scrolling list
        n.performClick(); rule.waitForIdle()
    }
    private fun back() { rule.onAllNodesWithContentDescription("Zurück").onFirst().performClick(); rule.waitForIdle() }

    @Test fun shots() {
        start()
        click("Woche") // the tablet opens in the staff view
        shot("TE_01_woche")
        click("Mitarbeiter")
        shot("TE_02_mitarbeiter")
        click("Woche")

        click("Neuer Termin")
        shot("TE_03_neuer_termin")
        back()

        // Erledigt for an appointment with an order: two calm questions.
        click("TEST Brennholz liefern")
        shot("TE_04_termin")
        click("Erledigt")
        shot("TE_05_geliefert_frage")
        click("Als geliefert markieren")
        shot("TE_06_rechnungsdatum_frage")
        click("Nicht übernehmen")
        if (device == "phone") back()

        // A series with a cancelled date: „Findet doch statt“.
        click("TEST Kaminholz stapeln")
        runCatching { rule.onAllNodesWithText("Findet doch statt", useUnmergedTree = true).onFirst().performScrollTo() }
        shot("TE_07_ausgefallene_tage")
        if (device == "phone") back()

        rule.onAllNodesWithContentDescription("Einstellungen").onFirst().performClick(); rule.waitForIdle()
        shot("TE_08_einstellungen")
    }

    /** TF 167: one date of a series marked done. */
    @Test fun seriesDateDone() {
        start()
        click("TEST Kaminholz stapeln")
        click("Erledigt")
        runCatching { rule.onAllNodesWithText("an diesem Tag erledigt", substring = true, useUnmergedTree = true).onFirst().performScrollTo() }
        shot("TE_10_reihe_tag_erledigt")
    }

    /** TF 168 (Termine side): the „Kontor“ button; [prefilledFromKontor]: the form opened from Kontor's „Termin planen“ with customer + order. */
    @Test fun fromKontor() {
        start()
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Kontor öffnen")).fetchSemanticsNodes().isNotEmpty() }
        shot("TE_11_knopf_kontor")
    }

    @Test fun prefilledFromKontor() {
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = today, opened = "edit:0:${today.plusDays(1).toEpochDay()}:1:7") } }
        rule.waitUntil(5000) { rule.onAllNodesWithText("TEST Kunde Holzbau", substring = true).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(200); rule.waitForIdle()
        runCatching { rule.onAllNodesWithText("Auftrag AU-2026-012 vom 03.12.2026", useUnmergedTree = true).onFirst().performScrollTo() }
        shot("TE_12_aus_kontor_vorausgefuellt")
    }

    /** Separate test: without Kontor only the calm notice. */
    @Test fun withoutKontor() {
        app.kontor = { KontorState.MISSING }
        fake.answering = false // no Kontor, no data
        start()
        rule.onNodeWithText("Kontor installieren").assertExists()
        listOf("Neuer Termin", "Woche", "Mitarbeiter").forEach { rule.onNodeWithText(it).assertDoesNotExist() }
        rule.onNodeWithText("hat gerade nicht geantwortet", substring = true).assertDoesNotExist()
        shot("TE_09_ohne_kontor")
    }
}

@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class TermineShotsPhoneTest : TermineShotsBase("phone")

@Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class TermineShotsTabletTest : TermineShotsBase("tablet")
