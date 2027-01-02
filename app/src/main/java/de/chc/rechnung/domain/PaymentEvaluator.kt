package de.chc.rechnung.domain

import de.chc.rechnung.data.InstallmentInterval
import de.chc.rechnung.data.Invoice
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** One rate of an invoice's payment plan. A single-payment invoice has exactly one, for the full amount. */
data class Installment(val number: Int, val dueDate: LocalDate, val amount: BigDecimal)

/** An installment together with how much of the money received so far is counted towards it (oldest rate first). */
data class InstallmentState(
    val installment: Installment,
    val paid: BigDecimal,
    val isPaid: Boolean,
    val isOverdue: Boolean
)

/**
 * How much of an invoice has been paid, how much is still due, and whether
 * it is overdue — derived fresh from the invoice total, its payment plan and
 * its logged [de.chc.rechnung.data.Payment] rows every time, never stored.
 *
 * With installments, an invoice is overdue only when less has been paid than
 * the rates whose due date has already passed: two of three rates paid on
 * time is not overdue, even though money is still open.
 */
data class PaymentStatus(
    val grossTotal: BigDecimal,
    val amountPaid: BigDecimal,
    val amountDue: BigDecimal,
    val isFullyPaid: Boolean,
    val isOverdue: Boolean,
    /** When the next money is due (the first rate not fully covered yet); the last rate's date once everything is paid. */
    val dueDate: LocalDate,
    /** The part of [amountDue] whose due date has already passed (0 if not overdue). */
    val overdueAmount: BigDecimal = BigDecimal.ZERO.setScale(2),
    val installments: List<InstallmentState> = emptyList()
) {
    val inInstallments: Boolean get() = installments.size > 1

    /** Paid beyond the total (0 if not). For totals of zero and above: [amountPaid] + [amountDue] - this = [grossTotal]. */
    val overpaid: BigDecimal get() = overpaid(amountPaid, grossTotal)

    companion object {
        /** Never with a minus total (a return): there nobody has paid too much, the business owes the money. */
        fun overpaid(paid: BigDecimal, gross: BigDecimal): BigDecimal = if (gross.signum() < 0) BigDecimal.ZERO else (paid - gross).max(BigDecimal.ZERO)
    }
}

/** Due date of the single payment or first installment; older invoices without the field fall back to date + payment term. */
fun Invoice.firstDue(): LocalDate = firstDueDate ?: invoiceDate.plusDays(paymentTermsDays.toLong())

/** Days from the invoice date to the due date. The stored number can be another one in a draft with a due date of its own. */
fun Invoice.termDays(): Int = if (paymentTerms != de.chc.rechnung.data.PaymentTerms.DAYS) paymentTermsDays
    else java.time.temporal.ChronoUnit.DAYS.between(invoiceDate, firstDue()).toInt().coerceAtLeast(0)

object InstallmentPlan {
    private fun money(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP)

    /** Equal rates, rounded down to the cent; the remainder goes on the last rate so the sum is exactly [gross]. */
    fun schedule(gross: BigDecimal, count: Int, interval: InstallmentInterval, firstDue: LocalDate): List<Installment> {
        val n = count.coerceAtLeast(1)
        val total = money(gross)
        val rate = total.divide(BigDecimal(n), 2, RoundingMode.DOWN)
        return (0 until n).map { i ->
            val date = when (interval) {
                InstallmentInterval.WEEKLY -> firstDue.plusWeeks(i.toLong())
                InstallmentInterval.BIWEEKLY -> firstDue.plusWeeks(2L * i)
                InstallmentInterval.MONTHLY -> firstDue.plusMonths(i.toLong())
            }
            val amount = if (i == n - 1) total - rate * BigDecimal(n - 1) else rate
            Installment(i + 1, date, amount)
        }
    }

    fun forInvoice(invoice: Invoice, gross: BigDecimal): List<Installment> =
        schedule(gross, invoice.installmentCount, invoice.installmentInterval, invoice.firstDue())
}

object PaymentEvaluator {
    private fun money(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

    /** Single payment due on [dueDate] — kept for callers without a payment plan. */
    fun evaluate(
        grossTotal: BigDecimal,
        paymentAmounts: List<Double>,
        dueDate: LocalDate,
        today: LocalDate = LocalDate.now()
    ): PaymentStatus = evaluateSchedule(grossTotal, paymentAmounts, listOf(Installment(1, dueDate, money(grossTotal))), today)

    /** The usual entry point: uses the invoice's own plan (installments, first due date). */
    fun evaluateInvoice(invoice: Invoice, grossTotal: BigDecimal, paymentAmounts: List<Double>, today: LocalDate = LocalDate.now()): PaymentStatus =
        evaluateSchedule(grossTotal, paymentAmounts, InstallmentPlan.forInvoice(invoice, grossTotal), today)

    fun evaluateSchedule(
        grossTotal: BigDecimal,
        paymentAmounts: List<Double>,
        schedule: List<Installment>,
        today: LocalDate = LocalDate.now()
    ): PaymentStatus {
        val paid = money(paymentAmounts.fold(BigDecimal.ZERO) { acc, v -> acc + BigDecimal.valueOf(v) })
        val due = money(grossTotal - paid)
        val fullyPaid = due.signum() <= 0

        // Money received is counted against the oldest rate first.
        var remaining = paid
        val states = schedule.map { inst ->
            val part = remaining.min(inst.amount).max(BigDecimal.ZERO)
            remaining -= part
            val covered = part.compareTo(inst.amount) >= 0
            InstallmentState(inst, money(part), covered, !covered && today.isAfter(inst.dueDate))
        }
        val dueByNow = schedule.filter { today.isAfter(it.dueDate) }.fold(BigDecimal.ZERO) { acc, i -> acc + i.amount }
        val overdueAmount = if (fullyPaid) BigDecimal.ZERO else (dueByNow - paid).max(BigDecimal.ZERO)
        val nextDue = states.firstOrNull { !it.isPaid }?.installment?.dueDate ?: schedule.last().dueDate

        return PaymentStatus(
            grossTotal = grossTotal,
            amountPaid = paid,
            amountDue = if (fullyPaid) BigDecimal.ZERO.setScale(2) else due,
            isFullyPaid = fullyPaid,
            isOverdue = overdueAmount.signum() > 0,
            dueDate = nextDue,
            overdueAmount = money(overdueAmount),
            installments = states
        )
    }
}
