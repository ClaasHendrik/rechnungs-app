package de.chc.rechnung.domain

import de.chc.kontor.desktop.data.DesktopSettings
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.data.TaxRateType
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/*
 * DESKTOP PORT (D-W2) of app/src/main/java/de/chc/rechnung/domain/TaxAdvisorExport.kt.
 *
 * Everything from "periods" down to (not including) "build" is the tablet's code VERBATIM, except that
 * `BusinessSettings` reads `DesktopSettings` (same property names). TaxAdvisorExportPortTest fails when
 * the original's section changes, so the copy cannot drift silently. Only the "build" section below is
 * desktop-specific: the tablet reads Room and draws PDFs, the desktop reads the Stand and uses the
 * tablet's PDFs from the PC export (D-W1). Same package and name as the original, so the shared
 * DatevExport.kt compiles against it unchanged.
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
            "Bezahlt bis ${date(periodEnd)}", "Offen", "Letzte Zahlung am"))
        for (b in bundles) {
            val inv = b.invoice
            val totals = TaxCalculator.totalsFor(inv, b.items)
            val s = split(b)
            val ku = inv.kleinunternehmerAtIssue && !inv.isImported
            fun netOf(r: TaxRateType) = if (ku || inv.isImported) "" else num(s.net[r])
            fun taxOf(r: TaxRateType) = if (ku || inv.isImported) "" else num(s.tax[r])
            val paid = b.payments.filter { !it.date.isAfter(periodEnd) }.fold(BigDecimal.ZERO) { a, p -> a + BigDecimal.valueOf(p.amount) }
            val open = if (inv.status == InvoiceStatus.CANCELLED) BigDecimal.ZERO else (totals.grossTotal - paid).max(BigDecimal.ZERO)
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
                num(paid), num(open), date(b.payments.filter { !it.date.isAfter(periodEnd) }.maxOfOrNull { it.date })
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

    fun summaryCsv(bundles: List<InvoiceBundle>, allBundles: List<InvoiceBundle>, period: Period, settings: DesktopSettings, excluded: Int): String = buildString {
        val active = bundles.filter { it.invoice.status != InvoiceStatus.CANCELLED }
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
        append(row("Rechnungen (ohne Stornos)", active.size.toString()))
        append(row("Davon storniert (nicht summiert)", (bundles.size - active.size).toString()))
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

    private fun readme(period: Period, settings: DesktopSettings, options: Options, excluded: Int) = buildString {
        appendLine("Export für den Steuerberater – ${settings.businessName}")
        appendLine("Zeitraum: ${date(period.from)} bis ${date(period.to)}")
        appendLine("Erstellt mit der Rechnungs-App am ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))}")
        appendLine()
        appendLine("Inhalt")
        appendLine("- Rechnungen.csv: Rechnungsausgangsliste, eine Zeile je Rechnung (Rechnungsdatum im Zeitraum), Netto/USt je Steuersatz.")
        appendLine("- Positionen.csv: alle Rechnungspositionen.")
        appendLine("- Zahlungen.csv: alle Zahlungseingänge mit Zahlungsdatum im Zeitraum (auch zu älteren Rechnungen).")
        appendLine("- Zusammenfassung.csv: Summen.")
        if (options.includePdfs) appendLine("- PDF/: jede Rechnung als PDF; PDF/Importiert: Scans von Altrechnungen, die nachträglich erfasst wurden.")
        appendLine("- Belege/ und Belege.csv (falls vorhanden): Ausgabenbelege (Foto/PDF) mit Datum, Lieferant, Kategorie, Steuersatz, Brutto/Netto/Vorsteuer und Zahlungsweg. Die Papieroriginale bewahrt der Betrieb auf.")
        appendLine("- Kontoauszuege/ (falls vorhanden): Kontoauszüge der Monate im Zeitraum.")
        appendLine("- Eingangsrechnungen/ und Eingangsrechnungen.csv (falls vorhanden): empfangene E-Rechnungen von Lieferanten als unveränderte Originaldateien (XRechnung/ZUGFeRD), Rechnungsdatum im Zeitraum. Zu reinen XML-Rechnungen liegt jeweils eine Lesefassung (…_Lesefassung.pdf) zum Ausdrucken bei – maßgeblich bleibt die Originaldatei.")
        appendLine()
        appendLine("Hinweise")
        appendLine("- CSV: Trennzeichen Semikolon, Zeichensatz UTF-8, Dezimalkomma, Datum TT.MM.JJJJ.")
        appendLine("- Entwürfe sind nie enthalten. Stornierte Rechnungen stehen mit Status \"Storniert\" in der Liste, werden aber nicht summiert.")
        appendLine("- Bei Kleinunternehmer-Rechnungen (§ 19 UStG) wird keine USt ausgewiesen; der Betrag steht in der Spalte \"Umsatz §19\".")
        appendLine("- \"Importiert (Altrechnung)\": vor der App geschriebene Rechnung, nur mit Bruttobetrag erfasst (keine Aufteilung nach Steuersätzen).")
        appendLine("- Spalte \"Steuerrelevant\": Markierung aus der App; alle Rechnungen des Zeitraums sind enthalten.")
    }

    /**
     * 0.9.6 (Claas: "leverage towards the tax advisor"): a plain checklist at the top of Liesmich.txt – what is in this
     * package and what is not, so nothing has to be asked for twice.
     */
    fun contentsOverview(
        period: Period, chosen: List<InvoiceBundle>, all: List<InvoiceBundle>, belege: de.chc.rechnung.belege.BelegeExportSource.Bundle,
        receivedCount: Int, datev: DatevExport.Result,
    ) = buildString {
        val payments = all.filter { it.invoice.status != InvoiceStatus.DRAFT }.flatMap { it.payments }.count { !it.date.isBefore(period.from) && !it.date.isAfter(period.to) }
        val missing = de.chc.rechnung.belege.Belege.monthsWithoutStatement(belege.statements, period.from, period.to)
        fun line(ok: Boolean, text: String) = appendLine((if (ok) "[x] " else "[ ] ") + text)
        appendLine("INHALT AUF EINEN BLICK (${date(period.from)} – ${date(period.to)})")
        line(true, "Ausgangsrechnungen: ${chosen.size} (Liste, Positionen, PDF)")
        line(true, "Zahlungseingänge: $payments (Zahlungen.csv)")
        line(true, "Belege/Ausgaben: ${belege.expenses.size}" + if (belege.expenses.any { it.fileName == null }) " (davon ${belege.expenses.count { it.fileName == null }} ohne Foto)" else "")
        line(missing.isEmpty(), "Kontoauszüge: ${belege.statements.size}" +
            if (missing.isEmpty()) " – alle Monate vorhanden" else " – fehlen für ${missing.joinToString(", ") { de.chc.rechnung.belege.Belege.monthLabel(it) }}")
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

    // ------------------------------------------------------------ build (desktop)

    /** What the desktop export reads; filled from the opened Stand. */
    interface Source {
        /** All invoices in the tablet's list order (InvoiceDao.observeAll). */
        val all: List<InvoiceBundle>
        val settings: DesktopSettings
        val expenses: List<de.chc.rechnung.belege.Expense>
        val statements: List<de.chc.rechnung.belege.BankStatement>
        val received: List<ReceivedInvoice>
        /** Attribute labels for an invoice's lines (frozen snapshot for issued invoices). */
        fun attributesFor(invoice: Invoice): AttributeLabels.Attributes
        /** A file below the tablet's filesDir, by path relative to it (e.g. "belege/x.jpg"). */
        fun file(relativePath: String): ByteArray?
        /** The tablet's own PDF of an issued invoice from the PC export, or null if missing. */
        fun invoicePdf(invoiceId: Long): ByteArray?
        /** The scan of an imported invoice (Invoice.attachmentPath maps into the Stand's files). */
        fun importedScan(invoice: Invoice): Pair<String, ByteArray>?
    }

    // Verbatim from the tablet's build section (summarize, fileName).
    fun summarize(all: List<InvoiceBundle>, period: Period, options: Options): Summary {
        val (chosen, excluded) = select(all, period, options)
        val active = chosen.filter { it.invoice.status != InvoiceStatus.CANCELLED }
        val gross = active.fold(BigDecimal.ZERO) { a, b -> a + TaxCalculator.totalsFor(b.invoice, b.items).grossTotal }
        val payments = all.filter { it.invoice.status != InvoiceStatus.DRAFT }.flatMap { it.payments }.count { !it.date.isBefore(period.from) && !it.date.isAfter(period.to) }
        return Summary(chosen.size, excluded, money(gross), payments)
    }

    fun fileName(period: Period) = "Steuerberater_Export_${period.label.replace(Regex("[^A-Za-z0-9_-]"), "_")}.zip"

    /** Invoices of the period without a PDF in the Stand (shown by the completeness check, never blocking). */
    fun missingPdfs(source: Source, period: Period): List<InvoiceBundle> =
        select(source.all, period, Options()).first.filter { !it.invoice.isImported && source.invoicePdf(it.invoice.id) == null }

    fun belegeFor(source: Source, period: Period) =
        de.chc.rechnung.belege.BelegeExportSource.forPeriod(source.expenses, source.statements.sortedWith(compareBy({ it.year }, { it.month }, { it.id })), period.from, period.to) { source.file("belege/$it") }

    fun datevFor(source: Source, period: Period, chosen: List<InvoiceBundle>): DatevExport.Result =
        DatevExport.build(chosen, source.all, period.from, period.to, source.settings.datev, expenses = belegeFor(source, period).expenses)

    /** Writes the export ZIP – same entries, names and order as the tablet's writeZip. */
    fun writeZip(source: Source, period: Period, options: Options, out: OutputStream) {
        val all = source.all
        val settings = source.settings
        val (chosen, excluded) = select(all, period, options)
        val attributesByInvoice = chosen.associate { it.invoice.id to source.attributesFor(it.invoice) }
        val describe: (InvoiceLineItem) -> String = { li ->
            val attrs = attributesByInvoice[li.invoiceId]
            val summary = if (attrs == null) "" else AttributeFormatter.compactSummary(AttributeJson.decode(li.attributeValuesJson), attrs.categories, attrs.optionsByCategory)
            AttributeFormatter.describe(li.description, summary)
        }
        val bom = "\uFEFF"
        ZipOutputStream(out.buffered()).use { zip ->
            fun put(name: String, data: ByteArray) { zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry() }
            fun putText(name: String, content: String) = put(name, (bom + content).toByteArray(Charsets.UTF_8))
            putText("Rechnungen.csv", invoicesCsv(chosen, period.to))
            putText("Positionen.csv", linesCsv(chosen, describe))
            putText("Zahlungen.csv", paymentsCsv(all, period))
            putText("Zusammenfassung.csv", summaryCsv(chosen, all, period, settings, excluded))
            val belege = belegeFor(source, period)
            val datev = DatevExport.build(chosen, all, period.from, period.to, settings.datev, expenses = belege.expenses)
            for ((name, bytes) in datev.files) put("DATEV/$name", bytes)
            if (datev.files.isNotEmpty()) put("DATEV/Liesmich_DATEV.txt", DatevExport.readme(settings.datev, datev).replace("\n", "\r\n").toByteArray(Charsets.UTF_8))
            if (belege.expenses.isNotEmpty()) putText("Belege.csv", de.chc.rechnung.belege.Belege.expensesCsv(belege.expenses))
            for (e in belege.expenses) {
                val bytes = e.fileName?.let(belege.fileFor) ?: continue
                put(de.chc.rechnung.belege.Belege.exportName(e), bytes)
            }
            for (st in belege.statements) {
                val bytes = belege.fileFor(st.fileName) ?: continue
                put(de.chc.rechnung.belege.Belege.exportName(st), bytes)
            }
            val received = receivedIn(source, period)
            put("Liesmich.txt", (contentsOverview(period, chosen, all, belege, received.size, datev) + readme(period, settings, options, excluded) + datevReadme(datev)).replace("\n", "\r\n").toByteArray(Charsets.UTF_8))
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
                        val (ext, bytes) = source.importedScan(b.invoice) ?: continue
                        put("PDF/Importiert/" + unique(safeNumber, ext.ifBlank { "dat" }), bytes)
                    } else {
                        val pdf = source.invoicePdf(b.invoice.id) ?: continue
                        val suffix = if (b.invoice.isStornoInvoice) "_STORNORECHNUNG" else if (b.invoice.status == InvoiceStatus.CANCELLED) "_STORNIERT" else ""
                        put("PDF/" + unique("Rechnung_$safeNumber$suffix", "pdf"), pdf)
                    }
                }
            }
            if (received.isNotEmpty()) {
                putText("Eingangsrechnungen.csv", receivedCsv(received))
                for (r in received) {
                    val bytes = source.file("received/" + r.storedName) ?: continue
                    put("Eingangsrechnungen/" + r.storedName, bytes)
                    // Tablet 722 (D-W13): an XML e-invoice gets a readable PDF next to it; the original stays the document.
                    if (r.sourceKind != "PDF") runCatching {
                        val inv = de.chc.rechnung.einvoice.EInvoiceReader.read(bytes)
                        de.chc.kontor.desktop.documents.ReceivedPrintView.renderBytes(inv, r.originalName,
                            de.chc.kontor.desktop.documents.EInvoiceCheck.findings(inv, settings))
                    }.getOrNull()?.let { put("Eingangsrechnungen/" + de.chc.kontor.desktop.documents.ReceivedPrintView.fileName(r.storedName), it) }
                }
            }
        }
    }

    fun receivedIn(source: Source, period: Period): List<ReceivedInvoice> =
        source.received.filter { r ->
            val d = r.issueDate ?: return@filter false
            !d.isBefore(period.from) && !d.isAfter(period.to)
        }.sortedBy { it.issueDate }

    fun receivedCsv(list: List<ReceivedInvoice>): String = buildString {
        append(row("Rechnungsdatum", "Lieferant", "Rechnungsnummer", "Art", "Betrag", "Währung", "Fällig", "Bezahlt (Merker)", "Format", "Datei"))
        for (r in list) append(row(
            date(r.issueDate), text(r.sellerName), text(r.number), if (r.isCreditNote) "Gutschrift" else "Rechnung",
            r.grandTotal?.let { num(it) } ?: "", r.currency, date(r.dueDate), if (r.paid) "ja" else "nein", "${r.syntax}/${r.sourceKind}", text("Eingangsrechnungen/" + r.storedName)
        ))
    }
}
