package de.chc.rechnung.guide

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.pakete.PaketKatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Build 742, stream B: choose an industry package from Optionen (C22 free text), answer the setup questions, check
 * the preview, apply, add the practice customers. Tablet and phone. TEST data only.
 */
abstract class Guide742Base : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @Test fun branchenpaketHandwerk() {
        seedBase()
        startApp()
        goTo("Branchenpaket")
        waitForText("Welche Branche passt zu Ihnen?")
        typeNoFocus(field("Ihr Beruf oder Ihre Branche"), "Malermeister")
        waitForText("Handwerk & Bau")
        shot(n("N742_01_paket_suche"), 1, text("Handwerk & Bau"))
        tap(text("Handwerk & Bau"))
        waitForText("Sind Sie Kleinunternehmer nach § 19 UStG?")
        waitForText("Bitte beantworten Sie noch", substring = true)
        tap(text("Nein – ich berechne Umsatzsteuer"))
        // Rule 3: leave mid-way, come back, the answer is offered again.
        tap(desc("Zurück"))
        waitForText("Welche Branche passt zu Ihnen?")
        tap(text("Handwerk & Bau"))
        waitForText("Unfertige Eingabe")
        shot(n("N742_02a_paket_weiter"), 2, text("Unfertige Eingabe"))
        tap(text("Weiter bearbeiten"))
        waitForText("Arbeiten Sie als Subunternehmer für andere Baufirmen?")
        compose.onAllNodes(hasText("Bitte beantworten Sie noch", substring = true)).assertCountEquals(0)
        scrollTo(text("Maler & Lackierer")); tap(text("Maler & Lackierer"))
        waitForText("Arbeiten Sie als Subunternehmer für andere Baufirmen?")
        waitFor(hasText("Paket übernehmen") and hasClickAction())
        scrollTo(text("Das ändert sich"))
        shot(n("N742_02_paket_vorschau"), 2, text("Das ändert sich"))
        scrollTo(text("Paket übernehmen")); tap(text("Paket übernehmen"))
        waitForText("Übernommen: Handwerk & Bau")
        tap(text("Übungsdaten anlegen"))
        waitForText("Angelegt: 3 Übungskunden, 1 Rechnung zum Prüfen, 1 Angebot.")
        shot(n("N742_03_paket_uebernommen"), 3, text("Angelegt: 3 Übungskunden, 1 Rechnung zum Prüfen, 1 Angebot."))
        runBlocking {
            val s = app.settingsRepository.settingsFlow.first()
            assertFalse(s.isKleinunternehmer)
            assertTrue(s.advanceInvoices)
            val decke = app.database.productDao().getAll().single { it.name == "Decke streichen" }
            assertEquals(0.0, decke.defaultUnitPriceNet, 0.0)
            assertEquals(PaketKatalog.HANDWERK.id, app.database.paketInstallationDao().current()?.packageId)
            assertEquals("answers are cleared once applied", null, de.chc.rechnung.pakete.PaketEntwurf.load(app, PaketKatalog.HANDWERK.id))
        }
        tap(text("Fertig"))
        waitForText("Branchenpaket")
    }

    /**
     * Sprint 2, P1: Brennholz with a multi-answer question (checkboxes). The seed is Steven's setup with its own
     * „Brennholz“ table: the package keeps that table and its prices instead of creating a second one.
     */
    @Test fun branchenpaketBrennholz() {
        seedBase()
        startApp()
        goTo("Branchenpaket")
        typeNoFocus(field("Ihr Beruf oder Ihre Branche"), "Kaminholz")
        waitForText("Brennholz & Heizmaterial")
        tap(text("Brennholz & Heizmaterial"))
        waitForText("Was verkaufen Sie außer Brennholz?")
        tap(text("Ja – ich berechne keine Umsatzsteuer"))
        scrollTo(text("Holzbriketts")); tap(text("Holzbriketts"))
        val before = runBlocking { app.database.productDao().getAll().filter { it.defaultUnitPriceNet > 0 }.map { it.id to it.defaultUnitPriceNet } }
        shot(n("N742_10_brennholz_fragen"), 2, text("Was verkaufen Sie außer Brennholz?"))
        scrollTo(text("Preistabelle „Brennholz“"))
        shot(n("N742_11_brennholz_vorschau"), 2, text("Preistabelle „Brennholz“"))
        scrollTo(text("Paket übernehmen")); tap(text("Paket übernehmen"))
        waitForText("Übernommen: Brennholz & Heizmaterial")
        runBlocking {
            val db = app.database
            assertTrue(db.productDao().getAll().any { it.name == "Holzbriketts (Palette)" })
            assertEquals(1, db.priceMatrixGroupDao().getAll().size)
            val after = db.productDao().getAll().associate { it.id to it.defaultUnitPriceNet }
            before.forEach { (id, price) -> assertEquals("own price kept", price, after[id]!!, 0.0) }
            assertEquals(de.chc.rechnung.data.PaymentTerms.CASH_ON_DELIVERY, app.settingsRepository.settingsFlow.first().defaultPaymentTerms)
        }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide742TabletTest : Guide742Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide742PhoneTest : Guide742Base() { override val phone = true }
