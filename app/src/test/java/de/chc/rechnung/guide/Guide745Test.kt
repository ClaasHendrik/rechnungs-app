package de.chc.rechnung.guide

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.Modules
import de.chc.rechnung.domain.KleinunternehmerLimit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Build 745: „Belege & Ausgaben“ as a switchable module; „Umstieg auf Kontor“ level A (continue numbers, turnover
 * before Kontor, old invoices one after another). TEST data only.
 */
abstract class Guide745Base : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    @Test fun belegeCanBeSwitchedOff() {
        seedBase()
        startApp()
        goTo("Zusatzbereiche")
        waitForText("Belege & Ausgaben")
        shot(n("N745_01_zusatzbereiche"), 1, text("Belege & Ausgaben"))
        tap(compose.onNode(androidx.compose.ui.test.isToggleable()))
        compose.waitUntil(UI_TIMEOUT_MS) { !Modules.belege }
        assertEquals("off", runBlocking { app.settingsRepository.uiChoice(Modules.BELEGE_KEY, "auto").first() })
        goTo("Start")
        waitForText("Zahlung erfassen")
        assertTrue(compose.onAllNodes(hasText("Beleg erfassen")).fetchSemanticsNodes().isEmpty())
        shot(n("N745_02_start_ohne_belege"), 2)
        goTo("Geld")
        waitForText("Offene Posten")
        assertTrue(compose.onAllNodes(hasText("Belege & Ausgaben")).fetchSemanticsNodes().isEmpty())
    }

    @Test fun umstiegContinuesNumbersAndCountsTurnover() {
        seedBase()
        startApp()
        goTo("Umstieg auf Kontor")
        waitForText("1. Rechnungsnummern fortsetzen")
        val year = LocalDate.now().year
        type(field("Laufende Nummer Ihrer letzten Rechnung $year"), "42")
        waitForText("Dann bekommt Ihre nächste Rechnung die Nummer", substring = true)
        shot(n("N745_03_umstieg_nummer"), 3, text("Nummer übernehmen"))
        tap(text("Nummer übernehmen"))
        waitForText("Übernommen. Kontor zählt ab 43 weiter.")
        val s = runBlocking { app.settingsRepository.settingsFlow.first() }
        assertEquals(43, s.sequenceFloorFor(year))

        scrollTo(field("Umsatz $year vor Kontor (€)"))
        type(field("Umsatz $year vor Kontor (€)"), "12.500,00")
        scrollTo(text("Umsatz übernehmen")); tap(text("Umsatz übernehmen"))
        waitForText("Übernommen. Umsatz $year jetzt zusammen", substring = true)
        val st = runBlocking { KleinunternehmerLimit.compute(app) }
        assertTrue("${st.thisYear}", st.thisYear >= BigDecimal("12500"))
        scrollTo(text("Alte Rechnungen eingeben"))
        shot(n("N745_04_umstieg_umsatz"), 4, text("Alte Rechnungen eingeben"))
    }

    /** Option C (Claas 17.12.): an area always opens at its own start page; „Zurück zu“ brings back the page left there. */
    @Test fun areaOpensAtStartPageWithWayBack() {
        seedBase()
        startApp()
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung"))
        tap(rail("Kunden")); waitFor(hasContentDescription("Neuer Kunde"))
        tap(rail("Rechnungen"))
        waitForText("Zurück zu: Rechnungen")
        assertTrue(compose.onAllNodes(hasContentDescription("Neue Rechnung")).fetchSemanticsNodes().isEmpty())
        shot(n("N745_06_zurueck_zu"), 6, text("Zurück zu: Rechnungen"))
        tap(text("Zurück zu: Rechnungen"))
        waitFor(hasContentDescription("Neue Rechnung"))
        assertTrue(compose.onAllNodes(hasText("Zurück zu: Rechnungen")).fetchSemanticsNodes().isEmpty())
        // Choosing something else in the area drops the offer.
        tap(rail("Kunden")); waitFor(hasContentDescription("Neuer Kunde"))
        tap(rail("Rechnungen")); waitForText("Zurück zu: Rechnungen")
        tap(text("Angebote")); waitFor(hasContentDescription("Neues Angebot"))
        tap(rail("Rechnungen")); tap(rail("Rechnungen")); waitForText("Angebote")
        assertTrue(compose.onAllNodes(hasText("Zurück zu: Rechnungen")).fetchSemanticsNodes().isEmpty())
    }

    @Test fun oldInvoicesOneAfterAnother() {
        seedBase()
        startApp()
        goTo("Umstieg auf Kontor")
        waitForText("Alte Rechnungen eingeben"); scrollTo(text("Alte Rechnungen eingeben")); tap(text("Alte Rechnungen eingeben"))
        waitForText("Alte Rechnung importieren")
        val before = runBlocking { app.database.invoiceDao().getAll().count { it.isImported } }
        for (i in 1..2) {
            tap(text("Kunde auswählen"))
            waitForText("Gasthof Zur Linde GmbH"); tap(text("Gasthof Zur Linde GmbH"))
            type(field("Rechnungsnummer auf dem Original"), "TEST-$i")
            scrollTo(field("Gesamtbetrag brutto (€)"))
            type(field("Gesamtbetrag brutto (€)"), "${i}00,00")
            scrollTo(text("Speichern und nächste")); tap(text("Speichern und nächste"))
            waitForText(if (i == 1) "1 alte Rechnung übernommen" else "$i alte Rechnungen übernommen", substring = true)
        }
        shot(n("N745_05_serie"), 5, text("2 alte Rechnungen übernommen", substring = true))
        val after = runBlocking { app.database.invoiceDao().getAll().count { it.isImported } }
        assertEquals(before + 2, after)
        assertFalse(compose.onAllNodes(hasText("TEST-2")).fetchSemanticsNodes().isNotEmpty())
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide745TabletTest : Guide745Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide745PhoneTest : Guide745Base() { override val phone = true }
