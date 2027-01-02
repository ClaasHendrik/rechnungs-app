package de.chc.rechnung.safety

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.*
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 773, second check: what a page that stays open does after a save, and two questions in a row. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FormChangesAfterSaveTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val parts = listOf(part("a"), part("b"), part("free", null))
    private fun part(key: String, group: String? = "g") = FormPart<Map<String, String>>(key, "TEST $key", { it.getValue(key) }, { it.getValue(key) }, group) { into, from -> into + (key to from.getValue(key)) }
    private fun of(a: String, b: String, free: String = "0") = mapOf("a" to a, "b" to b, "free" to free)
    private fun merge(from: Map<String, String>, mine: Map<String, String>, now: Map<String, String>, answers: Map<String, ClashAnswer> = emptyMap()) = parts.merge(FormStart(from, from), mine, now, answers)
    private fun keys(m: Merged<*>) = m.clashes.map { it.key }

    @Test fun partsThatBelongTogetherAreAsked() {
        assertEquals(listOf("a", "b"), keys(merge(of("1", "1"), of("2", "1"), of("1", "2"))))
        assertEquals("only one side changed them", of("2", "2"), merge(of("1", "1"), of("2", "2"), of("1", "1")).also { assertTrue(it.clashes.isEmpty()) }.record)
        assertEquals("nothing to do with each other", of("2", "1", "9"), merge(of("1", "1"), of("2", "1"), of("1", "1", "9")).also { assertTrue(it.clashes.isEmpty()) }.record)
    }
    @Test fun anAnswerCountsOnlyForBothValuesSeen() {
        val a = mapOf("free" to ClashAnswer("2", false, "3"))
        assertEquals("2", merge(of("1", "1", "1"), of("1", "1", "3"), of("1", "1", "2"), a).record["free"])
        assertEquals(listOf("free"), keys(merge(of("1", "1", "1"), of("1", "1", "4"), of("1", "1", "2"), a)))
        assertEquals(listOf("free"), keys(merge(of("1", "1", "1"), of("1", "1", "3"), of("1", "1", "5"), a)))
    }

    private lateinit var changes: FormChanges
    private var typed: MutableState<String>? = null
    private fun page() {
        compose.setContent { RechnungTheme { DraftScope(persistAs = "order", recordId = 4711L, storeKey = "TEST") {
            typed = retain(id = "TestPage.typed") { mutableStateOf("TEST alt") }
            changes = rememberFormChanges("TestPage"); DraftBaseline(true); changes.Question(); Text("TEST Seite")
        } } }
        compose.waitForIdle()
    }
    /** The saved record was offered again as unfinished, and continuing it wrote over the stored one. */
    @Test fun aSavedRecordIsNotOfferedAgain() {
        page(); compose.runOnIdle { typed!!.value = "TEST neu" }; compose.waitForIdle()
        compose.runOnIdle { assertFalse(changes.saved(mapOf("n" to "TEST neu"), mapOf("n" to "TEST neu"), true) {}) }
        compose.mainClock.advanceTimeBy(5_000); compose.waitForIdle(); Thread.sleep(300)
        assertEquals(0, Unfinished.list(app, "order", 4711L).size)
    }
    /** A value the form can't show exactly „came from elsewhere“ for ever. */
    @Test fun whatTheFormShowsAsBeforeIsNothingNew() {
        page()
        compose.runOnIdle {
            val shown = mapOf("price" to "1,2346"); val stored = mapOf("price" to "1,23456")
            assertFalse(changes.saved(shown, stored, true) { changes.begin(stored, shown) })
            assertTrue("really another one", changes.saved(shown, mapOf("price" to "5"), true) { changes.begin(mapOf("price" to "5"), mapOf("price" to "5")) })
        }
    }
    /** Two questions in a row: the first answer is not forgotten. */
    @Test fun earlierAnswersStay() {
        page(); var saves = 0
        listOf("a", "b").forEach { k ->
            compose.runOnIdle { changes.ask(NeedsAnswer(listOf(Clash(k, "TEST $k", "1", "2", "1", "2")))) { saves++ } }; compose.waitForIdle()
            compose.onNode(hasText("Ihre Eingabe: 2", true)).performClick(); compose.waitForIdle(); compose.onNode(hasText("Speichern")).performClick(); compose.waitForIdle()
        }
        assertEquals(2, saves); assertEquals(setOf("a", "b"), changes.answers.keys)
    }
}
