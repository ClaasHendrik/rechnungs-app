package de.chc.scanner.core

import de.chc.verbund.ScannerHandover
import de.chc.verbund.ScannerHandover.Art
import de.chc.verbund.ScannerHandover.Line
import de.chc.verbund.ScannerHandover.Party
import de.chc.verbund.ScannerHandover.VatPart
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * M2: suggestions from OCR text. Everything here is a suggestion the user sees and corrects before „Übernehmen“;
 * a field that is not found stays empty rather than guessed wildly. Pure Kotlin (no Android), tested with TEST texts.
 * The receipt heuristics follow the Belege PDF-text parser (spike hit rates 16–18 of 20 per field on printed pages).
 */
object Fields {

    // ------------------------------------------------------------------------------------------------ shared bits

    private val AMOUNT = Regex("""(?<![\d,.])-?(\d{1,3}(?:\.\d{3})*|\d+),(\d{2})(?!\d)""")
    private val DATE = Regex("""(?<!\d)(\d{1,2})\.\s?(\d{1,2})\.\s?(\d{4}|\d{2})(?!\d)""")
    private val TOTAL = Regex("""(?i)\b(gesamtbetrag|rechnungsbetrag|endbetrag|bruttobetrag|brutto|zu zahlen|zahlbetrag|summe|gesamt|total|bar|ec-karte|betrag)\b""")
    private val NET = Regex("""(?i)\b(netto|nettobetrag|zwischensumme|summe netto|warenwert)\b""")
    private val VAT_WORD = Regex("""(?i)\b(mwst|ust|umsatzsteuer|mehrwertsteuer)\b""")
    private val RATE = Regex("""(?<![\d,])(19|7|0)(?:[,.]0{1,2})?\s?%""")
    private val NUMBER = Regex("""(?i)\b(?:rechnungs?-?\s*nr\.?|rechnungsnummer|beleg-?\s*nr\.?|belegnummer|bon-?\s*nr\.?|quittungs?-?\s*nr\.?|nr\.)\s*[:#]?\s*([A-Za-z0-9][A-Za-z0-9/\-_.]{1,30})""")
    private val DUE = Regex("""(?i)(fällig|faellig|zahlbar bis|zahlungsziel|zu zahlen bis|spätestens)""")
    private val SERVICE = Regex("""(?i)(leistungsdatum|lieferdatum|leistungszeitraum|liefertag|ausgeführt am)""")
    private val ISSUE = Regex("""(?i)(rechnungsdatum|belegdatum|datum)""")
    private val PAID = Regex("""(?i)(bezahlt|betrag (dankend )?erhalten|bar erhalten|gegeben|rückgeld|ec-karte|girocard|kartenzahlung)""")
    private val KLEINUNTERNEHMER = Regex("""(?i)(§\s?19|kleinunternehmer)""")
    private val PLZ_CITY = Regex("""^(?:D-)?(\d{5})\s+([A-ZÄÖÜ][\p{L} .\-()/]+)$""")
    private val STREET = Regex("""^[\p{L}][\p{L} .\-]+\s\d+\s?[a-zA-Z]?(?:\s?[-/]\s?\d+[a-zA-Z]?)?$""")
    private val PHONE = Regex("""^(?:tel\.?:?\s*)?\+?[\d ()/\-]{6,}$""", RegexOption.IGNORE_CASE)
    private val EMAIL = Regex("""[\w.+\-]+@[\w\-]+\.[\w.\-]+""")
    // 20.12. (M #48.2): what identifies a supplier on its receipt – for matching with Kontor's contacts.
    private val VAT_ID = Regex("""\b(DE\s?\d{3}\s?\d{3}\s?\d{3}|ATU\s?\d{8})\b""")
    private val TAX_NO = Regex("""(?i)\bst(?:euer)?\.?\s?-?\s?nr\.?\s*[:.]?\s*(\d{2,3}/\d{3,4}/\d{4,5})""")
    private val IBAN = Regex("""\b([A-Z]{2}\d{2}(?:\s?[A-Z0-9]{4}){3,7}(?:\s?[A-Z0-9]{1,3})?)\b""")
    private val TEL = Regex("""(?i)\b(?:tel(?:efon)?|fon)\.?\s*[:.]?\s*(\+?\d[\d ()/\-]{5,}\d)""")
    val UNITS = setOf("stk", "stk.", "stück", "rm", "srm", "fm", "m³", "m3", "std", "std.", "h", "kg", "t", "m", "m²", "m2", "l", "pausch.", "pauschal", "sack", "palette", "kiste", "netz", "bund")

