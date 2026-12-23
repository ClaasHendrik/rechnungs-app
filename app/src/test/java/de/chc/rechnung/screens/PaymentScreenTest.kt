package de.chc.rechnung.screens

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.guide.TABLET
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Book, split (two part payments) and undo a payment in the invoice; then a payment from „Offene Posten“ that is higher
 * than the open amount, and a part payment on an invoice with instalments.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class PaymentWalk : ScreenWalk() {

    /** False on phones: the storno warning there never gets idle (see [LoudDialogPhoneTest]); booked through the repository then. */
    protected open val undoInScreen: Boolean = true

    @Test fun bookSplitUndo() {
        val maria = seedCustomer()
        val id = invoice(maria, daysAgo = 3)
        val rates = invoice(maria, daysAgo = 2, qty = 3.0, installments = 3)
        val total = gross(id)
        startApp()

        waitFor(hasContentDescription("Neue Rechnung"))
        tap(row(number(id)))
        waitForText("Zahlungen")

        // First part: cancel once, then book 50 €.
        press(button("+ Zahlung erfassen"))
        press(dialogButton("Abbrechen"))
        assertEquals(0.0, paid(id), 0.001)

        press(button("+ Zahlung erfassen"))
        field("Betrag (€)").performTextReplacement("50,00")
        typeNoFocus(field("Notiz (optional)"), "TEST bar")
        press(dialogButton("Speichern"))
        waitDb { paid(id) == 50.0 }
        waitForText("Offen: ${eur.format(total - 50.0)}", substring = true)

        // Second part: the dialog offers the rest as a chip.
        press(button("+ Zahlung erfassen"))
        press(button("Offen: ${eur.format(total - 50.0)} – übernehmen"))
        press(dialogButton("Speichern"))
        waitDb { paid(id) == total }
        waitForText("Vollständig bezahlt")

        // Undo the first part: needs a reason, the payment stays visible.
        if (undoInScreen) {
            press(button("Stornieren"))
            waitForText("Zahlung stornieren?")
            typeNoFocus(field("Grund (z. B. doppelt erfasst)"), "TEST doppelt")
            press(dialogButton("Zahlung stornieren"))
        } else runBlocking {
            app.invoiceRepository.reversePayment(app.database.paymentDao().getForInvoice(id).first(), "TEST doppelt")
        }
        waitDb { app.database.paymentDao().getForInvoice(id).size == 3 }
        waitForText("Stornobuchung", substring = true)
        assertTrue("one of the two parts is left", listOf(50.0, total - 50.0).any { kotlin.math.abs(paid(id) - it) < 0.001 })
        assertEquals(0, compose.onAllNodes(hasText("Vollständig bezahlt")).fetchSemanticsNodes().size)
        val rest = total - paid(id)

        // The rest again, this time from „Offene Posten“, with too much: it asks before it saves.
        goTo("Offene Posten")
        waitForText("Noch nicht fällig")
        // Wait for the card to show what is really open: the page draws before the payments have loaded.
        waitForText(eur.format(rest))
        // The cards are in due order; the invoice dated first is the first card.
        press(button("Zahlung erfassen"))
        waitFor(androidx.compose.ui.test.hasSetTextAction() and hasText("Betrag (€)"))
        field("Betrag (€)").performTextReplacement("%.2f".format(java.util.Locale.GERMANY, rest + 10.0))
        press(dialogButton("Speichern"))
        waitForText("Betrag höher als offener Betrag – trotzdem speichern?", substring = true)
        press(dialogButton("Trotzdem speichern"))
        waitDb { kotlin.math.abs(paid(id) - (total + 10.0)) < 0.001 }
        waitForText("Zahlung für ${number(id)} gespeichert.")

        // Instalments: a part payment shows as „teilweise“ on the second instalment.
        goTo("Rechnungen")
        tap(row(number(rates)))
        waitForText("Raten")
        press(button("+ Zahlung erfassen"))
        val third = runBlocking { gross(rates) } / 3
        field("Betrag (€)").performTextReplacement("%.2f".format(java.util.Locale.GERMANY, third + 5.0))
        press(dialogButton("Speichern"))
        waitDb { paid(rates) > 0 }
        waitForText("· bezahlt", substring = true)
        waitForText("teilweise (${eur.format(5.0)})", substring = true)
    }
}

@Config(qualifiers = PHONE_GUIDE) class PaymentPhoneTest : PaymentWalk() { override val undoInScreen = false }
@Config(qualifiers = TABLET) class PaymentTabletTest : PaymentWalk()
@Config(qualifiers = PHONE_GUIDE) class PaymentLargeFontTest : PaymentWalk() { override val systemFontScale = 1.5f; override val undoInScreen = false }
@Config(qualifiers = "w360dp-h740dp-night-xhdpi") class PaymentDarkTest : PaymentWalk() { override val undoInScreen = false }
