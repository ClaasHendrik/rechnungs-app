package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import kotlinx.coroutines.flow.first
import java.math.BigDecimal

/**
 * Per-customer billing history ("Rechnungshistorie"), always computed fresh
 * from invoices + line items + logged payments — nothing is stored
 * redundantly, so it can never drift out of sync with the invoices themselves.
 *
 * Only FINALIZED invoices count towards billed/paid/outstanding/overdue:
 * drafts aren't bills yet, and cancelled invoices are no longer owed. Both
 * are still listed in the history (with their own status), just not summed.
 */
object CustomerBilling {

    data class InvoiceEntry(
        val invoice: Invoice,
        val totals: InvoiceTotals,
        val payments: List<Payment>,
        /** Null unless the invoice is FINALIZED. */
        val paymentStatus: PaymentStatus?
    )

    data class Summary(
        val entries: List<InvoiceEntry>,
        val finalizedCount: Int,
        val draftCount: Int,
        val cancelledCount: Int,
        val totalBilled: BigDecimal,
        val totalPaid: BigDecimal,
        val totalOutstanding: BigDecimal,
        val totalOverdue: BigDecimal,
        val overdueCount: Int,
        /** Paid beyond the total, over all finished invoices; without returns totalPaid + totalOutstanding - this = totalBilled. */
        val totalOverpaid: BigDecimal
    )

    suspend fun summarize(db: AppDatabase, customerId: Long, smallBusinessToday: Boolean): Summary =
        summarizeInvoices(db, db.invoiceDao().observeAll().first().filter { it.customerId == customerId }, smallBusinessToday)

    /** One summary per customer that has at least one invoice — loads the invoice list only once (for the customer overview list). */
    suspend fun summarizeAll(db: AppDatabase, smallBusinessToday: Boolean): Map<Long, Summary> =
        db.invoiceDao().observeAll().first()
            .groupBy { it.customerId }
            .mapValues { (_, invoices) -> summarizeInvoices(db, invoices, smallBusinessToday) }

    private suspend fun summarizeInvoices(db: AppDatabase, invoices: List<Invoice>, smallBusinessToday: Boolean): Summary {
        val entries = invoices.map { invoice ->
            val items = db.invoiceLineItemDao().getForInvoice(invoice.id)
            val totals = TaxCalculator.totalsFor(TaxCalculator.asShown(invoice, smallBusinessToday), items)
            val payments = db.paymentDao().getForInvoice(invoice.id)
            val status = if (invoice.status == InvoiceStatus.FINALIZED) {
                PaymentEvaluator.evaluateInvoice(invoice, totals.grossTotal, payments.map { it.amount })
            } else null
            InvoiceEntry(invoice, totals, payments, status)
        }

        val finalized = entries.filter { it.paymentStatus != null }
        fun sum(selector: (InvoiceEntry) -> BigDecimal) = finalized.fold(BigDecimal.ZERO) { acc, e -> acc + selector(e) }

        return Summary(
            entries = entries,
            finalizedCount = finalized.size,
            draftCount = entries.count { it.invoice.status == InvoiceStatus.DRAFT },
            cancelledCount = entries.count { it.invoice.status == InvoiceStatus.CANCELLED },
            totalBilled = sum { it.paymentStatus!!.grossTotal },
            totalPaid = sum { it.paymentStatus!!.amountPaid },
            totalOutstanding = sum { it.paymentStatus!!.amountDue },
            totalOverdue = sum { it.paymentStatus!!.overdueAmount },
            overdueCount = finalized.count { it.paymentStatus!!.isOverdue },
            totalOverpaid = sum { it.paymentStatus!!.overpaid }
        )
    }
}
