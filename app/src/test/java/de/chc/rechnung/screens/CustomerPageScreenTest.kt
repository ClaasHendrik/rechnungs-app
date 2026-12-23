package de.chc.rechnung.screens

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.guide.TABLET
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Customer page: from the customer list (and from the customer's form) to the history, into an invoice, a payment
 * there, and back twice. The totals must follow the payment.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class CustomerPageWalk : ScreenWalk() {

    @Test fun historyInvoicePaymentBack() {
        val maria = seedCustomer()
        val old = invoice(maria, daysAgo = 60, qty = 1.0)
        val new = invoice(maria, daysAgo = 3, qty = 2.0)
        runBlocking { app.invoiceRepository.addPayment(old, 20.0, java.time.LocalDate.now(), "TEST bar") }
        val billed = gross(old) + gross(new)
        startApp()

        goTo("Kunden")
        scrollToNode(hasText(maria().name))
        // To the very end of the list: the „+“ button must not stay on top of the last row's history button.
        scrollToNode(hasContentDescription("Rechnungshistorie"))
        scrollListToEnd()
        shot("C4_kunden_ende")
        val icon = historyButton().fetchSemanticsNode().boundsInRoot
        val plus = desc("Neuer Kunde").fetchSemanticsNode().boundsInRoot
        assertTrue("the + button covers the history button: $icon / $plus", !icon.overlaps(plus))
        press(historyButton())

        waitForText("Rechnungshistorie")
        waitForText("Übersicht")
        waitForText("Abgerechnet (2 Rechnungen)")
        waitForText(eur.format(billed))
        waitForText("Davon überfällig (1)")
        scrollToNode(hasText("Zahlungseingänge:"))
        waitForText("TEST bar", substring = true)

        // Into the new invoice and book a payment there.
        scrollToNode(hasText(number(new)))
        tap(row(number(new)))
        waitForText("Zahlungen")
        press(button("+ Zahlung erfassen"))
        press(dialogButton("Speichern"))
        waitDb { paid(new) > 0 }
        waitForText("Vollständig bezahlt")

        // Back to the history: the new invoice counts as paid.
        press(desc("Zurück"))
        waitForText("Rechnungshistorie")
        scrollToNode(hasText("Übersicht"))
        waitForText(eur.format(20.0 + gross(new)))
        scrollToNode(hasText(number(new)))
        waitForText("Bezahlt")

        // Back to the customer list, then in through the customer's form.
        press(desc("Zurück"))
        scrollToNode(hasText(maria().name))
        tap(row(maria().name))
        press(button("Rechnungshistorie anzeigen"))
        waitForText("Übersicht")
        press(desc("Zurück"))
        waitFor(hasText("Rechnungshistorie anzeigen"))
    }

    /** The task names offers and orders on the customer page; today it shows neither. */
    @Ignore("Bug/gap: customer page shows no offers and no orders (CustomerHistoryScreen.kt:232-250) – M to decide")
    @Test fun offersAndOrdersOnTheCustomerPage() {
        val maria = seedCustomer()
        invoice(maria, daysAgo = 3)
        runBlocking {
            app.offerRepository.saveDraft(
                Offer(customerId = maria, notes = "TEST Angebot"),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Angebotsposten", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD))
            )
            app.orderRepository.save(
                Order(customerId = maria, notes = "TEST Auftrag"),
                listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Auftragsposten", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD))
            )
        }
        startApp()
        goTo("Kunden")
        scrollToNode(hasText(maria().name))
        press(historyButton())
        waitForText("Übersicht")
        assertTrue(compose.onAllNodes(hasText("Angebot", substring = true)).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodes(hasText("Auftr", substring = true)).fetchSemanticsNodes().isNotEmpty())
    }

    private fun scrollListToEnd() {
        val lists = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())
        lists[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        compose.waitForIdle()
    }

    private fun historyButton() = run {
        waitFor(hasContentDescription("Rechnungshistorie"))
        compose.onAllNodes(hasContentDescription("Rechnungshistorie"))[0]
    }
}

@Config(qualifiers = PHONE_GUIDE) class CustomerPagePhoneTest : CustomerPageWalk()
@Config(qualifiers = TABLET) class CustomerPageTabletTest : CustomerPageWalk()
@Config(qualifiers = PHONE_GUIDE) class CustomerPageLargeFontTest : CustomerPageWalk() { override val systemFontScale = 1.5f }
@Config(qualifiers = "w360dp-h740dp-night-xhdpi") class CustomerPageDarkTest : CustomerPageWalk()
