package de.chc.rechnung.domain

import de.chc.rechnung.ui.components.counted
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Completeness check before the hand-over to the tax advisor (0.9.4, spec v3 T5). Looks at the chosen
 * period and lists, in plain German, what is missing or worth a second look. It never blocks the export:
 * the user decides. Each finding can point to the invoice or received e-invoice it is about.
 */
object HandoverCheck {

    enum class Level { WARNING, INFO }

    data class Finding(
        val level: Level,
        val text: String,
        /** Invoice to open, if the finding is about one. */
        val invoiceId: Long? = null,
        /** Received e-invoice to open, if the finding is about one. */
        val receivedId: Long? = null,
        /** True when the finding concerns the backup (opens Datensicherung). */
        val aboutBackup: Boolean = false,
        /** True when the finding concerns the DATEV settings (opens DATEV-Einstellungen). */
        val aboutDatev: Boolean = false,
        /** True when the finding concerns receipts / bank statements (opens Belege & Ausgaben). */
        val aboutBelege: Boolean = false
    )

    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    suspend fun check(app: RechnungApp, period: TaxAdvisorExport.Period, today: LocalDate = LocalDate.now()): List<Finding> {
        val out = mutableListOf<Finding>()
        val all = TaxAdvisorExport.loadAll(app)
        fun inPeriod(d: LocalDate) = !d.isBefore(period.from) && !d.isAfter(period.to)

        // 1. Drafts dated in the period: not part of the export, probably forgotten.
        all.filter { it.invoice.status == InvoiceStatus.DRAFT && !it.invoice.isImported && inPeriod(it.invoice.invoiceDate) }.forEach { b ->
            out += Finding(Level.WARNING, "Entwurf vom ${b.invoice.invoiceDate.format(df)} (${b.customer?.name ?: "ohne Kunde"}) ist noch nicht abgeschlossen und fehlt im Export.", invoiceId = b.invoice.id)
        }

        // 2. Gaps in the own number series (per year and device series), between the lowest and the
        //    highest number issued in the app. Numbers below the first one may come from before the app.
        val issued = all.filter { it.invoice.status != InvoiceStatus.DRAFT && !it.invoice.isImported && it.invoice.invoiceSeq != null }
        val years = issued.filter { inPeriod(it.invoice.invoiceDate) }.mapNotNull { it.invoice.invoiceYear }.toSet()
        for ((key, group) in issued.groupBy { (it.invoice.invoiceYear ?: 0) to it.invoice.numberSeries }) {
            val (year, series) = key
            if (year !in years) continue
            val seqs = group.mapNotNull { it.invoice.invoiceSeq }.toSortedSet()
            val missing = (seqs.first()..seqs.last()).filter { it !in seqs }
            if (missing.isNotEmpty()) {
                val fmt = NumberFormats.invoice(app.settingsRepository.settingsFlow.first())
                val shown = missing.take(5).joinToString(", ") { fmt.format(year, it, series) } + if (missing.size > 5) " …" else ""
                out += Finding(Level.WARNING, "Lücke in der Rechnungsnummernfolge $year: $shown fehlt. Bitte mit dem Steuerberater klären.")
            }
        }

        // 3. E-invoice data incomplete on issued invoices of the period.
        for (b in issued.filter { inPeriod(it.invoice.invoiceDate) && !it.invoice.isStornoInvoice }) {
            val data = runCatching { de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, b.invoice.id)?.second }.getOrNull() ?: continue
            val problems = de.chc.rechnung.einvoice.EInvoiceCheck.problems(data)
            if (problems.isNotEmpty()) out += Finding(
                Level.INFO, "Rechnung ${b.invoice.invoiceNumber}: E-Rechnungsangaben unvollständig (${problems.first()}${if (problems.size > 1) " …" else ""}).",
                invoiceId = b.invoice.id
            )
        }

