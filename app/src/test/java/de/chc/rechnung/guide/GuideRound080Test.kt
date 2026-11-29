package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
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
class R080MahnungTest : GuideHarness() {
    @Test fun mahnung() {
        seedBase()
        runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = GuideSeed.draft(app, c, qty = 2.0)
            app.invoiceRepository.finalize(id)
            Reminders.create(app, id, LocalDate.now(), Reminders.DEFAULT_DEADLINE_DAYS, 0.0)
        }
        startApp()
        tap(rail("Rechnungen"))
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
class R080LieferscheinTest : GuideHarness() {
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
        tap(rail("Aufträge"))
        waitFor(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("TEST Maria Beispiel", substring = true) and hasClickAction())[0])
        waitForText("Lieferschein")
        shot("R80_04_lieferschein_knopf", 1, text("Lieferschein"))
    }
}
