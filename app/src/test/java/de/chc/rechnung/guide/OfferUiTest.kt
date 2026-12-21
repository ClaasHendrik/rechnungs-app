package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Angebote end to end in the real app (tablet): write, finalize, convert into a draft invoice. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class OfferUiTest : GuideHarness() {

    @Test
    fun writeFinalizeAndConvertAnOffer() {
        seedBase()
        runBlocking { GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Angebote")
        waitFor(hasContentDescription("Neues Angebot"))
        shot("OFFER_01_liste", null, desc("Neues Angebot"))
        tap(desc("Neues Angebot"))

        waitFor(hasText("Kunde"))
        tap(compose.onAllNodes(hasText("Kunde") and hasClickAction())[0])
        waitForText("TEST Maria Beispiel")
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1] })

        scrollTo(text("Aus Katalog"))
        tap(text("Aus Katalog"))
        waitForText("Artikel wählen")
        compose.onAllNodes(hasText("Buche · ofenfertig", substring = true) and hasClickAction())[0].let { scrollTo(it); tap(it) }

        scrollTo(text("Angebot abschließen"))
        shot("OFFER_02_entwurf", null, text("Gesamt:", substring = true), text("Angebot abschließen"))
        tap(text("Angebot abschließen"))
        waitForText("Angebot abschließen?")
        tap(text("Abschließen"))

        waitForText("AN-", substring = true)
        scrollTo(text("PDF speichern"))
        waitForText("Drucken")
        waitForText("Teilen")
        scrollTo(text("In Rechnung umwandeln"))
        shot("OFFER_03_abgeschlossen", null, text("In Rechnung umwandeln"), text("Angenommen"))
        tap(text("In Rechnung umwandeln"))

        // Lands in the invoice editor with the new invoice „Zum Prüfen“ (stored, no number yet).
        waitForText("Änderungen speichern (noch keine Nummer)")
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OfferUiTestPhone : OfferUiTest() { override val phonePrefix = true }