        // 4. Overdue invoices of the period (information for the advisor's open-items list).
        for (b in issued.filter { inPeriod(it.invoice.invoiceDate) && it.invoice.status == InvoiceStatus.FINALIZED }) {
            val gross = TaxCalculator.totalsFor(b.invoice, b.items).grossTotal
            val st = PaymentEvaluator.evaluateInvoice(b.invoice, gross, b.payments.map { it.amount }, today)
            if (!st.isOverdue || st.isFullyPaid) continue
            val eur = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY)
            // With instalments a part can be overdue: both amounts, in the words of the invoice list.
            val amount = if (st.overdueAmount.compareTo(st.amountDue) == 0) "noch ${eur.format(st.amountDue)} offen"
                else "${eur.format(st.overdueAmount)} (offen ${eur.format(st.amountDue)})"
            out += Finding(Level.INFO, "Rechnung ${b.invoice.invoiceNumber} (${b.customer?.name ?: ""}) ist überfällig: $amount.", invoiceId = b.invoice.id)
        }

        // 5. Received e-invoices of the period not marked as paid.
        app.database.receivedInvoiceDao().getAll()
            .filter { r -> r.issueDate?.let(::inPeriod) == true && !r.paid && !r.isCreditNote }
            .forEach { r -> out += Finding(Level.INFO, "Eingangsrechnung ${r.number} von ${r.sellerName}: noch nicht als bezahlt markiert.", receivedId = r.id) }

        // 6. DATEV file (0.9.6): settings missing, customer numbers outside the debtor range, legacy invoices left out.
        val datevSettings = app.settingsRepository.datevFlow.first()
        val chosen = TaxAdvisorExport.select(all, period, TaxAdvisorExport.Options()).first
        val datev = DatevExport.build(chosen, all, period.from, period.to, datevSettings)
        for (n in datev.notes) out += Finding(
            if (n.level == DatevExport.Level.WARNING) Level.WARNING else Level.INFO,
            if (!datevSettings.isConfigured) "DATEV-Datei wird nicht erstellt: Berater- und Mandantennummer fehlen (Mehr → DATEV-Einstellungen). Die übrigen Listen sind trotzdem dabei." else n.text,
            invoiceId = n.invoiceId, aboutDatev = n.invoiceId == null
        )

        // 7. Receipts and bank statements (0.9.6).
        de.chc.rechnung.verbund.BelegeMirror.refresh(app)
        val belege = de.chc.rechnung.belege.BelegeExportSource.forPeriod(app, period.from, period.to)
        // Only finished months: the statement for the running month does not exist yet.
        val lastFinished = minOf(period.to, today.withDayOfMonth(1).minusDays(1))
        val missing = belege.missingStatementMonths(period.from, lastFinished)
        // 745: with the module switched off and no receipts stored, the receipt checks are noise.
        val belegeRelevant = de.chc.rechnung.Modules.belege || !belege.isEmpty
        if (belegeRelevant && missing.isNotEmpty()) out += Finding(Level.INFO,
            "Kontoauszug fehlt für ${missing.joinToString(", ")} – unter „Belege & Ausgaben“ als PDF oder Foto hinzufügen.",
            aboutBelege = true)
        val noPhoto = belege.receiptsWithoutFile
        if (noPhoto > 0) out += Finding(Level.INFO, counted(noPhoto, "Beleg", "Belege") + " im Zeitraum ohne Foto – bitte nachfotografieren, damit der Steuerberater " + (if (noPhoto == 1) "ihn" else "sie") + " sieht.", aboutBelege = true)

        // 8. Backup state.
        val backup = de.chc.rechnung.domain.backup.BackupConfig(app)
        when {
            backup.targetKind == null -> out += Finding(Level.WARNING, "Es ist keine Datensicherung eingerichtet – die Daten liegen nur auf diesem Gerät.", aboutBackup = true)
            backup.lastError != null -> out += Finding(Level.WARNING, "Die letzte Datensicherung ist fehlgeschlagen: ${backup.lastError}", aboutBackup = true)
            // The last run without an error: after a quiet week the last copy is older, but still up to date.
            backup.lastOkAt > 0 && Instant.ofEpochMilli(backup.lastOkAt).atZone(ZoneId.systemDefault()).toLocalDate().isBefore(today.minusDays(7)) ->
                out += Finding(Level.WARNING, "Die letzte erfolgreiche Datensicherung ist älter als 7 Tage.", aboutBackup = true)
        }

        return out.sortedBy { it.level.ordinal }
    }
}
