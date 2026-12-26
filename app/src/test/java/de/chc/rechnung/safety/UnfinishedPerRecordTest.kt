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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.DraftBaseline
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.components.rememberDraftDiscard
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Unfinished input is kept once per record: input for one never replaces, hides or removes input for another. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class UnfinishedPerRecordTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val dir get() = File(app.filesDir, "unfinished").apply { mkdirs() }
    private fun resource(name: String) = javaClass.getResourceAsStream("/unfinished771/$name")!!.readBytes()

    @Before @After fun clear() = Unfinished.clearAll(app)

    // ---- a small form; every open() is a new visit, as after the app was ended
    private var shown by mutableStateOf<Triple<String, Long, Int>?>(null)
    private var editable = true
    private var visits = 0
    private var started = false
    @Composable private fun Form() {
        var loaded by retain(id = "TEST.Form.loaded") { mutableStateOf(false) }
        var text by retain(id = "TEST.Form.text") { mutableStateOf("") }
        val saved = rememberDraftDiscard()
        LaunchedEffect(Unit) { loaded = true }
        DraftBaseline(loaded)
        Column { OutlinedTextField(text, { text = it }, label = { Text("Feld") }); TextButton({ saved() }) { Text("Speichern") } }
    }
    private fun open(id: Long, type: String = "order") {
        shown = Triple(type, id, ++visits)
        if (!started) { started = true; compose.setContent { RechnungTheme { shown?.let { s -> key(s) {
            DraftScope(persistAs = s.first, recordId = s.second, storeKey = "visit${s.third}", stillEditable = { editable }) { Form() }
        } } } } }
        compose.waitUntil(30_000) { asked() || field() }
    }
    private fun leave() { shown = null; compose.waitForIdle() }
    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun asked() = there("Weiter bearbeiten")
    private fun field() = compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
    private fun type(t: String) { compose.onNode(hasSetTextAction()).performTextReplacement(t); compose.waitForIdle() }
    private fun tap(t: String) { compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun resumed(t: String) { tap("Weiter bearbeiten"); compose.onNode(hasSetTextAction()).assert(hasText(t)) }

    @Test fun twoOrdersAndANewOneWaitSideBySide() {
        for ((id, t) in listOf(5L to "TEST fünf", 6L to "TEST sechs", 0L to "TEST neu")) { open(id); type(t); leave() }
        open(5); assertTrue(asked()); resumed("TEST fünf"); tap("Speichern"); leave()
        open(6); assertTrue("the other one is still there", asked()); resumed("TEST sechs"); leave()
        open(0); assertTrue(asked()); resumed("TEST neu"); leave()
        open(5); assertTrue("saved: no question", !asked())
    }

    @Test fun anotherFormTypeWithTheSameNumberIsAnotherRecord() {
        open(5); type("TEST Auftrag"); leave()
        open(5, "offer"); assertTrue(!asked()); type("TEST Angebot"); tap("Speichern"); leave()
        open(5); resumed("TEST Auftrag")
    }

    @Test fun everyKeptInputOfTheSameFormCanBeReached() {
        open(0); type("TEST eins"); leave()
        // Not saved after its page was left, twice: these have files of their own.
        val one = Unfinished.read(app, "order")!!
        open(0); resumed("TEST eins"); type("TEST zwei"); leave()
        Unfinished.keepRefused(app, Unfinished.Slot("order", 0, one.savedAt - 60_000, one.payload))
        open(0); assertTrue(there("Weitere nicht gespeicherte Eingaben: 1"))
        tap("Die nächste ansehen"); resumed("TEST eins"); leave()
        open(0); assertTrue("nothing was lost", there("Weitere nicht gespeicherte Eingaben: 1"))
        val texts = mutableSetOf<String>()
        for (next in listOf(false, true)) {
            leave(); open(0); if (next) tap("Die nächste ansehen"); tap("Weiter bearbeiten")
            for (t in listOf("TEST eins", "TEST zwei")) if (there(t)) texts += t
        }
        assertEquals(setOf("TEST eins", "TEST zwei"), texts)
    }

    @Test fun inputForARecordThatCannotBeChangedNowIsNotThrownAway() {
        open(5); type("TEST fünf"); leave()
        editable = false; open(5); assertTrue(!asked()); leave()
        editable = true; open(5); assertTrue("still there", asked()); resumed("TEST fünf")
    }

    @Test fun newInputDoesNotReplaceInputThatWasNotOffered() {
        open(5); type("TEST alt"); leave()
        editable = false; open(5); type("TEST neuer"); leave(); editable = true
        open(5); assertTrue(there("Weitere nicht gespeicherte Eingaben: 1")); resumed("TEST neuer"); tap("Speichern"); leave()
        open(5); resumed("TEST alt")
    }

    // ---- files written by the code of 771
    @Test fun filesOf771AreTakenOverUnchanged() {
        dir.resolve("order.bin").writeBytes(resource("order-902.bin"))
        dir.resolve("invoice.bin").writeBytes(resource("invoice-new.bin"))
        dir.resolve("invoice.0.1798240477841.refused").writeBytes(resource("invoice.0.1798240477841.refused"))
        assertEquals(902L, Unfinished.read(app, "order")!!.recordId)
        assertEquals(0L, Unfinished.read(app, "invoice")!!.recordId)
        val files = dir.listFiles()!!
        assertEquals("nothing lost, nothing doubled", 3, files.size)
        assertArrayEquals(resource("order-902.bin"), files.single { it.name.startsWith("order.") }.readBytes())
        // Input for another order no longer replaces it.
        open(5); type("TEST fünf"); leave()
        open(902); assertTrue(asked()); leave()
        open(0, "invoice"); assertTrue(asked()); assertTrue(there("Weitere nicht gespeicherte Eingaben: 1"))
    }

    @Test fun aFileOf771NeverReplacesNewerInput() {
        open(902); type("TEST neu"); leave()
        dir.resolve("order.bin").writeBytes(resource("order-902.bin")) // as from a backup of 771
        open(902); assertTrue(there("Weitere nicht gespeicherte Eingaben: 1")); assertEquals(2, dir.listFiles()!!.size)
    }

    @Test fun aFileThatCannotBeReadStays() {
        dir.resolve("order.bin").writeBytes(byteArrayOf(1, 2, 3))
        open(0); assertTrue(!asked()); type("TEST neu"); tap("Speichern"); leave()
        assertArrayEquals(byteArrayOf(1, 2, 3), dir.resolve("order.bin").readBytes())
    }
}
