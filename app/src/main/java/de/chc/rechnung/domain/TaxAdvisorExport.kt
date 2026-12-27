package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.data.AttributeJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Export for the Steuerberater: for one period a ZIP with
 * - Rechnungen.csv (Rechnungsausgangsliste: one row per invoice, net/VAT per rate),
 * - Positionen.csv (every invoice line),
 * - Zahlungen.csv (payments received in the period),
 * - Zusammenfassung.csv (totals),
 * - Liesmich.txt (what is what),
 * - PDF/ (every invoice as PDF, scans of imported invoices under PDF/Importiert).
 *
 * CSV: semicolon-separated, UTF-8 with BOM, decimal comma, dates dd.MM.yyyy —
 * opens directly in Excel (German settings) and LibreOffice.
 * Included are finalized and cancelled invoices (status column) whose
 * invoice date lies in the period; drafts never.
 */
object TaxAdvisorExport {

    data class Period(val from: LocalDate, val to: LocalDate, val label: String)

    /** 0.9.3: the "only tax-relevant invoices" option is gone — every issued invoice of the period is exported (spec v3 §4.7). */
    data class Options(val includePdfs: Boolean = true)

    class InvoiceBundle(val invoice: Invoice, val items: List<InvoiceLineItem>, val payments: List<Payment>, val customer: Customer?)

    data class Summary(val invoiceCount: Int, val excludedNotTaxRelevant: Int, val grossTotal: BigDecimal, val paymentCount: Int)

    private val dFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private fun money(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP)
    private fun num(v: BigDecimal?) = v?.let { money(it).toPlainString().replace('.', ',') } ?: ""
    private fun num(v: Double) = num(BigDecimal.valueOf(v))
    private fun qty(v: Double) = BigDecimal.valueOf(v).stripTrailingZeros().toPlainString().replace('.', ',')
    private fun date(d: LocalDate?) = d?.format(dFmt) ?: ""

    // ------------------------------------------------------------ periods

    fun presets(today: LocalDate = LocalDate.now()): List<Period> {
        val lastMonthStart = today.withDayOfMonth(1).minusMonths(1)
        val q = today.get(IsoFields.QUARTER_OF_YEAR)
        val thisQuarterStart = LocalDate.of(today.year, (q - 1) * 3 + 1, 1)
        val lastQuarterStart = thisQuarterStart.minusMonths(3)
        val lastQ = lastQuarterStart.get(IsoFields.QUARTER_OF_YEAR)
        return listOf(
            Period(lastMonthStart, lastMonthStart.plusMonths(1).minusDays(1), lastMonthStart.format(DateTimeFormatter.ofPattern("MM-yyyy"))),
            Period(lastQuarterStart, thisQuarterStart.minusDays(1), "Q$lastQ-${lastQuarterStart.year}"),
            Period(LocalDate.of(today.year, 1, 1), today, "${today.year}-bisher"),
            Period(LocalDate.of(today.year - 1, 1, 1), LocalDate.of(today.year - 1, 12, 31), "${today.year - 1}")
        )
    }

    // ------------------------------------------------------------ selection

    fun select(all: List<InvoiceBundle>, period: Period, options: Options): Pair<List<InvoiceBundle>, Int> {
        val inPeriod = all.filter { b ->
            b.invoice.status != InvoiceStatus.DRAFT && !b.invoice.invoiceDate.isBefore(period.from) && !b.invoice.invoiceDate.isAfter(period.to)
        }
        val chosen = inPeriod
        return chosen.sortedWith(compareBy({ it.invoice.invoiceDate }, { it.invoice.invoiceYear ?: 0 }, { it.invoice.invoiceSeq ?: 0 }, { it.invoice.invoiceNumber ?: "" })) to (inPeriod.size - chosen.size)
    }

    // ------------------------------------------------------------ CSV