    fun amounts(line: String): List<BigDecimal> = AMOUNT.findAll(line).map { m ->
        BigDecimal(m.value.replace(".", "").replace(',', '.'))
    }.toList()

    fun money(b: BigDecimal?): String? = b?.setScale(2, RoundingMode.HALF_UP)?.toPlainString()

    private fun dateIn(line: String, today: LocalDate): LocalDate? = DATE.findAll(line).mapNotNull { m ->
        val (d, mo, y) = m.destructured
        val year = if (y.length == 2) 2000 + y.toInt() else y.toInt()
        runCatching { LocalDate.of(year, mo.toInt(), d.toInt()) }.getOrNull()
    }.firstOrNull { it.isAfter(today.minusYears(12)) && it.isBefore(today.plusYears(1)) }

    /** A date on a labelled line, or on the line right after the label (label above the value in tables). */
    private fun labelled(lines: List<String>, label: Regex, today: LocalDate): LocalDate? {
        for ((i, l) in lines.withIndex()) {
            val m = label.find(l) ?: continue
            dateIn(l.substring(m.range.first), today)?.let { return it }
            lines.getOrNull(i + 1)?.let { n -> dateIn(n, today)?.let { return it } }
        }
        return null
    }

    // ------------------------------------------------------------------------------------------------ documents

    /** Invoice or receipt header (+ line items where the layout allows) from the text of all pages. */
    fun document(text: String, art: Art, pages: Int = 1, today: LocalDate = LocalDate.now()): ScannerHandover {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ScannerHandover(art, pages)

        val due = labelled(lines, DUE, today)
        val service = labelled(lines, SERVICE, today)
        val issue = labelled(lines.filterNot { DUE.containsMatchIn(it) || SERVICE.containsMatchIn(it) }, ISSUE, today)
            ?: lines.asSequence().filterNot { DUE.containsMatchIn(it) || SERVICE.containsMatchIn(it) }
                .mapNotNull { dateIn(it, today) }.firstOrNull { !it.isAfter(today) }

        val totals = lines.filter { TOTAL.containsMatchIn(it) && !RATE.containsMatchIn(it) && !NET.containsMatchIn(it) }.flatMap { amounts(it) }
        val gross = totals.maxOrNull() ?: lines.flatMap { amounts(it) }.maxOrNull()
        val netLine = lines.filter { NET.containsMatchIn(it) && !VAT_WORD.containsMatchIn(it) }.flatMap { amounts(it) }.maxOrNull()

        val vat = vatParts(lines, gross, netLine)
        val kleinunternehmer = vat.isEmpty() && lines.any { KLEINUNTERNEHMER.containsMatchIn(it) }
        val net = when {
            kleinunternehmer -> gross
            vat.isNotEmpty() -> vat.mapNotNull { it.net?.let(::BigDecimal) }.takeIf { it.size == vat.size }?.reduce(BigDecimal::add) ?: netLine
            else -> netLine
        }

        val number = lines.asSequence().mapNotNull { l -> NUMBER.find(l)?.groupValues?.get(1)?.takeIf { it.any(Char::isDigit) } }.firstOrNull()
        val party = if (art == Art.BELEG) supplier(lines) else customer(lines)
        val paid = if (lines.any { PAID.containsMatchIn(it) }) true else null

        return ScannerHandover(
            art = art, pages = pages, party = party,
            date = issue?.toString(), number = number, dueDate = due?.toString(), serviceDate = service?.toString(),
            net = money(net), gross = money(gross), vat = vat, paid = paid,
            lines = if (art == Art.RECHNUNG_ALT || art == Art.BELEG) items(lines) else emptyList(),
        )
    }

