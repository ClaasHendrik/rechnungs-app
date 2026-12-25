package de.chc.zeiten

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.WithKontorRetry
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.ProjectScreen
import de.chc.verbund.KontorConnection
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 770, suite map gaps 2 and 3: „Kontor did not answer“ is never treated as „nothing there“. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class NoAnswerTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor

    @Before fun kontorThere() {
        kontor = FakeKontor(app) { m, _ -> if (m == C.DRAFT_FROM_PROJECT) null else C.bundle("[]") }.install()
        KontorConnection.retry()
    }
    @After fun reset() { kontor.uninstall(); KontorConnection.retry() }

    private fun silent(op: String): () -> Unit {
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == op) null else real(m, a, e) }
        return { app.database.call = real }
    }

    @Test fun deletingStopsWhenTheLockCannotBeChecked() = runBlocking {
        val pid = Zeiten.saveProject(app, Project(name = "TEST Dachstuhl", customerId = 5))
        kontor.db.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 60))
        val answerAgain = silent(C.ENTRIES_FOR_PROJECT)
        try { Zeiten.deleteProject(app, pid); fail("must stop") } catch (e: Zeiten.Locked) { assertEquals(C.NO_KONTOR, e.message) }
        answerAgain()
        assertEquals(1, kontor.db.projectDao().getAll().size)
        assertEquals(1, kontor.db.timeEntryDao().getAll().size)
        assertFalse(KontorConnection.readFailed.value) // the delete already said it
        // Only showing: empty for now, but reported.
        silent(C.PROJECTS_ALL)
        assertTrue(app.database.projectDao().getAll().isEmpty())
        assertTrue(KontorConnection.readFailed.value)
    }

    @Test fun anExistingProjectNeverOpensAsAnEmptyForm() {
        val pid = runBlocking { Zeiten.saveProject(app, Project(name = "TEST Dachstuhl", customerId = 5)) }
        val answerAgain = silent(C.PROJECT_BY_ID)
        compose.setContent { RechnungTheme { WithKontorRetry("Zeiten & Projekte") { ProjectEditorScreen(id = pid, onDone = {}, onNewCustomer = {}) } } }
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Noch einmal versuchen").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Speichern", substring = true).assertCountEquals(0)
        compose.onNodeWithText("gibt es nicht mehr – oder Kontor", substring = true).assertExists()
        answerAgain()
        compose.onNodeWithText("Noch einmal versuchen").performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithText("TEST Dachstuhl").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Noch einmal versuchen").assertCountEquals(0)
    }

    @Test fun closingAProjectSaysSoWhenOnlyTheSaveGoesUnanswered() {
        val pid = runBlocking { Zeiten.saveProject(app, Project(name = "TEST Dachstuhl", customerId = 5)) }
        silent(C.PROJECT_UPSERT)
        compose.setContent { RechnungTheme { ProjectScreen(id = pid, onBack = {}, onEdit = {}, onNewEntry = {}, onOpenEntry = {}, onOpenInvoice = {}, onOpenOffer = {}, onOpenOrder = {}) } }
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Projekt abschließen").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Projekt abschließen").performScrollTo().performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Kontor ist nicht erreichbar", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }
}
