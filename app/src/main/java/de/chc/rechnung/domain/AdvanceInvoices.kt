package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 732 (P2 Handwerk H1): Abschlagsrechnungen (partial invoices) and the Schlussrechnung (final invoice) of a job.
 *
 * - Partial invoices of one job share [Invoice.advanceGroupId] = the id of the job's first partial invoice. Each gets
 *   its number n („n. Abschlagsrechnung“) when issued; numbers never repeat within a job, even after a storno.
 * - The final invoice lists the whole work and deducts every issued, not cancelled partial invoice of the job as
 *   negative lines – one per partial invoice and tax rate, naming its number, date, net amount and VAT
 *   (§ 14 Abs. 5 Satz 2 UStG). So totals, VAT, payments, DATEV and the e-invoice need no special case.
 * - Same number range as every other invoice (Claas 12.12.2026).
 */
object AdvanceInvoices {
    private val dayFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)

    /** One job: its issued partial invoices, drafts still open, and whether a final invoice settled it. */
    data class Job(val groupId: Long, val label: String, val issued: List<Invoice>, val drafts: List<Invoice>, val finalInvoice: Invoice?) {
        val settled: Boolean get() = finalInvoice != null
        val nextNo: Int get() = (issued.mapNotNull { it.partialNo }.maxOrNull() ?: 0) + 1
    }

    private fun Invoice.groupKey(): Long? = advanceGroupId ?: id.takeIf { invoiceKind == InvoiceKind.PARTIAL }

    /** All jobs of [customerId] (groups of partial invoices), newest first. */
    suspend fun jobsFor(db: AppDatabase, customerId: Long): List<Job> {
        val all = db.invoiceDao().getAllForCustomer(customerId).filter { !it.isStornoInvoice }
        val partials = all.filter { it.invoiceKind == InvoiceKind.PARTIAL }
        return partials.groupBy { it.groupKey()!! }.map { (gid, list) ->
            val issuedAll = list.filter { it.status != InvoiceStatus.DRAFT }
            Job(
                groupId = gid,
                label = (list.firstOrNull { it.id == gid } ?: list.first()).advanceLabel,
                // Cancelled partial invoices still hold their number but are not deducted.
                issued = issuedAll.sortedBy { it.partialNo ?: 0 },
                drafts = list.filter { it.status == InvoiceStatus.DRAFT },
                finalInvoice = all.firstOrNull { it.invoiceKind == InvoiceKind.FINAL && it.advanceGroupId == gid && it.status == InvoiceStatus.FINALIZED }
            )
        }.sortedByDescending { it.groupId }
    }

    suspend fun job(db: AppDatabase, customerId: Long, groupId: Long): Job? = jobsFor(db, customerId).firstOrNull { it.groupId == groupId }

    /** The negative lines a final invoice of [job] must carry, starting at [firstPosition]. */
    suspend fun deductionLines(db: AppDatabase, job: Job, firstPosition: Int): List<InvoiceLineItem> {
        var pos = firstPosition
        val out = mutableListOf<InvoiceLineItem>()
        for (p in job.issued.filter { it.status == InvoiceStatus.FINALIZED }) {
            val lines = db.invoiceLineItemDao().getForInvoice(p.id)
            val ku = p.kleinunternehmerAtIssue
            for (rate in lines.map { it.taxRateType }.distinct()) {
                val t = TaxCalculator.calculateInvoiceTotals(lines.filter { it.taxRateType == rate }, ku, p.discountPercent)
                if (t.netSubtotal.signum() == 0) continue
                val what = "abzüglich ${p.partialNo ?: ""}. Abschlagsrechnung ${p.invoiceNumber} vom ${p.invoiceDate.format(dayFmt)}"
                val detail = if (ku) "" else " (netto ${eur.format(t.netSubtotal)}, darin USt ${pct(rate)}: ${eur.format(t.taxTotal)})"
                out += InvoiceLineItem(
                    invoiceId = 0, position = pos++, description = what + detail, quantity = -1.0, unit = "pauschal",
                    // EN 16931 BR-27: the unit price must not be negative, so the quantity carries the sign (as in a storno).
                    unitPriceNet = t.netSubtotal.toDouble(), taxRateType = rate, deductsInvoiceId = p.id
                )
            }
        }
        return out
    }

    /**
     * Why [invoice] (a draft) cannot be issued yet, or null. Called by finalize().
     */
    suspend fun problem(db: AppDatabase, invoice: Invoice, lines: List<InvoiceLineItem>, kleinunternehmer: Boolean): String? {
        val deductions = lines.filter { it.deductsInvoiceId != null }
        when (invoice.invoiceKind) {
            InvoiceKind.NORMAL -> if (deductions.isNotEmpty()) return "Abzüge von Abschlagsrechnungen gibt es nur in einer Schlussrechnung."
            InvoiceKind.PARTIAL -> {
                if (deductions.isNotEmpty()) return "Eine Abschlagsrechnung kann keine Abschläge abziehen."
                if (invoice.advanceLabel.isBlank()) return "Bitte das Vorhaben benennen (z. B. „Badsanierung Lindenweg 8“)."
                val gid = invoice.advanceGroupId
                if (gid != null && job(db, invoice.customerId, gid)?.settled == true) return "Für dieses Vorhaben gibt es schon eine Schlussrechnung."
            }
            InvoiceKind.FINAL -> {
                val gid = invoice.advanceGroupId ?: return "Bitte das Vorhaben wählen, das diese Schlussrechnung abschließt."
                val job = job(db, invoice.customerId, gid) ?: return "Zu diesem Vorhaben gibt es keine Abschlagsrechnung."
                if (job.settled) return "Für dieses Vorhaben gibt es schon eine Schlussrechnung."
                if (job.drafts.isNotEmpty()) return "Zu diesem Vorhaben gibt es noch einen Entwurf einer Abschlagsrechnung – bitte erst abschließen oder löschen."
                if (invoice.discountPercent > 0) return "Rabatt auf eine Schlussrechnung würde auch die Abzüge verkleinern – bitte als eigene Position eintragen."
                val expected = deductionLines(db, job, 0).map { Triple(it.deductsInvoiceId, it.taxRateType, it.unitPriceNet * it.quantity) }.toSet()
                val actual = deductions.map { Triple(it.deductsInvoiceId, it.taxRateType, it.unitPriceNet * it.quantity) }.toSet()
                if (expected != actual) return "Die Abzüge passen nicht mehr zu den Abschlagsrechnungen – bitte „Abschläge abziehen“ erneut tippen."
                val gross = TaxCalculator.calculateInvoiceTotals(lines, kleinunternehmer, 0).grossTotal
                if (gross.signum() < 0) return "Die Abschläge sind höher als die Gesamtleistung. Bitte prüfen (ggf. eine Abschlagsrechnung stornieren)."
            }
        }
        return null
    }

    /** Issued offers of [customerId] (newest first), for „Betrag aus Angebot“. */
    suspend fun offersFor(db: AppDatabase, customerId: Long): List<de.chc.rechnung.data.Offer> =
        db.offerDao().getAll().filter { it.customerId == customerId && !it.isDraft && it.rejectedAt == null }.sortedByDescending { it.offerDate }

    /**
     * Lines for a partial invoice worth [percent] % of an offer: one line per tax rate of the offer, e.g.
     * „Abschlag 30 % von Angebot A-2027-004 vom 02.03.2027 (Angebotssumme netto 10.000,00 €)“.
     */
    suspend fun linesFromOffer(db: AppDatabase, offerId: Long, percent: BigDecimal): List<InvoiceLineItem> {
        val offer = db.offerDao().getById(offerId) ?: return emptyList()
        val items = db.offerLineItemDao().getForOffer(offerId)
        val byRate = items.groupBy { it.taxRateType }
        val pctText = percent.stripTrailingZeros().toPlainString().replace('.', ',')
        return byRate.entries.mapIndexed { i, (rate, ls) ->
            val net = ls.fold(BigDecimal.ZERO) { a, l -> a + BigDecimal.valueOf(l.quantity * l.unitPriceNet) }
            val part = (net * percent).divide(BigDecimal(100), 2, java.math.RoundingMode.HALF_UP)
            val rateNote = if (byRate.size > 1) ", Anteil ${pct(rate)} USt" else ""
            InvoiceLineItem(
                invoiceId = 0, position = i,
                description = "Abschlag $pctText % von Angebot ${offer.offerNumber} vom ${offer.offerDate.format(dayFmt)} " +
                    "(Angebotssumme netto ${eur.format(net.setScale(2, java.math.RoundingMode.HALF_UP))}$rateNote)",
                quantity = 1.0, unit = "pauschal", unitPriceNet = part.toDouble(), taxRateType = rate
            )
        }
    }

    /** Title printed on the invoice: „Rechnung“, „2. Abschlagsrechnung“, „Schlussrechnung“. */
    fun title(kind: InvoiceKind, partialNo: Int?): String = when (kind) {
        InvoiceKind.NORMAL -> "Rechnung"
        InvoiceKind.PARTIAL -> (partialNo?.let { "$it. " } ?: "") + "Abschlagsrechnung"
        InvoiceKind.FINAL -> "Schlussrechnung"
    }

    private fun pct(rate: de.chc.rechnung.data.TaxRateType): String =
        BigDecimal.valueOf(rate.rate).movePointRight(2).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',') + " %"

    fun sumOf(lines: List<InvoiceLineItem>): BigDecimal = lines.fold(BigDecimal.ZERO) { a, l -> a + BigDecimal.valueOf(l.unitPriceNet * l.quantity) }
}
