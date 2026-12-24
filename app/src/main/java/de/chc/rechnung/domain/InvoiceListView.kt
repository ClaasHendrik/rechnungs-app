package de.chc.rechnung.domain

import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Views and sorting of the invoice list (0.8.0). A view narrows which invoices show, a sort only
 * changes their order. Payment state is always derived (PaymentEvaluator), never stored.
 */
object InvoiceListView {

    // 743 (rule 3, Claas 17.12.2026): no "Entwürfe" view any more. Unfinished invoices show at the top of every
    // view that contains them ("Alle"), labelled „Zum Prüfen“. A stored "DRAFTS" falls back to "Alle".
    enum class View(val label: String) {
        ALL("Alle"), OPEN("Offen"), OVERDUE("Überfällig"), PAID("Bezahlt"),
        CANCELLED("Storniert"), IMPORTED("Importiert")
    }

    enum class Sort(val label: String) { DATE("Datum"), NUMBER("Nummer"), CUSTOMER("Kunde"), AMOUNT("Betrag"), OPEN("Offener Betrag") }

    data class Row(val invoice: Invoice, val customerName: String, val gross: BigDecimal, val due: BigDecimal, val paid: Boolean, val overdue: Boolean)

    fun rows(invoices: List<Invoice>, items: List<InvoiceLineItem>, payments: List<Payment>, names: Map<Long, String>, smallBusinessToday: Boolean?, today: LocalDate = LocalDate.now()): List<Row> {
        val itemsBy = items.groupBy { it.invoiceId }
        val paysBy = payments.groupBy { it.invoiceId }
        return invoices.map { inv ->
            val gross = TaxCalculator.totalsFor(TaxCalculator.asShown(inv, smallBusinessToday), itemsBy[inv.id].orEmpty()).grossTotal
            if (inv.status == InvoiceStatus.FINALIZED) {
                val st = PaymentEvaluator.evaluateInvoice(inv, gross, paysBy[inv.id].orEmpty().map { it.amount }, today)
                Row(inv, names[inv.customerId] ?: "–", gross, st.amountDue.max(BigDecimal.ZERO), st.isFullyPaid, st.isOverdue)
            } else Row(inv, names[inv.customerId] ?: "–", gross, BigDecimal.ZERO, false, false)
        }
    }

    fun matches(r: Row, view: View): Boolean = when (view) {
        View.ALL -> true
        View.OPEN -> r.invoice.status == InvoiceStatus.FINALIZED && !r.paid
        View.OVERDUE -> r.invoice.status == InvoiceStatus.FINALIZED && r.overdue
        View.PAID -> r.invoice.status == InvoiceStatus.FINALIZED && r.paid
        View.CANCELLED -> r.invoice.status == InvoiceStatus.CANCELLED
        View.IMPORTED -> r.invoice.isImported
    }

    fun apply(rows: List<Row>, view: View, sort: Sort, descending: Boolean): List<Row> {
        val filtered = rows.filter { matches(it, view) }
        val cmp: Comparator<Row> = when (sort) {
            Sort.DATE -> compareBy<Row>({ it.invoice.invoiceDate }, { it.invoice.invoiceYear ?: 0 }, { it.invoice.invoiceSeq ?: 0 }, { it.invoice.id })
            Sort.NUMBER -> compareBy<Row>({ it.invoice.invoiceNumber == null }, { it.invoice.invoiceYear ?: 0 }, { it.invoice.invoiceSeq ?: 0 }, { it.invoice.invoiceNumber ?: "" }, { it.invoice.id })
            Sort.CUSTOMER -> compareBy<Row>({ it.customerName.lowercase() }, { it.invoice.invoiceDate })
            Sort.AMOUNT -> compareBy<Row>({ it.gross }, { it.invoice.invoiceDate })
            Sort.OPEN -> compareBy<Row>({ it.due }, { it.invoice.invoiceDate })
        }
        // 743: invoices still to check („Zum Prüfen“) first, then the chosen order.
        return filtered.sortedWith(compareBy<Row> { it.invoice.status != InvoiceStatus.DRAFT }.then(if (descending) cmp.reversed() else cmp))
    }

    /**
     * 769: the filters worth showing – „Alle“, those with entries, and always the [current] one, so the chosen filter
     * never vanishes under the user (e.g. „Offen“ after the last payment).
     */
    fun offered(rows: List<Row>, current: View): List<Pair<View, Int>> =
        View.values().map { v -> v to rows.count { matches(it, v) } }.filter { (v, n) -> n > 0 || v == View.ALL || v == current }

    fun parseView(s: String) = View.values().firstOrNull { it.name == s } ?: View.ALL
    fun parseSort(s: String) = Sort.values().firstOrNull { it.name == s } ?: Sort.DATE
}
