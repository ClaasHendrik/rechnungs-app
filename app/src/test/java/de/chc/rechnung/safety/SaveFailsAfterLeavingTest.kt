package de.chc.rechnung.safety

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.DraftBaseline
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.components.rememberOneSave
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.io.File

/** A save fails after its page was left: the input is kept with the time of leaving, and what the user reads is true. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SaveFailsAfterLeavingTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val dir get() = File(app.filesDir, "unfinished")
    private val refused = "Nicht gespeichert: Beleg."
    private val still = "$refused Ihre Eingaben sind noch da, wenn Sie das Formular wieder öffnen."
    @Before @After fun clear() { if (dir.isFile) dir.delete(); Unfinished.clearAll(app) }

    private var visit by mutableStateOf<Int?>(null); private var visits = 0
    private var saving = CompletableDeferred<Long>()
    @Composable private fun Form() {
        var loaded by retain(id = "TEST.Form.loaded") { mutableStateOf(false) }
        var text by retain(id = "TEST.Form.text") { mutableStateOf("") }
        val save = rememberOneSave<Long>("TEST.Form", onSaved = {}, onError = {}, onBack = { visit = null })
        LaunchedEffect(Unit) { loaded = true }
        DraftBaseline(loaded)
        Column { OutlinedTextField(text, { text = it }, label = { Text("Feld") })
            TextButton({ save.start { saving.await() } }) { Text("Speichern") }; TextButton({ save.leave(); visit = null }) { Text("Zurück") } }
    }
    private fun open() {
        if (visits++ == 0) compose.setContent { RechnungTheme { visit?.let { n -> key(n) { DraftScope(persistAs = "expense", recordId = 5, storeKey = "v$n") { Form() } } } } }
        visit = visits; compose.waitForIdle()
    }
    private fun type(t: String) { compose.onNode(hasSetTextAction()).performTextReplacement(t); compose.waitForIdle() }
    private fun tap(t: String) { compose.onNodeWithText(t).performClick(); compose.waitForIdle() }
    private fun fails(e: Exception = IllegalStateException("TEST")) { saving.completeExceptionally(e); repeat(10) { Thread.sleep(30); compose.waitForIdle() } }
    /** No file can be written, as with a full storage. */
    private fun full() { dir.deleteRecursively(); dir.writeText("TEST") }

    @Test fun keptAndSaid() {
        open(); type("TEST getippt"); tap("Speichern"); tap("Zurück"); fails()
        assertEquals(still, ShadowToast.getTextOfLatestToast()); assertEquals(1, Unfinished.offered(app, "expense", 5).size)
    }
    @Test fun storageFullAfterBack() {
        open(); type("TEST getippt"); tap("Speichern"); tap("Zurück"); full(); fails()
        assertEquals(refused, ShadowToast.getTextOfLatestToast())
    }
    /** Left in another way than „Zurück“, e.g. by another tab: the page itself puts the input aside, or can't. */
    @Test fun storageFullAfterAnotherTab() {
        open(); type("TEST getippt"); tap("Speichern"); full(); visit = null; compose.waitForIdle(); fails()
        assertEquals(refused, ShadowToast.getTextOfLatestToast())
    }
    @Test fun keptAfterAnotherTab() {
        open(); type("TEST getippt"); tap("Speichern"); visit = null; compose.waitForIdle(); fails()
        assertEquals(still, ShadowToast.getTextOfLatestToast()); assertEquals(1, Unfinished.offered(app, "expense", 5).size)
    }
    /** The record is deleted or finished meanwhile: the form does not come back with this input, so nobody says so. */
    @Test fun nothingPromisedForARecordThatIsGone() {
        class Gone : IllegalStateException("TEST"), de.chc.rechnung.ui.components.NotOfferedAgain
        open(); type("TEST getippt"); tap("Speichern"); tap("Zurück"); fails(Gone())
        assertEquals(refused, ShadowToast.getTextOfLatestToast())
    }
    /** What was typed later is the newer input, although the save before it fails after that. */
    @Test fun theNewerInputComesFirst() {
        open(); type("TEST alt"); tap("Speichern"); tap("Zurück"); Thread.sleep(20)
        open(); type("TEST neuer"); visit = null; compose.waitForIdle(); Thread.sleep(20); fails()
        assertEquals(2, Unfinished.offered(app, "expense", 5).size)
        open(); tap("Weiter bearbeiten"); compose.onNode(hasSetTextAction()).assert(hasText("TEST neuer"))
    }
}
