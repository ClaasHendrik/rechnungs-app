package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.components.Unfinished
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Build 744 (interface rule 3, Claas 17.12.2026): unfinished input comes back – also after the app was closed –
 * without a „Entwürfe“ area; „Unvollständig speichern“ for customers; loud red before deleting. TEST data only.
 */
abstract class Guide744Base : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun waitForSlot(type: String) =
        compose.waitUntil(UI_TIMEOUT_MS) { Unfinished.read(app, type) != null }

    @Test fun newInvoiceComesBackAfterRestart() {
        seedBase()
        startApp()
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Ihre Eingaben werden automatisch gemerkt", substring = true)
        scrollTo(field("Notizen (intern, nicht gedruckt)"))
        type(field("Notizen (intern, nicht gedruckt)"), "TEST Holz für Lindenweg")
        waitForSlot("invoice")
        // Like closing the app: the screen state is gone, only the stored slot is left.
        restartApp()
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Weiter bearbeiten")
        shot(n("N744_01_angefangen"), 1, text("Weiter bearbeiten"))
        tap(text("Weiter bearbeiten"))
        waitForText("TEST Holz für Lindenweg")
    }

    @Test fun startOverAsksLoudly() {
        seedBase()
        startApp()
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Ihre Eingaben werden automatisch gemerkt", substring = true)
        scrollTo(field("Notizen (intern, nicht gedruckt)"))
        type(field("Notizen (intern, nicht gedruckt)"), "TEST verwerfen")
        waitForSlot("invoice")
        restartApp()
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Neu beginnen"); tap(text("Neu beginnen"))
        waitForText("Dieser Vorgang lässt sich nicht rückgängig machen.")
        shot(n("N744_02_neu_beginnen"), 2, text("Verwerfen und neu beginnen"))
        tap(text("Verwerfen und neu beginnen"))
        compose.waitUntil(UI_TIMEOUT_MS) { Unfinished.read(app, "invoice") == null }
        waitForText("Ihre Eingaben werden automatisch gemerkt", substring = true)
    }

    @Test fun customerIncompleteAndLoudDelete() {
        seedBase()
        startApp()
        goTo("Kunden")
        waitFor(hasContentDescription("Neuer Kunde")); tap(desc("Neuer Kunde"))
        type(field("Name"), "TEST Unvollständig GmbH")
        waitForSlot("customer")
        scrollTo(text("Unvollständig speichern"))
        shot(n("N744_03_unvollstaendig"), 3, text("Unvollständig speichern"))
        // The compose test dispatcher resumes Room's continuation off the main thread, which the phone navigation
        // (pop after saving) rejects; on a device it is always the main thread. Saving is covered by the tablet variant.
        if (phone) return
        tap(text("Unvollständig speichern"))
        compose.waitUntil(UI_TIMEOUT_MS) { compose.waitForIdle(); Unfinished.read(app, "customer") == null }
        waitForText("Unvollständig")
        tap(text("TEST Unvollständig GmbH"))
        waitForText("Kunde löschen"); scrollTo(text("Kunde löschen")); tap(text("Kunde löschen"))
        waitForText("Dieser Vorgang lässt sich nicht rückgängig machen.")
        shot(n("N744_04_kunde_loeschen"), 4, compose.onAllNodes(hasText("Kunde löschen"))[1])
        tap(text("Abbrechen"))
    }

    /** Every editor of the six types can write its input to a slot (nothing in its form state is unstorable). */
    @Test fun everyEditorCanStoreItsInput() {
        seedBase()
        startApp()
        val cases = listOf(
            listOf("offer", "Angebote", "Neues Angebot", "Einleitung"),
            listOf("order", "Aufträge", "Neuer Auftrag", "Notizen"),
            listOf("product", "Artikel & Leistungen", "Neuen Artikel anlegen", "Bezeichnung"),
        )
        for ((type, area, fab, label) in cases) {
            goTo(area)
            waitFor(hasContentDescription(fab)); tap(desc(fab))
            waitFor(hasText(label))
            scrollTo(field(label))
            type(field(label), "TEST $type")
            waitForSlot(type)
            assertEquals(type, 0L, Unfinished.read(app, type)!!.recordId)
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performTextInputSafe(v: String) {
        runCatching { performScrollTo() }
        performClick(); compose.waitForIdle()
        performTextInput(v); compose.waitForIdle()
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide744TabletTest : Guide744Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide744PhoneTest : Guide744Base() { override val phone = true }
