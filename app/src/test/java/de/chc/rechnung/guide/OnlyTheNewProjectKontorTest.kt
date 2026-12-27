package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.zeiten.Project
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A time entry without a project never picks one by itself, or its hours could be billed to the wrong customer. The only
 * exception: the project the user has just made with „+ Neues Projekt“ from this form. TEST data only.
 */
abstract class OnlyTheNewProject : GuideHarness() {
    override val zeitenModule = true
    private fun there(t: String) = compose.onAllNodes(hasText(t), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun openEntry() {
        goTo("Zeiten & Projekte"); waitForText("Laufende Projekte"); tap(compose.onAllNodes(hasText("Zeit erfassen"), useUnmergedTree = true)[0])
        compose.waitUntil(UI_TIMEOUT_MS) { there("Weiter bearbeiten") || there("Projekt *") }
    }
    private fun noProject() { repeat(10) { Thread.sleep(50); compose.waitForIdle() }; assertTrue("a project was selected by itself", there("Projekt auswählen")) }
    private fun newProject() { scrollTo(text("Projekt auswählen")); tap(text("Projekt auswählen")); waitForText("+ Neues Projekt"); tap(text("+ Neues Projekt")); waitForText("Name des Projekts *") }
    private fun back() { val all = compose.onAllNodes(hasContentDescription("Zurück")); tap(all[all.fetchSemanticsNodes().size - 1]) }

    @Test fun neverAnotherOne() {
        seedBase(); Unfinished.clearAll(app)
        runBlocking { app.database.projectDao().upsert(Project(name = "TEST Dach")); app.database.projectDao().upsert(Project(name = "TEST Keller")) }
        startApp()
        openEntry(); noProject()
        scrollTo(field("Was wurde gemacht? (optional)")); type(field("Was wurde gemacht? (optional)"), "TEST Latten")
        compose.waitUntil(UI_TIMEOUT_MS) { Unfinished.read(app, "timeentry") != null }
        restartApp()
        openEntry(); tap(text("Weiter bearbeiten")); waitForText("TEST Latten"); noProject()

        newProject(); back(); waitForText("Projekt *"); noProject()
        runBlocking { app.database.projectDao().upsert(Project(name = "TEST Anderswo")) }; noProject()

        newProject(); type(field("Name des Projekts *"), "TEST Carport"); scrollTo(text("Speichern")); tap(text("Speichern"))
        waitForText("Projekt *"); compose.waitUntil(UI_TIMEOUT_MS) { there("TEST Carport") }; assertTrue(!there("Projekt auswählen"))
    }
}
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class OnlyTheNewProjectKontorPhoneTest : OnlyTheNewProject()
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class OnlyTheNewProjectKontorTabletTest : OnlyTheNewProject()
