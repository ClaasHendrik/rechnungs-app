package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.Reminders
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Screenshots for the 0.8.0 test cases (tablet). */
private const val TAB80 = "w1333dp-h800dp-land-hdpi"

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB80)
open class R080MahnungTest : GuideHarness() {
    @Test fun mahnung() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = GuideSeed.draft(app, c, qty = 2.0)
            app.invoiceRepository.finalize(id)
            Reminders.create(app, id, LocalDate.now(), Reminders.DEFAULT_DEADLINE_DAYS, 0.0)
        }
        startApp()
        goTo("Rechnungen")
        waitFor(hasText("-001", substring = true) and hasClickAction())
        shot("R80_01_liste_filter", 1, compose.onAllNodes(hasContentDescription("Sortieren", substring = true))[0])
        tap(compose.onAllNodes(hasText("-001", substring = true) and hasClickAction())[0])
        waitForText("1. Mahnung erstellen …")
        scrollTo(text("1. Mahnung erstellen …"))
        shot("R80_02_mahnwesen", 1, text("1. Mahnung erstellen …"))
        tap(text("1. Mahnung erstellen …"))
        waitForText("Neue Frist in Tagen")
        shot("R80_03_mahnung_dialog", 1, text("Mahngebühr in € (freiwillig)"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB80)
open class R080LieferscheinTest : GuideHarness() {
    @Test fun lieferschein() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            app.orderRepository.save(
                Order(customerId = c, orderDate = LocalDate.now()),
                listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche, ofenfertig 33 cm", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))
            )
        }
        startApp()
        goTo("Aufträge")
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())[0])
        waitForBarAction("Lieferschein")
        shot("R80_04_lieferschein_knopf", 1, barActionNode("Lieferschein"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TAB80)
open class R081ArtikelTest : GuideHarness() {
    @Test fun artikel() {
        seedBase()
        runBlocking { de.chc.rechnung.domain.Lieferzonen.migrate(app.database); GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }
        startApp()
        goTo("Artikel & Leistungen")
        waitFor(hasContentDescription("Neuen Artikel anlegen"))
        scrollToNode(hasText("Lieferung bis 25 km"))
        // Tables and the VAT question load in above the list and can push the heading out again: scroll until it stays.
        val heading = hasText("Leistungen & Zusatzkosten (z. B. Lieferung, Anfahrt)")
        compose.waitUntil(UI_TIMEOUT_MS) {
            scrollToNode(heading)
            Thread.sleep(400)
            compose.waitForIdle()
            compose.onAllNodes(heading).fetchSemanticsNodes().isNotEmpty()
        }
        shot("R81_01_artikel_leistungen", 1, text("Leistungen & Zusatzkosten (z. B. Lieferung, Anfahrt)"))
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitFor(hasText("Kunde"))
        tap(compose.onAllNodes(hasText("Kunde") and hasClickAction())[0])
        waitForText("TEST Maria Beispiel")
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1] })
        scrollTo(text("Aus Katalog")); tap(text("Aus Katalog"))
        waitForText("Artikel wählen")
        scrollTo(text("Lieferung bis 25 km"))
        shot("R81_02_artikel_waehlen", 1, text("Preis noch nicht eingetragen"))
        tap(text("Abbrechen"))
        scrollTo(text("Frei")); tap(text("Frei"))
        waitFor(hasText("Beschreibung"))
        type(field("Beschreibung"), "Lieferung 20 km")
        waitForText("Tipp: Leistungen wie Lieferung", substring = true)
        scrollTo(text("Verstanden"))
        shot("R81_03_tipp_freie_zeile", 1, text("Als Artikel speichern"))
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R080MahnungTestPhone : R080MahnungTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R080LieferscheinTestPhone : R080LieferscheinTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R081ArtikelTestPhone : R081ArtikelTest() { override val phonePrefix = true }