    private fun text(s: String): String {
        // Guard against spreadsheet formula injection from free-text fields.
        val safe = if (s.isNotEmpty() && s[0] in "=+-@") "'$s" else s
        return if (safe.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private fun row(vararg cells: String) = cells.joinToString(";") + "\r\n"

    private fun statusLabel(i: Invoice) = when {
        i.isStornoInvoice -> "Stornorechnung (hebt eine Rechnung auf)"
        i.status == InvoiceStatus.CANCELLED -> "Storniert"
        i.isImported -> "Importiert (Altrechnung)"
        else -> "Abgeschlossen"
    }

    private class RateSplit(val net: Map<TaxRateType, BigDecimal>, val tax: Map<TaxRateType, BigDecimal>)

    private fun split(b: InvoiceBundle): RateSplit {
        val inv = b.invoice
        if (inv.isImported) return RateSplit(emptyMap(), emptyMap())
        val ku = inv.kleinunternehmerAtIssue
        val factor = BigDecimal.ONE - BigDecimal.valueOf(inv.discountPercent.toLong(), 2)
        val net = b.items.groupBy { it.taxRateType }.mapValues { (_, items) ->
            money(items.fold(BigDecimal.ZERO) { acc, li -> acc + TaxCalculator.calculateLine(li, ku).netTotal } * factor)
        }
        val totals = TaxCalculator.totalsFor(inv, b.items)
        return RateSplit(net, totals.taxByRate)
    }

    fun invoicesCsv(bundles: List<InvoiceBundle>, periodEnd: LocalDate): String = buildString {
        append(row("Rechnungsnummer", "Rechnungsdatum", "Leistungsdatum", "Status", "Kunde", "Anschrift", "USt-IdNr. Kunde",
            "Steuerrelevant", "Kleinunternehmer §19", "Zahlungsart", "Raten",
            "Netto 19 %", "USt 19 %", "Netto 7 %", "USt 7 %", "Netto 0 % steuerfrei", "Netto §13b",
            "Umsatz §19 (ohne USt)", "Rabatt %", "Netto gesamt", "USt gesamt", "Brutto",
            "Bezahlt bis ${date(periodEnd)}", "Offen", "Letzte Zahlung am", "Überzahlt"))
        for (b in bundles) {
            val inv = b.invoice
            val totals = TaxCalculator.totalsFor(inv, b.items)
            val s = split(b)
            val ku = inv.kleinunternehmerAtIssue && !inv.isImported
            fun netOf(r: TaxRateType) = if (ku || inv.isImported) "" else num(s.net[r])
            fun taxOf(r: TaxRateType) = if (ku || inv.isImported) "" else num(s.tax[r])
            val paid = b.payments.filter { !it.date.isAfter(periodEnd) }.fold(BigDecimal.ZERO) { a, p -> a + BigDecimal.valueOf(p.amount) }
            val open = if (inv.status == InvoiceStatus.CANCELLED) BigDecimal.ZERO else (totals.grossTotal - paid).max(BigDecimal.ZERO)
            val overpaid = if (inv.status == InvoiceStatus.CANCELLED) BigDecimal.ZERO else (paid - totals.grossTotal).max(BigDecimal.ZERO)
            val c = b.customer
            val address = c?.let { listOf(it.streetLine, "${it.postalCode} ${it.city}".trim(), it.country.takeIf { x -> x != "Deutschland" }.orEmpty()).filter { x -> x.isNotBlank() }.joinToString(", ") }.orEmpty()
            append(row(
                text(inv.invoiceNumber ?: ""), date(inv.invoiceDate), date(inv.performanceDate ?: inv.invoiceDate), statusLabel(inv),
                text(c?.name ?: "?"), text(address), text(c?.vatId.orEmpty()),
                if (inv.taxRelevant) "ja" else "nein", if (ku) "ja" else "nein", inv.paymentType.label,
                if (inv.installmentCount > 1) "${inv.installmentCount} × ${inv.installmentInterval.label}" else "",
                netOf(TaxRateType.STANDARD), taxOf(TaxRateType.STANDARD), netOf(TaxRateType.REDUCED), taxOf(TaxRateType.REDUCED),
                netOf(TaxRateType.ZERO), netOf(TaxRateType.REVERSE_CHARGE),
                if (ku) num(totals.grossTotal) else "", if (inv.discountPercent > 0) inv.discountPercent.toString() else "",
                if (inv.isImported) "" else num(totals.netSubtotal), if (inv.isImported) "" else num(totals.taxTotal), num(totals.grossTotal),
                num(paid), num(open), date(b.payments.filter { !it.date.isAfter(periodEnd) }.maxOfOrNull { it.date }), num(overpaid)
            ))
        }
    }

    fun linesCsv(bundles: List<InvoiceBundle>, describe: (InvoiceLineItem) -> String): String = buildString {
        append(row("Rechnungsnummer", "Rechnungsdatum", "Pos.", "Beschreibung", "Menge", "Einheit", "Einzelpreis netto", "Steuersatz", "Netto", "USt", "Brutto"))
        for (b in bundles) {
            if (b.invoice.isImported) continue
            val ku = b.invoice.kleinunternehmerAtIssue
            for (li in b.items.sortedBy { it.position }) {
                val calc = TaxCalculator.calculateLine(li, ku)
                append(row(
                    text(b.invoice.invoiceNumber ?: ""), date(b.invoice.invoiceDate), li.position.toString(), text(describe(li)),
                    qty(li.quantity), text(li.unit), num(li.unitPriceNet),
                    if (ku) "§19 (keine USt)" else "${(li.taxRateType.rate * 100).toInt()} %" + if (li.taxRateType == TaxRateType.REVERSE_CHARGE) " §13b" else "",
                    num(calc.netTotal), num(calc.taxAmount), num(calc.grossTotal)
                ))
            }
            if (b.invoice.discountPercent > 0) append(row(text(b.invoice.invoiceNumber ?: ""), date(b.invoice.invoiceDate), "", text("Rabatt ${b.invoice.discountPercent} % auf alle Positionen (siehe Rechnungen.csv)"), "", "", "", "", "", "", ""))
        }
    }

    fun paymentsCsv(allBundles: List<InvoiceBundle>, period: Period): String = buildString {
        append(row("Zahlungsdatum", "Rechnungsnummer", "Rechnungsdatum", "Kunde", "Betrag", "Zahlungsart", "Notiz"))
        allBundles.flatMap { b -> b.payments.map { b to it } }
            .filter { (b, p) -> b.invoice.status != InvoiceStatus.DRAFT && !p.date.isBefore(period.from) && !p.date.isAfter(period.to) }
            .sortedBy { it.second.date }
            .forEach { (b, p) ->
                append(row(date(p.date), text(b.invoice.invoiceNumber ?: ""), date(b.invoice.invoiceDate), text(b.customer?.name ?: "?"),
                    num(p.amount), b.invoice.paymentType.label, text(p.note)))
            }
    }

    /**
     * 727 (review H3): one rule for cancellations in every report, the same as DATEV, the § 19 counter and Home: an
     * issued invoice always counts in the period of its own date – also after it was cancelled – and its
     * Stornorechnung counts with the negative amount in the period of *its* date. A Storno in a later year therefore
     * never changes a period that was already reported.
     */
    fun summaryCsv(bundles: List<InvoiceBundle>, allBundles: List<InvoiceBundle>, period: Period, settings: BusinessSettings, excluded: Int): String = buildString {
        val active = bundles
        fun sumNet(r: TaxRateType) = active.filter { !it.invoice.kleinunternehmerAtIssue && !it.invoice.isImported }.fold(BigDecimal.ZERO) { a, b -> a + (split(b).net[r] ?: BigDecimal.ZERO) }
        fun sumTax(r: TaxRateType) = active.filter { !it.invoice.kleinunternehmerAtIssue && !it.invoice.isImported }.fold(BigDecimal.ZERO) { a, b -> a + (split(b).tax[r] ?: BigDecimal.ZERO) }
        val ku = active.filter { it.invoice.kleinunternehmerAtIssue && !it.invoice.isImported }.fold(BigDecimal.ZERO) { a, b -> a + TaxCalculator.totalsFor(b.invoice, b.items).grossTotal }
        val imported = active.filter { it.invoice.isImported }.fold(BigDecimal.ZERO) { a, b -> a + TaxCalculator.totalsFor(b.invoice, b.items).grossTotal }
        val gross = active.fold(BigDecimal.ZERO) { a, b -> a + TaxCalculator.totalsFor(b.invoice, b.items).grossTotal }
        val received = allBundles.filter { it.invoice.status != InvoiceStatus.DRAFT }.flatMap { it.payments }
            .filter { !it.date.isBefore(period.from) && !it.date.isAfter(period.to) }.fold(BigDecimal.ZERO) { a, p -> a + BigDecimal.valueOf(p.amount) }
        append(row("Angabe", "Wert"))
        append(row("Firma", text(settings.businessName)))
        append(row("Steuernummer", text(settings.taxNumber)))
        append(row("Zeitraum", "${date(period.from)} – ${date(period.to)}"))
        append(row("Erstellt am", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))))
        append(row("Rechnungen", active.count { !it.invoice.isStornoInvoice }.toString()))
        append(row("Davon später storniert (im Zeitraum mitgezählt)", active.count { !it.invoice.isStornoInvoice && it.invoice.status == InvoiceStatus.CANCELLED }.toString()))
        append(row("Stornorechnungen (negativ mitgezählt)", active.count { it.invoice.isStornoInvoice }.toString()))
        if (excluded > 0) append(row("Nicht enthalten: als nicht steuerrelevant markiert", excluded.toString()))
        append(row("Netto 19 %", num(sumNet(TaxRateType.STANDARD))))
        append(row("USt 19 %", num(sumTax(TaxRateType.STANDARD))))
        append(row("Netto 7 %", num(sumNet(TaxRateType.REDUCED))))
        append(row("USt 7 %", num(sumTax(TaxRateType.REDUCED))))
        append(row("Netto 0 % steuerfrei", num(sumNet(TaxRateType.ZERO))))
        append(row("Netto §13b", num(sumNet(TaxRateType.REVERSE_CHARGE))))
        append(row("Umsatz Kleinunternehmer §19", num(ku)))
        append(row("Importierte Altrechnungen (brutto, ohne Aufteilung)", num(imported)))
        append(row("Brutto gesamt", num(gross)))
        append(row("Zahlungseingänge im Zeitraum", num(received)))
    }

