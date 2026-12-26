package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Build 743 (menu B + interface rules, Claas 17.12.2026): the five areas on phone and tablet, the area pages,
 * the loud Storno warning (rule 7), the recurring setup as a page (rule 10). TEST data only.
 */
abstract class Guide743Base : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name
    private suspend fun seedMaria(): Long {
        GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        return app.database.customerDao().getAll().first { it.name == GuideSeed.TEST_MARIA.name }.id
    }

    @Test fun fiveAreas() {
        seedBase()
        startApp()
        val areas = listOf("Start", "Rechnungen", "Kunden", "Geld", "Mehr")
        waitFor(hasText("Mehr") and isSelectable())
        for (a in areas) assertTrue(a, compose.onAllNodes(hasText(a) and isSelectable()).fetchSemanticsNodes().isNotEmpty())
        for (old in listOf("Betrieb", "Optionen", "Home")) assertTrue(old, compose.onAllNodes(hasText(old) and isSelectable()).fetchSemanticsNodes().isEmpty())
        goTo("Start")
        compose.waitForIdle()
        waitForText("Belege & Ausgaben ansehen")
        shot(n("N743_01_start"), 1, rail("Start"))
        goTo("Verkauf")
        waitForText("Wiederkehrende Rechnungen")
        shot(n("N743_02_verkauf"), 2, rail("Rechnungen"))
        goTo("Geld"); waitForText("Export für Steuerberater")
        shot(n("N743_03_geld"), 3, rail("Geld"))
        goTo("Betrieb"); waitForText("Firmendaten & Steuer")
        shot(n("N743_04_betrieb"), 4, rail("Mehr"))
        // Sub-page: back arrow (rule 4), the area stays highlighted (rule 2), re-tap returns to the area page.
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung"))
        waitFor(hasContentDescription("Zurück"))
        assertTrue(compose.onAllNodes(hasText("Rechnungen") and isSelectable() and androidx.compose.ui.test.isSelected()).fetchSemanticsNodes().isNotEmpty())
        tap(desc("Zurück"))
        waitForText("Wiederkehrende Rechnungen")
    }

    @Test fun openItemsFromGeld() {
        seedBase()
        startApp()
        // 746: its own page; the invoice list's filter is left alone.
        goTo("Offene Posten")
        waitForText("Alles bezahlt.")
        assertEquals("ALL", runBlocking { app.settingsRepository.uiChoice("invoices_view", "ALL").first() })
    }

    @Test fun loudStorno() {
        seedBase()
        runBlocking { app.invoiceRepository.finalize(GuideSeed.draft(app, seedMaria(), qty = 1.0)) }
        startApp()
        val row = hasText("TEST Maria Beispiel", substring = true) and hasClickAction()
        waitFor(row); tap(compose.onAllNodes(row)[0])
        waitFor(hasContentDescription("Weitere Aktionen"))
        tap(desc("Weitere Aktionen"))
        waitForText("Stornieren …"); tap(text("Stornieren …"))
        waitForText("Dieser Vorgang lässt sich nicht rückgängig machen.")
        shot(n("N743_05_storno_warnung"), 5, text("Stornorechnung erstellen"))
        tap(text("Abbrechen"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide743TabletTest : Guide743Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide743PhoneTest : Guide743Base() { override val phone = true }
