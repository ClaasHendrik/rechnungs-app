package de.chc.zeiten

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.KontorConnection
import de.chc.verbund.KontorMark
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Found 03.01.2027 (C7): a form stayed open while Kontor restored a backup in which the same number belongs to another project
 * or entry, and saving wrote the typed input into that one. With the restore mark nothing is written: the pages are dropped,
 * the app says so, and the input stays kept where it cannot reach the other record. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-xhdpi")
class OpenFormAfterKontorRestoreTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val day = LocalDate.of(2026, 12, 1)
    private val project = Project(id = 7, name = "TEST Dach", createdAt = 1000)
    private val entry = TimeEntry(id = 8, projectId = 7, date = day, minutes = 60, billable = false, description = "TEST Latten", createdAt = 1000)

    @Before fun setUp() {
        KontorMark.reset()
        Unfinished.clearAll(app)
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        kontor = FakeKontor(app) { m, _ -> if (m in listOf(C.CUSTOMERS, C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS)) C.bundle("[]") else null }.install()
        kontor.mark = "A"
        // The real Kontor sends a notice only after a write, and none after a restore.
        app.database.changes = { flowOf(Unit) }
        store(project, entry); compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall(); Unfinished.clearAll(app); KontorMark.reset() }

    private fun store(p: Project, e: TimeEntry?) = runBlocking { kontor.db.projectDao().upsert(p); e?.let { kontor.db.timeEntryDao().upsert(it) } }
    private fun idle() { repeat(8) { Thread.sleep(50); compose.waitForIdle() } }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String) { compose.waitUntil(30_000) { there(t) }; compose.onAllNodesWithText(t, substring = true)[0].let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun type(label: String, t: String) { compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun wait(t: String) { compose.waitUntil(30_000) { there(t) }; idle() }
    private fun save() { compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].performScrollTo().performClick() }; idle() }
    private fun entries() = runBlocking { listOf(7L, 9L).flatMap { kontor.db.timeEntryDao().forProject(it) } }

    private fun restore(p: Project, e: TimeEntry?) { kontor.mark = "B"; store(p, e) }
    private fun noticeThenOk() {
        compose.waitUntil(30_000) { there("Sicherung wiederhergestellt") }
        idle(); tap("OK"); idle()
    }

    @Test fun aNoteTypedForOneProjectDoesNotLandOnTheOther() {
        tap("TEST Dach"); compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Projekt bearbeiten")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("Projekt bearbeiten")).performClick(); wait("Name des Projekts *")
        type("Notiz (intern)", "TEST Schlüssel beim Nachbarn")
        restore(project.copy(name = "TEST Keller", createdAt = 500), null)
        save()
        noticeThenOk()
        runBlocking { kontor.db.projectDao().getById(7)!! }.let { assertEquals("TEST Keller" to "", it.name to it.notes) }
        assertEquals("the input is kept", 1, Unfinished.list(app, "project", 7).size)
        // … and not offered for the other project.
        tap("TEST Keller"); compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Projekt bearbeiten")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("Projekt bearbeiten")).performClick(); wait("Name des Projekts *")
        assertEquals(false, there("Weiter bearbeiten"))
    }

    @Test fun hoursTypedForOneEntryDoNotLandOnTheOther() {
        tap("TEST Dach"); tap("TEST Latten"); wait("Was wurde gemacht?")
        type("Dauer", "3")
        restore(project, entry.copy(description = "TEST Putz", createdAt = 500))
        save()
        noticeThenOk()
        runBlocking { kontor.db.timeEntryDao().getById(8)!! }.let { assertEquals("TEST Putz" to 60, it.description to it.minutes) }
        assertEquals("the input is kept", 1, Unfinished.list(app, "timeentry", 8).size)
    }

    @Test fun aNewEntryIsNotBookedOnTheProjectThatNowHasTheNumber() {
        tap("TEST Dach"); tap("Zeit erfassen"); wait("Was wurde gemacht?")
        tap("Nur Dauer"); type("Dauer", "3"); type("Was wurde gemacht? (optional)", "TEST Dachrinne"); type("Stundensatz netto *", "48,00")
        restore(project.copy(name = "TEST Keller", createdAt = 500), entry.copy(description = "TEST Putz", createdAt = 500))
        save()
        noticeThenOk()
        assertEquals(listOf("TEST Putz"), entries().map { it.description })
        // Offered again without its project, and it says so: nothing is saved until one is chosen.
        compose.onNode(hasContentDescription("Zeit erfassen")).performClick(); wait("Weiter bearbeiten")
        assertEquals(true, there("In Kontor wurde inzwischen eine Sicherung wiederhergestellt"))
        tap("Weiter bearbeiten"); wait("TEST Dachrinne")
        save()
        assertEquals(listOf("TEST Putz"), entries().map { it.description })
    }
}
