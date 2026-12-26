package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.input.Shortcut
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Aufträge end to end in the real app (tablet): create, confirm (auto-draft invoice), tap through to it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class OrderUiTest : GuideHarness() {

    @Test
    fun createConfirmAndOpenTheLinkedInvoice() {
        seedBase()
        runBlocking { GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Aufträge")
        waitFor(hasContentDescription("Neuer Auftrag"))
        shot("ORDER_01_liste", null, desc("Neuer Auftrag"))
        tap(desc("Neuer Auftrag"))

        waitFor(hasText("Kunde"))
        tap(compose.onAllNodes(hasText("Kunde") and hasClickAction())[0])
        waitForText("TEST Maria Beispiel")
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1] })

        scrollTo(text("Aus Katalog"))
        tap(text("Aus Katalog"))
        waitForText("Artikel wählen")
        compose.onAllNodes(hasText("Buche · ofenfertig", substring = true) and hasClickAction())[0].let { scrollTo(it); tap(it) }

        scrollTo(text("Speichern"))
        shot("ORDER_02_entwurf", null, text("Gesamt:", substring = true), text("Speichern"))
        // Ctrl+S saves without closing the editor (unlike the "Speichern" button, which also
        // calls onDone()) — keeps the order's own stage switches reachable right away.
        shortcut(Shortcut.SAVE)

        waitForText("Status")
        scrollTo(text("Bestätigt (festschreiben)"))
        // The switch is a sibling of the "Bestätigt" label, not merged with it; match by
        // vertical position (same StageRow) rather than by index, which shifts if content above changes.
        val bestaetigtY = text("Bestätigt (festschreiben)").fetchSemanticsNode().boundsInWindow.center.y
        val toggles = compose.onAllNodes(isToggleable())
        val bestaetigtSwitchIndex = toggles.fetchSemanticsNodes().indexOfFirst { kotlin.math.abs(it.boundsInWindow.center.y - bestaetigtY) < 40f }
        tap(toggles[bestaetigtSwitchIndex])
        // 0.9.4: confirming fixes the order — a dialog explains it first.
        waitForText("Festschreiben")
        tap(text("Festschreiben"))
        waitForText("Entwurfsrechnung wurde erstellt", substring = true)
        waitForText("Stornieren und als neuen Auftrag kopieren")
        scrollTo(text("Rechnung öffnen"))
        shot("ORDER_03_bestaetigt", null, text("Rechnung öffnen"))
        tap(text("Rechnung öffnen"))

        // 772: without a number it opens in the editor, where it can be finished (before: the preview, where it cannot).
        waitForText("Rechnung abschließen", substring = true)
        shot("ORDER_04_rechnung")
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OrderUiTestPhone : OrderUiTest() { override val phonePrefix = true }
