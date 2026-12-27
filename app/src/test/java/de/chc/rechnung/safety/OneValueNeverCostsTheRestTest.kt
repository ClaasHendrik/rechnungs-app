package de.chc.rechnung.safety

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import de.chc.rechnung.belege.text.DocumentTextSuggestions
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.DraftBaseline
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.DraftStore
import de.chc.rechnung.ui.components.LocalDraftStore
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private class NotStorable
private class HoldsOne(@Suppress("unused") val inside: NotStorable = NotStorable()) : java.io.Serializable

/**
 * One value of a form that can't be written or read never costs what was typed in the other fields. The rest comes back, and
 * the page says that something is missing. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OneValueNeverCostsTheRestTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private var visit by mutableIntStateOf(1)
    private var store: DraftStore? = null
    private val missing = "Einzelne Angaben konnten nicht gemerkt werden. Bitte prüfen Sie alle Felder."

    @Before @After fun clear() = Unfinished.clearAll(app)

    private fun show(type: String, form: @Composable () -> Unit) {
        compose.setContent { RechnungTheme { key(visit) { if (visit > 0) DraftScope(persistAs = type, storeKey = "visit$visit") {
            store = LocalDraftStore.current; form()
        } } } }
    }
    private fun leave() { visit = 0; compose.waitForIdle() }
    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun type(label: String, t: String) {
        compose.waitUntil(30_000) { there(label) }
        compose.onNode(hasSetTextAction() and hasText(label)).let { runCatching { it.performScrollTo() }; it.performTextReplacement(t) }
        compose.waitForIdle()
    }

    /** A PDF was chosen for a new receipt; the card with what was read from it is still showing. */
    @Test fun typedWhileTheSuggestionOfAPdfIsShown() {
        show("expense") { ExpenseEditorScreen(0L, onDone = {}) }
        compose.waitUntil(30_000) { there("Lieferant / Geschäft") }
        val key = store!!.named.entries.single { it.value.endsWith(".suggestion") }.key
        @Suppress("UNCHECKED_CAST")
        compose.runOnUiThread { (store!!.values[key] as MutableState<Any?>).value = DocumentTextSuggestions.Suggestion() }
        type("Lieferant / Geschäft", "TEST Baumarkt"); leave()
        visit = 2; compose.waitUntil(30_000) { there("Weiter bearbeiten") || there("Lieferant / Geschäft") }
        assertTrue("typed input is lost", there("Weiter bearbeiten"))
        assertTrue("the suggestion is no input: nothing is missing", !there(missing))
        compose.onNodeWithText("Weiter bearbeiten").performClick()
        compose.waitUntil(30_000) { there("TEST Baumarkt") }
    }

    @Composable private fun Form(other: Any?) {
        var loaded by retain(id = "TEST.Form.loaded") { mutableStateOf(false) }
        var text by retain(id = "TEST.Form.text") { mutableStateOf("") }
        var more by retain(id = "TEST.Form.more") { mutableStateOf<Any?>(null) }
        LaunchedEffect(Unit) { loaded = true }
        DraftBaseline(loaded)
        LaunchedEffect(text) { if (text.isNotEmpty()) more = other }
        Column { OutlinedTextField(text, { text = it }, label = { Text("Feld") }) }
    }
    private fun theTextComesBack(other: Any) {
        show("order") { Form(other) }
        type("Feld", "TEST getippt"); leave()
        visit = 2; compose.waitUntil(30_000) { there("Weiter bearbeiten") || there("Feld") }
        assertTrue("typed input is lost", there("Weiter bearbeiten")); assertTrue("not said", there(missing))
        compose.onNodeWithText("Weiter bearbeiten").performClick()
        compose.onNode(hasSetTextAction()).assert(hasText("TEST getippt"))
        // Left again without a change: still the same one.
        leave(); visit = 3; compose.waitUntil(30_000) { there("Weiter bearbeiten") }
        assertEquals(1, Unfinished.list(app, "order").size)
    }

    @Test fun aValueThatCannotBeWritten() = theTextComesBack(NotStorable())
    @Test fun aValueWithSomethingInsideThatCannotBeWritten() = theTextComesBack(HoldsOne())
    @Test fun aListWithSomethingInsideThatCannotBeWritten() = theTextComesBack(listOf(NotStorable()))
    /** Written without a complaint, refused when it is read; the same as a class that has changed with an update. */
    @Test fun aValueThatCannotBeRead() = theTextComesBack(java.io.File("TEST"))
}
