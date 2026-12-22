package de.chc.rechnung.domain

import de.chc.rechnung.ui.components.counted
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.PaymentType
import de.chc.rechnung.data.TaxRateType
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.Charset
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * DATEV-Format (EXTF) files for the tax-advisor export (0.9.6, Claas 05.12.2026; spec: docs/datev/DATEV_Integration_Reference.md §1).
 *
 * - Invoices (incl. Stornorechnungen) → "Buchungsstapel" (format 21, v13, 125 columns), one file per month.
 *   One booking per invoice and tax rate: gross amount, debtor account "S" against the revenue account
 *   (automatic VAT accounts 8400/8300 resp. 4400/4300, so no BU key). A Stornorechnung (negative) is booked "H".
 * - Payments → separate Buchungsstapel per month, only if [DatevSettings.payments] says so (Kasse/Bank "S" against debtor).
 * - Customers that appear in the invoices → "Debitoren/Kreditoren" (format 16, v5, 254 columns). Phone/e-mail are left out on purpose.
 *
 * Not booked (with a note): imported pre-app invoices (gross only, usually already booked by the advisor),
 * cancelled invoices without a Stornorechnung (legacy data).
 *
 * Status: PREVIEW until the tax advisor has test-imported a file – the default accounts are the usual
 * standard accounts and are configurable.
 */
object DatevExport {

    enum class Level { WARNING, INFO }
    data class Note(val level: Level, val text: String, val invoiceId: Long? = null)
    class Result(val files: List<Pair<String, ByteArray>>, val notes: List<Note>, val bookingCount: Int, val debtorCount: Int)

    val CP1252: Charset = Charset.forName("windows-1252")

    // ------------------------------------------------------------ field formatting (unit-tested)

    /** Amount for field 1: always positive, decimal comma, two decimals, no thousands separator. */
    fun amount(v: BigDecimal): String = v.abs().setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')

    /** Text field: quoted, inner quotes doubled, control characters removed, cut to [max] characters. */
    fun text(s: String?, max: Int = Int.MAX_VALUE): String {
        val clean = (s ?: "").map { if (it < ' ' || it == '\u007f') ' ' else it }.joinToString("")
            .replace(Regex(" {2,}"), " ").trim().let(::cp1252Friendly)
        return "\"" + clean.take(max).replace("\"", "\"\"") + "\""
    }

    /** Belegfeld 1/2: only A–Z a–z 0–9 _ $ & % * + - / and at most 36 characters (OPOS key – must match on invoice and payment). */
    fun belegfeld(s: String?): String {
        val t = (s ?: "").replace("Ä", "Ae").replace("Ö", "Oe").replace("Ü", "Ue")
            .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
            .map { if (it.isLetterOrDigit() && it.code < 128 || it in "_$&%*+-/") it else '-' }.joinToString("")
        return t.take(36)
    }

    /** Characters CP1252 cannot hold become a close ASCII/Latin-1 equivalent instead of "?". */
    private fun cp1252Friendly(s: String): String {
        val enc = CP1252.newEncoder()
        return s.map { c -> if (enc.canEncode(c)) c.toString() else when (c) {
            '‐', '‑', '‒', '−' -> "-"
            ' ', ' ', ' ' -> " "
            else -> "?"
        } }.joinToString("")
    }

    fun ttmm(d: LocalDate): String = "%02d%02d".format(d.dayOfMonth, d.monthValue)
    private fun yyyymmdd(d: LocalDate) = d.format(DateTimeFormatter.BASIC_ISO_DATE)

    /** First day of the fiscal year that contains [d]. */
    fun fiscalYearStart(d: LocalDate, startMonth: Int): LocalDate {
        val candidate = LocalDate.of(d.year, startMonth, 1)
        return if (d.isBefore(candidate)) candidate.minusYears(1) else candidate
    }

    /** Valid debtor range for the configured account length (length 4 → 10000–69999). */
    fun debtorRange(accountLength: Int): LongRange {
        val p = BigDecimal.TEN.pow(accountLength).toLong()
        return p until 7 * p
    }