    private fun readme(period: Period, settings: BusinessSettings, options: Options, excluded: Int) = buildString {
        appendLine("Export für den Steuerberater – ${settings.businessName}")
        appendLine("Zeitraum: ${date(period.from)} bis ${date(period.to)}")
        appendLine("Erstellt mit der Rechnungs-App am ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))}")
        appendLine()
        appendLine("Inhalt")
        appendLine("- Rechnungen.csv: Rechnungsausgangsliste, eine Zeile je Rechnung (Rechnungsdatum im Zeitraum), Netto/USt je Steuersatz.")
        appendLine("- Positionen.csv: alle Rechnungspositionen.")
        appendLine("- Zahlungen.csv: alle Zahlungseingänge mit Zahlungsdatum im Zeitraum (auch zu älteren Rechnungen).")
        appendLine("- Zusammenfassung.csv: Summen.")
        appendLine("  Stornos: Eine Rechnung zählt immer im Zeitraum ihres Rechnungsdatums, auch wenn sie später storniert wurde. Die Stornorechnung zählt mit negativem Betrag im Zeitraum ihres eigenen Datums – wie in den DATEV-Dateien.")
        if (options.includePdfs) appendLine("- PDF/: jede Rechnung als PDF; PDF/Importiert: Scans von Altrechnungen, die nachträglich erfasst wurden.")
        appendLine("- Belege/ und Belege.csv (falls vorhanden): Ausgabenbelege (Foto/PDF) mit Datum, Lieferant, Kategorie, Steuersatz, Brutto/Netto/Vorsteuer und Zahlungsweg. Die Papieroriginale bewahrt der Betrieb auf.")
        appendLine("- Kontoauszuege/ (falls vorhanden): Kontoauszüge der Monate im Zeitraum.")
        appendLine("- Eingangsrechnungen/ und Eingangsrechnungen.csv (falls vorhanden): empfangene E-Rechnungen von Lieferanten als unveränderte Originaldateien (XRechnung/ZUGFeRD), Rechnungsdatum im Zeitraum. Zu reinen XML-Rechnungen liegt jeweils eine Lesefassung (…_Lesefassung.pdf) zum Ausdrucken bei – maßgeblich bleibt die Originaldatei.")
        appendLine()
        appendLine("Hinweise")
        appendLine("- CSV: Trennzeichen Semikolon, Zeichensatz UTF-8, Dezimalkomma, Datum TT.MM.JJJJ.")
        appendLine("- Entwürfe sind nie enthalten. Stornierte Rechnungen stehen mit Status \"Storniert\" in der Liste, werden aber nicht summiert.")
        appendLine("- Bei Kleinunternehmer-Rechnungen (§ 19 UStG) wird keine USt ausgewiesen; der Betrag steht in der Spalte \"Umsatz §19\".")
        appendLine("- \"Überzahlt\" (letzte Spalte in Rechnungen.csv): was bis zum Ende des Zeitraums über den Rechnungsbetrag hinaus bezahlt wurde.")
        appendLine("- \"Importiert (Altrechnung)\": vor der App geschriebene Rechnung, nur mit Bruttobetrag erfasst (keine Aufteilung nach Steuersätzen).")
        appendLine("- Spalte \"Steuerrelevant\": Markierung aus der App; alle Rechnungen des Zeitraums sind enthalten.")
    }