    /**
     * VAT per rate. Two layouts: receipts list „19 % … gross“ (largest amount on the rate rows is the gross), invoices
     * list „Netto 19 % …“ and „zzgl. 19 % USt …“ (largest = net, gross = net + VAT). Whichever adds up to the total wins;
     * a single rate is accepted when net + VAT = gross.
     */
    private fun vatParts(lines: List<String>, gross: BigDecimal?, netLine: BigDecimal?): List<VatPart> {
        val onRate = linkedMapOf<Int, MutableList<BigDecimal>>()
        for (l in lines) {
            val m = RATE.find(l) ?: continue
            if (!(VAT_WORD.containsMatchIn(l) || NET.containsMatchIn(l) || TOTAL.containsMatchIn(l) || amounts(l).size >= 2)) continue
            val r = m.groupValues[1].toInt()
            if (r == 0) continue
            onRate.getOrPut(r) { mutableListOf() } += amounts(l.removeRange(m.range)).filter { it.signum() > 0 }
        }
        if (onRate.isEmpty() || gross == null) return emptyList()
        // One rate and a separate net line („Nettobetrag 100,00“ / „zzgl. 19 % USt 19,00“): the net belongs to that rate.
        if (onRate.size == 1 && netLine != null) onRate.values.first() += netLine
        fun pct(r: Int) = BigDecimal(r).movePointLeft(2)
        fun c(b: BigDecimal) = b.setScale(2, RoundingMode.HALF_UP)

        // Reading B: largest = net; VAT = an amount ≈ net × rate, else computed.
        val b = onRate.mapNotNull { (r, a) ->
            val n = a.maxOrNull() ?: return@mapNotNull null
            val expect = c(n * pct(r))
            val v = a.firstOrNull { (it - expect).abs() <= BigDecimal("0.02") && it != n } ?: expect
            VatPart(r.toString(), money(n), money(v), money(n + v))
        }
        // Reading A: largest = gross; net/VAT computed back.
        val a = onRate.mapNotNull { (r, am) ->
            val g = am.maxOrNull() ?: return@mapNotNull null
            val n = c(g.divide(BigDecimal.ONE + pct(r), 4, RoundingMode.HALF_UP))
            VatPart(r.toString(), money(n), money(g - n), money(g))
        }
        fun sum(p: List<VatPart>) = p.mapNotNull { it.gross?.let(::BigDecimal) }.fold(BigDecimal.ZERO, BigDecimal::add)
        val target = c(gross)
        // With a net line and one rate, prefer the invoice reading when it matches.
        val order = if (netLine != null) listOf(b, a) else listOf(a, b)
        return order.firstOrNull { it.isNotEmpty() && c(sum(it)).compareTo(target) == 0 }.orEmpty()
    }

    private val SKIP_TOP = Regex("""(?i)^(rechnung|quittung|kassenbon|beleg|kundenbeleg|vielen dank|danke|willkommen|seite|datum|rechnungsnummer)\b""")

    /** Received receipt: the shop name is usually the first mostly-letter line. */
    private fun supplier(lines: List<String>): Party? = lines.take(8).firstOrNull { l ->
        l.count { it.isLetter() } >= 3 && l.count { it.isDigit() } * 3 < l.length && !SKIP_TOP.containsMatchIn(l)
    }?.let { Party(it.take(60), phone = phone(lines), email = email(lines), vatId = vatId(lines), iban = iban(lines)) }

