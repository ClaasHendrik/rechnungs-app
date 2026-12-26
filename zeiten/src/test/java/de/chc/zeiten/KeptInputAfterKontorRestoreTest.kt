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
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The counterpart of the Belege app's test: after a restore of Kontor a project or entry number can belong to another one. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KeptInputAfterKontorRestoreTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val project = Project(id = 7, name = "TEST Dach", createdAt = 1000)
    private val entry = TimeEntry(id = 8, projectId = 7, date = LocalDate.now(), minutes = 60, description = "TEST Latten", createdAt = 1000)

    @Before fun setUp() {
        Unfinished.clearAll(app)
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        kontor = FakeKontor(app) { m, _ -> if (m in listOf(C.CUSTOMERS, C.PRODUCTS_HOURLY, C.ORDERS, C.INVOICES, C.OFFERS)) C.bundle("[]") else null }.install()
        store(project, entry); compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; kontor.uninstall(); Unfinished.clearAll(app) }

    private fun store(p: Project, e: TimeEntry) = runBlocking { kontor.db.projectDao().upsert(p); kontor.db.timeEntryDao().upsert(e) }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String) { compose.waitUntil(30_000) { there(t) }; compose.onAllNodesWithText(t, substring = true)[0].let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun back() { compose.onNode(hasContentDescription("Zurück")).performClick(); compose.waitForIdle() }
    private fun formOrQuestion(label: String) = compose.waitUntil(30_000) { there("Weiter bearbeiten") || there(label) }
    private fun type(label: String, t: String) { compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }

    private fun openProject(name: String) { tap(name); compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Projekt bearbeiten")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("Projekt bearbeiten")).performClick(); formOrQuestion("Name des Projekts *") }
    private fun openEntry(name: String, what: String) { tap(name); tap(what); formOrQuestion("Was wurde gemacht?") }

    @Test fun anotherProjectWithTheSameNumberDoesNotGetIt() {
        openProject("TEST Dach"); type("Name des Projekts *", "TEST Dach Nord"); back(); back()
        assertEquals(1, Unfinished.list(app, "project", 7).size)
        openProject("TEST Dach"); assertTrue("the same one gets it", there("Weiter bearbeiten")); back(); back()
        store(project.copy(name = "TEST Keller", createdAt = 500), entry); compose.activityRule.scenario.recreate()
        openProject("TEST Keller"); assertTrue("offered for another project", !there("Weiter bearbeiten"))
        assertEquals("kept", 1, Unfinished.list(app, "project", 7).size)
    }

    @Test fun anotherEntryWithTheSameNumberDoesNotGetIt() {
        openEntry("TEST Dach", "TEST Latten"); type("Was wurde gemacht? (optional)", "TEST Latten und Folie"); back(); back()
        assertEquals(1, Unfinished.list(app, "timeentry", 8).size)
        openEntry("TEST Dach", "TEST Latten"); assertTrue("the same one gets it", there("Weiter bearbeiten")); back(); back()
        store(project, entry.copy(description = "TEST Putz", createdAt = 500)); compose.activityRule.scenario.recreate()
        openEntry("TEST Dach", "TEST Putz"); assertTrue("offered for another entry", !there("Weiter bearbeiten"))
        assertEquals("kept", 1, Unfinished.list(app, "timeentry", 8).size)
    }

    private fun newEntry(what: String) { tap("TEST Dach"); tap("Zeit erfassen"); formOrQuestion("Was wurde gemacht?"); type("Was wurde gemacht? (optional)", what); back(); back() }
    private fun goOn(name: String) { tap(name); tap("Zeit erfassen"); tap("Weiter bearbeiten"); compose.waitUntil(30_000) { there("Was wurde gemacht?") }; repeat(10) { Thread.sleep(50); compose.waitForIdle() } }

    /** A new entry is offered whatever happened, but the hours must not land on the project that now has the number. */
    @Test fun aNewEntryLeavesTheProjectEmptyWhenItIsAnotherOne() {
        newEntry("TEST Arbeit am Dach")
        store(project.copy(name = "TEST Keller", createdAt = 500), entry.copy(description = "TEST Putz", createdAt = 500)); compose.activityRule.scenario.recreate()
        goOn("TEST Keller"); assertTrue("the text is there", there("TEST Arbeit am Dach")); assertTrue("no project", there("Projekt auswählen"))
    }
    @Test fun aNewEntryKeepsItsProjectWhenItIsTheSameOne() {
        newEntry("TEST Arbeit am Dach")
        store(project.copy(name = "TEST Dach Nord"), entry); compose.activityRule.scenario.recreate()
        goOn("TEST Dach Nord"); assertTrue(there("TEST Arbeit am Dach")); assertTrue("still selected", !there("Projekt auswählen"))
    }
}