    /** Debtor account for a customer number, or null if it does not fit DATEV's debtor range. */
    fun debtorAccount(customerNumber: String?, accountLength: Int): Long? {
        val n = customerNumber?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toLongOrNull() ?: return null
        return n.takeIf { it in debtorRange(accountLength) }
    }

    // ------------------------------------------------------------ header + column titles

    fun header(
        category: Int, formatName: String, formatVersion: Int, created: LocalDateTime, s: DatevSettings,
        fyStart: LocalDate, from: LocalDate? = null, to: LocalDate? = null, label: String = "",
    ): String {
        val ts = created.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"))
        val booking = from != null
        val f = listOf(
            "\"EXTF\"", "700", category.toString(), "\"$formatName\"", formatVersion.toString(), ts, "", "\"RE\"", "\"\"", "\"\"",
            s.beraterNr, s.mandantNr, yyyymmdd(fyStart), s.accountLength.toString(),
            from?.let(::yyyymmdd) ?: "", to?.let(::yyyymmdd) ?: "",
            "\"" + label.filter { it.isLetterOrDigit() || it in "._-/ " }.take(30) + "\"", "\"\"",
            if (booking) "1" else "", if (booking) "0" else "", if (booking) "0" else "",
            "\"EUR\"", "", "\"\"", "", "", "\"${s.skr.code}\"", "", "", "\"\"", "\"\"",
        )
        check(f.size == 31)
        return f.joinToString(";")
    }

    const val BOOKING_COLUMNS = "Umsatz (ohne Soll/Haben-Kz);Soll/Haben-Kennzeichen;WKZ Umsatz;Kurs;Basis-Umsatz;WKZ Basis-Umsatz;Konto;Gegenkonto (ohne BU-Schlüssel);BU-Schlüssel;Belegdatum;Belegfeld 1;Belegfeld 2;Skonto;Buchungstext;Postensperre;Diverse Adressnummer;Geschäftspartnerbank;Sachverhalt;Zinssperre;Beleglink;Beleginfo - Art 1;Beleginfo - Inhalt 1;Beleginfo - Art 2;Beleginfo - Inhalt 2;Beleginfo - Art 3;Beleginfo - Inhalt 3;Beleginfo - Art 4;Beleginfo - Inhalt 4;Beleginfo - Art 5;Beleginfo - Inhalt 5;Beleginfo - Art 6;Beleginfo - Inhalt 6;Beleginfo - Art 7;Beleginfo - Inhalt 7;Beleginfo - Art 8;Beleginfo - Inhalt 8;KOST1 - Kostenstelle;KOST2 - Kostenstelle;Kost-Menge;EU-Land u. UStID (Bestimmung);EU-Steuersatz (Bestimmung);Abw. Versteuerungsart;Sachverhalt L+L;Funktionsergänzung L+L;BU 49 Hauptfunktionstyp;BU 49 Hauptfunktionsnummer;BU 49 Funktionsergänzung;Zusatzinformation - Art 1;Zusatzinformation- Inhalt 1;Zusatzinformation - Art 2;Zusatzinformation- Inhalt 2;Zusatzinformation - Art 3;Zusatzinformation- Inhalt 3;Zusatzinformation - Art 4;Zusatzinformation- Inhalt 4;Zusatzinformation - Art 5;Zusatzinformation- Inhalt 5;Zusatzinformation - Art 6;Zusatzinformation- Inhalt 6;Zusatzinformation - Art 7;Zusatzinformation- Inhalt 7;Zusatzinformation - Art 8;Zusatzinformation- Inhalt 8;Zusatzinformation - Art 9;Zusatzinformation- Inhalt 9;Zusatzinformation - Art 10;Zusatzinformation- Inhalt 10;Zusatzinformation - Art 11;Zusatzinformation- Inhalt 11;Zusatzinformation - Art 12;Zusatzinformation- Inhalt 12;Zusatzinformation - Art 13;Zusatzinformation- Inhalt 13;Zusatzinformation - Art 14;Zusatzinformation- Inhalt 14;Zusatzinformation - Art 15;Zusatzinformation- Inhalt 15;Zusatzinformation - Art 16;Zusatzinformation- Inhalt 16;Zusatzinformation - Art 17;Zusatzinformation- Inhalt 17;Zusatzinformation - Art 18;Zusatzinformation- Inhalt 18;Zusatzinformation - Art 19;Zusatzinformation- Inhalt 19;Zusatzinformation - Art 20;Zusatzinformation- Inhalt 20;Stück;Gewicht;Zahlweise;Forderungsart;Veranlagungsjahr;Zugeordnete Fälligkeit;Skontotyp;Auftragsnummer;Buchungstyp;USt-Schlüssel (Anzahlungen);EU-Land (Anzahlungen);Sachverhalt L+L (Anzahlungen);EU-Steuersatz (Anzahlungen);Erlöskonto (Anzahlungen);Herkunft-Kz;Buchungs GUID;KOST-Datum;SEPA-Mandatsreferenz;Skontosperre;Gesellschaftername;Beteiligtennummer;Identifikationsnummer;Zeichnernummer;Postensperre bis;Bezeichnung SoBil-Sachverhalt;Kennzeichen SoBil-Buchung;Festschreibung;Leistungsdatum;Datum Zuord. Steuerperiode;Fälligkeit;Generalumkehr (GU);Steuersatz;Land;Abrechnungsreferenz;BVV-Position;EU-Land u. UStID (Ursprung);EU-Steuersatz (Ursprung);Abw. Skontokonto"

