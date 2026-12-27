package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Reminder
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Mahnwesen (0.8.0, Claas: three stages, deadline 10 days, optional fee, no interest):
 * Zahlungserinnerung → 1. Mahnung → 2. Mahnung for an issued, not fully paid invoice.
 * Home (HomeSummary) shows the stage next to each overdue invoice.
 */
object Reminders {
    const val DEFAULT_DEADLINE_DAYS = 10L

    class Problem(message: String) : de.chc.rechnung.ui.components.Refusal(message)

    private suspend fun status(app: RechnungApp, inv: Invoice, today: LocalDate): PaymentStatus {
        val gross = TaxCalculator.totalsFor(inv, app.database.invoiceLineItemDao().getForInvoice(inv.id)).grossTotal
        return PaymentEvaluator.evaluateInvoice(inv, gross, app.database.paymentDao().getForInvoice(inv.id).map { it.amount }, today)
    }

    /** Open amount of the invoice today (0 when paid). */
    suspend fun openAmount(app: RechnungApp, invoiceId: Long, today: LocalDate = LocalDate.now()): BigDecimal =
        app.database.invoiceDao().getById(invoiceId)?.let { status(app, it, today).amountDue.max(BigDecimal.ZERO) } ?: BigDecimal.ZERO

    /** [last]: the letter that counts for what is open now. [nextLevel]: the stage after it, null when all three were sent. */
    data class Stage(val last: Reminder?, val nextLevel: Int?)

    /**
     * Where the invoice stands with its letters. The only place that decides this. One payment: all its letters, one stage after the other.
     * Instalments: the letters that were about the oldest open one, so a newly missed one starts with the friendly letter.
     */
    fun stage(letters: List<Reminder>, status: PaymentStatus): Stage {
        if (!status.inInstallments) {
            val last = letters.maxWithOrNull(compareBy<Reminder>({ it.level }, { it.date }))
            return Stage(last, next(last?.level ?: 0))
        }
        val open = status.installments.firstOrNull { !it.isPaid }?.installment ?: return Stage(letters.maxWithOrNull(inOrder), null)
        val about = letters.filter { isAbout(it, open) }
        return Stage(about.maxWithOrNull(inOrder), next(about.size))
    }

    private fun next(sent: Int) = if (sent >= Reminder.MAX_LEVEL) null else sent + 1

    /** As they were written. */
    val inOrder = compareBy<Reminder>({ it.date }, { it.id })

    /** A letter is about its first instalment and all after it that were due by then; one from before schema 45 about all that were due by then. */
    fun isAbout(letter: Reminder, installment: Installment): Boolean =
        installment.number >= (letter.firstInstallment ?: 1) && installment.dueDate.isBefore(letter.date)

    /** The stage the next letter would have, or null when all three were sent. */
    suspend fun nextLevel(app: RechnungApp, invoiceId: Long, today: LocalDate = LocalDate.now()): Int? {
        val inv = app.database.invoiceDao().getById(invoiceId) ?: return null
        return stage(app.database.reminderDao().getForInvoice(invoiceId), status(app, inv, today)).nextLevel
    }

    /** Why no letter can be made yet: an invoice in instalments of which none is overdue. One payment: always possible. */
    fun notYet(status: PaymentStatus): String? =
        if (!status.inInstallments || status.isFullyPaid || status.isOverdue) null
        else "Es ist noch keine Rate überfällig. Die nächste ist am ${status.dueDate.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))} fällig."

    /** [formKey]: one opened dialog makes one letter; sent again, the first letter comes back instead of the next stage. */
    suspend fun create(app: RechnungApp, invoiceId: Long, today: LocalDate, deadlineDays: Long, fee: Double, formKey: String? = null): Reminder =
        app.database.withTransaction { createOnce(app, invoiceId, today, deadlineDays, fee, formKey) }

    private suspend fun createOnce(app: RechnungApp, invoiceId: Long, today: LocalDate, deadlineDays: Long, fee: Double, formKey: String?): Reminder {
        val db = app.database
        FormKeys.stored(db, formKey)?.let { id -> db.reminderDao().getForInvoice(invoiceId).firstOrNull { it.id == id }?.let { return it } }
        val inv = db.invoiceDao().getById(invoiceId) ?: throw Problem("Rechnung nicht gefunden.")
        if (inv.status != InvoiceStatus.FINALIZED) throw Problem("Nur für abgeschlossene, nicht stornierte Rechnungen.")
        val st = status(app, inv, today)
        if (st.amountDue.signum() <= 0) throw Problem("Die Rechnung ist bereits bezahlt.")
        notYet(st)?.let { throw Problem(it) }
        val level = stage(db.reminderDao().getForInvoice(invoiceId), st).nextLevel ?: throw Problem("Es wurden bereits alle drei Stufen verschickt.")
        if (deadlineDays < 1) throw Problem("Die neue Frist muss mindestens einen Tag betragen.")
        if (fee < 0) throw Problem("Die Gebühr darf nicht negativ sein.")
        val r = Reminder(invoiceId = invoiceId, level = level, date = today, deadline = today.plusDays(deadlineDays), fee = fee,
            openAmount = (if (st.inInstallments) st.overdueAmount else st.amountDue).toDouble(),
            firstInstallment = if (st.inInstallments) st.installments.first { !it.isPaid }.installment.number else null,
            laterAmount = if (st.inInstallments) (st.amountDue - st.overdueAmount).toDouble() else 0.0)
        return r.copy(id = db.reminderDao().upsert(r)).also { FormKeys.remember(db, formKey, "reminder", it.id) }
    }

}
