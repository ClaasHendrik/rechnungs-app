package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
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

    /** Open amount of the invoice today (0 when paid). */
    suspend fun openAmount(app: RechnungApp, invoiceId: Long, today: LocalDate = LocalDate.now()): BigDecimal {
        val db = app.database
        val inv = db.invoiceDao().getById(invoiceId) ?: return BigDecimal.ZERO
        val gross = TaxCalculator.totalsFor(inv, db.invoiceLineItemDao().getForInvoice(invoiceId)).grossTotal
        return PaymentEvaluator.evaluateInvoice(inv, gross, db.paymentDao().getForInvoice(invoiceId).map { it.amount }, today).amountDue.max(BigDecimal.ZERO)
    }

    /** The stage the next letter would have, or null when all three were sent. */
    suspend fun nextLevel(app: RechnungApp, invoiceId: Long): Int? {
        val last = app.database.reminderDao().getForInvoice(invoiceId).maxOfOrNull { it.level } ?: 0
        return if (last >= Reminder.MAX_LEVEL) null else last + 1
    }

    /** [formKey]: one opened dialog makes one letter; sent again, the first letter comes back instead of the next stage. */
    suspend fun create(app: RechnungApp, invoiceId: Long, today: LocalDate, deadlineDays: Long, fee: Double, formKey: String? = null): Reminder =
        app.database.withTransaction { createOnce(app, invoiceId, today, deadlineDays, fee, formKey) }

    private suspend fun createOnce(app: RechnungApp, invoiceId: Long, today: LocalDate, deadlineDays: Long, fee: Double, formKey: String?): Reminder {
        val db = app.database
        FormKeys.stored(db, formKey)?.let { id -> db.reminderDao().getForInvoice(invoiceId).firstOrNull { it.id == id }?.let { return it } }
        val inv = db.invoiceDao().getById(invoiceId) ?: throw Problem("Rechnung nicht gefunden.")
        if (inv.status != InvoiceStatus.FINALIZED) throw Problem("Nur für abgeschlossene, nicht stornierte Rechnungen.")
        val open = openAmount(app, invoiceId, today)
        if (open.signum() <= 0) throw Problem("Die Rechnung ist bereits bezahlt.")
        val level = nextLevel(app, invoiceId) ?: throw Problem("Es wurden bereits alle drei Stufen verschickt.")
        if (deadlineDays < 1) throw Problem("Die neue Frist muss mindestens einen Tag betragen.")
        if (fee < 0) throw Problem("Die Gebühr darf nicht negativ sein.")
        val r = Reminder(invoiceId = invoiceId, level = level, date = today, deadline = today.plusDays(deadlineDays), fee = fee, openAmount = open.toDouble())
        return r.copy(id = db.reminderDao().upsert(r)).also { FormKeys.remember(db, formKey, "reminder", it.id) }
    }

}
