package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Guide shots for versionCode 704: Kleinunternehmer limit (tablet) and "Zahlung erfassen" on a phone. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
open class GuideT19Test : GuideHarness() {
    @Test fun t19() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            // 192 Ster × 110 € = 21.120 € → above 80 % of 25.000 €.
            app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 192.0))
        }
        startApp()
        waitForText("Kleinunternehmer-Grenze", substring = true)
        shot("T19_01_liste_hinweis", 1, text("Kleinunternehmer-Grenze", substring = true))
        goTo("Optionen")
        waitForText("Steuerliches")
        scrollTo(text("Gezählt werden nur Rechnungen", substring = true))
        shot("T19_02_optionen", 2, compose.onAllNodes(hasText("Kleinunternehmer-Grenze (§ 19 UStG)"))[0], text("Gezählt werden nur Rechnungen", substring = true))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class GuideT20PhoneTest : GuideHarness() {
    @Test fun t20() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 2.0))
        }
        startApp()
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())[0])
        waitForText("+ Zahlung erfassen")
        scrollTo(text("+ Zahlung erfassen"))
        shot("T20_01_telefon_zahlung", 1, text("+ Zahlung erfassen"))
        tap(text("+ Zahlung erfassen"))
        waitFor(hasSetTextAction() and hasText("Betrag (€)"))
        shot("T20_02_telefon_dialog", 2, field("Betrag (€)"))
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class GuideT19TestPhone : GuideT19Test() { override val phonePrefix = true }
