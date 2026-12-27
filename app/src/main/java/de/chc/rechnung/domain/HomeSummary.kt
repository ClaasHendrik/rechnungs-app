package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferStatus
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Everything the Home screen shows (0.7.2): what needs doing now plus two figures for the
 * year. Deliberately only the current state - history, trends and breakdowns belong to the
 * Auswertungen module.
 */
object HomeSummary {

    data class Item(val id: Long, val title: String, val detail: String)

    data class Summary(
        val nextInvoiceNumber: String,
        val overdue: List<Item>,
        val overdueAmount: BigDecimal,
        val openInvoices: List<Item>,
        val openAmount: BigDecimal,
        val drafts: List<Item>,
        val ordersToDeliver: List<Item>,
        val offersExpiring: List<Item>,
        /** 0.9.5: customers saved as drafts, still to be completed. */
        val draftCustomers: List<Item>,
        val revenueThisYear: BigDecimal,
        val hasAnyData: Boolean,
        /** 736: billable hours not on an invoice yet (module "Zeiten & Projekte"). */
        val openBillableMinutes: Int = 0
    ) {
        val todoCount get() = overdue.size + drafts.size + ordersToDeliver.size + offersExpiring.size + draftCustomers.size
    }

    /** An offer counts as "expiring soon" this many days before its "gültig bis" date. */
    const val OFFER_WARN_DAYS = 7L

    suspend fun compute(app: RechnungApp, today: LocalDate = LocalDate.now()): Summary {
        val db = app.database
        val customers = db.customerDao().getAll().associateBy { it.id }
        fun name(id: Long) = customers[id]?.name ?: "–"
        val invoices = db.invoiceDao().getAll()
        val itemsByInvoice = db.invoiceLineItemDao().getAll().groupBy { it.invoiceId }
        // All at once: asked once per invoice, the page got slower with every invoice ever written.
        val paymentsByInvoice = db.paymentDao().observeAll().first().groupBy { it.invoiceId }
        val lastReminder = db.reminderDao().getAll().groupBy { it.invoiceId }.mapValues { (_, r) -> r.maxBy { it.level } }

        val overdue = mutableListOf<Item>(); var overdueAmount = BigDecimal.ZERO
        val open = mutableListOf<Item>(); var openAmount = BigDecimal.ZERO
        var revenue = BigDecimal.ZERO
        for (inv in invoices) {
            if (inv.status == InvoiceStatus.DRAFT) continue
            val totals = TaxCalculator.totalsFor(inv, itemsByInvoice[inv.id].orEmpty())
            if (inv.invoiceDate.year == today.year) revenue += totals.grossTotal
            if (inv.status != InvoiceStatus.FINALIZED) continue // cancelled + Storno: nothing open
            val payments = paymentsByInvoice[inv.id].orEmpty().map { it.amount }
            val st = PaymentEvaluator.evaluateInvoice(inv, totals.grossTotal, payments, today)
            if (st.isFullyPaid || st.amountDue.signum() <= 0) continue
            val label = "${inv.invoiceNumber ?: "–"} · ${name(inv.customerId)}"
            openAmount += st.amountDue
            open += Item(inv.id, label, "offen ${Amounts.euro(st.amountDue.toDouble())}")
            if (st.isOverdue) {
                overdueAmount += st.overdueAmount // with instalments only what is due by now
                // 0.8.0 Mahnwesen: which letter is next (or running) for this invoice.
                val r = lastReminder[inv.id]
                val stage = when {
                    r == null -> "Zahlungserinnerung fällig"
                    !today.isAfter(r.deadline) -> "${r.title} läuft bis ${r.deadline.format(dateFmt)}"
                    r.level < de.chc.rechnung.data.Reminder.MAX_LEVEL -> "${de.chc.rechnung.data.Reminder.levelTitle(r.level + 1)} fällig"
                    else -> "alle Mahnstufen verschickt"
                }
                overdue += Item(inv.id, label, "seit ${st.dueDate.format(dateFmt)} fällig · ${Amounts.euro(st.overdueAmount.toDouble())} · $stage")
            }
        }
        val drafts = invoices.filter { it.status == InvoiceStatus.DRAFT && !it.isImported }
            .sortedByDescending { it.invoiceDate }
            .map { Item(it.id, "Entwurf · ${name(it.customerId)}", "vom ${it.invoiceDate.format(dateFmt)}") }
        val orders = db.orderDao().observeAll().first()
            .filter { !it.isCancelled && it.bestaetigtAt != null && it.geliefertAt == null }
            .map { Item(it.id, name(it.customerId), "bestätigt am ${it.bestaetigtAt!!.format(dateFmt)}" + if (it.unterwegsAt != null) " · unterwegs" else "") }
        val offers = db.offerDao().getAll()
            .filter { it.statusOn(today) == OfferStatus.OFFEN && !it.validUntil.isAfter(today.plusDays(OFFER_WARN_DAYS)) }
            .sortedBy { it.validUntil }
            .map { Item(it.id, "${it.offerNumber ?: "Angebot"} · ${name(it.customerId)}", "gültig bis ${it.validUntil.format(dateFmt)}") }
        return Summary(
            nextInvoiceNumber = app.invoiceRepository.previewNextNumber(today),
            overdue = overdue, overdueAmount = overdueAmount,
            openInvoices = open, openAmount = openAmount,
            drafts = drafts, ordersToDeliver = orders, offersExpiring = offers,
            draftCustomers = customers.values.filter { it.isDraft }.sortedBy { it.name }
                .map { Item(it.id, it.name, "Entwurf – noch nicht für Rechnungen wählbar") },
            revenueThisYear = revenue,
            hasAnyData = customers.isNotEmpty() || invoices.isNotEmpty(),
            openBillableMinutes = de.chc.rechnung.zeiten.ZeitenSource.openBillableMinutes(app)
        )
    }

    private val dateFmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
}