    /** USt-IdNr. (DE…/ATU…) or else a labelled Steuernummer; "" if none. */
    fun vatId(lines: List<String>): String = lines.firstNotNullOfOrNull { VAT_ID.find(it)?.value?.replace(" ", "") }
        ?: lines.firstNotNullOfOrNull { TAX_NO.find(it)?.groupValues?.get(1) }.orEmpty()
    /** The first IBAN whose check digits are right (so an order or customer number is never taken for one). */
    fun iban(lines: List<String>): String = lines.asSequence().flatMap { IBAN.findAll(it).map { m -> m.value.replace(" ", "") } }
        .firstOrNull(::ibanValid).orEmpty()
    fun ibanValid(iban: String): Boolean {
        if (iban.length !in 15..34) return false
        val r = iban.drop(4) + iban.take(4)
        var mod = 0
        for (ch in r) {
            val v = if (ch.isDigit()) ch.toString() else if (ch in 'A'..'Z') (ch - 'A' + 10).toString() else return false
            for (d in v) mod = (mod * 10 + (d - '0')) % 97
        }
        return mod == 1
    }
    fun phone(lines: List<String>): String = lines.firstNotNullOfOrNull { TEL.find(it)?.groupValues?.get(1)?.trim() }.orEmpty()
    fun email(lines: List<String>): String = lines.firstNotNullOfOrNull { EMAIL.find(it)?.value }.orEmpty()

    /**
     * Own old invoice: the recipient's address block (name, street, „PLZ Ort“). The sender's one-line return address
     * („Firma · Straße 1 · 12345 Ort“) does not match because the PLZ line must stand alone.
     */
    private fun customer(lines: List<String>): Party? {
        val i = lines.take(30).indexOfFirst { PLZ_CITY.matches(it) }
        if (i < 1) return null
        val (plz, city) = PLZ_CITY.find(lines[i])!!.destructured
        val street = lines[i - 1].takeIf { STREET.matches(it) }
        val nameAt = if (street != null) i - 2 else i - 1
        val name = lines.getOrNull(nameAt)?.takeIf { it.count(Char::isLetter) >= 2 && !SKIP_TOP.containsMatchIn(it) } ?: return null
        return Party(name.take(80), street.orEmpty(), plz, city.trim())
    }

    private val ITEM = Regex("""^(\d+(?:,\d+)?)\s+(?:(\S+)\s+)?(.+?)\s+(-?[\d.]+,\d{2})(?:\s*€|\s*EUR)?\s+(-?[\d.]+,\d{2})(?:\s*€|\s*EUR)?(?:\s+[A-B12]|\s+\d{1,2}\s?%)?$""")

    /** Item rows „Menge [Einheit] Bezeichnung Einzelpreis Gesamt“ – only when the row adds up (quantity × price = total). */
    fun items(lines: List<String>): List<Line> = lines.mapNotNull { l ->
        val m = ITEM.find(l) ?: return@mapNotNull null
        var (q, unit, desc, price, total) = m.destructured
        if (unit.isNotEmpty() && unit.lowercase() !in UNITS) { desc = "$unit $desc"; unit = "" }
        val qty = BigDecimal(q.replace(',', '.'))
        val p = amounts(price).firstOrNull() ?: return@mapNotNull null
        val t = amounts(total).firstOrNull() ?: return@mapNotNull null
        if ((qty * p).setScale(2, RoundingMode.HALF_UP).subtract(t).abs() > BigDecimal("0.02")) return@mapNotNull null
        Line(desc.trim(), qty.stripTrailingZeros().toPlainString(), unit.ifEmpty { null }, money(p), money(t))
    }

    // ------------------------------------------------------------------------------------------------ lists

    enum class Role(val label: String) {
        IGNORE("nicht übernehmen"), NAME("Name"), STREET("Straße"), PLZ("PLZ"), CITY("Ort"), PLZ_CITY("PLZ und Ort"),
        PHONE("Telefon"), EMAIL("E-Mail"), PRODUCT("Bezeichnung"), UNIT("Einheit"), PRICE("Preis"),
    }

    val CUSTOMER_ROLES = listOf(Role.NAME, Role.STREET, Role.PLZ, Role.CITY, Role.PLZ_CITY, Role.PHONE, Role.EMAIL, Role.IGNORE)
    val PRODUCT_ROLES = listOf(Role.PRODUCT, Role.UNIT, Role.PRICE, Role.IGNORE)

