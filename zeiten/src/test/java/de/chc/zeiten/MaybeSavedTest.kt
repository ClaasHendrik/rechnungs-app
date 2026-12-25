package de.chc.zeiten

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** New hours or a new project were sent and no answer came: the page says that they may be stored. Not when Kontor refused or is not there. TEST data only. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class MaybeSavedTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val sentence = "Vielleicht ist der Eintrag schon gespeichert. Bitte sehen Sie in der Liste nach."
    private val visit = mutableIntStateOf(0)

    @Before fun setUp() { kontor = FakeKontor(app) { _, _ -> C.bundle("[]") }.install() }
    @After fun reset() = kontor.uninstall()

    private fun answers(op: String, with: () -> android.os.Bundle?): () -> Unit {
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == op) { real(m, a, e); with() } else real(m, a, e) }
        return { app.database.call = real }
    }
    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(t: String) = compose.waitUntil(30_000) { compose.waitForIdle(); there(t) }
    private fun save() = compose.onNodeWithText("Speichern").performScrollTo().performClick()
    private fun hours() {
        waitFor("Nur Dauer"); compose.onNodeWithText("Nur Dauer").performScrollTo().performClick()
        compose.onNode(hasText("Dauer") and hasSetTextAction()).performScrollTo().performTextInput("2")
        compose.onNode(hasText("Stundensatz netto *") and hasSetTextAction()).performScrollTo().performTextReplacement("45")
    }
    private fun picture(name: String) {
        compose.onNode(hasText(sentence, substring = true)).performScrollTo(); compose.waitForIdle()
        captureScreenRoboImage(File("build/look/maybe_saved/$name.png").apply { parentFile!!.mkdirs() }, RoborazziOptions())
    }

    private fun hoursAnswerLost(name: String) {
        val pid = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach")) }
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { key(visit.intValue) { TimeEntryEditorScreen(0, pid, {}, {}) } } } }
        hours(); answers(C.ENTRIES_UPSERT_ALL) { null }; save()
        waitFor(sentence); assertEquals("after the sentence that was there before", true, there("${C.NO_KONTOR} $sentence")); picture(name)
    }
    @Test fun hoursPhone() = hoursAnswerLost("phone")
    @Test @Config(fontScale = 2f) fun hoursLargeText() = hoursAnswerLost("phone_text2")

    @Test fun refusedOrNoKontorSaysNothingOfIt() {
        val pid = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach")) }
        compose.setContent { RechnungTheme { TimeEntryEditorScreen(0, pid, {}, {}) } }
        hours(); val back = answers(C.ENTRIES_UPSERT_ALL) { C.bundle(JSONObject().put("error", "Das ist gesperrt.").toString()) }; save()
        waitFor("Das ist gesperrt."); assertEquals(false, there(sentence)); back()
        app.database.call = { _, _, _ -> throw de.chc.rechnung.data.KontorRefused(C.NO_KONTOR) } // Kontor is not installed: nothing was sent
        save(); waitFor(C.NO_KONTOR); assertEquals(false, there(sentence))
    }

    @Test fun aNewProject() {
        compose.setContent { RechnungTheme { ProjectEditorScreen(0, {}, {}) } }
        waitFor("Name des Projekts *"); compose.onNode(hasText("Name des Projekts *") and hasSetTextAction()).performScrollTo().performTextInput("TEST Neu")
        answers(C.PROJECT_UPSERT) { null }; save(); waitFor(sentence)
    }
}
