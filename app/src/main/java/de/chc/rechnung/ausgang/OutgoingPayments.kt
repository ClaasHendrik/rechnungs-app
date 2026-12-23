package de.chc.rechnung.ausgang

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ausgang.OutgoingMatch.Doc
import de.chc.rechnung.ausgang.OutgoingMatch.Kind
import de.chc.rechnung.ausgang.OutgoingMatch.cents
import de.chc.rechnung.belege.BelegePaymentSource
import de.chc.rechnung.belege.BelegePaymentSource.Payment
import de.chc.rechnung.belege.BelegePaymentSource.Receipt
import de.chc.rechnung.data.BankLineLink
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.verbund.BelegeMoved

/**
 * Outgoing bank payments ↔ receipts and supplier invoices (M2, 23.12.2026). A match is a link, not a booking: amount, date,
 * tax, category and „Bezahlt mit“ of the document stay as they are, so exports book the same as before and a receipt
 * already given to the tax advisor needs no correction. Only the reminder [ReceivedInvoice.paid] follows a match.
 * Every write reads and checks again inside one transaction: once only, both or nothing.
 */
object OutgoingPayments {

    /**
     * The part of a payment that belongs to one document. [settled]: the user says the supplier invoice is paid although
     * less was paid (Skonto).
     */
    data class Share(val kind: Kind, val docId: Long, val cents: Long, val settled: Boolean = false) : java.io.Serializable

    /** A message the screen shows as it is. */
    class Refused(message: String) : Exception(message)

    /** Belege moved to the Belege app (old installs): Kontor's rows are a copy that every refresh rewrites, links included. */
    fun available(app: RechnungApp): Boolean = BelegeMoved.movedAt(app) == 0L

    /**
     * Links the payment to the documents of [shares]. Asking again for the same shares changes nothing. Returns the
     * ids of the links, also for a repeat, so „Rückgängig“ works after a double tap.
     */
    suspend fun link(app: RechnungApp, lineId: Long, shares: List<Share>): List<Long> {
        requireAvailable(app)
        require(shares.isNotEmpty() && shares.distinctBy { it.kind to it.docId }.size == shares.size) { "Bitte wählen Sie mindestens einen Beleg." }
        val db = app.database
        val dao = db.outgoingDao()
        return db.withTransaction {
            val line = BelegePaymentSource.payment(app, lineId) ?: throw Refused("Diese Zahlung gibt es nicht mehr.")
            val existing = dao.linksOfPayment(lineId)
            // Repeat (double tap): everything asked for is already there.
            val same = shares.mapNotNull { s -> existing.firstOrNull { it.isFor(s.kind, s.docId) && cents(it.amount) == s.cents }?.id }
            if (same.size == shares.size) return@withTransaction same
            if (line.finished) throw Refused("Diese Zahlung ist schon erledigt.")
            if (shares.any { s -> existing.any { it.isFor(s.kind, s.docId) } }) throw Refused("Diese Zahlung ist dem Beleg schon zugeordnet.")
            if (shares.any { it.cents <= 0 }) throw Refused("Der Betrag muss größer als 0 sein.")
            if (existing.sumOf { cents(it.amount) } + shares.sumOf { it.cents } > line.cents) throw Refused("Von dieser Zahlung ist nicht mehr genug übrig.")
            shares.map { s ->
                when (s.kind) {
                    Kind.EXPENSE -> {
                        val e = BelegePaymentSource.receipt(app, s.docId) ?: throw Refused("Diesen Beleg gibt es nicht mehr.")
                        requireOpen(e.cents, dao.linksOfExpense(e.id), s)
                        dao.insert(BankLineLink(bankLineId = lineId, expenseId = e.id, amount = s.cents / 100.0))
                    }
                    Kind.RECEIVED_INVOICE -> {
                        val r = db.receivedInvoiceDao().getById(s.docId) ?: throw Refused("Diese Rechnung gibt es nicht mehr.")
                        if (!payable(r)) throw Refused("Dieser Rechnung kann keine Zahlung zugeordnet werden.")
                        val open = requireOpen(cents(r.grandTotal!!), dao.linksOfInvoice(r.id), s)
                        val marks = !r.paid && (s.settled || s.cents == open)
                        if (marks) ReceivedInvoices.setPaid(app, r, true)
                        dao.insert(BankLineLink(bankLineId = lineId, receivedInvoiceId = r.id, amount = s.cents / 100.0, setPaid = marks))
                    }
                }
            }
        }
    }