    /**
     * 0.9.6 (Claas: "leverage towards the tax advisor"): a plain checklist at the top of Liesmich.txt – what is in this
     * package and what is not, so nothing has to be asked for twice.
     */
    fun contentsOverview(
        period: Period, chosen: List<InvoiceBundle>, all: List<InvoiceBundle>, belege: de.chc.rechnung.belege.BelegeExportSource.Bundle,
        receivedCount: Int, datev: DatevExport.Result, missingFiles: String? = null,
    ) = buildString {
        val payments = all.filter { it.invoice.status != InvoiceStatus.DRAFT }.flatMap { it.payments }.count { !it.date.isBefore(period.from) && !it.date.isAfter(period.to) }
        val missing = belege.missingStatementMonths(period.from, period.to)
        fun line(ok: Boolean, text: String) = appendLine((if (ok) "[x] " else "[ ] ") + text)
        appendLine("INHALT AUF EINEN BLICK (${date(period.from)} – ${date(period.to)})")
        line(missingFiles == null, "Ausgangsrechnungen: ${chosen.size} (Liste, Positionen, PDF)")
        missingFiles?.let { appendLine("    $it") }
        line(true, "Zahlungseingänge: $payments (Zahlungen.csv)")
        line(true, "Belege/Ausgaben: ${belege.receiptCount}" + if (belege.receiptsWithoutFile > 0) " (davon ${belege.receiptsWithoutFile} ohne Foto)" else "")
        line(missing.isEmpty(), "Kontoauszüge: ${belege.statementCount}" +
            if (missing.isEmpty()) " – alle Monate vorhanden" else " – fehlen für ${missing.joinToString(", ")}")
        line(true, "Empfangene E-Rechnungen: $receivedCount (Originaldateien)")
        line(datev.files.isNotEmpty(), if (datev.files.isNotEmpty()) "DATEV-Dateien: ${datev.bookingCount} Buchungen, ${datev.debtorCount} Debitoren (Vorschau)" else "DATEV-Dateien: nicht enthalten (siehe unten)")
        appendLine()
    }

