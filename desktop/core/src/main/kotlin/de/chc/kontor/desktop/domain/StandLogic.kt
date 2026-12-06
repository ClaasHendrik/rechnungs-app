package de.chc.kontor.desktop.domain

import de.chc.kontor.desktop.stand.PcDocument
import de.chc.kontor.desktop.stand.Stand
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferStatus
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.domain.AttributeLabels
import de.chc.rechnung.domain.DatevExport
import de.chc.rechnung.domain.InvoiceListView
import de.chc.rechnung.domain.InvoiceNumbers
import de.chc.rechnung.domain.KleinunternehmerLimit
import de.chc.rechnung.domain.PaymentEvaluator
import de.chc.rechnung.domain.PaymentStatus
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.TaxCalculator
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
fun LocalDate.de(): String = format(dateFmt)
fun BigDecimal.euro(): String = Amounts.euro(toDouble())

/**
 * The tablet's read-side logic over an opened [Stand]. Each function is a DESKTOP PORT of the tablet
 * function named in its comment (those take Room/RechnungApp and cannot be shared); the money math itself
 * is always the shared TaxCalculator / PaymentEvaluator.
 */
class StandLogic(val stand: Stand, val today: LocalDate = LocalDate.now()) {
    private val d = stand.data

    fun totals(inv: Invoice) = TaxCalculator.totalsFor(inv, d.itemsByInvoice[inv.id].orEmpty())

    fun paymentStatus(inv: Invoice): PaymentStatus? =
        if (inv.status != InvoiceStatus.FINALIZED) null
        else PaymentEvaluator.evaluateInvoice(inv, totals(inv).grossTotal, d.paymentsByInvoice[inv.id].orEmpty().map { it.amount }, today)

    /** Rows of the Rechnungen list – shared InvoiceListView. */
    val invoiceRows: List<InvoiceListView.Row> by lazy {
        InvoiceListView.rows(d.invoices, d.invoiceItems, d.payments, d.customers.associate { it.id to it.name }, today)
    }

    fun attributes(inv: Invoice) = AttributeLabels.forInvoice(inv, d.categories, d.options)

    // ------------------------------------------------------------ Home (port of domain/HomeSummary.compute)
    data class Item(val id: Long, val title: String, val detail: String, val kind: Kind)
    enum class Kind { INVOICE, CUSTOMER, ORDER, OFFER }

    class Home(
        val overdue: List<Item>, val overdueAmount: BigDecimal, val openAmount: BigDecimal, val drafts: List<Item>,
        val ordersToDeliver: List<Item>, val offersExpiring: List<Item>, val draftCustomers: List<Item>,
        val revenueThisYear: BigDecimal,
    ) { val todoCount get() = overdue.size + drafts.size + ordersToDeliver.size + offersExpiring.size + draftCustomers.size }