    /**
     * A recognised table: rows of cells (already split), whether the first row is a header, and guessed roles.
     * [outside]: rows that do not fit into the columns, as read; [unread] names them. [uneven]: the [rows] (by
     * number) that had fewer or more cells than there are columns, as read; their cells may stand in the wrong column.
     */
    data class Table(val rows: List<List<String>>, val header: Boolean, val roles: List<Role>, val outside: List<String> = emptyList(),
        val uneven: Map<Int, String> = emptyMap()) {
        val columns: Int get() = roles.size
        val body: List<List<String>> get() = if (header) rows.drop(1) else rows
    }

    private val HEADER_WORDS = mapOf(
        Role.NAME to Regex("""(?i)^(name|kunde|kundin|firma|nachname)"""), Role.STREET to Regex("""(?i)^(stra(ß|ss)e|str\.|adresse|anschrift)"""),
        Role.PLZ_CITY to Regex("""(?i)^plz\s*(/|und|,)?\s*ort"""), Role.PLZ to Regex("""(?i)^(plz|postleitzahl)$"""),
        Role.CITY to Regex("""(?i)^(ort|stadt|wohnort)"""), Role.PHONE to Regex("""(?i)^(tel|telefon|handy|mobil|fon)"""),
        Role.EMAIL to Regex("""(?i)^(e-?mail|mail)"""), Role.PRODUCT to Regex("""(?i)^(artikel|bezeichnung|produkt|ware|leistung|sorte)"""),
        Role.UNIT to Regex("""(?i)^(einheit|me|eh)$"""), Role.PRICE to Regex("""(?i)^(preis|vk|ep|einzelpreis|€|eur|brutto|netto)"""),
    )

    fun table(text: String, art: Art): Table {
        val raw = ListCsv.rows(text).filter { it.isNotEmpty() }
        if (raw.isEmpty()) return Table(emptyList(), false, emptyList())
        // Column count: the most common row width (OCR may merge or split cells on single rows).
        val cols = raw.groupingBy { it.size }.eachCount().maxWith(compareBy({ it.value }, { it.key })).key
        // A short row keeps its place with empty cells, one cell too many joins the last column; whether such a row is
        // taken depends on the columns ([suits]). What is left cannot be assigned to the columns: far too many cells, or a
        // single cell in a wide table (a heading, a page number).
        val readable = raw.filter { it.size <= cols + 1 && (it.size > 1 || cols <= 2) }
        val allowed = if (art == Art.ARTIKEL) PRODUCT_ROLES else CUSTOMER_ROLES
        // Short lines above the first full row („Stand  24.12.2026“) are headings, too, with or without column titles.
        val top = readable.indexOfFirst { it.size >= cols - 1 }
        val first = readable[top]
        val headerRoles = first.map { cell -> HEADER_WORDS.entries.firstOrNull { (r, re) -> r in allowed && re.containsMatchIn(cell.trim()) }?.key }
        val header = headerRoles.count { it != null } >= minOf(2, cols) && first.none { amounts(it).isNotEmpty() }
        val kept = readable.drop(top)
        val rows = kept.map { r -> List(cols) { c -> if (c == cols - 1) r.drop(c).joinToString(" ") else r.getOrElse(c) { "" } } }
        val outside = raw.filter { r -> kept.none { it === r } }.map(::asRead)
        // Much shorter rows say nothing about the columns.
        val body = rows.filterIndexed { i, _ -> kept[i].size >= cols - 1 && !(header && i == 0) }
        val roles = (0 until cols).map { c ->
            headerRoles.getOrNull(c).takeIf { header } ?: guess(body.map { it[c] }, art)
        }.toMutableList()
        // The first plain text column is the name / product, unless a header said otherwise.
        val main = if (art == Art.ARTIKEL) Role.PRODUCT else Role.NAME
        if (main !in roles) roles.indexOfFirst { it == Role.IGNORE }.takeIf { it >= 0 }?.let { roles[it] = main }
        // A role should appear only once; later duplicates are switched off.
        val seen = mutableSetOf<Role>()
        for (i in roles.indices) if (roles[i] != Role.IGNORE && !seen.add(roles[i])) roles[i] = Role.IGNORE
        return Table(rows, header, roles, outside, kept.indices.filter { kept[it].size != cols }.associateWith { asRead(kept[it]) })
    }

