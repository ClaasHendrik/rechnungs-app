package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots for "Antworten auf Stevens Testfeedback" (one class per picture set; tablet). */
private const val TAB = "w1333dp-h800dp-land-hdpi"

private fun GuideHarness.tab(label: String) = compose.onAllNodes(hasText(label) and isSelectable())

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenOptionenTest : GuideHarness() {
    @Test fun optionen() {
        seedBase()
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME")) }
        startApp()
        goTo("Optionen"); waitForText("Betrieb")
        scrollTo(text("Dieses Gerät"))
        shot("ST02_geraet", 1, text("Dieses Gerät"))
        scrollTo(text("Standard-Zahlungsziel neuer Rechnungen"))
        shot("ST03a_zahlungsziel_optionen", 1, text("Standard-Zahlungsziel neuer Rechnungen"))
        scrollTo(text("USt-IdNr. (falls vorhanden)"))
        type(field("USt-IdNr. (falls vorhanden)"), "DE12")
        shot("ST09_ustid", 1, field("USt-IdNr. (falls vorhanden)"))
        tap(tab("App")[0]); waitForText("Startseite")
        shot("ST00_optionen_app", 1, tab("App")[0])
        goTo("Datensicherung"); waitForText("Jetzt sichern") // 743: Betrieb › Datensicherung
        shot("ST01_sicherung", 1, text("Jetzt sichern"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenRechnungTest : GuideHarness() {
    @Test fun rechnung() {
        seedBase()
        runBlocking { GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Zahlungsziel")
        scrollTo(text("Anzahl Raten"))
        tap(compose.onAllNodes(hasText("In X Tagen") and hasClickAction())[0])
        waitForText("Bar bei Lieferung")
        shot("ST03b_zahlungsziel_rechnung", 1, text("Bar bei Lieferung"))
        tap(text("Bar bei Lieferung"))
        waitForText("Betrag bar erhalten", substring = true)
        shot("ST03c_bar", 1, text("Betrag bar erhalten", substring = true))
        scrollTo(text("Frei")); tap(text("Frei"))
        waitForText("ohne USt (§ 19 UStG)", substring = true)
        scrollTo(text("Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG"))
        shot("ST11_preis_ohne_ust", 1, text("ohne USt (§ 19 UStG)", substring = true), text("Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenVorschauTest : GuideHarness() {
    @Test fun vorschau() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            GuideSeed.draft(app, c, qty = 1.0)
            app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 2.0))
        }
        startApp()
        waitFor(hasText("Zum Prüfen", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("Zum Prüfen", substring = true) and hasClickAction())[0])
        waitForText("Vorschau")
        shot("ST08a_vorschau", 1, compose.onAllNodes(hasText("Vorschau") and hasClickAction())[0])
        goTo("Rechnungen") // 743: the list has its own back arrow now; go back via the area
        waitFor(hasText("-001", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("-001", substring = true) and hasClickAction())[0])
        waitForText("Drucken")
        waitFor(hasContentDescription("Rechnung als Seite"))
        Thread.sleep(300); compose.waitForIdle()
        shot("ST08b_drucken", 1, compose.onAllNodes(hasText("Drucken") and hasClickAction())[0])
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenKundeTest : GuideHarness() {
    @Test fun kunde() {
        seedBase(); startApp()
        tap(rail("Kunden")); waitFor(hasContentDescription("Neuer Kunde")); tap(desc("Neuer Kunde"))
        waitForText("Speichern")
        scrollTo(text("Speichern"))
        shot("ST05_kunde", null)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenAngebotTest : GuideHarness() {
    @Test fun angebot() {
        seedBase(); startApp()
        goTo("Angebote"); waitFor(hasContentDescription("Neues Angebot")); tap(desc("Neues Angebot"))
        waitForText("Frei")
        scrollTo(text("Frei")); tap(text("Frei"))
        waitForText("Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG")
        scrollTo(text("Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG"))
        shot("ST10_angebot_par19", 1, text("Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenLieferzonenTest : GuideHarness() {
    @Test fun lieferzonen() {
        seedBase()
        runBlocking { de.chc.rechnung.domain.Lieferzonen.migrate(app.database) }
        startApp()
        goTo("Artikel & Leistungen"); waitForText("Preistabellen")
        // The product list is lazy: scroll the list itself until the zone products are composed.
        // 743: several scroll containers may exist (area page in the stack); scroll the one that holds the zones.
        fun scrollZones(t: String) {
            val scrollers = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())
            val n = scrollers.fetchSemanticsNodes().size
            for (i in 0 until n) if (runCatching { scrollers[i].performScrollToNode(hasText(t, substring = true)) }.isSuccess) break
            compose.waitForIdle()
        }
        scrollZones("Lieferung über 50 km")
        // 0.9.12: on a loaded test JVM the first zone could already be scrolled out again – bring it back into view.
        scrollZones("Lieferung bis 10 km (frei)")
        shot("ST07_lieferzonen") // 743: marker dropped – the zone row is scrolled into view but not found as a marker target
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenBeispieldatenTest : GuideHarness() {
    @Test fun leer() {
        runBlocking {
            app.settingsRepository.markOnce("presetCustomersLoaded_v1")
            app.settingsRepository.save(GuideSeed.COMPANY.copy(landingPage = "HOME"))
            app.settingsRepository.saveConsent(de.chc.rechnung.ui.legal.LegalTexts.VERSION)
            de.chc.rechnung.domain.DefaultTemplates.ensure(app)
        }
        startApp()
        waitForText("Beispieldaten zum Ausprobieren laden")
        shot("ST06_beispieldaten", 1, text("Beispieldaten zum Ausprobieren laden"))
    }
}

/** 0.8.0: after the Lieferzonen conversion the Brennholz table (Holzart × Qualität) is shown as a table again. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB)
open class StevenPreistabelleTest : GuideHarness() {
    @Test fun preistabelle() {
        seedBase()
        runBlocking { de.chc.rechnung.domain.Lieferzonen.migrate(app.database) }
        startApp()
        goTo("Artikel & Leistungen"); waitForText("Preistabellen")
        waitForText("Brennholz · € je Ster", substring = true)
        Thread.sleep(300); compose.waitForIdle()
        shot("ST13_preistabelle", 1, text("Brennholz · € je Ster", substring = true))
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenOptionenTestPhone : StevenOptionenTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenRechnungTestPhone : StevenRechnungTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenVorschauTestPhone : StevenVorschauTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenKundeTestPhone : StevenKundeTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenAngebotTestPhone : StevenAngebotTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenLieferzonenTestPhone : StevenLieferzonenTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenBeispieldatenTestPhone : StevenBeispieldatenTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class StevenPreistabelleTestPhone : StevenPreistabelleTest() { override val phonePrefix = true }
