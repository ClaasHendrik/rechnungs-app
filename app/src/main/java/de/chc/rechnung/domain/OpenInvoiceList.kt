package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Read-only list of invoices with money still open, for modules that match incoming payments (Belege & Ausgaben,
 * bank-statement import; S 18.12.2026). Owned by the invoice side, like [PaymentBooking]: modules never read the
 * invoice tables themselves. Same rules as the page „Offene Posten“ ([OpenItems]).
 */
object OpenInvoiceList {
    data class Entry(val invoiceId: Long, val number: String, val customerName: String, val open: Double)

    suspend fun load(app: RechnungApp, today: LocalDate = LocalDate.now()): List<Entry> {
        val db = app.database
        val names = db.customerDao().observeAll().first().associate { it.id to it.name }
        val summary = OpenItems.compute(
            db.invoiceDao().observeAll().first(), db.invoiceLineItemDao().observeAll().first(),
            db.paymentDao().observeAll().first(), db.reminderDao().observeAll().first(), names, today
        )
        return summary.all.map { Entry(it.invoice.id, it.invoice.invoiceNumber.orEmpty(), it.customerName, it.open.toDouble()) }
    }
}
