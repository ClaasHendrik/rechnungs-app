package de.chc.rechnung.domain

import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.Reminder
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 746 (Claas 17.12.2026): the page „Offene Posten“ under Geld – what customers still owe, by due date.
 * Its own page instead of a preset filter of the invoice list: writing invoices (Verkauf) and watching
 * the money come in (Geld) are two jobs. Only issued invoices with money still open; payment state is
 * derived (PaymentEvaluator), never stored.
 */
object OpenItems {

    data class Item(
        val invoice: Invoice,
        val customerName: String,
        val open: BigDecimal,
        /** The part of [open] that is overdue: with instalments only the missed ones. */
        val overdueAmount: BigDecimal,
        val dueDate: LocalDate,
        val overdue: Boolean,
        /** Days past the due date (0 when not overdue). */
        val daysOverdue: Long,
        /** The latest reminder letter sent for what is open now, if any. */
        val lastReminder: Reminder?,
        val status: PaymentStatus
    )

    data class Summary(val overdue: List<Item>, val notDue: List<Item>) {
        val all get() = overdue + notDue
        val totalOpen: BigDecimal get() = all.fold(BigDecimal.ZERO) { a, i -> a + i.open }
        val totalOverdue: BigDecimal get() = overdue.fold(BigDecimal.ZERO) { a, i -> a + i.overdueAmount }
    }

    fun compute(
        invoices: List<Invoice>, items: List<InvoiceLineItem>, payments: List<Payment>, reminders: List<Reminder>,
        names: Map<Long, String>, today: LocalDate = LocalDate.now()
    ): Summary {
        val itemsBy = items.groupBy { it.invoiceId }
        val paysBy = payments.groupBy { it.invoiceId }
        val remBy = reminders.groupBy { it.invoiceId }
        val list = invoices.filter { it.status == InvoiceStatus.FINALIZED }.mapNotNull { inv ->
            val gross = TaxCalculator.totalsFor(inv, itemsBy[inv.id].orEmpty()).grossTotal
            val st = PaymentEvaluator.evaluateInvoice(inv, gross, paysBy[inv.id].orEmpty().map { it.amount }, today)
            val open = st.amountDue
            if (st.isFullyPaid || open.signum() <= 0) return@mapNotNull null
            Item(
                invoice = inv, customerName = names[inv.customerId] ?: "–", open = open, overdueAmount = st.overdueAmount, dueDate = st.dueDate,
                overdue = st.isOverdue, daysOverdue = if (st.isOverdue) ChronoUnit.DAYS.between(st.dueDate, today).coerceAtLeast(0) else 0,
                lastReminder = Reminders.stage(remBy[inv.id].orEmpty(), st).last, status = st
            )
        }
        // Oldest due date first: what has waited longest comes first.
        val order = compareBy<Item>({ it.dueDate }, { it.invoice.invoiceDate }, { it.invoice.id })
        return Summary(list.filter { it.overdue }.sortedWith(order), list.filter { !it.overdue }.sortedWith(order))
    }
}