    private fun datevReadme(r: DatevExport.Result) = buildString {
        appendLine()
        if (r.files.isNotEmpty()) {
            appendLine("DATEV (Vorschau – bitte mit Ihrem Steuerberater prüfen)")
            appendLine("- DATEV/: Buchungsstapel und Debitoren im DATEV-Format (EXTF) zum Import in DATEV Rechnungswesen; Details in DATEV/Liesmich_DATEV.txt.")
        } else {
            appendLine("DATEV")
            appendLine("- Keine DATEV-Datei enthalten. " + r.notes.joinToString(" ") { it.text })
        }
    }

    // ------------------------------------------------------------ build

    suspend fun loadAll(app: RechnungApp): List<InvoiceBundle> = withContext(Dispatchers.IO) {
        val db = app.database
        val customers = db.customerDao().observeAll().first().associateBy { it.id }
        db.invoiceDao().observeAll().first().map { inv ->
            InvoiceBundle(inv, db.invoiceLineItemDao().getForInvoice(inv.id), db.paymentDao().getForInvoice(inv.id), customers[inv.customerId])
        }
    }

    fun summarize(all: List<InvoiceBundle>, period: Period, options: Options): Summary {
        val (chosen, excluded) = select(all, period, options)
        val active = chosen // 727 (H3): see summaryCsv
        val gross = active.fold(BigDecimal.ZERO) { a, b -> a + TaxCalculator.totalsFor(b.invoice, b.items).grossTotal }
        val payments = all.filter { it.invoice.status != InvoiceStatus.DRAFT }.flatMap { it.payments }.count { !it.date.isBefore(period.from) && !it.date.isAfter(period.to) }
        return Summary(chosen.size, excluded, money(gross), payments)
    }

