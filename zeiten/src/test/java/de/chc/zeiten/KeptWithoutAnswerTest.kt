package de.chc.zeiten

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Kontor does not answer when a form with unfinished input is opened: the input stays and is offered once it answers. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KeptWithoutAnswerTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private var visit by mutableIntStateOf(1)

    @Before fun setUp() { Unfinished.clearAll(app); kontor = FakeKontor(app).install() }
    @After fun reset() { kontor.uninstall(); Unfinished.clearAll(app) }

    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun waitForText(t: String) = compose.waitUntil(30_000) { there(t) }

    @Test fun theInputIsStillOffered() {
        val id = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach")) }
        // As the app shows it (MainActivity, KeptEditor).
        compose.setContent { RechnungTheme { key(visit) { if (visit > 0) DraftScope(
            persistAs = "project", recordId = id, storeKey = "visit$visit",
            stillEditable = { app.database.projectDao().getById(it) != null }
        ) { ProjectEditorScreen(id, {}, {}) } } } }
        waitForText("Name des Projekts *")
        compose.onNode(hasText("Name des Projekts *") and hasSetTextAction()).performScrollTo().performTextReplacement("TEST Dach Nord")
        compose.waitForIdle(); visit = 0; compose.waitForIdle()
        assertNotNull(Unfinished.read(app, "project"))

        val answers = app.database.call
        app.database.call = { _, _, _ -> null }
        visit = 2; waitForText("Dieses Projekt gibt es nicht mehr"); visit = 0; compose.waitForIdle()
        app.database.call = answers
        visit = 3; compose.waitUntil(30_000) { there("Weiter bearbeiten") || there("Name des Projekts *") }
        assertNotNull("the input is gone", Unfinished.read(app, "project")); waitForText("Weiter bearbeiten")
    }
}
