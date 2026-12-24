package de.chc.rechnung.belege.text

import de.chc.rechnung.data.FileLimits
import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.einvoice.EInvoiceReader
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/*
 * Belege & Ausgaben, item 3 (S, 18.12.2026): reads a receipt that arrives as PDF and suggests what to fill in.
 * No OCR: a photo or a scanned PDF without a text layer gives an empty suggestion. The user always sees the
 * suggestion in the editor and confirms or corrects it – nothing is saved from here.
 * Order: an e-invoice (ZUGFeRD / Factur-X / XRechnung) is read exactly with the app's e-invoice reader; any other PDF
 * is read as text and searched for the usual words on German receipts and invoices.
 */
object DocumentTextSuggestions {

    /** What was found. Every field may be missing; [source] says how sure it is. */
    data class Suggestion(
        val supplier: String? = null,
        val date: LocalDate? = null,
        val gross: Double? = null,
        /** Gross amount per VAT rate, when the document shows a breakdown with more than one rate. */
        val perRate: Map<TaxRateType, Double> = emptyMap(),
        val receiptNumber: String? = null,
        val source: Source = Source.NOTHING,
    ) {
        val isEmpty: Boolean get() = supplier == null && date == null && gross == null && receiptNumber == null
    }

    enum class Source(val label: String) {
        E_INVOICE("aus den E-Rechnungsdaten (genau)"),
        PDF_TEXT("aus dem Text der PDF (bitte prüfen)"),
        NOTHING("nichts gefunden"),
    }

    fun suggest(context: Context, file: File): Suggestion {
        if (file.length() > FileLimits.DOCUMENT) return Suggestion()
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return Suggestion()
        val isPdf = bytes.size >= 4 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "%PDF"
        val isXml = !isPdf && String(bytes, 0, minOf(bytes.size, 200), Charsets.UTF_8).trimStart().startsWith("<")
        if (!isPdf && !isXml) return Suggestion() // photo: no OCR yet
        PDFBoxResourceLoader.init(context.applicationContext)
        runCatching { EInvoiceReader.read(bytes) }.getOrNull()?.let { return fromEInvoice(it) }
        if (!isPdf) return Suggestion()
        val text = runCatching { EInvoiceReader.load(bytes).use { PDFTextStripper().getText(it) } }.getOrNull() ?: return Suggestion()
        return fromText(text)
    }

    fun fromEInvoice(inv: EInvoiceReader.Invoice): Suggestion {
        val perRate = inv.taxes.mapNotNull { t ->
            val rate = rateOf(t.percent ?: return@mapNotNull null) ?: return@mapNotNull null
            val gross = (t.basis ?: return@mapNotNull null) + (t.amount ?: BigDecimal.ZERO)
            rate to gross.setScale(2, RoundingMode.HALF_UP).toDouble()
        }.groupBy({ it.first }, { it.second }).mapValues { (_, v) -> v.sum() }
        return Suggestion(
            supplier = inv.seller.name.takeIf { it.isNotBlank() }, date = inv.issueDate,
            gross = inv.grandTotal?.setScale(2, RoundingMode.HALF_UP)?.toDouble(),
            perRate = if (perRate.size >= 2) perRate else emptyMap(),
            receiptNumber = inv.number.takeIf { it.isNotBlank() }, source = Source.E_INVOICE,
        )
    }

    private fun rateOf(p: BigDecimal): TaxRateType? = when (p.setScale(0, RoundingMode.HALF_UP).toInt()) {
        19 -> TaxRateType.STANDARD; 7 -> TaxRateType.REDUCED; 0 -> TaxRateType.ZERO; else -> null
    }

    private val AMOUNT = Regex("""(?<![\d,.])(\d{1,3}(?:\.\d{3})*|\d+),(\d{2})(?!\d)""")
    private val DATE = Regex("""(?<!\d)(\d{1,2})\.(\d{1,2})\.(\d{4}|\d{2})(?!\d)""")
    private val TOTAL_WORDS = Regex("""(?i)\b(gesamtbetrag|rechnungsbetrag|endbetrag|zu zahlen|zahlbetrag|summe|gesamt|total|bar|ec-karte|betrag)\b""")
    private val NUMBER = Regex("""(?i)\b(?:rechnungs?-?\s*nr\.?|rechnungsnummer|beleg-?\s*nr\.?|belegnummer|bon-?\s*nr\.?|quittungs?-?\s*nr\.?)\s*[:#]?\s*([A-Za-z0-9][A-Za-z0-9/\-_.]{1,30})""")
    private val RATE_ROW = Regex("""(?<![\d,])(19|7)(?:[,.]0{1,2})?\s?%""")