    fun fileName(period: Period) = "Steuerberater_Export_${period.label.replace(Regex("[^A-Za-z0-9_-]"), "_")}.zip"

    /** What to say when the files of the invoices [numbers] are not in the export, null when none is missing. The first ten by name. */
    fun missingFiles(numbers: List<String>): String? {
        if (numbers.isEmpty()) return null
        val more = numbers.size - NAMED
        return "Bei ${numbers.size} ${if (numbers.size == 1) "Rechnung" else "Rechnungen"} fehlt die PDF-Datei: " +
            numbers.take(NAMED).joinToString(", ") + (if (more > 0) " und $more weitere" else "") + ". Die Listen und Summen sind vollständig."
    }
    private const val NAMED = 10

    /**
     * Writes the export ZIP to [out]. [renderPdf] draws one invoice; when it cannot, the export goes on without this file.
     * Returns the numbers of the invoices whose file is missing, for [missingFiles].
     */
    suspend fun writeZip(app: RechnungApp, period: Period, options: Options, out: File, renderPdf: suspend (Long) -> ByteArray?): List<String> {
        val all = loadAll(app)
        val settings = app.settingsRepository.settingsFlow.first()
        val (chosen, excluded) = select(all, period, options)
        // Each invoice's lines are described with the attribute labels frozen on that invoice.
        val attributesByInvoice = chosen.associate { it.invoice.id to de.chc.rechnung.print.InvoiceRenderDataLoader.attributesFor(app, it.invoice) }
        val describe: (InvoiceLineItem) -> String = { li ->
            val attrs = attributesByInvoice[li.invoiceId]
            val summary = if (attrs == null) "" else AttributeFormatter.compactSummary(AttributeJson.decode(li.attributeValuesJson), attrs.categories, attrs.optionsByCategory)
            AttributeFormatter.describe(li.description, summary)
        }
        val bom = "﻿"
        var exportedReceipts = emptyList<Long>()
        val missing = mutableListOf<String>()
        withContext(Dispatchers.IO) {
            ZipOutputStream(out.outputStream().buffered()).use { zip ->
                fun put(name: String, data: ByteArray) { zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry() }
                fun putText(name: String, content: String) = put(name, (bom + content).toByteArray(Charsets.UTF_8))
                putText("Rechnungen.csv", invoicesCsv(chosen, period.to))
                putText("Positionen.csv", linesCsv(chosen, describe))
                putText("Zahlungen.csv", paymentsCsv(all, period))
                putText("Zusammenfassung.csv", summaryCsv(chosen, all, period, settings, excluded))
                // 0.9.6: DATEV-Format files (preview until the tax advisor confirmed a test import).
                val datevSettings = app.settingsRepository.datevFlow.first()
                de.chc.rechnung.verbund.BelegeMirror.refresh(app) // after the move: current receipts from the Belege app
                val belege = de.chc.rechnung.belege.BelegeExportSource.forPeriod(app, period.from, period.to)
                val datev = DatevExport.build(chosen, all, period.from, period.to, datevSettings, expenses = belege.bookings /* S, 37: split receipts book per VAT rate */)
                for ((name, bytes) in datev.files) put("DATEV/$name", bytes)
                if (datev.files.isNotEmpty()) put("DATEV/Liesmich_DATEV.txt", DatevExport.readme(datevSettings, datev).replace("\n", "\r\n").toByteArray(Charsets.UTF_8))
                // 0.9.6: receipts and bank statements ("Belege & Ausgaben").
                // M #11.2: the Belege part comes complete from the module's export interface.
                for (part in belege.zipParts()) part.text?.let { putText(part.name, it) } ?: part.file?.let { put(part.name, it.readBytes()) }
                exportedReceipts = belege.receiptIds
                val received = receivedIn(app, period)
                if (options.includePdfs) {
                    val used = mutableSetOf<String>()
                    fun unique(base: String, ext: String): String {
                        var n = "$base.$ext"; var i = 2
                        while (!used.add(n)) { n = "$base ($i).$ext"; i++ }
                        return n
                    }
                    for (b in chosen) {
                        val safeNumber = (b.invoice.invoiceNumber ?: "ohne_Nummer_${b.invoice.id}").replace(Regex("[^A-Za-z0-9 _.-]"), "_")
                        if (b.invoice.isImported) {
                            val path = b.invoice.attachmentPath ?: continue
                            val f = File(path)
                            if (f.exists()) put("PDF/Importiert/" + unique(safeNumber, f.extension.ifBlank { "dat" }), f.readBytes())
                            else missing += b.invoice.invoiceNumber ?: safeNumber
                        } else {
                            // Throwable: a drawing that needs too much memory must not cost the whole export either.
                            val pdf = try { renderPdf(b.invoice.id) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { null }
                            if (pdf == null) { missing += b.invoice.invoiceNumber ?: safeNumber; continue }
                            val suffix = if (b.invoice.isStornoInvoice) "_STORNORECHNUNG" else if (b.invoice.status == InvoiceStatus.CANCELLED) "_STORNIERT" else ""
                            put("PDF/" + unique("Rechnung_$safeNumber$suffix", "pdf"), pdf)
                        }
                    }
                }
                // After the files, because it names the ones that are missing.
                put("Liesmich.txt", (contentsOverview(period, chosen, all, belege, received.size, datev, missingFiles(missing)) + readme(period, settings, options, excluded) + datevReadme(datev)).replace("\n", "\r\n").toByteArray(Charsets.UTF_8))
                // 0.9.1: received e-invoices (originals, unchanged) with issue date in the period, plus a list.
                if (received.isNotEmpty()) {
                    putText("Eingangsrechnungen.csv", receivedCsv(received))
                    for (r in received) {
                        val f = ReceivedInvoices.file(app, r)
                        if (f.exists()) put("Eingangsrechnungen/" + r.storedName, f.readBytes())
                        // 722 (Claas 07.12.2026): an XML e-invoice gets a readable PDF next to it; the original stays the document.
                        if (f.exists() && r.sourceKind != "PDF") ReceivedInvoices.printView(app, r)?.let {
                            put("Eingangsrechnungen/" + de.chc.rechnung.print.ReceivedInvoicePdfRenderer.fileName(r.storedName), it)
                        }
                    }
                }
            }
            // Level B (schema 25): receipts that went out are locked – booking fields change only as a documented correction.
            val exportedAt = System.currentTimeMillis()
            de.chc.rechnung.belege.BelegeExportSource.markExported(app, exportedReceipts, exportedAt)
            de.chc.rechnung.verbund.BelegeMirror.markExported(app, exportedReceipts, exportedAt)
        }
        return missing
    }

    suspend fun receivedIn(app: RechnungApp, period: Period): List<de.chc.rechnung.data.ReceivedInvoice> =
        app.database.receivedInvoiceDao().getAll().filter { r ->
            val d = r.issueDate ?: return@filter false
            !d.isBefore(period.from) && !d.isAfter(period.to)
        }.sortedBy { it.issueDate }

    fun receivedCsv(list: List<de.chc.rechnung.data.ReceivedInvoice>): String = buildString {
        append(row("Rechnungsdatum", "Lieferant", "Rechnungsnummer", "Art", "Betrag", "Währung", "Fällig", "Bezahlt (Merker)", "Format", "Datei"))
        for (r in list) append(row(
            date(r.issueDate), text(r.sellerName), text(r.number), if (r.isCreditNote) "Gutschrift" else "Rechnung",
            r.grandTotal?.let { num(it) } ?: "", r.currency, date(r.dueDate), if (r.paid) "ja" else "nein", "${r.syntax}/${r.sourceKind}", text("Eingangsrechnungen/" + r.storedName)
        ))
    }
}