    val home: Home by lazy {
        fun name(id: Long) = d.customerName(id)
        val lastReminder = d.reminders.groupBy { it.invoiceId }.mapValues { (_, r) -> r.maxBy { it.level } }
        val overdue = mutableListOf<Item>(); var overdueAmount = BigDecimal.ZERO
        var openAmount = BigDecimal.ZERO; var revenue = BigDecimal.ZERO
        for (inv in d.invoices) {
            if (inv.status == InvoiceStatus.DRAFT) continue
            val t = totals(inv)
            if (inv.invoiceDate.year == today.year) revenue += t.grossTotal
            if (inv.status != InvoiceStatus.FINALIZED) continue
            val st = paymentStatus(inv)!!
            if (st.isFullyPaid || st.amountDue.signum() <= 0) continue
            openAmount += st.amountDue
            if (st.isOverdue) {
                overdueAmount += st.amountDue
                val r = lastReminder[inv.id]
                val stage = when {
                    r == null -> "Zahlungserinnerung fällig"
                    !today.isAfter(r.deadline) -> "${r.title} läuft bis ${r.deadline.de()}"
                    r.level < Reminder.MAX_LEVEL -> "${Reminder.levelTitle(r.level + 1)} fällig"
                    else -> "alle Mahnstufen verschickt"
                }
                overdue += Item(inv.id, "${inv.invoiceNumber ?: "–"} · ${name(inv.customerId)}", "seit ${st.dueDate.de()} fällig · ${st.amountDue.euro()} · $stage", Kind.INVOICE)
            }
        }
        Home(
            overdue = overdue, overdueAmount = overdueAmount, openAmount = openAmount,
            drafts = d.invoices.filter { it.status == InvoiceStatus.DRAFT && !it.isImported }.sortedByDescending { it.invoiceDate }
                .map { Item(it.id, "Entwurf · ${name(it.customerId)}", "vom ${it.invoiceDate.de()}", Kind.INVOICE) },
            ordersToDeliver = d.orders.filter { !it.isCancelled && it.bestaetigtAt != null && it.geliefertAt == null }
                .map { Item(it.id, name(it.customerId), "bestätigt am ${it.bestaetigtAt!!.de()}" + if (it.unterwegsAt != null) " · unterwegs" else "", Kind.ORDER) },
            offersExpiring = d.offers.filter { it.statusOn(today) == OfferStatus.OFFEN && !it.validUntil.isAfter(today.plusDays(7)) }.sortedBy { it.validUntil }
                .map { Item(it.id, "${it.offerNumber ?: "Angebot"} · ${name(it.customerId)}", "gültig bis ${it.validUntil.de()}", Kind.OFFER) },
            draftCustomers = d.customers.filter { it.isDraft }.sortedBy { it.name }
                .map { Item(it.id, it.name, "Entwurf – am Tablet vervollständigen", Kind.CUSTOMER) },
            revenueThisYear = revenue,
        )
    }

    // ------------------------------------------------------------ § 19 (port of KleinunternehmerLimit.compute)
    val limit: KleinunternehmerLimit.Status by lazy {
        var thisYear = BigDecimal.ZERO; var lastYear = BigDecimal.ZERO
        for (inv in d.invoices) {
            if (inv.status == InvoiceStatus.DRAFT) continue
            val y = inv.invoiceDate.year
            if (y != today.year && y != today.year - 1) continue
            val amount = totals(inv).netSubtotal
            if (y == today.year) thisYear += amount else lastYear += amount
        }
        KleinunternehmerLimit.Status(today.year, thisYear, lastYear)
    }

    // ------------------------------------------------------------ tax-advisor export
    val exportSource: TaxAdvisorExport.Source by lazy {
        object : TaxAdvisorExport.Source {
            // InvoiceDao.observeAll order: newest first
            override val all = d.invoices.sortedWith(
                compareByDescending<Invoice> { it.invoiceDate }.thenByDescending { it.invoiceYear ?: 0 }.thenByDescending { it.invoiceSeq ?: 0 }.thenByDescending { it.id }
            ).map { TaxAdvisorExport.InvoiceBundle(it, d.itemsByInvoice[it.id].orEmpty(), d.paymentsByInvoice[it.id].orEmpty(), d.customerById[it.customerId]) }
            override val settings = stand.settings
            override val expenses = d.expenses
            override val statements = d.statements
            override val received = d.received
            override fun attributesFor(invoice: Invoice) = attributes(invoice)
            override fun file(relativePath: String) = stand.file(relativePath)
            override fun invoicePdf(invoiceId: Long): ByteArray? = d.invoiceById[invoiceId]?.let { invoicePdf(it) }
            override fun importedScan(invoice: Invoice): Pair<String, ByteArray>? {
                val path = invoice.attachmentPath ?: return null
                return stand.file(path)?.let { path.substringAfterLast('.', "") to it }
            }
        }
    }

    fun invoicePdf(inv: Invoice): ByteArray? = stand.document(if (inv.isStornoInvoice) PcDocument.STORNO else PcDocument.INVOICE, inv.id)

    // ------------------------------------------------------------ completeness check (port of domain/HandoverCheck.check)
    data class Finding(val warning: Boolean, val text: String, val invoiceId: Long? = null)

