package de.chc.zeiten

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.Unfinished
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Zeiten app: a form that was only looked at, or where the input was removed again, is no unfinished input; what was typed is
 * offered. The counterpart in Kontor is UntouchedFormsTest. TEST data only.
 */
abstract class UntouchedForms(private val kleinunternehmer: Boolean) {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Before fun kontorThere() {
        Unfinished.clearAll(app)
        runBlocking { app.settingsRepository.setKleinunternehmer(kleinunternehmer) }
        val kontor = FakeKontor(app).install()
        runBlocking { kontor.db.projectDao().upsert(de.chc.rechnung.zeiten.Project(name = "TEST Dach")) }
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        KontorConnection.retry()
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry(); Unfinished.clearAll(app) }

    /** Form type to its button on the first page and a field for text. */
    private val ways = mapOf("project" to ("Neues Projekt" to "Name des Projekts *"), "timeentry" to ("Zeit erfassen" to "Was wurde gemacht? (optional)"))

    private fun there(m: androidx.compose.ui.test.SemanticsMatcher) = compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun asked() = there(hasText("Weiter bearbeiten"))
    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))
    private fun open(w: Pair<String, String>) {
        compose.waitUntil(30_000) { there(hasText(w.first)) }
        compose.onAllNodes(hasText(w.first), useUnmergedTree = true)[0].performClick()
        compose.waitUntil(30_000) { asked() || compose.onAllNodes(hasSetTextAction() and hasText(w.second)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }
    private fun type(w: Pair<String, String>, text: String) { field(w.second).performScrollTo().performTextReplacement(text); compose.waitForIdle() }
    private fun leave() { compose.onNode(hasContentDescription("Zurück")).performClick(); compose.waitForIdle() }

    @Test fun onlyWhatWasTypedIsAskedFor() {
        val wrong = mutableListOf<String>()
        for ((type, w) in ways) {
            Unfinished.clearAll(app)
            open(w); leave()
            open(w); if (asked()) wrong += "$type: asked although nothing was entered"
            leave(); Unfinished.clearAll(app)
            open(w); type(w, "TEST Eingabe"); compose.mainClock.advanceTimeBy(2200); type(w, ""); leave()
            open(w); if (asked()) wrong += "$type: asked although the input was removed again"
            leave(); Unfinished.clearAll(app)
            open(w); type(w, "TEST Eingabe"); leave()
            open(w); if (!asked()) wrong += "$type: typed input is not offered"
            leave()
        }
        assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty())
    }
}

@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class UntouchedFormsPhoneTest : UntouchedForms(kleinunternehmer = true)
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class UntouchedFormsVatPhoneTest : UntouchedForms(kleinunternehmer = false)
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class UntouchedFormsTabletTest : UntouchedForms(kleinunternehmer = true)
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class UntouchedFormsVatTabletTest : UntouchedForms(kleinunternehmer = false)
