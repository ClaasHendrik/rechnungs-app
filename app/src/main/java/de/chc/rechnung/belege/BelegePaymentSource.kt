package de.chc.rechnung.belege

import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Outgoing bank payments and receipts for matching them (M2, 23.12.2026). Owned by Belege, like [BelegeExportSource]: Kontor's
 * `ausgang` package, which knows supplier invoices too, sees only the types declared here. Amounts are in cents.
 */
object BelegePaymentSource {
    /** Money that left the account; [cents] is positive. [finished] = „Ohne Beleg erledigt“. */
    data class Payment(val id: Long, val date: LocalDate, val cents: Long, val payee: String, val iban: String, val reference: String, val finished: Boolean)

    /** [byBank]: recorded as paid by transfer or card, so a bank payment is expected. */
    data class Receipt(val id: Long, val date: LocalDate, val supplier: String, val number: String, val cents: Long, val byBank: Boolean)

    private fun cents(amount: Double) = Math.round(amount * 100)

    private fun payment(l: BankLine) = if (l.amount >= 0) null else
        Payment(l.id, l.bookingDate, -cents(l.amount), l.counterparty, l.iban, l.reference, finished = l.statusEnum != BankLineStatus.NEW)

    private fun receipt(e: Expense) = Receipt(e.id, e.date, e.supplier, e.receiptNumber, cents(e.gross),
        byBank = e.paidWithEnum == PaidWith.BANK || e.paidWithEnum == PaidWith.CARD)

    /** Newest first. */
    fun observePayments(app: RechnungApp): Flow<List<Payment>> = app.database.bankLineDao().observeAll().map { it.mapNotNull(::payment) }
    suspend fun payments(app: RechnungApp): List<Payment> = app.database.bankLineDao().getAll().mapNotNull(::payment)
    suspend fun payment(app: RechnungApp, id: Long): Payment? = app.database.bankLineDao().getById(id)?.let(::payment)

    fun observeReceipts(app: RechnungApp): Flow<List<Receipt>> = app.database.expenseDao().observeAll().map { it.map(::receipt) }
    suspend fun receipts(app: RechnungApp): List<Receipt> = app.database.expenseDao().getAll().map(::receipt)
    suspend fun receipt(app: RechnungApp, id: Long): Receipt? = app.database.expenseDao().getById(id)?.let(::receipt)

    /** „Ohne Beleg erledigt“ and back; run it in a transaction. Incoming money and unknown ids are left alone. */
    suspend fun setFinished(app: RechnungApp, id: Long, finished: Boolean) {
        val p = payment(app, id) ?: return
        if (p.finished != finished) app.database.bankLineDao().setStatus(id, (if (finished) BankLineStatus.IGNORED else BankLineStatus.NEW).name, null)
    }
}
