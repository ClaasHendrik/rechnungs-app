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

    private fun openOptions() {
        if (phone) { waitFor(hasText("Mehr") and isSelectable()); tap(rail("Mehr")); tap(text("Optionen")) }
        else { waitFor(hasText("Optionen") and isSelectable()); tap(rail("Optionen")) }
        waitForText("Betrieb")
        tap(text("App"))
        waitForText("Datensicherung")
    }

    @Test fun branchenpaketHandwerk() {
        seedBase()
        startApp()
        openOptions()
        scrollTo(text("Branchenpaket")); tap(text("Branchenpaket"))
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
        tap(text("Übungskunden anlegen (3)"))
        waitForText("3 Übungskunden angelegt.")
        shot(n("N742_03_paket_uebernommen"), 3, text("3 Übungskunden angelegt."))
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
        waitForText("Datensicherung")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide742TabletTest : Guide742Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide742PhoneTest : Guide742Base() { override val phone = true }