    /** 1-based text columns of the Buchungsstapel (empty text = `""`, empty number = nothing). */
    val BOOKING_TEXT_FIELDS: Set<Int> = buildSet {
        addAll(listOf(2, 3, 6, 9, 11, 12, 14, 16, 20)); addAll(21..38); add(40); add(42); addAll(48..87)
        addAll(listOf(91, 95, 96, 98, 102, 103, 105, 107, 109, 110, 112, 118, 120, 121, 123))
    }

    /** Debitoren/Kreditoren v5 column titles, derived from the field table (reference §1.8). */
    val DEBTOR_COLUMNS: List<String> = buildList {
        addAll(listOf("Konto", "Name (Adressatentyp Unternehmen)", "Unternehmensgegenstand", "Name (Adressatentyp natürl. Person)",
            "Vorname (Adressatentyp natürl. Person)", "Name (Adressatentyp keine Angabe)", "Adressatentyp", "Kurzbezeichnung",
            "EU-Land", "EU-UStID", "Anrede", "Titel/Akad. Grad", "Adelstitel", "Namensvorsatz", "Adressart", "Straße", "Postfach",
            "Postleitzahl", "Ort", "Land", "Versandzusatz", "Adresszusatz", "Abweichende Anrede", "Abw. Zustellbezeichnung 1",
            "Abw. Zustellbezeichnung 2", "Kennz. Korrespondenzadresse", "Adresse Gültig von", "Adresse Gültig bis", "Telefon",
            "Bemerkung (Telefon)", "Telefon GL", "Bemerkung (Telefon GL)", "E-Mail", "Bemerkung (E-Mail)", "Internet",
            "Bemerkung (Internet)", "Fax", "Bemerkung (Fax)", "Sonstige", "Bemerkung (Sonstige)"))
        fun bank(n: Int) = addAll(listOf("Bankleitzahl $n", "Bankbezeichnung $n", "Bank-Kontonummer $n", "Länderkennzeichen $n",
            "IBAN-Nr. $n", "Leerfeld", "SWIFT-Code $n", "Abw. Kontoinhaber $n", "Kennz. Hauptbankverb. $n",
            "Bankverb $n Gültig von", "Bankverb $n Gültig bis"))
        for (n in 1..5) bank(n)
        addAll(listOf("Leerfeld", "Briefanrede", "Grußformel", "Kunden-/Lief.-Nr.", "Steuernummer", "Sprache", "Ansprechpartner",
            "Vertreter", "Sachbearbeiter", "Diverse-Konto", "Ausgabeziel", "Währungssteuerung", "Kreditlimit (Debitor)",
            "Zahlungsbedingung", "Fälligkeit in Tagen (Debitor)", "Skonto in Prozent (Debitor)",
            "Kreditoren-Ziel 1 Tg.", "Kreditoren-Skonto 1 %", "Kreditoren-Ziel 2 Tg.", "Kreditoren-Skonto 2 %",
            "Kreditoren-Ziel 3 Brutto Tg.", "Kreditoren-Ziel 4 Tg.", "Kreditoren-Skonto 4 %", "Kreditoren-Ziel 5 Tg.",
            "Kreditoren-Skonto 5 %", "Mahnung", "Kontoauszug", "Mahntext 1", "Mahntext 2", "Mahntext 3", "Kontoauszugstext",
            "Mahnlimit Betrag", "Mahnlimit %", "Zinsberechnung", "Mahnzinssatz 1", "Mahnzinssatz 2", "Mahnzinssatz 3",
            "Lastschrift", "Leerfeld", "Mandantenbank", "Zahlungsträger"))
        for (n in 1..15) add("Indiv. Feld $n")
        addAll(listOf("Abweichende Anrede (Rechnungsadresse)", "Adressart (Rechnungsadresse)", "Straße (Rechnungsadresse)",
            "Postfach (Rechnungsadresse)", "Postleitzahl (Rechnungsadresse)", "Ort (Rechnungsadresse)", "Land (Rechnungsadresse)",
            "Versandzusatz (Rechnungsadresse)", "Adresszusatz (Rechnungsadresse)", "Abw. Zustellbezeichnung 1 (Rechnungsadresse)",
            "Abw. Zustellbezeichnung 2 (Rechnungsadresse)", "Adresse Gültig von (Rechnungsadresse)", "Adresse Gültig bis (Rechnungsadresse)"))
        for (n in 6..10) bank(n)
        addAll(listOf("Nummer Fremdsystem", "Insolvent"))
        for (n in 1..10) add("SEPA-Mandatsreferenz $n")
        addAll(listOf("Verknüpftes OPOS-Konto", "Mahnsperre bis", "Lastschriftsperre bis", "Zahlungssperre bis", "Gebührenberechnung",
            "Mahngebühr 1", "Mahngebühr 2", "Mahngebühr 3", "Pauschalenberechnung", "Verzugspauschale 1", "Verzugspauschale 2",
            "Verzugspauschale 3", "Alternativer Suchname", "Status", "Anschrift manuell geändert (Korrespondenzadresse)",
            "Anschrift individuell (Korrespondenzadresse)", "Anschrift manuell geändert (Rechnungsadresse)",
            "Anschrift individuell (Rechnungsadresse)", "Fristberechnung bei Debitor", "Mahnfrist 1", "Mahnfrist 2", "Mahnfrist 3",
            "Letzte Frist"))
    }