    /**
     * Same checks as the tablet, minus two that only the tablet can answer: e-invoice completeness (needs the
     * tablet's renderer data) and the backup state. Plus one PC-only check: PDFs missing in the Stand.
     */
    fun handoverCheck(period: TaxAdvisorExport.Period): List<Finding> {
        val out = mutableListOf<Finding>()
        val all = exportSource.all
        fun inPeriod(x: LocalDate) = !x.isBefore(period.from) && !x.isAfter(period.to)
        all.filter { it.invoice.status == InvoiceStatus.DRAFT && !it.invoice.isImported && inPeriod(it.invoice.invoiceDate) }.forEach { b ->
            out += Finding(true, "Entwurf vom ${b.invoice.invoiceDate.de()} (${b.customer?.name ?: "ohne Kunde"}) ist noch nicht abgeschlossen und fehlt im Export.", b.invoice.id)
        }
        val issued = all.filter { it.invoice.status != InvoiceStatus.DRAFT && !it.invoice.isImported && it.invoice.invoiceSeq != null }
        val years = issued.filter { inPeriod(it.invoice.invoiceDate) }.mapNotNull { it.invoice.invoiceYear }.toSet()
        for ((key, group) in issued.groupBy { (it.invoice.invoiceYear ?: 0) to it.invoice.numberSeries }) {
            val (year, series) = key
            if (year !in years) continue
            val seqs = group.mapNotNull { it.invoice.invoiceSeq }.toSortedSet()
            val missing = (seqs.first()..seqs.last()).filter { it !in seqs }
            if (missing.isNotEmpty()) {
                val shown = missing.take(5).joinToString(", ") { InvoiceNumbers.format(year, it, series) } + if (missing.size > 5) " …" else ""
                out += Finding(true, "Lücke in der Rechnungsnummernfolge $year: $shown fehlt. Bitte mit dem Steuerberater klären.")
            }
        }
        for (b in issued.filter { inPeriod(it.invoice.invoiceDate) && it.invoice.status == InvoiceStatus.FINALIZED }) {
            val st = paymentStatus(b.invoice) ?: continue
            if (st.isOverdue && !st.isFullyPaid) out += Finding(false, "Rechnung ${b.invoice.invoiceNumber} (${b.customer?.name ?: ""}) ist überfällig: noch ${st.amountDue.euro()} offen.", b.invoice.id)
        }
        d.received.filter { r -> r.issueDate?.let(::inPeriod) == true && !r.paid && !r.isCreditNote }
            .forEach { r -> out += Finding(false, "Eingangsrechnung ${r.number} von ${r.sellerName}: noch nicht als bezahlt markiert.") }
        val datevSettings = stand.settings.datev
        val chosen = TaxAdvisorExport.select(all, period, TaxAdvisorExport.Options()).first
        for (n in DatevExport.build(chosen, all, period.from, period.to, datevSettings).notes) out += Finding(
            n.level == DatevExport.Level.WARNING,
            if (!datevSettings.isConfigured) "DATEV-Datei wird nicht erstellt: Berater- und Mandantennummer fehlen (am Tablet unter Optionen → DATEV). Die übrigen Listen sind trotzdem dabei." else n.text,
            n.invoiceId,
        )
        val belege = TaxAdvisorExport.belegeFor(exportSource, period)
        val lastFinished = minOf(period.to, today.withDayOfMonth(1).minusDays(1))
        val missingSt = if (lastFinished.isBefore(period.from)) emptyList() else Belege.monthsWithoutStatement(belege.statements, period.from, lastFinished)
        if (missingSt.isNotEmpty()) out += Finding(false, "Kontoauszug fehlt für ${missingSt.joinToString(", ") { Belege.monthLabel(it) }} – am Tablet unter „Belege & Ausgaben“ hinzufügen.")
        val noPhoto = belege.expenses.count { it.fileName == null }
        if (noPhoto > 0) out += Finding(false, "$noPhoto Beleg(e) im Zeitraum ohne Foto – bitte am Tablet nachfotografieren, damit der Steuerberater sie sieht.")
        // PC only: documents the tablet did not send.
        val missingPdf = TaxAdvisorExport.missingPdfs(exportSource, period)
        if (missingPdf.isNotEmpty()) out += Finding(true,
            if (!stand.hasDocuments) "Dieser Stand enthält keine Rechnungs-PDFs. Bitte am Tablet „Für den PC bereitstellen“ verwenden – sonst fehlen die PDFs im Export."
            else "${missingPdf.size} Rechnung(en) ohne PDF im Stand (z. B. ${missingPdf.first().invoice.invoiceNumber}) – sie fehlen im Ordner PDF/.")
        return out.sortedBy { if (it.warning) 0 else 1 }
    }
}