    /** What is still unpaid; refuses a share above it. */
    private fun requireOpen(total: Long, links: List<BankLineLink>, s: Share): Long {
        val open = total - links.sumOf { cents(it.amount) }
        if (s.cents > total) throw Refused("Der Beleg ist jetzt niedriger als diese Zahlung. Bitte ordnen Sie sie neu zu.")
        if (s.cents > open) throw Refused("Dafür ist schon eine Zahlung zugeordnet.")
        return open
    }

    /**
     * Takes a link back; a link already gone is fine. „Bezahlt“ goes only if a match had set it (a mark set by hand stays),
     * also when another part payment carried the mark: without this part the invoice is not covered any more.
     */
    suspend fun unlink(app: RechnungApp, linkIds: List<Long>) {
        requireAvailable(app)
        val db = app.database
        val dao = db.outgoingDao()
        db.withTransaction {
            for (id in linkIds) {
                val link = dao.link(id) ?: continue
                val invoiceId = link.receivedInvoiceId
                val markedByMatch = invoiceId != null && dao.linksOfInvoice(invoiceId).any { it.setPaid }
                dao.delete(id)
                if (invoiceId != null && markedByMatch) {
                    dao.clearSetPaid(invoiceId)
                    db.receivedInvoiceDao().getById(invoiceId)?.takeIf { it.paid }?.let { ReceivedInvoices.setPaid(app, it, false) }
                }
            }
        }
    }

    /** „Habe ich bezahlt“ ticked or unticked by the user: from now on it is their mark, taking a match back leaves it alone. */
    suspend fun setPaidByHand(app: RechnungApp, r: ReceivedInvoice, paid: Boolean) = app.database.withTransaction {
        app.database.outgoingDao().clearSetPaid(r.id)
        ReceivedInvoices.setPaid(app, r, paid)
    }

    /** [unlink] that can be taken back: returns the step that restores the links and the „Bezahlt“ marks. */
    suspend fun unlinkWithUndo(app: RechnungApp, links: List<BankLineLink>): suspend () -> Unit {
        val dao = app.database.outgoingDao()
        val shares = links.map { l ->
            val invoiceId = l.receivedInvoiceId
            l.bankLineId to if (invoiceId == null) Share(Kind.EXPENSE, l.expenseId!!, cents(l.amount))
                else Share(Kind.RECEIVED_INVOICE, invoiceId, cents(l.amount), settled = l.setPaid || dao.linksOfInvoice(invoiceId).any { it.setPaid })
        }.groupBy({ it.first }, { it.second })
        unlink(app, links.map { it.id })
        return { shares.forEach { (lineId, list) -> link(app, lineId, list) } }
    }

    /** „Ohne Beleg erledigt“ (bank fee, private withdrawal, wages …). Links already made stay. */
    suspend fun finishWithoutDocument(app: RechnungApp, lineId: Long) = setFinished(app, lineId, true)
    suspend fun reopen(app: RechnungApp, lineId: Long) = setFinished(app, lineId, false)

    private suspend fun setFinished(app: RechnungApp, lineId: Long, finished: Boolean) {
        requireAvailable(app)
        app.database.withTransaction { BelegePaymentSource.setFinished(app, lineId, finished) }
    }

    private fun requireAvailable(app: RechnungApp) {
        if (!available(app)) throw Refused("Ihre Belege liegen jetzt in der App Belege & Ausgaben.")
    }

