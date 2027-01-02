package de.chc.termine

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/** Termine app against a Kontor stand-in. TEST data only; „today“ is Monday 21.12.2026. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class TermineAppTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()
    private lateinit var app: TermineApp
    private val today = LocalDate.of(2026, 12, 21)

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
        app.view = null
        app.changes = { changes }
    }
    private val changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    private fun start() { rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = today) } }; rule.waitForIdle() }
    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun click(text: String) { rule.onNodeWithText(text).performScrollTo().performClick(); rule.waitForIdle() }

    @Test fun weekListsDaysWholeDayFirstThenByTime() {
        start()
        rule.onNodeWithText("KW 52 · 21.12.–27.12.2026").assertExists()
        rule.onNodeWithText("Montag, 21.12.").assertExists()
        // Tuesday: the whole-day one comes before 08:00 (Claas Q10).
        val whole = rule.onNodeWithText("TEST Betriebsurlaub Büro").fetchSemanticsNode().boundsInRoot.top
        val eight = rule.onNodeWithText("TEST Brennholz liefern").fetchSemanticsNode().boundsInRoot.top
        assertTrue(whole < eight)
        rule.onNodeWithText("08:00–10:00").assertExists()
        rule.onNodeWithText("Lieferung · TEST Kunde Holzbau · TEST-Weg 1, 00000 TEST-Dorf").assertExists()
        // The weekly series shows on Monday; next week it shows again.
        rule.onNodeWithText("Einsatz · TEST Familie Muster · TEST-Straße 5, 00000 TEST-Stadt · jede Woche").assertExists()
        rule.onNodeWithContentDescription("Woche danach").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Kaminholz stapeln").assertExists()
        rule.onNodeWithText("TEST Brennholz liefern").assertDoesNotExist()
        click("Heute")
        rule.onNodeWithText("TEST Brennholz liefern").assertExists()
    }

    @Test fun staffFilterShowsOnePerson() {
        start()
        rule.onAllNodesWithText("TEST Anna").onFirst().performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Brennholz liefern").assertExists()
        rule.onNodeWithText("TEST Kaminholz stapeln").assertDoesNotExist()
        rule.onNodeWithText("Ohne Mitarbeiter").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Betriebsurlaub Büro").assertExists()
        rule.onNodeWithText("TEST Brennholz liefern").assertDoesNotExist()
    }

    @Test fun staffViewGroupsByPersonAndIsRemembered() {
        start()
        rule.onNodeWithText("Mitarbeiter").performClick(); rule.waitForIdle()
        rule.onNode(hasText("TEST Ben") and androidx.compose.ui.test.isHeading()).assertExists()
        rule.onNodeWithText("Mo 21.12. · 13:00").assertExists()
        assertEquals("MITARBEITER", app.view)
    }

    @Test fun newAppointmentNeedsOnlyTitleAndDate() {
        start()
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle()
        val before = fake.termine.size
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Noch offen: Titel").assertExists()
        field("Titel").assertIsFocused()
        assertEquals(before, fake.termine.size)
        field("Titel").performTextInput("TEST Ofen abnehmen")
        field("Beginn").performScrollTo().performTextInput("9")
        field("Ende").performScrollTo().performTextInput("8")
        rule.onNodeWithText("Das Ende liegt vor dem Beginn.").performScrollTo().assertExists()
        rule.onNodeWithText("Speichern").performScrollTo().assertIsNotEnabled()
        field("Ende").performScrollTo().performTextInput(":30") // "8:30" still before 9:00
        field("Ende").performScrollTo().performTextClearanceAndType("11")
        field("Name hinzufügen").performScrollTo().performTextInput("TEST Carla")
        click("Hinzufügen")
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled().performClick(); rule.waitForIdle()
        val t = fake.termine.last()
        assertEquals("TEST Ofen abnehmen", t.title)
        assertEquals("2026-12-21", t.date)
        assertEquals(9 * 60, t.startMinute); assertEquals(11 * 60, t.endMinute)
        assertEquals(listOf("TEST Carla"), t.workers)
        assertEquals(null, t.customerId)
        rule.onNodeWithText("Termin").assertExists() // its own page opened
        rule.onNodeWithText("TEST Ofen abnehmen").assertExists()
    }

    @Test fun customerPickerOffersTheCustomersOrder() {
        start()
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle()
        field("Titel").performTextInput("TEST Holz bringen")
        field("Kunde suchen").performScrollTo().performTextInput("Holzbau")
        click("TEST Kunde Holzbau · TEST-Weg 1, 00000 TEST-Dorf")
        click("Auftrag AU-2026-012 vom 03.12.2026")
        click("Speichern")
        val t = fake.termine.last()
        assertEquals(1L, t.customerId); assertEquals(7L, t.orderId); assertEquals("CUSTOMER", t.addressMode)
    }

    @Test fun aSavedDeliveryAddressOfTheCustomerCanBeThePlace() {
        start()
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle()
        field("Titel").performTextInput("TEST Holz ins Lager")
        field("Kunde suchen").performScrollTo().performTextInput("Holzbau")
        click("TEST Kunde Holzbau · TEST-Weg 1, 00000 TEST-Dorf")
        click("Lager Nord: TEST-Lagerweg 9, 00002 TEST-Stadt")
        click("Speichern")
        val t = fake.termine.last()
        assertEquals("OTHER", t.addressMode); assertEquals("TEST-Lagerweg", t.street); assertEquals("9", t.houseNumber); assertEquals("TEST-Stadt", t.city)
    }

    @Test fun doneWithOrderAsksBothQuestions() {
        start()
        rule.onNodeWithText("TEST Brennholz liefern").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Auftrag AU-2026-012 vom 03.12.2026").assertExists()
        click("Erledigt")
        rule.onNodeWithText("Auftrag als geliefert markieren?").assertExists()
        rule.onNodeWithText("Als geliefert markieren").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Datum für die Rechnung übernehmen?").assertExists()
        rule.onNodeWithText("Datum übernehmen").performClick(); rule.waitForIdle()
        assertEquals(C.Done(1, true, "2026-12-22", orderDelivered = true, takeDateForInvoice = true), fake.done.single())
        rule.onNodeWithText("erledigt am 22.12.2026").assertExists()
        click("Wieder auf „geplant“")
        assertEquals(false, fake.done.last().done)
    }

    @Test fun doneWithoutOrderAsksNothing() {
        start()
        rule.onNodeWithText("TEST Betriebsurlaub Büro").performClick(); rule.waitForIdle()
        click("Erledigt")
        assertEquals(C.Done(2, true, "2026-12-22"), fake.done.single())
    }

    @Test fun oneDateOfASeriesCanBeCancelled() {
        start()
        rule.onNodeWithText("TEST Kaminholz stapeln").performClick(); rule.waitForIdle()
        click("Fällt an diesem Tag aus")
        rule.onNodeWithText("Fällt aus").performClick(); rule.waitForIdle()
        assertEquals(C.Skip(3, "2026-12-21"), fake.skips.single())
        rule.onNodeWithText("Montag, 21.12.").assertExists() // back on the week
        rule.onNodeWithText("TEST Kaminholz stapeln").assertDoesNotExist()
    }

    @Test fun kontorsPlanButtonOpensTheFormWithCustomerAndOrder() {
        // What MainActivity.startFrom makes of Kontor's „Termin planen“ on order 7 of customer 1.
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = today, opened = "edit:0:${today.toEpochDay()}:1:7") } }
        rule.waitForIdle()
        rule.onNodeWithText("Neuer Termin").assertExists()
        field("Titel").performTextInput("TEST Holz bringen")
        click("Speichern")
        val t = fake.termine.last()
        assertEquals(1L, t.customerId); assertEquals(7L, t.orderId); assertEquals("2026-12-21", t.date)
    }

    @Test fun kontorButtonInTheTopBar() {
        var toKontor = 0
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = today, onKontor = { toKontor++ }) } }
        rule.waitForIdle()
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Kontor öffnen")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Kontor öffnen").performClick(); rule.waitForIdle()
        assertEquals(1, toKontor)
    }

    @Test fun noKontorButtonWhileKontorIsMissing() {
        app.kontor = { KontorState.MISSING }
        start()
        rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Einstellungen")).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(200); rule.waitForIdle()
        rule.onNodeWithContentDescription("Kontor öffnen").assertDoesNotExist()
    }

    @Test fun oneDateOfASeriesCanBeMarkedDone() {
        start()
        rule.onNodeWithText("TEST Kaminholz stapeln").performClick(); rule.waitForIdle()
        click("Erledigt")
        assertEquals(C.Done(3, true, "2026-12-21"), fake.done.single())
        rule.onNodeWithText("an diesem Tag erledigt").assertExists()
        val series = fake.termine.first { it.id == 3L }
        assertEquals("GEPLANT", series.status); assertEquals(listOf("2026-12-21"), series.doneDates)
        // Only that date: the next occurrence is still open.
        val occ = C.occurrences(listOf(series), java.time.LocalDate.of(2026, 12, 21), java.time.LocalDate.of(2026, 12, 28))
        assertEquals(listOf(true, false), occ.map { it.isDone })
        click("Wieder auf „geplant“")
        assertEquals(C.Done(3, false, "2026-12-21"), fake.done.last())
        assertEquals(emptyList<String>(), fake.termine.first { it.id == 3L }.doneDates)
    }

    @Test fun aCancelledDateCanBeBroughtBack() {
        fake.skips += C.Skip(3, "2026-12-14")
        start()
        rule.onNodeWithText("TEST Kaminholz stapeln").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Ausgefallene Tage").performScrollTo().assertExists()
        rule.onNodeWithText("Montag, 14.12.2026").assertExists()
        click("Findet doch statt")
        assertEquals(emptyList<C.Skip>(), fake.skips)
        rule.onNodeWithText("Ausgefallene Tage").assertDoesNotExist()
    }

    @Test fun deleteAsksLoudly() {
        start()
        rule.onNodeWithText("TEST Betriebsurlaub Büro").performClick(); rule.waitForIdle()
        click("Termin löschen")
        rule.onNodeWithText("Der Termin wird gelöscht. Dieser Vorgang lässt sich nicht rückgängig machen.").assertExists()
        rule.onAllNodesWithText("Termin löschen").onFirst().assertExists()
        rule.onNode(hasText("Termin löschen") and androidx.compose.ui.test.hasClickAction() and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog()))
            .performClick(); rule.waitForIdle()
        assertEquals(listOf(2L), fake.deleted)
        rule.onNodeWithText("TEST Betriebsurlaub Büro").assertDoesNotExist()
    }

    @Test fun aChangeInKontorShowsAtOnce() {
        start()
        rule.onNodeWithText("TEST Betriebsurlaub Büro").assertExists()
        fake.termine.removeAll { it.id == 2L } // deleted in Kontor
        fake.termine += C.Termin(9, "TEST Neu aus Kontor", date = "2026-12-23")
        changes.tryEmit(Unit); rule.waitForIdle()
        rule.onNodeWithText("TEST Betriebsurlaub Büro").assertDoesNotExist()
        rule.onNodeWithText("TEST Neu aus Kontor").assertExists()
    }

    @Test fun withoutKontorACalmNotice() {
        fake.answering = false
        app.kontor = { KontorState.MISSING }
        start()
        rule.onNodeWithText("Termine arbeitet zusammen mit Kontor").assertExists()
        rule.onNodeWithText("Kontor hat gerade nicht geantwortet", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Neuer Termin").assertDoesNotExist()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performTextClearanceAndType(s: String) {
        performTextClearance(); performTextInput(s)
    }
}

/** Tablet: the staff grid is the default view; the opened appointment shows on the right. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-mdpi")
class TermineTabletTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()

    @Test fun staffGridByDefaultAndDetailOnTheRight() {
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        app.source = fake; app.kontor = { KontorState.CONNECTED }; app.view = null
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }
        rule.waitForIdle()
        rule.onNodeWithText("Di 22.12.").assertExists()
        rule.onNodeWithText("TEST Anna").assertExists()
        rule.onNodeWithText("Ohne Mitarbeiter").assertExists()
        rule.onNodeWithText("Wählen Sie links einen Termin – er öffnet sich hier.").assertExists()
        rule.onNodeWithText("TEST Brennholz liefern").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Erledigt").assertExists()
        rule.onNodeWithText("KW 52 · 21.12.–27.12.2026").assertExists() // the week stays on the left
    }
}
