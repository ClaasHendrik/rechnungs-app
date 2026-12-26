package de.chc.rechnung.guide

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Product
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A form that was only looked at is no unfinished input: open a new one, enter nothing, leave, open it again – no question.
 * The same when something was typed and removed again. What was really typed is still offered. Every form type of
 * [Unfinished.TYPES], opened the way a user opens it. TEST data only.
 */
abstract class UntouchedForms(private val kleinunternehmer: Boolean) : GuideHarness() {
    override val zeitenModule = true

    /** Where the form is opened, its button, its title, and a field for text. */
    private class Way(val page: String, val button: String, val title: String, val field: String)
    private val ways = mapOf(
        "invoice" to Way("Rechnungen", "Neue Rechnung", "Neue Rechnung", "Notizen (intern, nicht gedruckt)"),
        "offer" to Way("Angebote", "Neues Angebot", "Neues Angebot", "Bedingungen / Hinweise"),
        "order" to Way("Aufträge", "Neuer Auftrag", "Neuer Auftrag", "Notizen"),
        "customer" to Way("Kunden", "Neuer Kunde", "Neuer Kunde", "Name"),
        "product" to Way("Artikel & Leistungen", "Neuen Artikel anlegen", "Neuer Artikel", "Bezeichnung"),
        "expense" to Way("Belege & Ausgaben", "Beleg erfassen", "Beleg erfassen", "Lieferant / Geschäft"),
        "project" to Way("Zeiten & Projekte", "Neues Projekt", "Neues Projekt", "Name des Projekts *"),
        "timeentry" to Way("Zeiten & Projekte", "Zeit erfassen", "Zeit erfassen", "Was wurde gemacht? (optional)"),
    )

    private fun open(w: Way) {
        goTo(w.page)
        val button = hasContentDescription(w.button) or hasText(w.button)
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(button, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onAllNodes(button, useUnmergedTree = true)[0]
        scrollTo(node); tap(node)
        compose.waitUntil(UI_TIMEOUT_MS) { asked() || typed(w) }
        compose.waitForIdle()
    }
    private fun asked() = compose.onAllNodes(hasText("Weiter bearbeiten")).fetchSemanticsNodes().isNotEmpty()
    private fun input(w: Way) = hasSetTextAction() and hasText(w.field)
    private fun typed(w: Way) = compose.onAllNodes(input(w)).fetchSemanticsNodes().isNotEmpty()

    private fun kept(w: Way) = compose.onAllNodes(input(w))[0].fetchSemanticsNode().config
        .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText)?.text == "TEST Eingabe"

    /** „Zurück“ of the form; beside it on a tablet the list has one of its own. */
    private fun leave() {
        val all = compose.onAllNodes(hasContentDescription("Zurück"))
        val nodes = all.fetchSemanticsNodes()
        tap(all[nodes.indices.maxBy { nodes[it].positionInRoot.x }])
        compose.waitForIdle()
    }

    @Test fun onlyWhatWasTypedIsAskedFor() {
        assertEquals("every form type has its way here", Unfinished.TYPES.keys, ways.keys)
        seedBase()
        runBlocking {
            val s = app.settingsRepository
            s.save(s.settingsFlow.first().copy(isKleinunternehmer = kleinunternehmer))
            app.database.productDao().upsert(Product(name = "TEST Geselle", unit = "Stunde", defaultUnitPriceNet = 55.0, catalogGroup = "Arbeitszeit"))
            Zeiten.saveProject(app, Project(name = "TEST Werkstatt (intern)"))
        }
        startApp()
        val wrong = mutableListOf<String>()
        for ((type, w) in ways) {
            Unfinished.clearAll(app)
            open(w); leave()
            open(w); if (asked()) wrong += "$type: asked although nothing was entered"
            leave(); Unfinished.clearAll(app)

            open(w)
            compose.onAllNodes(input(w))[0].let { scrollTo(it); it.performTextReplacement("TEST Eingabe") }
            compose.waitForIdle(); compose.mainClock.advanceTimeBy(2200); compose.waitForIdle()
            compose.onAllNodes(input(w))[0].performTextReplacement("")
            compose.waitForIdle(); leave()
            open(w); if (asked()) wrong += "$type: asked although the input was removed again"
            leave(); Unfinished.clearAll(app)

            open(w)
            compose.onAllNodes(input(w))[0].let { scrollTo(it); it.performTextReplacement("TEST Eingabe") }
            compose.waitForIdle(); leave()
            open(w); // The customer form in the two-pane view still holds it and shows it at once.
            if (!asked() && !kept(w)) wrong += "$type: typed input is lost"
            leave()
        }
        assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty())
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class UntouchedFormsPhoneTest : UntouchedForms(kleinunternehmer = true)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class UntouchedFormsVatPhoneTest : UntouchedForms(kleinunternehmer = false)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class UntouchedFormsTabletTest : UntouchedForms(kleinunternehmer = true)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class UntouchedFormsVatTabletTest : UntouchedForms(kleinunternehmer = false)