    private fun guess(cells: List<String>, art: Art): Role {
        val filled = cells.map { it.trim() }.filter { it.isNotEmpty() }
        if (filled.isEmpty()) return Role.IGNORE
        fun most(p: (String) -> Boolean) = filled.count(p) * 2 > filled.size
        return when {
            art == Art.ARTIKEL && most { amounts(it).isNotEmpty() && it.count(Char::isLetter) <= 3 } -> Role.PRICE
            art == Art.ARTIKEL && most { it.lowercase() in UNITS } -> Role.UNIT
            art == Art.ARTIKEL -> Role.IGNORE
            most { EMAIL.containsMatchIn(it) } -> Role.EMAIL
            most { PLZ_CITY.matches(it) } -> Role.PLZ_CITY
            most { it.matches(Regex("""\d{5}""")) } -> Role.PLZ
            most { STREET.matches(it) } -> Role.STREET
            most { PHONE.matches(it) && it.count(Char::isDigit) >= 6 } -> Role.PHONE
            else -> Role.IGNORE
        }
    }

    /** What a cell looks like, to compare the columns that have no role. */
    private fun kind(cell: String): String = when {
        EMAIL.containsMatchIn(cell) -> "e-mail"
        amounts(cell).isNotEmpty() -> "amount"
        PLZ_CITY.matches(cell) -> "postcode and town"
        cell.matches(POSTCODE) -> "postcode"
        isPhone(cell) -> "phone"
        cell.none(Char::isLetter) -> "number"
        else -> "text"
    }
    private val POSTCODE = Regex("""(?:D-)?\d{5}""")
    private fun isPhone(cell: String) = PHONE.matches(cell) && cell.count(Char::isDigit) >= 6
    /** One amount and nothing else; „1 250,00 €“ is none, the digits before it may belong to it. */
    private val ONE_AMOUNT = Regex("""^(?:€|EUR)?\s*${AMOUNT.pattern}\s*(?:€|EUR)?$""")
    /** Lines below or between the rows of a list. */
    private val NO_NAME = Regex("""(?i)^(seite|blatt|summe|gesamt|gesamtsumme|anzahl|übertrag|stand)\b""")

    /**
     * Does every filled cell of an uneven row suit its column? If not, something is missing or too much in the middle and
     * the rest has moved: better to name such a row than to take a phone number for a street.
     */
    private fun suits(row: List<String>, t: Table): Boolean {
        val complete = t.body.filterIndexed { i, _ -> t.at(i) !in t.uneven }
        // Net and gross side by side: with one of them missing the other moves into its place and looks right there.
        val amountColumns = (0 until t.columns).filter { c ->
            val filled = complete.map { it[c].trim() }.filter { it.isNotEmpty() }
            t.roles[c] == Role.PRICE || filled.count { kind(it) == "amount" } * 2 > filled.size
        }
        if (amountColumns.size > 1 && amountColumns.any { kind(row[it].trim()) != "amount" }) return false
        return row.withIndex().filter { it.value.isNotBlank() }.all { (c, raw) ->
            val cell = raw.trim()
            val name = kind(cell) == "text" && cell.count(Char::isLetter) >= 2 && !NO_NAME.containsMatchIn(cell)
            when (t.roles[c]) {
                Role.NAME -> name
                Role.PRODUCT -> name && cell.lowercase() !in UNITS
                Role.STREET -> STREET.matches(cell)
                Role.PLZ -> cell.matches(POSTCODE)
                Role.CITY -> kind(cell) == "text" && cell.none(Char::isDigit)
                Role.PLZ_CITY -> PLZ_CITY.matches(cell)
                Role.PHONE -> isPhone(cell)
                Role.EMAIL -> EMAIL.matches(cell)
                Role.UNIT -> cell.lowercase() in UNITS || (kind(cell) == "text" && complete.any { it[c].trim().equals(cell, ignoreCase = true) })
                Role.PRICE -> ONE_AMOUNT.matches(cell)
                Role.IGNORE -> complete.any { it[c].isNotBlank() && kind(it[c].trim()) == kind(cell) }
            }
        }
    }

