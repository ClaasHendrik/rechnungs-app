package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import java.time.LocalDate

/**
 * The one way a module books a payment onto an invoice (17.12.2026, for the Belege bank-statement matching).
 * Owned by the invoice side; modules never write payments directly.
 */
object PaymentBooking {
    suspend fun book(app: RechnungApp, invoiceId: Long, amount: Double, date: LocalDate, note: String) =
        app.invoiceRepository.addPayment(invoiceId, amount, date, note)
}
