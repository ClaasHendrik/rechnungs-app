package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import java.time.LocalDate

/**
 * Bank matching in the Belege app (step 1): open invoices and payments live in Kontor. Until Kontor answers over the
 * Verbund channel (`invoices/open`, `payments.book`, a later step), the list is empty, so no payment can be booked
 * here and imported bank lines simply wait. Same names as Kontor's objects, so the shared Belege code is unchanged.
 */
object OpenInvoiceList {
    data class Entry(val invoiceId: Long, val number: String, val customerName: String, val open: Double)

    @Suppress("UNUSED_PARAMETER")
    suspend fun load(app: RechnungApp, today: LocalDate = LocalDate.now()): List<Entry> = emptyList()
}

object PaymentBooking {
    @Suppress("UNUSED_PARAMETER")
    suspend fun book(app: RechnungApp, invoiceId: Long, amount: Double, date: LocalDate, note: String): Unit =
        error("Zahlungen werden in Kontor gebucht.")
}
