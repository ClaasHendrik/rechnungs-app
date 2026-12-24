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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One test per class: the harness keeps one database across the methods of a class. */
abstract class CustomerPageSteps : ScreenWalk() {

    protected fun scrollListToEnd() {
        val lists = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())
        lists[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        compose.waitForIdle()
    }

    protected fun historyButton() = run {
        waitFor(hasContentDescription("Rechnungshistorie"))
        compose.onAllNodes(hasContentDescription("Rechnungshistorie"))[0]
    }
}

/**
 * Customer page: from the customer list (and from the customer's form) to the history, into an invoice, a payment
 * there, and back twice. The totals must follow the payment.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class CustomerPageWalk : CustomerPageSteps() {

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
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class CustomerDocsWalk : CustomerPageSteps() {

    /** Offers and orders on the customer page: newest three, „Alle anzeigen“, into one and back to the same place. */
    @Test fun offersAndOrdersOnTheCustomerPage() {
        val maria = seedCustomer()
        invoice(maria, daysAgo = 3)
        runBlocking {
            // Five offers on five days, 10 € to 50 € net: the two oldest wait behind „Alle anzeigen“.
            (1..5).forEach { n ->
                app.offerRepository.saveDraft(
                    Offer(customerId = maria, offerDate = java.time.LocalDate.now().minusDays(20L - n)),
                    listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Angebotsposten", unitPriceNet = 10.0 * n, taxRateType = TaxRateType.STANDARD))
                )
            }
            app.orderRepository.save(
                Order(customerId = maria, notes = "TEST Auftrag"),
                listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Auftragsposten", unitPriceNet = 77.0, taxRateType = TaxRateType.STANDARD))
            )
        }
        startApp()
        goTo("Kunden")
        scrollToNode(hasText(maria().name))
        scrollToNode(hasContentDescription("Rechnungshistorie"))
        scrollListToEnd()
        press(historyButton())
        waitForText("Übersicht")
        waitForText("Abgerechnet (1 Rechnung)")
        scrollToNode(hasText("Alle anzeigen (5)"))
        waitForText(eur.format(50.0))
        assertTrue(compose.onAllNodes(hasText(eur.format(10.0))).fetchSemanticsNodes().isEmpty())
        press(button("Alle anzeigen (5)"))
        scrollToNode(hasText(eur.format(10.0)))
        press(row(eur.format(10.0)))
        waitForText("TEST Angebotsposten", substring = true)
        press(desc("Zurück"))
        // Still opened out and still at that offer.
        waitForText(eur.format(10.0))
        waitForText("Weniger anzeigen")

        scrollToNode(hasText(eur.format(77.0)))
        press(row(eur.format(77.0)))
        waitForText("TEST Auftragsposten", substring = true)
        press(desc("Zurück"))
        waitForText(eur.format(77.0))
    }
}

@Config(qualifiers = PHONE_GUIDE) class CustomerPagePhoneTest : CustomerPageWalk()
@Config(qualifiers = TABLET) class CustomerPageTabletTest : CustomerPageWalk()
@Config(qualifiers = PHONE_GUIDE) class CustomerPageLargeFontTest : CustomerPageWalk() { override val systemFontScale = 1.5f }
@Config(qualifiers = PHONE_GUIDE) class CustomerPageHugeFontTest : CustomerPageWalk() { override val systemFontScale = 2.0f }
@Config(qualifiers = "w360dp-h740dp-night-xhdpi") class CustomerPageDarkTest : CustomerPageWalk()

@Config(qualifiers = PHONE_GUIDE) class CustomerDocsPhoneTest : CustomerDocsWalk()
@Config(qualifiers = TABLET) class CustomerDocsTabletTest : CustomerDocsWalk()
@Config(qualifiers = PHONE_GUIDE) class CustomerDocsLargeFontTest : CustomerDocsWalk() { override val systemFontScale = 1.5f }
@Config(qualifiers = PHONE_GUIDE) class CustomerDocsHugeFontTest : CustomerDocsWalk() { override val systemFontScale = 2.0f }
@Config(qualifiers = "w360dp-h740dp-night-xhdpi") class CustomerDocsDarkTest : CustomerDocsWalk()