    /** 1-based text columns of Debitoren/Kreditoren. */
    val DEBTOR_TEXT_FIELDS: Set<Int> = buildSet {
        addAll(2..25); addAll(29..40)
        for (start in listOf(41, 52, 63, 74, 85, 165, 176, 187, 198, 209)) addAll(start..start + 8)
        addAll(listOf(96, 97, 98, 99, 100, 102, 103, 104, 133, 136)); addAll(137..162); add(220); addAll(222..231)
        addAll(listOf(244, 247, 249))
    }

    /** One record line: [values] maps 1-based column → already formatted value; missing columns become `""` or empty. */
    fun record(columns: Int, textFields: Set<Int>, values: Map<Int, String>): String =
        (1..columns).joinToString(";") { i -> values[i] ?: if (i in textFields) "\"\"" else "" }

    // ------------------------------------------------------------ bookings

    data class Booking(
        val date: LocalDate, val amount: BigDecimal, val debit: Boolean, val account: Long, val contra: Long,
        val belegfeld1: String, val text: String, val buKey: String = "",
    )

    fun bookingLine(b: Booking): String = record(125, BOOKING_TEXT_FIELDS, mapOf(
        1 to amount(b.amount), 2 to if (b.debit) "\"S\"" else "\"H\"", 3 to "\"EUR\"",
        7 to b.account.toString(), 8 to b.contra.toString(), 9 to "\"" + (if (b.buKey.isEmpty()) "" else b.buKey.padStart(4, '0')) + "\"", 10 to ttmm(b.date),
        11 to "\"" + belegfeld(b.belegfeld1) + "\"", 14 to text(b.text, 60), 114 to "0",
    ))

