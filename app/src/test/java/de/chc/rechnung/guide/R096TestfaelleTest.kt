package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots for the 0.9.3–0.9.5 test cases in the Testprotokoll (tablet). */
private const val TAB96 = "w1333dp-h800dp-land-hdpi"

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB96)
open class R096ExportTest : GuideHarness() {
    @Test fun export() {
        seedBase()
        runBlocking {
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME"))
            // Something to hand over: two invoices, one of them paid, and a receipt, all of this year.
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val paid = GuideSeed.draft(app, c, qty = 2.0)
            app.invoiceRepository.finalize(paid)
            app.invoiceRepository.addPayment(paid, 220.0, LocalDate.now(), "bar")
            app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 3.0))
            Belege.saveExpense(app, Expense(date = LocalDate.now(), supplier = "TEST Tankstelle", gross = 80.5, category = "FUEL"), null)
        }
        startApp()
        goTo("Export für Steuerberater")
        waitForText("1 · Zeitraum wählen")
        tap(text("Dieses Jahr"))
        waitForText("2 Rechnungen", substring = true)
        shot("R96_Export_01_zeitraum", 1, text("Letzter Monat"), text("Letztes Jahr"))
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(hasText("Wird geprüft …")).fetchSemanticsNodes().isEmpty() }
        val finding = text("Es ist keine Datensicherung eingerichtet", substring = true)
        scrollTo(finding)
        shot("R96_Export_02_pruefen", 2, finding)
        // Below the buttons, so that both stand whole in the picture.
        scrollTo(text("DATEV-Einstellungen"))
        shot("R96_Export_03_senden", 3, text("Als Datei speichern"), text("Per E-Mail senden"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB96)
open class R096DatenschutzTest : GuideHarness() {
    @Test fun datenschutz() {
        seedBase()
        startApp()
        tap(rail("Kunden")); waitForText("Kunden")
        tap(text("Anna Krüger"))
        waitForText("Kontaktdaten löschen (Datenschutz-Anfrage)")
        // 730: the PLZ hint can appear after the first scroll and push the button down; scroll again once settled.
        waitForText("Datensatz ist vollständig", substring = true)
        scrollTo(text("Kontaktdaten löschen (Datenschutz-Anfrage)"))
        scrollTo(text("Kontaktdaten löschen (Datenschutz-Anfrage)"))
        shot("R96_Datenschutz_01_knopf", 1, text("Kontaktdaten löschen (Datenschutz-Anfrage)"))
        tap(text("Kontaktdaten löschen (Datenschutz-Anfrage)"))
        // In a full suite run the form can still shift under the first tap; tap once more if no dialog opened.
        if (runCatching { waitForText("Kontaktdaten löschen (Datenschutz)?", timeoutMs = 5_000) }.isFailure) {
            scrollTo(text("Kontaktdaten löschen (Datenschutz-Anfrage)"))
            tap(text("Kontaktdaten löschen (Datenschutz-Anfrage)"))
        }
        waitForText("Kontaktdaten löschen (Datenschutz)?")
        shot("R96_Datenschutz_02_frage", 1, text("Kontaktdaten löschen (Datenschutz)?"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB96)
open class R096GeraetTest : GuideHarness() {
    @Test fun geraet() {
        seedBase()
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME")) }
        startApp()
        goTo("Optionen"); waitForText("Betrieb")
        scrollTo(text("Dieses Gerät"))
        tap(compose.onAllNodes(hasText("Dieses Gerät") and hasClickAction())[0])
        waitForText("Hauptgerät bei mehreren Geräten", substring = true)
        shot("R96_Geraet_01_auswahl", 1, text("Hauptgerät bei mehreren Geräten", substring = true))
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R096ExportTestPhone : R096ExportTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R096DatenschutzTestPhone : R096DatenschutzTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R096GeraetTestPhone : R096GeraetTest() { override val phonePrefix = true }