    // ------------------------------------------------------------------ reading

    /** An outgoing payment with its links. */
    data class Entry(val line: Payment, val links: List<BankLineLink>) {
        val cents: Long get() = line.cents
        val restCents: Long = cents - links.sumOf { cents(it.amount) }
        val isOpen: Boolean get() = !line.finished && restCents > 0
        /** For the matching: what is not assigned yet. */
        fun asPayment() = OutgoingMatch.Payment(line.id, line.date, restCents, line.payee, line.iban, line.reference)
    }

    fun entries(lines: List<Payment>, links: List<BankLineLink>): List<Entry> {
        val byLine = links.groupBy { it.bankLineId }
        return lines.map { Entry(it, byLine[it.id].orEmpty()) }
    }

    /** Every document a payment can be linked to, with what is paid so far. */
    suspend fun docs(app: RechnungApp): List<Doc> {
        val dao = app.database.outgoingDao()
        return docs(BelegePaymentSource.receipts(app), app.database.receivedInvoiceDao().getAll(), BelegePaymentSource.payments(app), dao.links())
    }

    internal fun docs(receipts: List<Receipt>, invoices: List<ReceivedInvoice>, lines: List<Payment>, links: List<BankLineLink>): List<Doc> {
        val ofExpense = links.filter { it.expenseId != null }.groupBy { it.expenseId }
        val ofInvoice = links.filter { it.receivedInvoiceId != null }.groupBy { it.receivedInvoiceId }
        fun paid(l: List<BankLineLink>?) = l.orEmpty().sumOf { cents(it.amount) }
        val plain = receipts.map { e ->
            Doc(Kind.EXPENSE, e.id, e.supplier, e.number, e.date, e.cents, paid(ofExpense[e.id]), suggestable = e.byBank)
        } + invoices.filter(::payable).map { r ->
            Doc(Kind.RECEIVED_INVOICE, r.id, r.sellerName, r.number, r.issueDate, cents(r.grandTotal!!), paid(ofInvoice[r.id]),
                // Settled with less (Skonto): done, although a rest is left.
                suggestable = ofInvoice[r.id].orEmpty().none { it.setPaid })
        }
        val ibans = knownIbans(plain, lines, links)
        return if (ibans.isEmpty()) plain else plain.map { d -> ibans[partyKey(d.party)]?.let { d.copy(knownIbans = it) } ?: d }
    }

    /** Accounts of earlier confirmed payments per supplier. One used for several suppliers (payment service) proves nothing. */
    private fun knownIbans(docs: List<Doc>, lines: List<Payment>, links: List<BankLineLink>): Map<String, Set<String>> {
        val lineById = lines.associateBy { it.id }
        val docByKey = docs.associateBy { it.kind to it.id }
        val pairs = links.mapNotNull { l ->
            val iban = lineById[l.bankLineId]?.iban?.filter { it.isLetterOrDigit() }?.uppercase()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val doc = docByKey[l.expenseId?.let { Kind.EXPENSE to it } ?: (Kind.RECEIVED_INVOICE to l.receivedInvoiceId)] ?: return@mapNotNull null
            partyKey(doc.party).takeIf { it.isNotEmpty() }?.let { it to iban }
        }.distinct()
        val shared = pairs.groupBy { it.second }.filterValues { it.size > 1 }.keys
        return pairs.filter { it.second !in shared }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    }

    private fun partyKey(name: String) = name.trim().lowercase()

    /** Credit notes, other currencies and invoices without a total are left to the user („Habe ich bezahlt“). */
    private fun payable(r: ReceivedInvoice) = !r.isCreditNote && (r.grandTotal ?: 0.0) > 0 && (r.currency.isBlank() || r.currency.equals("EUR", ignoreCase = true))

    private fun BankLineLink.isFor(kind: Kind, id: Long) = if (kind == Kind.EXPENSE) expenseId == id else receivedInvoiceId == id
}
