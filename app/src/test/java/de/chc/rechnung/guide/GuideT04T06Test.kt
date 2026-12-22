package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextClearance
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The clickable row of an invoice/customer whose texts contain [name]. */
private fun GuideHarness.row(name: String) =
    compose.onAllNodes(hasText(name, substring = true) and hasClickAction())[0]

/** T04 „Eine Rechnung schreiben (als Entwurf)“. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class GuideT04Test : GuideHarness() {

    @Test
    fun t04() {
        seedBase()
        runBlocking { GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        shot("T04_01_rechnungen", 1, rail("Rechnungen"))
        shot("T04_02_plus", 2, desc("Neue Rechnung"))
        tap(desc("Neue Rechnung"))

        // 3: customer field → list → TEST Maria Beispiel.
        waitFor(hasText("Kunde"))
        tap(compose.onAllNodes(hasText("Kunde") and hasClickAction())[0])
        waitForText("TEST Maria Beispiel")
        shot("T04_03_kunde", 3, compose.onAllNodes(hasText("TEST Maria Beispiel") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1] })
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1] })

        // 4: template field stays as it is.
        shot("T04_04_vordruck", 4, compose.onAllNodes(hasText("Vordruck / Layout"))[0])

        // 5: + Aus Katalog.
        scrollTo(text("Aus Katalog"))
        shot("T04_05_aus_katalog", 5, text("Aus Katalog"))
        tap(text("Aus Katalog"))

        // 6: product list.
        waitForText("Artikel wählen")
        val buche = compose.onAllNodes(hasText("Buche · ofenfertig", substring = true) and hasClickAction())[0]
        scrollTo(buche) // 0.8.1: picker rows are taller (price line), so the row may start below the fold
        shot("T04_06_produkt", 6, buche)
        tap(buche)

        // 7: quantity 2 — tapping the field selects the 1, typing 2 replaces it.
        val menge = field("Menge")
        scrollTo(desc("Position entfernen"))
        tap(menge)
        shot("T04_07a_menge_markiert", 7, menge)
        type(menge, "2")
        shot("T04_07_menge", 7, field("Menge"))

        // 8: total + tax line (§ 19).
        val gesamt = text("Gesamt:", substring = true)
        scrollTo(text("Rechnung abschließen (Nummer vergeben)"))
        shot("T04_08_gesamt", 8, gesamt, text("Kleinunternehmer nach § 19 UStG", substring = true))

        // 9 (744, rule 3): no draft button any more – the input is kept automatically until the invoice is finished.
        scrollTo(text("Rechnung abschließen (Nummer vergeben)"))
        shot("T04_09_automatisch_gemerkt", 9, text("Ihre Eingaben werden automatisch gemerkt", substring = true))
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { de.chc.rechnung.ui.components.Unfinished.read(app, "invoice") != null }
    }
}

/** T05 „Rechnung abschließen und als PDF speichern“ (no printer yet). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class GuideT05Test : GuideHarness() {

    @Test
    fun t05() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            GuideSeed.draft(app, c, qty = 2.0)
        }
        startApp()
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        Thread.sleep(300); compose.waitForIdle()
        shot("T05_01_entwurf", 1, row("TEST Maria Beispiel"))
        tap(row("TEST Maria Beispiel"))

        // 2: check customer, quantity, amount.
        waitForText("Änderungen speichern (noch keine Nummer)")
        scrollTo(text("Änderungen speichern (noch keine Nummer)"))
        shot("T05_02_pruefen", 2, text("Gesamt:", substring = true))

        // 3: finalize.
        scrollTo(text("Rechnung löschen"))
        shot("T05_03_abschliessen", 3, text("Rechnung abschließen (Nummer vergeben)"))
        tap(text("Rechnung abschließen (Nummer vergeben)"))

        // 4: dialog with number + date.
        waitForText("Rechnung abschließen?")
        Thread.sleep(200); compose.waitForIdle()
        shot("T05_04_dialog", 4, text("Abschließen"))
        tap(text("Abschließen"))

        // 5: preview ("Rechnung 2026-001") → ⋮ menu.
        waitFor(hasContentDescription("Weitere Aktionen"))
        waitForText("Zahlungen")
        shot("T05_05_vorschau_menue", 5, desc("Weitere Aktionen"))
        tap(desc("Weitere Aktionen"))

        // 6: Als PDF speichern (not tapped: PDF rendering is native-only in the test).
        waitForText("Als PDF speichern")
        shot("T05_06_als_pdf", 6, compose.onAllNodes(hasText("Als PDF speichern") and hasClickAction())[0])
    }
}

/** T06 „Eine Zahlung eintragen“ (0.6.1: opens in the preview, open amount suggested, overpayment warning). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class GuideT06Test : GuideHarness() {

    private fun betrag() = field("Betrag (€)")

    @Test
    fun t06() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = GuideSeed.draft(app, c, qty = 2.0)
            app.invoiceRepository.finalize(id)
        }
        startApp()
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        waitForText("Offen", substring = true)
        shot("T06_01_rechnung", 1, row("TEST Maria Beispiel"))
        tap(row("TEST Maria Beispiel"))

        // 2: the finished invoice opens directly in the preview → + Zahlung erfassen.
        waitForText("+ Zahlung erfassen")
        scrollTo(text("+ Zahlung erfassen"))
        shot("T06_02_zahlung_erfassen", 2, text("+ Zahlung erfassen"))
        tap(text("+ Zahlung erfassen"))

        // 3: the dialog shows the open amount and suggests it; half is entered instead (+ note).
        waitFor(hasSetTextAction() and hasText("Betrag (€)"))
        shot("T06_03_vorschlag", 3, compose.onAllNodes(hasText("Offen: 220,00", substring = true)).let { it[it.fetchSemanticsNodes().size - 1] }, betrag())
        betrag().performTextClearance()
        type(betrag(), "110")
        type(compose.onAllNodes(hasSetTextAction() and hasText("Notiz", substring = true))[0], "bar")
        shot("T06_04_betrag", 4, betrag(), compose.onAllNodes(hasSetTextAction() and hasText("Notiz", substring = true))[0])

        // 5: save.
        tap(text("Speichern"))
        waitForText("Bezahlt:", substring = true)
        Thread.sleep(300); compose.waitForIdle()

        // 6: list row shows the open rest.
        // 768: on the phone the preview fills the screen (no list beside it) – the rest is marked there instead.
        if (phonePrefix) shot("T06_05_offen", 6, text("Offen", substring = true)) else shot("T06_05_offen", 6, row("TEST Maria Beispiel"))

        // 7 (768): second payment: „Betrag“ starts empty; the chip „Offen: 110,00 € – übernehmen“ fills in the rest.
        tap(text("+ Zahlung erfassen"))
        waitFor(hasSetTextAction() and hasText("Betrag (€)"))
        waitForText("übernehmen", substring = true)
        shot("T06_06_rest", 7, text("übernehmen", substring = true))
        tap(text("übernehmen", substring = true))
        tap(text("Speichern"))
        waitForText("Vollständig bezahlt")
        Thread.sleep(300); compose.waitForIdle()
        if (phonePrefix) shot("T06_07_bezahlt", 7, text("Vollständig bezahlt")) else shot("T06_07_bezahlt", 7, row("TEST Maria Beispiel"))

        // 8: practice: one more payment of 10 € → warning, then cancel.
        tap(text("+ Zahlung erfassen"))
        waitFor(hasSetTextAction() and hasText("Betrag (€)"))
        type(betrag(), "10")
        tap(text("Speichern"))
        waitForText("trotzdem speichern?", substring = true)
        shot("T06_08_zu_viel", 8, text("trotzdem speichern?", substring = true))
        tap(text("Abbrechen"))
    }
}

/** T18 „Rechnung stornieren“ (new in 0.6.1). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class GuideT18Test : GuideHarness() {

    @Test
    fun t18() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 2.0))
        }
        val year = java.time.LocalDate.now().year
        startApp()
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        tap(row("TEST Maria Beispiel"))
        waitFor(hasContentDescription("Weitere Aktionen"))
        tap(desc("Weitere Aktionen"))
        waitForText("Stornieren …")
        shot("T18_02_stornieren", 2, compose.onAllNodes(hasText("Stornieren …") and hasClickAction())[0])
        tap(compose.onAllNodes(hasText("Stornieren …") and hasClickAction())[0])
        waitForText("Rechnung stornieren?")
        shot("T18_03_dialog", 3, text("Stornorechnung erstellen"))
        tap(text("Stornorechnung erstellen"))
        waitForText("Stornorechnung $year-002", substring = true)
        Thread.sleep(300); compose.waitForIdle()
        shot("T18_04_stornorechnung", 4, text("Stornorechnung: hebt die Rechnung", substring = true))
        // On a tablet the list stands next to the invoice; on a phone it is a page of its own.
        if (phonePrefix) { goTo("Rechnungen"); waitFor(hasText("$year-002", substring = true) and hasClickAction()) }
        shot("T18_05_liste", 5, row("$year-002"), row("$year-001"))
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class GuideT04TestPhone : GuideT04Test() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class GuideT05TestPhone : GuideT05Test() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class GuideT06TestPhone : GuideT06Test() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class GuideT18TestPhone : GuideT18Test() { override val phonePrefix = true }
