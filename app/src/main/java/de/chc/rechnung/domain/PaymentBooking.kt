package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeEntry
import java.time.LocalDate

/**
 * The one way a module books a payment onto an invoice (17.12.2026, for the Belege bank-statement matching).
 * Owned by the invoice side; modules never write payments directly.
 */
object PaymentBooking {
    suspend fun book(app: RechnungApp, invoiceId: Long, amount: Double, date: LocalDate, note: String) =
        app.invoiceRepository.addPayment(invoiceId, amount, date, note)

    /**
     * 770: books the bank line [lineId] once. Line status and payment are written in one transaction, so a repeat (lost
     * answer, double tap, app stopped in between) finds the line booked and adds nothing.
     */
    suspend fun bookBankLine(app: RechnungApp, lineId: Long, invoiceId: Long, amount: Double, date: LocalDate, note: String) {
        val dao = app.database.bankLineDao()
        // Less than the bank line is fine (part of it), more cannot have arrived with it.
        dao.getById(lineId)?.let { require(!(amount > it.amount + HALF_A_CENT)) { "Der Betrag ist höher als die Zahlung auf dem Kontoauszug." } }
        // Before the open check: after the first booking the invoice is usually paid, and a repeat must still get its OK.
        if (BelegeEntry.bankLineBooked(dao, lineId, invoiceId)) return
        requireOpen(app, invoiceId, amount)
        app.database.withTransaction {
            if (!BelegeEntry.bankLineBooked(dao, lineId, invoiceId)) {
                BelegeEntry.markBankLineBooked(dao, lineId, invoiceId)
                book(app, invoiceId, amount, date, note)
            }
        }
    }

    private const val HALF_A_CENT = 0.005

    /** The invoice must be open and the amount positive; more than the open amount is allowed (a customer can overpay). */
    suspend fun requireOpen(app: RechnungApp, invoiceId: Long, amount: Double) {
        OpenInvoiceList.load(app).firstOrNull { it.invoiceId == invoiceId } ?: error("Diese Rechnung ist in Kontor nicht mehr offen.")
        require(amount > 0.0) { "Der Betrag muss größer als 0 sein." }
        require(Amounts.isPlausible(amount)) { "Der Betrag ist keine gültige Zahl." }
    }
}