    /** Gross amount per tax rate, summing exactly to the invoice's gross total (same rounding as [TaxCalculator]). */
    fun grossByRate(b: TaxAdvisorExport.InvoiceBundle): Map<TaxRateType, BigDecimal> {
        val inv = b.invoice
        val totals = TaxCalculator.totalsFor(inv, b.items)
        if (inv.kleinunternehmerAtIssue) return mapOf(TaxRateType.STANDARD to totals.grossTotal)
        val factor = BigDecimal.ONE - BigDecimal.valueOf(inv.discountPercent.toLong(), 2)
        return b.items.groupBy { it.taxRateType }.mapValues { (rate, items) ->
            val net = items.fold(BigDecimal.ZERO) { a, li -> a + TaxCalculator.calculateLine(li, false).netTotal }
            (net * factor).setScale(2, RoundingMode.HALF_UP) + (totals.taxByRate[rate] ?: BigDecimal.ZERO)
        }
    }

    private fun revenueAccount(s: DatevSettings, ku: Boolean, rate: TaxRateType): String = when {
        ku -> s.revenueKleinunternehmer
        rate == TaxRateType.STANDARD -> s.revenue19
        rate == TaxRateType.REDUCED -> s.revenue7
        rate == TaxRateType.ZERO -> s.revenueTaxFree
        else -> s.revenueReverseCharge
    }

    private fun isCash(b: TaxAdvisorExport.InvoiceBundle) =
        b.invoice.paymentType == PaymentType.CASH || b.invoice.paymentTerms == PaymentTerms.CASH_ON_DELIVERY

