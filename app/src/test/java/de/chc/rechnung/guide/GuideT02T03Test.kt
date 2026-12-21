package de.chc.rechnung.guide

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.input.Shortcut
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** T02 „Mit der Tastatur arbeiten“ (0.6.1: Enter / ↑ ↓, lists with the keyboard, focus frame). Steps 1–2 reuse T01_04 / T01_05. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
@OptIn(ExperimentalTestApi::class)
class GuideT02Test : GuideHarness() {

    private fun focused() = compose.onNode(isFocused())
    private fun focusedHas(label: String) = compose.onAllNodes(isFocused() and hasText(label, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun key(k: Key) {
        focused().performKeyInput { pressKey(k) }; compose.waitForIdle()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun t02() {
        seedBase()
        startApp()
        tap(rail("Kunden"))
        waitForText("Kundendatenbank")
        tap(desc("Neuer Kunde"))
        waitFor(hasSetTextAction() and hasText("Name"))
        type(field("Name"), "Übung")
        keyboardMode()

        // 3: Enter → next field ("Straße"); then twice more.
        key(Key.Enter)
        shot("T02_03_enter", 3, focused())
        repeat(2) { key(Key.Enter) }

        // 4: ↑ → one field back.
        key(Key.DirectionUp)
        shot("T02_04_pfeil", 4, focused())

        // 5: ↓ down to "Steuerstatus des Kunden", Enter opens the list, ↓ + Enter chooses.
        repeat(12) { if (!focusedHas("Steuerstatus")) key(Key.DirectionDown) }
        key(Key.Enter)
        waitForText("Unternehmen (Inland)")
        shot("T02_05_liste", 5, focused())
        key(Key.DirectionDown)
        key(Key.Enter)

        // 6: on to "Speichern": the orange frame shows where the keyboard is.
        repeat(8) { if (!focusedHas("Speichern")) { if (focusedHas("Notizen")) key(Key.Tab) else key(Key.DirectionDown) } }
        scrollTo(focused())
        shot("T02_06_rahmen")  // no red ring here: it would cover the orange focus frame

        // 7: ← top left closes the form, nothing saved.
        tap(desc("Zurück"))
        shot("T02_07_zurueck")
    }
}

/** T03 „Einen neuen Kunden anlegen“ (0.6.1: customer number, street + house number, phone +49). Step 2 reuses T01_04. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class GuideT03Test : GuideHarness() {

    @Test
    fun t03() {
        seedBase()
        startApp()
        waitFor(androidx.compose.ui.test.hasContentDescription("Neue Rechnung"))
        shot("T03_01_kunden", 1, rail("Kunden"))
        tap(rail("Kunden"))
        waitForText("Kundendatenbank")
        tap(desc("Neuer Kunde"))
        waitFor(hasSetTextAction() and hasText("Name"))
        waitForText("10007", substring = true)
        shot("T03_03_kundennummer", 3, field("Kundennummer"))

        type(field("Name"), "TEST Maria Beispiel")
        shot("T03_04_name", 4, field("Name"))
        type(field("Straße"), "Hauptstraße")
        type(field("Nr."), "1")
        shot("T03_05_strasse", 5, field("Straße"), field("Nr."), field("Zusatz"))
        type(field("PLZ"), "67471")
        type(field("Ort"), "Elmstein")
        shot("T03_06_plz_ort", 6, field("PLZ"), field("Ort"))
        type(field("Telefon"), "0123 456789")
        waitForText("+49 123 456789", substring = true)
        shot("T03_07_telefon", 7, field("Telefon"))
        scrollTo(text("Speichern"))
        shot("T03_08_speichern", 8, text("Speichern"))
        tap(text("Speichern"))

        // Result: the customer is in the list, with number.
        waitForText("Nr. 10007", substring = true)
        shot("T03_09_ergebnis", null, compose.onAllNodes(hasText("TEST Maria Beispiel") and hasClickAction())[0])
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class GuideT03TestPhone : GuideT03Test() { override val phonePrefix = true }
