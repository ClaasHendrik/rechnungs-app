package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME")) }
        startApp()
        goTo("Export für Steuerberater")
        waitForText("1 · Zeitraum wählen")
        shot("R96_Export_01_zeitraum", 1, text("1 · Zeitraum wählen"))
        scrollTo(text("2 · Vollständigkeit prüfen"))
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(hasText("Wird geprüft …")).fetchSemanticsNodes().isEmpty() }
        shot("R96_Export_02_pruefen", 1, text("2 · Vollständigkeit prüfen"))
        scrollTo(text("3 · An den Steuerberater senden"))
        shot("R96_Export_03_senden", 1, text("3 · An den Steuerberater senden"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB96)
open class R096DatenschutzTest : GuideHarness() {
    @Test fun datenschutz() {
        seedBase()
        startApp()
        tap(rail("Kunden")); waitForText("Kundendatenbank")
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
