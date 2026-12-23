package de.chc.rechnung.belege.bank

import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.PaymentBooking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory

/*
 * Belege & Ausgaben, item 4 (S, 18.12.2026): read the bank statement file the user saved from online banking –
 * CAMT.053 (XML, every German bank offers it) first, CSV as fallback – and suggest which incoming payment belongs
 * to which open invoice. Nothing goes online (D-8): the file comes from the file picker. Booking a payment goes
 * through the invoice side ([PaymentBooking]); the user confirms every booking.
 */
object BankImport {

    /** One line as read from the file, before it is stored. */
    data class Parsed(val date: LocalDate, val amount: Double, val counterparty: String, val iban: String, val reference: String, val bankRef: String = "")

    data class Result(val added: Int, val skipped: Int, val format: String)

    class NotReadable(message: String) : Exception(message)

    // ------------------------------------------------------------------ CAMT.053

    fun isCamt(bytes: ByteArray): Boolean {
        val head = String(bytes, 0, minOf(bytes.size, 2000), Charsets.UTF_8)
        return head.contains("camt.053") || (head.contains("<BkToCstmrStmt") || head.contains(":BkToCstmrStmt"))
    }

    /** Reads every booking entry (Ntry) of a CAMT.053 statement, any version (001.02 … 001.08), namespace-agnostic. */
    fun parseCamt(bytes: ByteArray): List<Parsed> {
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // No external entities or DTDs: a statement file must not reach out anywhere.
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            isExpandEntityReferences = false
        }
        val doc = runCatching { f.newDocumentBuilder().parse(ByteArrayInputStream(bytes)) }.getOrElse { throw NotReadable("Die Datei ist kein lesbarer CAMT-Kontoauszug.") }
        return doc.getElementsByTagNameNS("*", "Ntry").let { nl -> (0 until nl.length).map { nl.item(it) as Element } }.mapNotNull { e ->
            val amt = e.child("Amt")?.textContent?.trim()?.money() ?: return@mapNotNull null
            val credit = e.child("CdtDbtInd")?.textContent?.trim() == "CRDT"
            val date = (e.child("BookgDt") ?: e.child("ValDt"))?.let { d -> (d.child("Dt") ?: d.child("DtTm"))?.textContent?.trim()?.take(10) }
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
            val tx = e.descendant("TxDtls")
            val parties = tx?.child("RltdPties")
            // Incoming money: the payer is the debtor; outgoing: the creditor.
            val party = parties?.child(if (credit) "Dbtr" else "Cdtr")
            val name = (party?.child("Nm") ?: party?.child("Pty")?.child("Nm"))?.textContent?.trim().orEmpty()
            val iban = parties?.child(if (credit) "DbtrAcct" else "CdtrAcct")?.descendant("IBAN")?.textContent?.trim().orEmpty()
            val rmt = (tx ?: e).descendant("RmtInf")
            val reference = rmt?.let { r -> r.childrenNamed("Ustrd").joinToString(" ") { it.textContent.trim() } }.orEmpty()
                .ifBlank { e.child("AddtlNtryInf")?.textContent?.trim().orEmpty() }
            val ref = e.child("AcctSvcrRef")?.textContent?.trim().orEmpty()
            Parsed(date, if (credit) amt else -amt, name, iban, reference.replace(Regex("\\s+"), " "), ref)
        }
    }

    private fun Element.child(name: String): Element? {
        val nl = childNodes
        for (i in 0 until nl.length) { val n = nl.item(i); if (n is Element && n.localName == name) return n }
        return null
    }
    private fun Element.childrenNamed(name: String): List<Element> {
        val nl = childNodes; val out = mutableListOf<Element>()
        for (i in 0 until nl.length) { val n = nl.item(i); if (n is Element && n.localName == name) out += n }
        return out
    }
    private fun Element.descendant(name: String): Element? = getElementsByTagNameNS("*", name).let { if (it.length > 0) it.item(0) as Element else null }

    // ------------------------------------------------------------------ CSV

    /** Which column holds what (0-based). [counterparty], [iban] and [reference] may be missing (-1). */
    data class CsvMapping(val date: Int, val amount: Int, val counterparty: Int = -1, val iban: Int = -1, val reference: Int = -1) {
        fun encode() = "$date,$amount,$counterparty,$iban,$reference"
        companion object { fun decode(s: String?) = s?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 5 }?.let { CsvMapping(it[0], it[1], it[2], it[3], it[4]) } }
    }

    data class Csv(val header: List<String>, val rows: List<List<String>>) {
        /** Same bank, same export layout = same header: the key under which a mapping is remembered. */
        val signature: String get() = header.joinToString("|") { it.lowercase().trim() }
    }

    fun parseCsv(bytes: ByteArray): Csv {
        // Banks export UTF-8 or Windows-1252; a replacement char means the latter.
        var text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        if (text.contains('\uFFFD')) text = bytes.toString(charset("windows-1252"))
        val lines = text.lines().filter { it.isNotBlank() }
        val delim = if (lines.take(20).sumOf { l -> l.count { it == ';' } } >= lines.take(20).sumOf { l -> l.count { it == ',' } }) ';' else ','
        val rows = lines.map { splitCsv(it, delim) }
        // Header = the first row that names a date and an amount column (banks put account info lines above it).
        val hi = rows.indexOfFirst { r -> guessMapping(r) != null }
        if (hi < 0) throw NotReadable("In der CSV-Datei wurde keine Kopfzeile mit Datum und Betrag gefunden.")
        return Csv(rows[hi], rows.drop(hi + 1).filter { it.size >= rows[hi].size - 1 })
    }

    private fun splitCsv(line: String, d: Char): List<String> {
        val out = mutableListOf<String>(); val cur = StringBuilder(); var q = false; var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && q && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> q = !q
                c == d && !q -> { out += cur.toString().trim(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        out += cur.toString().trim(); return out
    }

    /** Guesses the mapping from the usual German header names; null if date or amount is not found. */
    fun guessMapping(header: List<String>): CsvMapping? {
        // Words in priority order: the first word that any header contains wins (so "Verwendungszweck" beats "Buchungstext").
        fun find(vararg words: String) = words.firstNotNullOfOrNull { w -> header.indexOfFirst { it.lowercase().contains(w) }.takeIf { it >= 0 } } ?: -1
        val date = find("buchungstag", "buchungsdatum", "buchung", "datum", "valuta", "wertstellung").takeIf { it >= 0 } ?: return null
        val amount = find("betrag", "umsatz", "amount").takeIf { it >= 0 } ?: return null
        return CsvMapping(
            date, amount,
            counterparty = find("auftraggeber", "zahlungspflichtige", "empfänger", "beguenstigter", "begünstigter", "name", "gegenkonto inhaber"),
            iban = find("iban"),
            reference = find("verwendungszweck", "buchungstext", "zweck", "referenz"),
        )
    }

    private val CSV_DATES = listOf("dd.MM.yyyy", "dd.MM.yy", "yyyy-MM-dd").map { DateTimeFormatter.ofPattern(it) }
    private fun csvDate(s: String) = CSV_DATES.firstNotNullOfOrNull { f -> runCatching { LocalDate.parse(s.trim(), f) }.getOrNull() }
    private fun csvAmount(s: String): Double? {
        val t = s.replace("€", "").replace("EUR", "").replace(" ", "").trim()
        val norm = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
        return norm.money()
    }

    fun rows(csv: Csv, m: CsvMapping): List<Parsed> = csv.rows.mapNotNull { r ->
        val date = r.getOrNull(m.date)?.let(::csvDate) ?: return@mapNotNull null
        val amount = r.getOrNull(m.amount)?.let(::csvAmount) ?: return@mapNotNull null
        Parsed(date, amount, r.getOrNull(m.counterparty).orEmpty(), r.getOrNull(m.iban).orEmpty(), r.getOrNull(m.reference).orEmpty())
    }

    /** The bank's confirmed CSV layout, kept in the database (travels with the backup). */
    suspend fun rememberedMapping(app: RechnungApp, csv: Csv): CsvMapping? =
        CsvMapping.decode(app.database.bankCsvMappingDao().get(csv.signature))
    suspend fun rememberMapping(app: RechnungApp, csv: Csv, m: CsvMapping) =
        app.database.bankCsvMappingDao().put(de.chc.rechnung.belege.BankCsvMapping(csv.signature, m.encode()))

    /** Outcome of [openFrom]: either imported, or a CSV whose columns the user confirms once. */
    sealed interface Opened {
        data class Imported(val result: Result) : Opened
        data class NeedsMapping(val csv: Csv) : Opened
    }

    /**
     * Single entry point for a statement file (file picker or Android „Teilen“): reads the [uri],
     * imports CAMT directly and CSV with a remembered mapping. Throws [NotReadable] for files it cannot use.
     * UI callers use [de.chc.rechnung.belege.bank.BankStatementImport].
     */
    suspend fun openFrom(app: RechnungApp, uri: android.net.Uri): Opened {
        val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            app.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw NotReadable("Die Datei konnte nicht geöffnet werden.")
        }
        if (isCamt(bytes)) return Opened.Imported(importCamt(app, bytes))
        val csv = parseCsv(bytes)
        val known = rememberedMapping(app, csv) ?: return Opened.NeedsMapping(csv)
        return Opened.Imported(store(app, rows(csv, known), "CSV"))
    }

    /** What makes a payment this payment: date, amount, name and text. */
    private fun content(date: LocalDate, amount: Double, counterparty: String, reference: String) =
        "$date|${"%.2f".format(java.util.Locale.ROOT, amount)}|${counterparty.lowercase()}|${reference.lowercase()}"
    private val Parsed.content get() = content(date, amount, counterparty, reference)
    private fun hash(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)

    /** A bank amount that can be stored and booked („NaN“ or „1e999“ in a file is not money). */
    private fun String.money(): Double? = toDoubleOrNull()?.takeIf { it.isFinite() }

    /**
     * Stores each payment once, also from overlapping statements. The bank's reference alone is not enough: some banks
     * give one reference to several payments (770, M3's review). The first payment with a reference keeps the short key,
     * as every line stored before; a different one gets its content added. So old lines are still recognised.
     */
    suspend fun store(app: RechnungApp, lines: List<Parsed>, source: String): Result = withContext(Dispatchers.IO) {
        val dao = app.database.bankLineDao()
        val prefix = if (source == "CSV") "CSV" else "BANK"
        var stored: Map<String, String>? = null // key → content, read only when a reference is already taken
        val new = HashMap<String, String>()
        var added = 0
        for (p in lines) {
            suspend fun insert(key: String): Boolean {
                val ok = dao.insert(BankLine(bookingDate = p.date, amount = p.amount, counterparty = p.counterparty, iban = p.iban,
                    reference = p.reference, dedupeKey = key, source = source)) > 0
                if (ok) { new[key] = p.content; added++ }
                return ok
            }
            if (p.bankRef.isBlank()) { insert("$prefix:${hash(p.content)}"); continue }
            val key = "$prefix:${p.bankRef}"
            if (insert(key)) continue
            val there = new[key] ?: (stored ?: dao.getAll().associate { it.dedupeKey to content(it.bookingDate, it.amount, it.counterparty, it.reference) }.also { stored = it })[key]
            if (there != p.content) insert("$key:${hash(p.content)}")
        }
        Result(added, lines.size - added, source)
    }

    /** CAMT file: stored right away. A CSV needs a mapping (remembered per bank after the first time). */
    suspend fun importCamt(app: RechnungApp, bytes: ByteArray): Result = store(app, parseCamt(bytes), "CAMT")

    // ------------------------------------------------------------------ matching + booking

    data class Match(val entry: OpenInvoiceList.Entry, val why: String, val exact: Boolean)

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9äöüß]"), "")

    /**
     * Suggests the open invoice an incoming payment belongs to: first an invoice number named in the reference,
     * then the same amount from a payer whose name matches the customer. Null when nothing fits well enough.
     */
    fun suggest(line: BankLine, open: List<OpenInvoiceList.Entry>): Match? {
        if (line.amount <= 0) return null
        val ref = norm(line.reference)
        open.filter { it.number.isNotBlank() && norm(it.number).length >= 4 && ref.contains(norm(it.number)) }
            .maxByOrNull { it.number.length }
            ?.let { return Match(it, "Rechnungsnummer ${it.number} im Verwendungszweck", exact = Math.round(it.open * 100) == Math.round(line.amount * 100)) }
        val payer = norm(line.counterparty)
        val sameAmount = open.filter { Math.round(it.open * 100) == Math.round(line.amount * 100) }
        sameAmount.firstOrNull { e ->
            val words = e.customerName.split(Regex("\\s+")).map(::norm).filter { it.length >= 3 && it != "test" }
            words.isNotEmpty() && words.any { payer.contains(it) }
        }?.let { return Match(it, "gleicher Betrag, Zahler passt zum Kunden", exact = true) }
        return null
    }

    /** Books [amount] of [line] onto the invoice and marks the line as booked – both or nothing, and only once (770). */
    suspend fun book(app: RechnungApp, line: BankLine, invoiceId: Long, amount: Double = line.amount) {
        val note = ("Kontoauszug: " + listOf(line.counterparty, line.reference).filter { it.isNotBlank() }.joinToString(" – ")).take(200)
        PaymentBooking.bookBankLine(app, line.id, invoiceId, amount, line.bookingDate, note)
    }

    suspend fun ignore(app: RechnungApp, line: BankLine) = app.database.bankLineDao().setStatus(line.id, BankLineStatus.IGNORED.name, null)

    /** „Rückgängig“: back to the status [line] had before. */
    suspend fun restore(app: RechnungApp, line: BankLine) = app.database.bankLineDao().setStatus(line.id, line.status, line.invoiceId)
}