    private fun accountOrNull(s: String) = s.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) && it.length <= 9 }?.toLongOrNull()?.takeIf { it > 0 }

    /** Problems with the settings themselves (shown in the settings screen and the export check). */
    fun settingsProblems(s: DatevSettings): List<String> = buildList {
        if (!s.isConfigured) add("Beraternummer (4–7 Ziffern) und Mandantennummer (1–5 Ziffern) fehlen.")
        val gl = mapOf("Erlöse Kleinunternehmer" to s.revenueKleinunternehmer, "Erlöse 19 %" to s.revenue19, "Erlöse 7 %" to s.revenue7,
            "Erlöse steuerfrei" to s.revenueTaxFree, "Erlöse §13b" to s.revenueReverseCharge, "Kasse" to s.cashAccount, "Bank" to s.bankAccount,
            "Privateinlage" to s.privateAccount) +
            de.chc.rechnung.belege.BelegeExportSource.accountCategories.associate { "Ausgaben ${it.label}" to s.expenseAccount(it) }
        for ((label, v) in gl) if (accountOrNull(v) == null || v.trim().length != s.accountLength)
            add("$label: Kontonummer „$v“ passt nicht zur Sachkontenlänge ${s.accountLength}.")
        if (debtorAccount(s.fallbackDebtor, s.accountLength) == null)
            add("Sammeldebitor „${s.fallbackDebtor}“ liegt nicht im Debitorenbereich ${debtorRange(s.accountLength).first}–${debtorRange(s.accountLength).last}.")
    }

    // ------------------------------------------------------------ main entry

    /**
     * Builds all DATEV files for [chosen] (the period's invoices as selected by [TaxAdvisorExport.select]) and the payments of
     * [all] dated within [from]..[to]. Returns no files if the settings are incomplete (with a note).
     */
    fun build(
        chosen: List<TaxAdvisorExport.InvoiceBundle>, all: List<TaxAdvisorExport.InvoiceBundle>,
        from: LocalDate, to: LocalDate, s: DatevSettings, created: LocalDateTime = LocalDateTime.now(),
        expenses: List<de.chc.rechnung.belege.BelegeExportSource.Booking> = emptyList(),
    ): Result {
        val notes = mutableListOf<Note>()
        val problems = settingsProblems(s)
        if (problems.isNotEmpty()) {
            notes += Note(Level.INFO, "DATEV-Datei nicht erstellt: " + problems.joinToString(" "))
            return Result(emptyList(), notes, 0, 0)
        }
        val fallback = s.fallbackDebtor.trim().toLong()
        val stornoTargets = all.mapNotNull { it.invoice.cancelsInvoiceId }.toSet()
        val usedDebtors = linkedMapOf<Long, TaxAdvisorExport.InvoiceBundle>()
        val fallbackNumbers = sortedSetOf<String>()

        fun debtorFor(b: TaxAdvisorExport.InvoiceBundle): Long {
            val number = b.invoice.customerNumber ?: b.customer?.customerNumber
            val acc = debtorAccount(number, s.accountLength)
            if (acc == null) { fallbackNumbers += (number ?: "ohne Nummer"); return fallback }
            if (acc != fallback) usedDebtors.putIfAbsent(acc, b)
            return acc
        }

        // Invoices
        val invoiceBookings = mutableListOf<Booking>()
        var importedSkipped = 0
        for (b in chosen) {
            val inv = b.invoice
            if (inv.status == InvoiceStatus.DRAFT) continue
            if (inv.isImported) { importedSkipped++; continue }
            if (inv.status == InvoiceStatus.CANCELLED && !inv.isStornoInvoice && inv.id !in stornoTargets) {
                notes += Note(Level.INFO, "Rechnung ${inv.invoiceNumber} ist storniert, hat aber keine Stornorechnung – nicht an DATEV übergeben.", inv.id)
                continue
            }
            val debtor = debtorFor(b)
            val original = inv.cancelsInvoiceId?.let { id -> all.firstOrNull { it.invoice.id == id }?.invoice?.invoiceNumber }
            val prefix = if (inv.isStornoInvoice) "Storno" else "Rechnung"
            for ((rate, gross) in grossByRate(b)) {
                if (gross.signum() == 0) continue
                invoiceBookings += Booking(
                    date = inv.invoiceDate, amount = gross.abs(), debit = gross.signum() > 0, account = debtor,
                    contra = revenueAccount(s, inv.kleinunternehmerAtIssue, rate).trim().toLong(),
                    belegfeld1 = inv.invoiceNumber ?: "",
                    text = "$prefix ${inv.invoiceNumber ?: ""}" + (original?.let { " zu $it" } ?: "") + " ${b.customer?.name ?: ""}",
                )
            }
        }
        if (importedSkipped > 0) notes += Note(Level.INFO,
            counted(importedSkipped, "importierte Altrechnung ist", "importierte Altrechnungen sind") +
            " nicht in der DATEV-Datei (nur Bruttobetrag erfasst; siehe Rechnungen.csv).")

        // Payments
        val paymentBookings = mutableListOf<Booking>()
        if (s.payments != DatevSettings.PaymentsMode.NONE) {
            for (b in all) {
                if (b.invoice.status == InvoiceStatus.DRAFT || b.invoice.isImported) continue
                val cash = isCash(b)
                if (s.payments == DatevSettings.PaymentsMode.CASH && !cash) continue
                for (p in b.payments) {
                    if (p.date.isBefore(from) || p.date.isAfter(to) || p.amount == 0.0) continue
                    val amt = BigDecimal.valueOf(p.amount)
                    paymentBookings += Booking(
                        date = p.date, amount = amt.abs(), debit = amt.signum() > 0,
                        account = (if (cash) s.cashAccount else s.bankAccount).trim().toLong(), contra = debtorFor(b),
                        belegfeld1 = b.invoice.invoiceNumber ?: "", text = "Zahlung ${b.invoice.invoiceNumber ?: ""} ${b.customer?.name ?: ""}",
                    )
                }
            }
        }

        if (fallbackNumbers.isNotEmpty()) notes += Note(Level.WARNING,
            (if (fallbackNumbers.size == 1) "Kundennummer ${fallbackNumbers.first()} passt" else "Kundennummern ${fallbackNumbers.joinToString(", ")} passen") +
                " nicht in den DATEV-Debitorenbereich " +
                "${debtorRange(s.accountLength).first}–${debtorRange(s.accountLength).last} – gebucht auf Sammeldebitor $fallback.")

        val files = mutableListOf<Pair<String, ByteArray>>()
        fun batches(list: List<Booking>, kind: String, label: String) {
            list.groupBy { YearMonth.from(it.date) }.toSortedMap().forEach { (ym, rows) ->
                val first = ym.atDay(1); val last = ym.atEndOfMonth()
                val content = buildString {
                    append(header(21, "Buchungsstapel", 13, created, s, fiscalYearStart(first, s.fiscalYearStartMonth),
                        maxOf(first, from), minOf(last, to), "$label ${"%02d".format(ym.monthValue)}/${ym.year}")).append("\r\n")
                    append(BOOKING_COLUMNS).append("\r\n")
                    rows.sortedWith(compareBy({ it.date }, { it.belegfeld1 })).forEach { append(bookingLine(it)).append("\r\n") }
                }
                files += "EXTF_Buchungsstapel_${kind}_${ym}.csv" to content.toByteArray(CP1252)
            }
        }
        batches(invoiceBookings, "Rechnungen", "Rechnungsausgang")
        val expenseBookings = expenses.filter { it.gross > 0 && !it.date.isBefore(from) && !it.date.isAfter(to) }.map { expenseBooking(it, s) }
        batches(expenseBookings, "Ausgaben", "Ausgaben")
        batches(paymentBookings, "Zahlungen", "Zahlungseingang")

        if (usedDebtors.isNotEmpty()) {
            val content = buildString {
                append(header(16, "Debitoren/Kreditoren", 5, created, s, fiscalYearStart(from, s.fiscalYearStartMonth))).append("\r\n")
                append(DEBTOR_COLUMNS.joinToString(";")).append("\r\n")
                usedDebtors.toSortedMap().forEach { (acc, b) -> append(debtorLine(acc, b)).append("\r\n") }
            }
            files += "EXTF_Debitoren_Kreditoren.csv" to content.toByteArray(CP1252)
        }
        return Result(files, notes, invoiceBookings.size + paymentBookings.size + expenseBookings.size, usedDebtors.size)
    }

    /**
     * Expense (receipt): expense account "S" against Kasse / Bank / Privateinlage, gross amount.
     * Input tax only if deductible (not for a Kleinunternehmer): BU key 9 (19 % Vorsteuer) or 8 (7 % Vorsteuer) – to be confirmed by the advisor.
     * BU key written 4-digit as the v13 field rule demands (\"0009\") – to be verified with the Prüfprogramm (flagged).
     * A card payment is booked against the bank account (debit card); a credit-card clearing account is up to the advisor.
     */
    fun expenseBooking(e: de.chc.rechnung.belege.BelegeExportSource.Booking, s: DatevSettings): Booking {
        val contra = when (e.contra) {
            de.chc.rechnung.belege.BelegeExportSource.Contra.CASH -> s.cashAccount
            de.chc.rechnung.belege.BelegeExportSource.Contra.BANK -> s.bankAccount
            de.chc.rechnung.belege.BelegeExportSource.Contra.PRIVATE -> s.privateAccount
        }
        val bu = if (!e.inputTaxDeductible) "" else when (e.taxRate) { TaxRateType.STANDARD -> "9"; TaxRateType.REDUCED -> "8"; else -> "" }
        return Booking(
            date = e.date, amount = BigDecimal.valueOf(e.gross), debit = true,
            account = s.expenseAccount(e.category).trim().toLong(), contra = contra.trim().toLong(),
            belegfeld1 = e.receiptNumber.ifBlank { "B${e.receiptId}" }, text = "${e.category.label} ${e.supplier}", buKey = bu,
        )
    }

    fun debtorLine(account: Long, b: TaxAdvisorExport.InvoiceBundle): String {
        val c = b.customer
        val name = c?.name ?: "Kunde ${b.invoice.customerNumber ?: account}"
        val business = c?.taxStatus in setOf(CustomerTaxStatus.DOMESTIC_BUSINESS, CustomerTaxStatus.EU_BUSINESS_REVERSE_CHARGE)
        val v = mutableMapOf(
            1 to account.toString(),
            7 to if (business) "\"2\"" else "\"0\"",
            8 to text(name, 15),
            26 to "1",
            99 to text(b.invoice.customerNumber ?: c?.customerNumber, 15),
        )
        if (business) v[2] = text(name, 50) else v[6] = text(name, 50)
        if (c != null) {
            val vat = c.vatId.replace(" ", "").uppercase()
            if (vat.length > 2 && vat.take(2).all { it in 'A'..'Z' }) { v[9] = text(vat.take(2), 2); v[10] = text(vat.drop(2), 13) }
            if (c.streetLine.isNotBlank()) { v[15] = "\"STR\""; v[16] = text(c.streetLine, 36) }
            val plz = c.postalCode.trim()
            if (plz.isNotEmpty() && plz.all(Char::isDigit) && plz.length <= 10) v[18] = "\"$plz\""
            if (c.city.isNotBlank()) v[19] = text(c.city, 30)
            val iso = Validation.country(c.country).isoCode
            if (iso.length == 2) v[20] = "\"$iso\""
        }
        return record(254, DEBTOR_TEXT_FIELDS, v)
    }

    /** Text for Liesmich.txt / the DATEV folder. */
    fun readme(s: DatevSettings, result: Result): String = buildString {
        appendLine("DATEV-Dateien (DATEV-Format, EXTF) – VORSCHAU: bitte mit Ihrem Steuerberater prüfen.")
        appendLine()
        appendLine("- EXTF_Buchungsstapel_Rechnungen_JJJJ-MM.csv: Ausgangsrechnungen je Monat (auch Stornorechnungen), brutto je Steuersatz, Debitor an Erlöskonto.")
        if (s.payments != DatevSettings.PaymentsMode.NONE) appendLine("- EXTF_Buchungsstapel_Zahlungen_JJJJ-MM.csv: Zahlungseingänge (${s.payments.label}), Kasse/Bank an Debitor.")
        appendLine("- EXTF_Buchungsstapel_Ausgaben_JJJJ-MM.csv: Ausgaben laut Belegen (Ordner Belege/), Aufwandskonto an Kasse/Bank/Privateinlage, brutto" +
            " (Vorsteuer per BU-Schlüssel 9/8 nur ohne Kleinunternehmerregelung).")
        appendLine("- EXTF_Debitoren_Kreditoren.csv: Stammdaten der Kunden aus diesen Rechnungen (ohne Telefon/E-Mail).")
        appendLine()
        appendLine("Einstellungen: Berater ${s.beraterNr}, Mandant ${s.mandantNr}, ${s.skr.label}, Sachkontenlänge ${s.accountLength}, " +
            "Wirtschaftsjahr ab Monat ${s.fiscalYearStartMonth}.")
        appendLine("Konten: Erlöse §19 ${s.revenueKleinunternehmer}, 19 % ${s.revenue19}, 7 % ${s.revenue7}, steuerfrei ${s.revenueTaxFree}, " +
            "§13b ${s.revenueReverseCharge}, Kasse ${s.cashAccount}, Bank ${s.bankAccount}, Privateinlage ${s.privateAccount}, Sammeldebitor ${s.fallbackDebtor}.")
        appendLine("Aufwandskonten: " + de.chc.rechnung.belege.BelegeExportSource.accountCategories.joinToString(", ") { "${it.label} ${s.expenseAccount(it)}" } + ".")
        appendLine("Zeichensatz Windows-1252 (ANSI), Buchungen nicht festgeschrieben. Belegfeld 1 = Rechnungsnummer (für den OPOS-Ausgleich).")
        if (result.notes.isNotEmpty()) {
            appendLine()
            appendLine("Hinweise:")
            result.notes.forEach { appendLine("- " + it.text) }
        }
    }
}
