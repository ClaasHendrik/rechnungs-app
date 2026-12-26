package de.chc.rechnung.belege.bank

import de.chc.rechnung.data.FileLimits
import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineDao
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.belege.BelegeHost
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.PaymentBooking
import de.chc.verbund.StrictReads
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
    data class Parsed(val date: LocalDate, val amount: Double, val counterparty: String, val iban: String, val reference: String,
        /** The bank's reference, "" when there is none that can be used ([usableRef]). */
        val bankRef: String = "",
        /** Part of a collective booking: which one in the file, and the whole booking as it was stored before 770. */
        val booking: Int = -1, val whole: Parsed? = null,
        /** 0, 1, 2 …: counts equal payments inside one collective booking. */
        val copy: Int = 0,
        /** CSV: the same line as it was read and stored with the bank's earlier choices of columns ([rows]). */
        val before: List<Parsed> = emptyList())

    data class Result(val added: Int, val skipped: Int, val format: String) {
        /** The [skipped] ones: already stored, shown as „Schon vorhanden“ so the user can add one anyway ([addAnyway]). */
        var known: List<Parsed> = emptyList(); internal set
        /** Payments of the file the bank has only noted down or announced, not booked („vorgemerkt“): left out, they come with a later statement. */
        var pending: Int = 0; internal set
        /** Lines that are only information from the bank, never a payment: left out. */
        var info: Int = 0; internal set
        /** Ids of a new payment and a stored one from the other format (CSV, CAMT) that nearly match. Both stay, the user is asked to look. */
        var alike: List<Pair<Long, Long>> = emptyList(); internal set
    }

    class NotReadable(message: String) : Exception(message)

    // ------------------------------------------------------------------ CAMT.053

    fun isCamt(bytes: ByteArray): Boolean {
        val head = String(bytes, 0, minOf(bytes.size, 2000), Charsets.UTF_8)
        return head.contains("camt.053") || (head.contains("<BkToCstmrStmt") || head.contains(":BkToCstmrStmt"))
    }

    /** Reads every booking entry (Ntry) of a CAMT.053 statement, any version (001.02 … 001.08), namespace-agnostic. */
    fun parseCamt(bytes: ByteArray): List<Parsed> = readCamt(bytes).booked

    /** The booked payments, how many are only noted down, and how many lines are information only. */
    private class Camt(val booked: List<Parsed>, val pending: Int, val info: Int)
    private fun readCamt(bytes: ByteArray): Camt {
        if (FileLimits.hasDtd(bytes)) throw NotReadable("Die Datei ist kein lesbarer CAMT-Kontoauszug.")
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // No external entities or DTDs: a statement file must not reach out anywhere.
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            isExpandEntityReferences = false
        }
        val doc = runCatching { f.newDocumentBuilder().parse(ByteArrayInputStream(bytes)) }.getOrElse { throw NotReadable("Die Datei ist kein lesbarer CAMT-Kontoauszug.") }
        val entries = doc.getElementsByTagNameNS("*", "Ntry").let { nl -> (0 until nl.length).map { nl.item(it) as Element } }
        // „PDNG“ stands in Sts itself in older versions, in Sts/Cd in newer ones. Day and text can still change until it is booked.
        val byStatus = entries.withIndex().groupBy { (_, e) -> when (e.child("Sts")?.textContent?.trim()) { in NOT_BOOKED -> 1; INFO -> 2; else -> 0 } }
        return Camt(byStatus[0].orEmpty().flatMap { (i, e) -> parseEntry(e, i) }, byStatus[1].orEmpty().size, byStatus[2].orEmpty().size)
    }

    /** Noted down, or announced for a later day. */
    private val NOT_BOOKED = setOf("PDNG", "FUTR")
    /** For information only: no money was or will be booked for this line. */
    private const val INFO = "INFO"

    /** What was left out and why, "" when nothing was. */
    internal fun leftOut(pending: Int, info: Int): String = listOfNotNull(
        when { pending == 1 -> "1 Zahlung ist bei der Bank noch nicht gebucht. Sie kommt mit einem späteren Auszug."
            pending > 1 -> "$pending Zahlungen sind bei der Bank noch nicht gebucht. Sie kommen mit einem späteren Auszug."; else -> null },
        when { info == 1 -> "1 Zeile ist nur ein Hinweis der Bank und keine Zahlung. Kontor lässt sie weg."
            info > 1 -> "$info Zeilen sind nur Hinweise der Bank und keine Zahlungen. Kontor lässt sie weg."; else -> null }).joinToString(" ")
    private fun nothingBooked(pending: Int, info: Int) = NotReadable("In dieser Datei steht keine gebuchte Zahlung. " + leftOut(pending, info))

    /** One booking (Ntry): one line, or one per payment when it is a collective booking whose parts add up to it. */
    private fun parseEntry(e: Element, index: Int): List<Parsed> {
        val amt = BelegeHost.fileAmount(e.child("Amt")?.textContent) ?: return emptyList()
        val credit = e.child("CdtDbtInd")?.textContent?.trim() == "CRDT"
        val date = (e.child("BookgDt") ?: e.child("ValDt"))?.let { d -> (d.child("Dt") ?: d.child("DtTm"))?.textContent?.trim()?.take(10) }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return emptyList()
        val entryRef = usableRef(e.child("AcctSvcrRef")?.textContent)
        val entryInfo = e.child("AddtlNtryInf")?.textContent?.trim().orEmpty()

        fun line(tx: Element?, amount: Double, incoming: Boolean, ref: String): Parsed {
            val parties = tx?.child("RltdPties")
            // Incoming money: the payer is the debtor; outgoing: the creditor.
            val party = parties?.child(if (incoming) "Dbtr" else "Cdtr")
            val name = (party?.child("Nm") ?: party?.child("Pty")?.child("Nm"))?.textContent?.trim().orEmpty()
            val iban = parties?.child(if (incoming) "DbtrAcct" else "CdtrAcct")?.descendant("IBAN")?.textContent?.trim().orEmpty()
            val rmt = (tx ?: e).descendant("RmtInf")
            val reference = rmt?.let { r -> r.childrenNamed("Ustrd").joinToString(" ") { it.textContent.trim() } }.orEmpty().ifBlank { entryInfo }
            return Parsed(date, if (incoming) amount else -amount, name, iban, reference.replace(Regex("\\s+"), " "), ref)
        }

        val txs = e.getElementsByTagNameNS("*", "TxDtls").let { nl -> (0 until nl.length).map { nl.item(it) as Element } }
        val whole = line(txs.firstOrNull(), amt, credit, entryRef)
        if (txs.size < 2) return listOf(whole)
        val currency = e.child("Amt")?.getAttribute("Ccy")
        val seen = HashMap<Pair<String, String>, Int>()
        val parts = txs.map { tx ->
            val a = tx.child("Amt") ?: tx.child("AmtDtls")?.child("TxAmt")?.child("Amt")
            // No own amount or another currency: the parts can't be told apart safely, the booking stays one line.
            val value = BelegeHost.fileAmount(a?.textContent)?.takeIf { a?.getAttribute("Ccy") == currency } ?: return listOf(whole)
            val incoming = tx.child("CdtDbtInd")?.textContent?.trim()?.let { it == "CRDT" } ?: credit
            val p = line(tx, value, incoming, usableRef(tx.child("Refs")?.child("AcctSvcrRef")?.textContent).ifEmpty { entryRef })
            val copy = seen.merge(p.bankRef to p.content, 1, Int::plus)!! - 1
            p.copy(booking = index, whole = whole, copy = copy)
        }
        return if (parts.sumOf { cents(it.amount) } == cents(whole.amount)) parts else listOf(whole)
    }

    private fun cents(amount: Double) = Math.round(amount * 100)

    /** "" for a missing reference and for what banks write instead of one (NONREF, NOTPROVIDED, N/A, zeros). */
    private fun usableRef(raw: String?): String {
        val ref = raw?.trim().orEmpty()
        val bare = ref.uppercase().filter { it.isLetterOrDigit() }
        return if (bare in NO_REFERENCE || bare.all { it == '0' }) "" else ref
    }
    private val NO_REFERENCE = setOf("NONREF", "NOREF", "NOTPROVIDED", "NA")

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

    /** [pending]: how many lines were left out because the bank has only noted them down. */
    data class Csv(val header: List<String>, val rows: List<List<String>>, val pending: Int = 0) {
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
        val hi = rows.indexOfFirst(::isHeader)
        if (hi < 0) throw NotReadable("In der CSV-Datei wurde keine Kopfzeile mit Datum und Betrag gefunden.")
        val status = rows[hi].indices.filter { columnName(rows[hi][it]) in STATUS_COLUMNS }
        val (pending, booked) = rows.drop(hi + 1).filter { it.size >= rows[hi].size - 1 }
            .partition { r -> status.any { "vorgemerkt" in r.getOrNull(it).orEmpty().lowercase() } }
        return Csv(rows[hi], booked, pending.size)
    }
    /** Where banks write „Umsatz vorgemerkt“ (Sparkasse: Info) or „Vorgemerkt“ (DKB: Status). The same word in a purpose means nothing. */
    private val STATUS_COLUMNS = setOf("info", "status", "umsatzstatus", "buchungsstatus")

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

    /** A column name as the words below are written: „Betrag (€)“ = „betrag“, „Empfänger“ = „empfaenger“. */
    private fun columnName(header: String) = header.lowercase().replace(Regex("\\(.*?\\)"), "")
        .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss").trim()

    /** The user's own account (Sparkasse, Volksbank, Commerzbank and others name it in every line): never the payer. */
    private fun isOwnAccount(header: String) = columnName(header).let { h ->
        (h.startsWith("eigene") || listOf("auftragskonto", "auftraggeberkonto", "kontoinhaber").any { it in h }) && "gegenkonto" !in h
    }
    /** An amount that was not booked: a returned direct debit's first amount, one in another currency, fees, the balance. */
    private fun isOtherAmount(header: String) = columnName(header).let { h -> listOf("ursprung", "original", "fremdwaehrung", "gebuehr", "saldo", "guthaben").any { it in h } }

    /** The row with the column names: it names a date and some amount, whichever. */
    private fun isHeader(row: List<String>) = row.map(::columnName).let { names ->
        names.any { n -> DATE_WORDS.any { it in n } } && names.any { n -> n == "haben" || listOf("betrag", "umsatz", "amount").any { it in n } }
    }
    private val DATE_WORDS = arrayOf("buchungstag", "buchungsdatum", "buchung", "datum", "valuta", "wertstellung")

    /**
     * Guesses the mapping from the usual German header names; null if no date is found. No amount that was booked
     * („Betrag in Fremdwährung“ only) = amount -1: the user chooses, nothing is proposed.
     */
    fun guessMapping(header: List<String>): CsvMapping? {
        val names = header.map(::columnName)
        // Words in priority order (so "Verwendungszweck" beats "Buchungstext"); for each, the exact name beats one that only contains it.
        fun find(vararg words: String, not: (Int) -> Boolean = { false }) = words.firstNotNullOfOrNull { w ->
            (names.indices.firstOrNull { names[it] == w && !not(it) } ?: names.indices.firstOrNull { w in names[it] && !not(it) })
        } ?: -1
        fun isAny(i: Int, vararg parts: String) = parts.any { it in names[i] }
        val date = find(*DATE_WORDS,
            not = { isAny(it, "text", "saldo", "betrag", "waehrung", "referenz") }).takeIf { it >= 0 } ?: return null
        // „Haben“ last: files with „Soll“ and „Haben“ instead of one amount; the money that came in is there.
        val amount = find("betrag", "umsatz", "amount", "haben",
            not = { isOtherAmount(header[it]) || isAny(it, "umsatzart", "umsatztyp", "gekennzeichnet", "getaetigt", "waehrung") })
        return CsvMapping(
            date, amount,
            counterparty = find("auftraggeber", "zahlungspflichtige", "zahlungsbeteiligte", "empfaenger", "beguenstigter", "name", "gegenkonto inhaber",
                not = { isOwnAccount(header[it]) || isAny(it, "iban", "bic", "bankname", "kontoname", "abweichend") }),
            iban = find("iban", not = { isOwnAccount(header[it]) }),
            reference = find("verwendungszweck", "buchungstext", "zweck", "referenz"),
        )
    }

    private val CSV_DATES = listOf("d.M.yyyy", "d.M.yy", "yyyy-MM-dd").map { DateTimeFormatter.ofPattern(it) }
    private fun csvDate(s: String) = CSV_DATES.firstNotNullOfOrNull { f -> runCatching { LocalDate.parse(s.trim(), f) }.getOrNull() }
    private fun csvAmount(s: String): Double? {
        val t = s.replace("€", "").replace("EUR", "").replace(" ", "").trim()
        val norm = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
        return norm.toDoubleOrNull()?.takeIf(BelegeHost::isPlausibleAmount)
    }

    /**
     * The payments of [csv] with the choice [m]. Each also says how it was read with the [earlier] choices of this bank
     * and with [m] before 772 ([corrected]), as far as the amount is the same ([Parsed.before]): so later files, too, are
     * compared with what was stored then. Otherwise every known payment would come in once more under its new name.
     */
    fun rows(csv: Csv, m: CsvMapping, earlier: List<CsvMapping> = emptyList()): List<Parsed> {
        val now = corrected(csv, m)
        val others = (listOf(m) + earlier).flatMap { listOf(it, corrected(csv, it)) }.distinct() - now
        fun read(r: List<String>, c: CsvMapping): Parsed? {
            val date = r.getOrNull(c.date)?.let(::csvDate) ?: return null
            val amount = r.getOrNull(c.amount)?.let(::csvAmount) ?: return null
            return Parsed(date, amount, r.getOrNull(c.counterparty).orEmpty(), r.getOrNull(c.iban).orEmpty(), r.getOrNull(c.reference).orEmpty())
        }
        return csv.rows.mapNotNull { r ->
            val p = read(r, now) ?: return@mapNotNull null
            p.copy(before = others.mapNotNull { read(r, it) }.filter { cents(it.amount) == cents(p.amount) && it.content != p.content }.distinctBy { it.content })
        }
    }

    /** [m] with today's proposal for payer and IBAN where it names the user's own account: that was proposed (and then remembered) before 772. */
    private fun corrected(csv: Csv, m: CsvMapping): CsvMapping {
        fun own(i: Int) = csv.header.getOrNull(i)?.let(::isOwnAccount) == true
        if (!own(m.counterparty) && !own(m.iban)) return m
        val guess = guessMapping(csv.header)
        return m.copy(counterparty = if (own(m.counterparty)) guess?.counterparty ?: -1 else m.counterparty, iban = if (own(m.iban)) guess?.iban ?: -1 else m.iban)
    }

    /** The choice [last] with only the date or amount column replaced that cannot be right; null when nothing can be read that way either. */
    fun repaired(csv: Csv, last: CsvMapping): CsvMapping? {
        val guess = guessMapping(csv.header)?.takeIf { it.amount >= 0 } ?: return null
        val m = corrected(csv, last)
        val amount = if (hasWrongAmount(csv, last) || csv.rows.none { r -> r.getOrNull(m.amount)?.let(::csvAmount) != null }) guess.amount else m.amount
        val date = if (csv.rows.none { r -> r.getOrNull(m.date)?.let(::csvDate) != null }) guess.date else m.date
        return listOf(m.copy(date = date, amount = amount), m.copy(date = guess.date, amount = guess.amount)).firstOrNull { rows(csv, it).isNotEmpty() }
    }

    /** A wrong amount column was proposed before 772; it may even read a line now and then. Wrong only when there is a better one. */
    private fun hasWrongAmount(csv: Csv, m: CsvMapping): Boolean {
        val better = guessMapping(csv.header)?.amount ?: -1
        return better >= 0 && better != m.amount && csv.header.getOrNull(m.amount)?.let(::isOtherAmount) == true
    }

    /** The bank's confirmed CSV layout, kept in the database (travels with the backup). */
    suspend fun rememberedMapping(app: RechnungApp, csv: Csv): CsvMapping? =
        CsvMapping.decode(app.database.bankCsvMappingDao().get(csv.signature))
    suspend fun rememberMapping(app: RechnungApp, csv: Csv, m: CsvMapping) =
        app.database.bankCsvMappingDao().put(de.chc.rechnung.belege.BankCsvMapping(csv.signature, m.encode()))

    /** Choices this bank had before the remembered one, in a row of their own; an older version of the app does not look for it. */
    private suspend fun earlierMappings(app: RechnungApp, csv: Csv): List<CsvMapping> =
        app.database.bankCsvMappingDao().get(csv.signature + EARLIER)?.split(';')?.mapNotNull(CsvMapping::decode).orEmpty()
    private const val EARLIER = "|#earlier"

    /** Outcome of [openFrom]: either imported, or a CSV whose columns the user confirms once. */
    sealed interface Opened {
        data class Imported(val result: Result) : Opened
        /** [last]: the choice remembered for this bank, with which not one line can be read (or only wrong amounts). */
        data class NeedsMapping(val csv: Csv, val last: CsvMapping? = null) : Opened
    }

    /**
     * Reads [csv] with the columns the user confirmed. Null when not one line can be read with them; then they are not
     * remembered. [StrictReads]: „no answer“ is not „no earlier choice“; taken for that, every known payment came in again.
     */
    suspend fun importCsv(app: RechnungApp, csv: Csv, m: CsvMapping): Result? = withContext(StrictReads) {
        val earlier = (earlierMappings(app, csv) + listOfNotNull(rememberedMapping(app, csv))).distinct() - m
        val lines = rows(csv, m, earlier).ifEmpty { return@withContext null }
        // The earlier ones first: stopped in between, nothing is lost.
        if (earlier.isNotEmpty()) app.database.bankCsvMappingDao().put(de.chc.rechnung.belege.BankCsvMapping(csv.signature + EARLIER, earlier.joinToString(";") { it.encode() }))
        rememberMapping(app, csv, m)
        store(app, lines, "CSV").also { it.pending = csv.pending }
    }

    /**
     * Single entry point for a statement file (file picker or Android „Teilen“): reads the [uri],
     * imports CAMT directly and CSV with a remembered mapping. Throws [NotReadable] for files it cannot use.
     * UI callers use [de.chc.rechnung.belege.bank.BankStatementImport].
     */
    suspend fun openFrom(app: RechnungApp, uri: android.net.Uri): Opened {
        val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if ((FileLimits.statedSize(app, uri) ?: 0) > FileLimits.DOCUMENT) throw NotReadable(FileLimits.tooLarge(FileLimits.DOCUMENT))
            val stream = app.contentResolver.openInputStream(uri) ?: throw NotReadable("Die Datei konnte nicht geöffnet werden.")
            stream.use { FileLimits.readCapped(it, FileLimits.DOCUMENT) } ?: throw NotReadable(FileLimits.tooLarge(FileLimits.DOCUMENT))
        }
        if (isCamt(bytes)) return Opened.Imported(importCamt(app, bytes))
        val csv = parseCsv(bytes)
        if (csv.rows.isEmpty() && csv.pending > 0) throw nothingBooked(csv.pending, 0)
        if (csv.rows.isEmpty()) throw NotReadable("In dieser Datei stehen keine Buchungen. Vielleicht gab es im gewählten Zeitraum keine.")
        return withContext(StrictReads) { openCsv(app, csv) }
    }
    private suspend fun openCsv(app: RechnungApp, csv: Csv): Opened {
        val known = rememberedMapping(app, csv) ?: return Opened.NeedsMapping(csv)
        val lines = if (hasWrongAmount(csv, known)) emptyList() else rows(csv, known, earlierMappings(app, csv))
        return if (lines.isEmpty()) Opened.NeedsMapping(csv, last = known) else Opened.Imported(store(app, lines, "CSV").also { it.pending = csv.pending })
    }

    /** What makes a payment this payment: date, amount, name and text. */
    private fun content(date: LocalDate, amount: Double, counterparty: String, reference: String) =
        "$date|${"%.2f".format(java.util.Locale.ROOT, amount)}|${counterparty.lowercase()}|${reference.lowercase()}"
    private val BankLine.content get() = content(bookingDate, amount, counterparty, reference)
    private val Parsed.content get() = content(date, amount, counterparty, reference)
    private fun hash(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)

    /**
     * Stores the payments of one file that are not there yet. The file is compared with what was stored before it, and
     * equal payments (same date, amount, name and text) are counted: two in the file and one stored = one is new. The
     * bank's reference decides when there is one, but it may be shared by different payments. Whatever is taken for
     * „already there“ is returned in [Result.known], nothing is dropped silently. [StrictReads]: without an answer from
     * Kontor the import stops, instead of taking everything for new.
     */
    suspend fun store(app: RechnungApp, lines: List<Parsed>, source: String): Result = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.bankLineDao()
        val rows = dao.getAll()
        val keys = rows.mapTo(HashSet()) { it.dedupeKey }
        // Stored payments by day and amount; each one can account for one payment of the file only.
        val left = rows.groupByTo(HashMap()) { it.bookingDate to cents(it.amount) }
        fun take(p: Parsed, fits: (BankLine) -> Boolean): Boolean {
            val list = left[p.date to cents(p.amount)] ?: return false
            val i = list.indexOfFirst(fits)
            if (i >= 0) list.removeAt(i)
            return i >= 0
        }
        fun BankLine.hasRef(ref: String) = ref.isNotEmpty() && (dedupeKey == "BANK:$ref" || dedupeKey.startsWith("BANK:$ref:"))
        fun exactly(p: Parsed) = take(p) { it.hasRef(p.bankRef) && it.content == p.content }
        // Same reference, day, amount and name or IBAN, only the text reads differently (banks change it between statements).
        fun byRef(p: Parsed) = take(p) { it.hasRef(p.bankRef) && (plain(it.counterparty) == plain(p.counterparty) || (p.iban.isNotBlank() && plain(it.iban) == plain(p.iban))) }
        // Stored from a CSV with the earlier choice of columns; a CAMT line never had the own bank as payer.
        fun before(p: Parsed) = p.before.any { b -> take(b) { it.dedupeKey.startsWith("CSV:") && it.content == b.content } }
        fun withoutRef(p: Parsed) = take(p) { it.content == p.content && hasNoRef(it) } || (p.bankRef.isEmpty() && take(p) { it.content == p.content })
        // CSV and CAMT of one bank name the same payment a little differently. Only between the two: inside one format the wording is the same.
        // For the whole file the closest texts first: of two equal payments, the one that is new must be the one that comes in.
        fun otherFormat(open: List<Parsed>, there: BooleanArray) = open.indices.filter { !there[it] }.flatMap { i ->
            left[open[i].date to cents(open[i].amount)].orEmpty()
                .filter { it.dedupeKey.startsWith("CSV:") != (source == "CSV") && samePayment(it, open[i]) }
                .map { Triple(i, it, kotlin.math.abs(plain(it.reference).length - plain(open[i].reference).length)) }
        }.sortedBy { it.third }.forEach { (i, l, _) -> if (!there[i]) there[i] = take(open[i]) { it.id == l.id } }
        // A CSV has one line without a name for a collective booking. It must say so itself, otherwise both stay.
        fun wholeInCsv(p: Parsed) = source != "CSV" && take(p) { it.dedupeKey.startsWith("CSV:") && it.counterparty.isBlank() && it.iban.isBlank() && "sammel" in it.reference.lowercase() }

        // The other way round: the parts are stored under one reference of the bank and add up to the line of the CSV.
        fun partsInCamt(p: Parsed): Boolean {
            if (source != "CSV" || p.counterparty.isNotBlank() || p.iban.isNotBlank() || "sammel" !in p.reference.lowercase()) return false
            val day = left.filterKeys { it.first == p.date }.values.flatten()
            val parts = day.filter { it.dedupeKey.startsWith("BANK:") && !hasNoRef(it) }.map { it.dedupeKey.removePrefix("BANK:") }
                .firstNotNullOfOrNull { ref -> day.filter { it.hasRef(ref) }.takeIf { l -> l.size > 1 && l.sumOf { cents(it.amount) } == cents(p.amount) } } ?: return false
            parts.forEach { left.getValue(it.bookingDate to cents(it.amount)).remove(it) }
            return true
        }

        val known = mutableListOf<Parsed>()
        // A collective booking stored as one line before 770 is not stored again in parts.
        val oldBookings = lines.filter { it.whole != null }.distinctBy { it.booking }
            .filter { val w = it.whole!!; exactly(w) || byRef(w) || withoutRef(w) || wholeInCsv(w) }.onEach { known += it.whole!! }.mapTo(HashSet()) { it.booking }
        // The same booking twice in one file (same reference, same content) is one payment.
        val seen = HashSet<Triple<String, String, Int>>()
        val open = lines.filter { it.whole == null || it.booking !in oldBookings }
            .filter { p -> (p.bankRef.isEmpty() || seen.add(Triple(p.bankRef, p.content, p.copy))).also { if (!it) known += p } }
        // Best fits first, for the whole file.
        val there = BooleanArray(open.size)
        for (fit in listOf<(Parsed) -> Boolean>(::exactly, ::byRef, ::withoutRef, ::before)) open.forEachIndexed { i, p -> if (!there[i]) there[i] = fit(p) }
        otherFormat(open, there)
        open.forEachIndexed { i, p -> if (!there[i]) there[i] = partsInCamt(p) }
        var added = 0
        val new = mutableListOf<Pair<BankLine, Parsed>>()
        open.forEachIndexed { i, p ->
            val line = if (there[i]) null else insert(dao, p, source, keys)
            if (line == null) known += p else { added++; new += line to p }
        }
        // What is left now has no counterpart in this file. Without that, two real payments of one customer would look alike, too.
        val alike = onlyBest(new.flatMap { (line, p) ->
            left[p.date to cents(p.amount)].orEmpty()
                .filter { it.dedupeKey.startsWith("CSV:") != (source == "CSV") && !it.addedByHand && nearly(it, p) }.map { Triple(line, it, closeness(it, p)) }
        })
        Result(added, known.size, source).also { it.known = known; it.alike = alike }
    }

    /**
     * The same payment in the other format? Day and amount are the same already. Two different accounts never are; the text must fit,
     * and without an account on both sides the name, too. In doubt no: a payment too many is seen, a missing one is not.
     */
    private fun samePayment(l: BankLine, p: Parsed): Boolean {
        val a = plain(l.iban); val b = plain(p.iban)
        if (a.isNotEmpty() && b.isNotEmpty()) return a == b && sameText(l.reference, p.reference)
        val n = words(l.counterparty).joinToString(""); val m = words(p.counterparty).joinToString("")
        if (n.isEmpty() || m.isEmpty()) return words(l.reference).joinToString("").let { it.isNotEmpty() && it == words(p.reference).joinToString("") }
        // Banks cut long names off (at 27 or more characters); a short name inside a longer one is somebody else.
        val cut = minOf(n.length, m.length) >= 20 && (n.startsWith(m) || m.startsWith(n))
        return (n == m || cut) && sameText(l.reference, p.reference)
    }

    /** Same day and amount, but not enough for [samePayment]: worth a look by the user. Two different accounts or names are not. */
    private fun nearly(l: BankLine, p: Parsed): Boolean {
        val a = plain(l.iban); val b = plain(p.iban)
        if (a.isNotEmpty() && b.isNotEmpty()) return a == b
        val n = words(l.counterparty); val m = words(p.counterparty)
        if (n.isNotEmpty() && m.isNotEmpty()) return n.containsAll(m) || m.containsAll(n) || n.joinToString("") == m.joinToString("")
        val x = words(l.reference); val y = words(p.reference)
        return x.isEmpty() || y.isEmpty() || sameText(l.reference, p.reference) || x.any { it.length >= 4 && it in y }
    }

    /**
     * The pairs to point out, as ids of the new and the stored payment; each payment in one pair at most, and the same pairs in
     * whatever order the payments come. A pair must be the best for both of its sides, and the only best: who follows a wrong
     * hint leaves out a real payment, so where two different ones fit equally well none is named. Payments with the same content
     * are one here, it makes no difference which of them is shown.
     */
    private fun onlyBest(all: List<Triple<BankLine, BankLine, List<Int>>>): List<Pair<Long, Long>> {
        class Edge(val new: Any, val stored: Any, val fit: List<Int>, val ids: List<Pair<Long, Long>>)
        fun same(l: BankLine) = l.content to plain(l.iban)
        var edges = all.groupBy { (n, o, _) -> same(n) to same(o) }.map { (k, g) ->
            Edge(k.first, k.second, g[0].third, g.map { it.first.id }.distinct().sorted().zip(g.map { it.second.id }.distinct().sorted()))
        }
        val better = Comparator<List<Int>> { a, b -> a.indices.map { a[it].compareTo(b[it]) }.firstOrNull { it != 0 } ?: 0 }
        val pairs = mutableListOf<Pair<Long, Long>>()
        while (true) {
            val best = edges.filter { e -> edges.none { it !== e && (it.new == e.new || it.stored == e.stored) && better.compare(it.fit, e.fit) >= 0 } }
            if (best.isEmpty()) return pairs.sortedBy { it.first }
            best.forEach { pairs += it.ids }
            edges = edges.filter { e -> best.none { it.new == e.new || it.stored == e.stored } }
        }
    }

    /** How well two fit, the most important first: the longest run of words in both texts, all words in both (numbers count double), then the names. A similar length says nothing. */
    private fun closeness(l: BankLine, p: Parsed): List<Int> {
        fun parts(s: String) = words(s).map { w -> if (w.all(Char::isDigit)) w.trimStart('0') else w } // „2026-002“ is „2026-2“
        val x = parts(l.reference); val y = parts(p.reference)
        fun weight(w: String) = if (w.any(Char::isDigit)) 2 else 1
        var run = 0
        for (i in x.indices) for (j in y.indices) {
            var sum = 0; var k = 0
            while (i + k < x.size && j + k < y.size && x[i + k] == y[j + k]) sum += weight(x[i + k++])
            run = maxOf(run, sum)
        }
        return listOf(run, x.toSet().intersect(y.toSet()).sumOf(::weight),
            words(l.counterparty).toSet().let { n -> val m = words(p.counterparty).toSet(); 2 * n.intersect(m).size - n.union(m).size })
    }

    /** Equal but for spaces, or one is a part of the other in whole words: „2026-1“ is no part of „2026-12“. */
    private fun sameText(a: String, b: String): Boolean {
        val x = words(a); val y = words(b)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x.joinToString("") == y.joinToString("")) return true
        val (short, long) = if (x.size <= y.size) x to y else y to x
        return long.windowed(short.size).any { it == short }
    }
    private fun words(s: String) = s.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        .split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    private fun plain(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /**
     * „Trotzdem hinzufügen“: the user knows that [p] is one more payment and not the stored one. Returns the stored line,
     * marked as added by hand ([BankLine.addedByHand]), so it can be removed again.
     */
    suspend fun addAnyway(app: RechnungApp, p: Parsed, source: String): BankLine? = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.bankLineDao()
        insert(dao, p, source, dao.getAll().mapTo(HashSet()) { it.dedupeKey }, byHand = true)
    }

    /** Removes a payment added by hand. Returns the reason when it stays (booked, matched, no answer from Kontor). */
    suspend fun remove(app: RechnungApp, line: BankLine): String? = withContext(Dispatchers.IO) { BelegeHost.removeAddedPayment(app, line.id) }

    /**
     * „Rückgängig“ after [remove]: the same line again, with its id and status; asking twice changes nothing. False when an
     * import took its place in the meantime, or another payment has its id (backup restored, Kontor set up anew). Throws
     * when Kontor gives no answer.
     */
    suspend fun putBack(app: RechnungApp, line: BankLine): Boolean = withContext(Dispatchers.IO + StrictReads) {
        val dao = app.database.bankLineDao()
        dao.insert(line) > 0 || dao.getById(line.id)?.dedupeKey == line.dedupeKey
    }

    /** Null when another import stored the same key in the meantime. */
    private suspend fun insert(dao: BankLineDao, p: Parsed, source: String, keys: MutableSet<String>, byHand: Boolean = false): BankLine? {
        val h = hash(p.content)
        // The first payment with a reference keeps the short key all versions write; the others get content and count.
        val base = if (source == "CSV") "CSV:$h" else if (p.bankRef.isEmpty()) "BANK:$h" else "BANK:${p.bankRef}:$h"
        val names = (if (source != "CSV" && p.bankRef.isNotEmpty()) sequenceOf("BANK:${p.bankRef}") else emptySequence()) +
            base + generateSequence(2) { it + 1 }.map { "$base#$it" }
        val key = names.first(keys::add)
        val line = BankLine(bookingDate = p.date, amount = p.amount, counterparty = p.counterparty, iban = p.iban,
            reference = p.reference, dedupeKey = key, source = if (byHand) source + BankLine.BY_HAND else source)
        return dao.insert(line).takeIf { it > 0 }?.let { line.copy(id = it) }
    }

    /** Stored from a CSV, or from a CAMT entry without a usable reference (before 770 also under „NONREF“ and the like). */
    private fun hasNoRef(l: BankLine): Boolean {
        if (l.dedupeKey.startsWith("CSV:")) return true
        if (!l.dedupeKey.startsWith("BANK:")) return false
        val h = hash(l.content)
        val bare = l.dedupeKey.removePrefix("BANK:").replace(Regex("#\\d+$"), "")
        return bare == h || usableRef(bare.removeSuffix(":$h")).isEmpty()
    }

    /** CAMT file: stored right away. A CSV needs a mapping (remembered per bank after the first time). */
    suspend fun importCamt(app: RechnungApp, bytes: ByteArray): Result {
        val f = readCamt(bytes)
        if (f.booked.isEmpty() && f.pending + f.info > 0) throw nothingBooked(f.pending, f.info)
        return store(app, f.booked, "CAMT").also { it.pending = f.pending; it.info = f.info }
    }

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