    /** Position in [Table.body] → position in [Table.rows], which [Table.uneven] counts by. */
    private fun Table.at(bodyRow: Int) = bodyRow + if (header) 1 else 0

    private val DIGITS_BEFORE_AMOUNT = Regex("""\d\s+${AMOUNT.pattern}""")
    private val THREE_DIGITS_AMOUNT = Regex("""^\d{3},\d{2}(?!\d)""")
    private fun isNumber(cell: String) = cell.isNotEmpty() && cell.all(Char::isDigit)

    /**
     * Rows whose price may have lost its thousands to a gap: „1 250,00 €“ in one cell, or „1“ in the cell before and
     * „250,00 €“ behind it, unless that column holds plain numbers anyway („100“ pieces). Named, not guessed.
     */
    private fun tornPrice(t: Table): (List<String>) -> Boolean {
        val price = t.roles.indexOf(Role.PRICE)
        if (price < 0) return { false }
        val numbersBefore = price > 0 && t.body.map { it[price - 1].trim() }.filter { it.isNotEmpty() }.let { b -> b.count(::isNumber) * 2 > b.size }
        return { r ->
            DIGITS_BEFORE_AMOUNT.containsMatchIn(r[price]) ||
                (price > 0 && !numbersBefore && isNumber(r[price - 1].trim()) && THREE_DIGITS_AMOUNT.containsMatchIn(r[price].trim()))
        }
    }

    /** The rows to take: the complete ones, and those with fewer or more cells where it is clear what is what. */
    private fun taken(t: Table): List<IndexedValue<List<String>>> {
        val torn = tornPrice(t)
        return t.body.withIndex().filter { (i, r) -> (t.at(i) !in t.uneven || suits(r, t)) && !torn(r) }
    }

    /** Applies the (possibly user-corrected) roles. Rows without a name / product are skipped. */
    fun fromTable(t: Table, art: Art, pages: Int = 1): ScannerHandover {
        fun cell(r: List<String>, role: Role) = t.roles.indexOf(role).takeIf { it >= 0 }?.let { r.getOrNull(it)?.trim() }.orEmpty()
        return if (art == Art.ARTIKEL) ScannerHandover(art, pages, products = taken(t).mapNotNull { (_, r) ->
            val name = cell(r, Role.PRODUCT).ifEmpty { return@mapNotNull null }
            Product(name, cell(r, Role.UNIT), money(amounts(cell(r, Role.PRICE)).firstOrNull()))
        }) else ScannerHandover(art, pages, customers = taken(t).mapNotNull { (_, r) ->
            val name = cell(r, Role.NAME).ifEmpty { return@mapNotNull null }
            val pc = PLZ_CITY.find(cell(r, Role.PLZ_CITY))
            Party(
                name, cell(r, Role.STREET),
                pc?.groupValues?.get(1) ?: cell(r, Role.PLZ), pc?.groupValues?.get(2)?.trim() ?: cell(r, Role.CITY),
                cell(r, Role.PHONE), EMAIL.find(cell(r, Role.EMAIL))?.value.orEmpty(),
            )
        })
    }

    /** Rows [fromTable] leaves out, as read, so the user hears about each of them. */
    fun unread(t: Table, art: Art): List<String> {
        val main = t.roles.indexOf(if (art == Art.ARTIKEL) Role.PRODUCT else Role.NAME)
        // No column chosen as the name yet: that is for the user to do, no row is to blame.
        if (main < 0) return t.outside
        val named = taken(t).filter { it.value[main].isNotBlank() }.map { it.index }.toSet()
        return t.outside + t.body.withIndex().filter { it.index !in named }.map { (i, r) -> t.uneven[t.at(i)] ?: asRead(r) }
    }

    private fun asRead(row: List<String>) = row.filter { it.isNotBlank() }.joinToString("  ")

    private fun Product(name: String, unit: String, price: String?) = ScannerHandover.Product(name, unit, price)
}