    private fun amounts(line: String): List<Double> = AMOUNT.findAll(line).map { m ->
        (m.groupValues[1].replace(".", "") + "." + m.groupValues[2]).toDouble()
    }.toList()

    /** Pure text heuristics – also used by the tests with TEST texts. */
    fun fromText(text: String, today: LocalDate = LocalDate.now()): Suggestion {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return Suggestion()

        // Date: the first plausible date (not in the future, not older than ~3 years).
        val date = lines.asSequence().flatMap { DATE.findAll(it) }.mapNotNull { m ->
            val (d, mo, y) = m.destructured
            val year = if (y.length == 2) 2000 + y.toInt() else y.toInt()
            runCatching { LocalDate.of(year, mo.toInt(), d.toInt()) }.getOrNull()
        }.firstOrNull { !it.isAfter(today) && it.isAfter(today.minusYears(3)) }

        // Gross: the largest amount on a line with a "total" word; else the largest amount overall.
        val totals = lines.filter { TOTAL_WORDS.containsMatchIn(it) && !RATE_ROW.containsMatchIn(it) }.flatMap { amounts(it) }
        val gross = (totals.maxOrNull() ?: lines.flatMap { amounts(it) }.maxOrNull())

        // Per rate: rows that name 19 % or 7 % with amounts. Reading A (receipts): the largest amount on the rate's rows is
        // its gross. Reading B (invoices that show „Nettobetrag 19 %“ and „zzgl. 19 % USt“ on separate rows): the largest
        // amount is the net, gross = net + the VAT amount found on those rows (or net × rate). Whichever reading adds up
        // to the document's total is used; if neither does, no split is suggested.
        val onRate = mutableMapOf<TaxRateType, MutableList<Double>>()
        for (l in lines) {
            val m = RATE_ROW.find(l) ?: continue
            val rate = if (m.groupValues[1] == "19") TaxRateType.STANDARD else TaxRateType.REDUCED
            onRate.getOrPut(rate) { mutableListOf() } += amounts(l.removeRange(m.range))
        }
        fun cents(d: Double) = Math.round(d * 100)
        val readingA = onRate.mapNotNull { (r, a) -> a.maxOrNull()?.let { r to it } }.toMap()
        val readingB = onRate.mapNotNull { (r, a) ->
            val net = a.maxOrNull() ?: return@mapNotNull null
            val vat = a.firstOrNull { kotlin.math.abs(it - net * r.rate) <= 0.02 && it != net } ?: (cents(net * r.rate) / 100.0)
            r to cents(net + vat) / 100.0
        }.toMap()
        val split = listOf(readingA, readingB).firstOrNull { it.size >= 2 && gross != null && cents(it.values.sum()) == cents(gross) }.orEmpty()

        // Supplier: the first line that is mostly letters (shop name at the top), skipping greetings and document words.
        val skip = Regex("""(?i)^(rechnung|quittung|kassenbon|beleg|kundenbeleg|vielen dank|danke|willkommen|seite)\b""")
        val supplier = lines.take(8).firstOrNull { l -> l.count { it.isLetter() } >= 3 && l.count { it.isDigit() } * 3 < l.length && !skip.containsMatchIn(l) }
            ?.take(60)

        val number = lines.asSequence().mapNotNull { NUMBER.find(it)?.groupValues?.get(1) }.firstOrNull()
        val any = date != null || gross != null || supplier != null || number != null
        return Suggestion(supplier, date, gross, split, number, if (any) Source.PDF_TEXT else Source.NOTHING)
    }

    private val dmy = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    fun describe(s: Suggestion): String = buildList {
        s.supplier?.let { add("Lieferant: $it") }
        s.date?.let { add("Datum: ${it.format(dmy)}") }
        s.gross?.let { add("Betrag: " + "%.2f €".format(java.util.Locale.GERMANY, it)) }
        if (s.perRate.isNotEmpty()) add("Aufteilung: " + s.perRate.entries.joinToString(" + ") { "${(it.key.rate * 100).toInt()} % " + "%.2f €".format(java.util.Locale.GERMANY, it.value) })
        s.receiptNumber?.let { add("Nummer: $it") }
    }.joinToString(" · ")
}
