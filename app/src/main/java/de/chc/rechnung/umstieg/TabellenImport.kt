package de.chc.rechnung.umstieg

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.data.UnitEntity
import de.chc.rechnung.data.UnitType
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.domain.ImportedInvoices
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

/**
 * 747 (Umstieg level B): customers, articles & services and open old invoices taken over from an Excel/CSV list.
 *
 * Steps: [guess] the column mapping from the header row → the user checks it → [preview] lists every row with its
 * problems → [apply] saves the rows the user kept. Nothing existing is ever changed: a row that matches an existing
 * record is a duplicate and skipped unless the user explicitly asks for it as a new record.
 * Old invoices go through [ImportedInvoices.create], the same path as entering them by hand.
 */
object TabellenImport {

    enum class Art(val title: String, val plural: String) {
        KUNDEN("Kunden", "Kunden"),
        ARTIKEL("Artikel & Leistungen", "Artikel & Leistungen"),
        RECHNUNGEN("Offene alte Rechnungen", "alte Rechnungen")
    }

    /** One thing the import needs; [aliases] are header words it recognises (lower case, without spaces/dots). */
    data class Feld(val key: String, val label: String, val required: Boolean, val aliases: List<String>)

    fun felder(art: Art): List<Feld> = when (art) {
        Art.KUNDEN -> listOf(
            Feld("name", "Name", true, listOf("name", "kunde", "kundenname", "firma", "firmenname", "nachname", "empfänger")),
            Feld("number", "Kundennummer", false, listOf("kundennummer", "kundennr", "kdnr", "nummer", "nr")),
            Feld("street", "Straße (gern mit Hausnummer)", false, listOf("straße", "strasse", "str", "adresse", "anschrift")),
            Feld("house", "Hausnummer", false, listOf("hausnummer", "hausnr", "hnr")),
            Feld("zip", "PLZ", false, listOf("plz", "postleitzahl")),
            Feld("city", "Ort", false, listOf("ort", "stadt", "wohnort")),
            Feld("email", "E-Mail", false, listOf("email", "e-mail", "mail")),
            Feld("phone", "Telefon", false, listOf("telefon", "tel", "telefonnummer", "handy", "mobil")),
            Feld("vat", "USt-IdNr.", false, listOf("ustidnr", "ust-idnr", "ustid", "umsatzsteuerid"))
        )
        Art.ARTIKEL -> listOf(
            Feld("name", "Bezeichnung", true, listOf("bezeichnung", "artikel", "name", "leistung", "artikelname", "produkt")),
            Feld("desc", "Beschreibung", false, listOf("beschreibung", "text", "details")),
            Feld("unit", "Einheit", false, listOf("einheit", "me", "mengeneinheit")),
            Feld("price", "Preis netto (€)", false, listOf("preis", "preisnetto", "nettopreis", "netto", "ep", "einzelpreis", "vk")),
            Feld("tax", "MwSt.-Satz", false, listOf("mwst", "ust", "steuersatz", "mwstsatz", "steuer")),
            Feld("group", "Warengruppe", false, listOf("warengruppe", "gruppe", "kategorie"))
        )
        Art.RECHNUNGEN -> listOf(
            Feld("number", "Rechnungsnummer", false, listOf("rechnungsnummer", "rechnungsnr", "renr", "nummer", "nr", "belegnr")),
            Feld("date", "Rechnungsdatum", true, listOf("datum", "rechnungsdatum", "redatum", "belegdatum")),
            Feld("customer", "Kunde", true, listOf("kunde", "kundenname", "name", "empfänger", "firma")),
            Feld("gross", "Betrag brutto (€)", true, listOf("brutto", "betrag", "bruttobetrag", "summe", "gesamt", "rechnungsbetrag", "betragbrutto")),
            Feld("paid", "Bisher bezahlt (€)", false, listOf("bezahlt", "gezahlt", "zahlung", "bishergezahlt", "bisherbezahlt", "eingang")),
            Feld("terms", "Zahlungsziel (Tage)", false, listOf("zahlungsziel", "ziel", "tage"))
        )
    }

    private fun norm(s: String) = s.lowercase(Locale.GERMANY).replace(Regex("[\\s._:()€-]"), "")

    /** Field key → column index, from the header row. Exact alias first, then "header starts with alias"; each column used once. */
    fun guess(art: Art, header: List<String>): Map<String, Int?> {
        val heads = header.map(::norm)
        val used = mutableSetOf<Int>()
        val result = linkedMapOf<String, Int?>()
        for (pass in 0..1) for (f in felder(art)) {
            if (result[f.key] != null) continue
            val idx = heads.indices.firstOrNull { i ->
                i !in used && f.aliases.any { a -> if (pass == 0) heads[i] == norm(a) else heads[i].startsWith(norm(a)) }
            }
            if (idx != null) { used += idx; result[f.key] = idx }
        }
        return felder(art).associate { it.key to result[it.key] }
    }

    // ---- German formats ----

    fun parseAmount(text: String): Double? = Amounts.parse(text.replace("EUR", "", ignoreCase = true))

    private val dateFormats = listOf("d.M.yyyy", "d.M.yy", "yyyy-M-d", "d/M/yyyy", "d-M-yyyy").map { DateTimeFormatter.ofPattern(it, Locale.GERMANY) }

    /** "31.12.2026", "31.12.26", "2026-12-31", or an Excel day number (xlsx stores dates as numbers). */
    fun parseDate(text: String): LocalDate? {
        val t = text.trim().substringBefore(' ').substringBefore('T')
        if (t.isEmpty()) return null
        t.toDoubleOrNull()?.let { n -> return if (n in 20000.0..80000.0) LocalDate.of(1899, 12, 30).plusDays(n.toLong()) else null }
        for (f in dateFormats) runCatching { return LocalDate.parse(t, f) }
        return null
    }

    fun parseTax(text: String): TaxRateType? {
        val t = norm(text).removeSuffix("%")
        if (t.isEmpty()) return null
        val n = t.replace(",", ".").toDoubleOrNull()?.let { if (it < 1.0) it * 100 else it }
        return when (n) { 19.0 -> TaxRateType.STANDARD; 7.0 -> TaxRateType.REDUCED; 0.0 -> TaxRateType.ZERO; else -> null }
    }

    /** "Hauptstraße 5a" → ("Hauptstraße", "5a"); without a number the whole text is the street. */
    fun splitStreet(text: String): Pair<String, String> {
        val m = Regex("^(.*?\\D)\\s*(\\d+\\s*[a-zA-Z]?(\\s*[-/]\\s*\\d+\\s*[a-zA-Z]?)?)$").find(text.trim()) ?: return text.trim() to ""
        return m.groupValues[1].trim().trimEnd(',') to m.groupValues[2].replace(" ", "")
    }

    // ---- preview ----

    /** One row of the file as it would be taken over. [values] are cleaned; [problems] block the row; [notes] don't. */
    data class Zeile(
        val line: Int,
        val title: String,
        val detail: String,
        val values: Map<String, String>,
        val problems: List<String>,
        val notes: List<String>,
        val duplicateOf: String?
    ) {
        val importable get() = problems.isEmpty()
    }

    data class Vorschau(val art: Art, val rows: List<Zeile>)

    suspend fun preview(app: RechnungApp, art: Art, table: Tabelle, mapping: Map<String, Int?>): Vorschau {
        val db = app.database
        val customers = db.customerDao().getAll()
        val byName = customers.groupBy { key(it.name) }
        val byNumber = customers.filter { !it.customerNumber.isNullOrBlank() }.associateBy { it.customerNumber!!.trim() }
        val products = db.productDao().getAll().groupBy { key(it.name) }
        val invoices = db.invoiceDao().observeAll().first()
        val invoiceNumbers = invoices.mapNotNull { it.invoiceNumber }.toSet()
        // A line without a number is known by customer, day and amount. Two equal invoices of one day are real: each stored one
        // stands for one line only, and one that belongs to a numbered line of this file stands for none ([known]).
        val numbered = if (art != Art.RECHNUNGEN) emptySet() else table.rows.map { "Alt " + table.cell(it, mapping["number"]) }.toSet()
        val takenOver = invoices.filter { it.isImported && ownNumber(it.invoiceNumber, numbered) !in numbered }
        val likeStored = mutableMapOf<Int, Triple<Long, LocalDate, Long>>() // line to customer, day and amount
        val seen = mutableSetOf<String>()
        // 747 free version (Claas 17.12.): new customers only up to the free ones; imported invoices never count.
        var freeCustomers = de.chc.rechnung.domain.Kostenlos.freieKunden(app)
        val rows = table.rows.mapIndexed { i, r ->
            val v = felder(art).associate { f -> f.key to table.cell(r, mapping[f.key]) }
            val line = i + 2 // header is line 1
            val problems = mutableListOf<String>()
            val notes = mutableListOf<String>()
            for (f in felder(art)) if (f.required && v[f.key].isNullOrBlank()) problems += "${f.label} fehlt"
            when (art) {
                Art.KUNDEN -> {
                    val name = v.getValue("name")
                    val number = v.getValue("number")
                    val dup = byNumber[number]?.let { "Kundennummer $number gehört schon zu „${it.name}“" }
                        ?: byName[key(name)]?.firstOrNull()?.let { "„${it.name}“ gibt es schon" }
                        ?: if (!seen.add("c:" + key(name)) && name.isNotBlank()) "steht in der Datei schon weiter oben" else null
                    if (v.getValue("street").isBlank() || v.getValue("zip").isBlank() || v.getValue("city").isBlank())
                        notes += "Adresse unvollständig – wird als „Unvollständig“ gespeichert"
                    if (dup == null && problems.isEmpty() && !de.chc.rechnung.domain.PracticeData.isTestCustomer(name)) {
                        if (freeCustomers > 0) freeCustomers-- else problems += "nur mit dem Kontor-Abo (kostenlos: ${de.chc.rechnung.domain.Kostenlos.KUNDEN} Kunden)"
                    }
                    val (street, house) = streetAndHouse(v)
                    Zeile(line, name, listOf("$street $house".trim(), "${v["zip"]} ${v["city"]}".trim()).filter { it.isNotBlank() }.joinToString(", "),
                        v, problems, notes, dup)
                }
                Art.ARTIKEL -> {
                    val name = v.getValue("name")
                    val priceText = v.getValue("price")
                    val price = if (priceText.isBlank()) 0.0 else parseAmount(priceText)
                    if (price == null) problems += "Preis „$priceText“ nicht lesbar" else if (priceText.isBlank()) notes += "ohne Preis"
                    val taxText = v.getValue("tax")
                    if (taxText.isNotBlank() && parseTax(taxText) == null) problems += "MwSt.-Satz „$taxText“ nicht lesbar (19, 7 oder 0)"
                    val dup = products[key(name)]?.firstOrNull()?.let { "„${it.name}“ gibt es schon" }
                        ?: if (!seen.add("p:" + key(name)) && name.isNotBlank()) "steht in der Datei schon weiter oben" else null
                    val unit = v.getValue("unit").ifBlank { "Stück" }
                    Zeile(line, name, listOfNotNull(price?.takeIf { priceText.isNotBlank() }?.let { Amounts.euro(it) + " / " + unit }).joinToString(), v, problems, notes, dup)
                }
                Art.RECHNUNGEN -> {
                    val date = v.getValue("date").let { if (it.isBlank()) null else parseDate(it) }
                    if (v.getValue("date").isNotBlank() && date == null) problems += "Datum „${v["date"]}“ nicht lesbar"
                    val gross = v.getValue("gross").let { if (it.isBlank()) null else parseAmount(it) }
                    if (v.getValue("gross").isNotBlank() && (gross == null || gross <= 0)) problems += "Betrag „${v["gross"]}“ nicht lesbar"
                    val paidText = v.getValue("paid")
                    val paid = if (paidText.isBlank()) 0.0 else parseAmount(paidText)
                    if (paid == null) problems += "Bezahlt „$paidText“ nicht lesbar"
                    val termsText = v.getValue("terms")
                    if (termsText.isNotBlank() && termsText.filter(Char::isDigit).toIntOrNull() == null) problems += "Zahlungsziel „$termsText“ nicht lesbar"
                    val cname = v.getValue("customer")
                    if (cname.isNotBlank() && byName[key(cname)] == null && byNumber[cname] == null && !seen.contains("n:" + key(cname))) {
                        if (freeCustomers > 0 || de.chc.rechnung.domain.PracticeData.isTestCustomer(cname)) {
                            if (!de.chc.rechnung.domain.PracticeData.isTestCustomer(cname)) freeCustomers--
                            notes += "Kunde „$cname“ ist neu – wird als „Unvollständig“ angelegt"
                            seen += "n:" + key(cname)
                        } else problems += "Kunde „$cname“ ist neu – neue Kunden nur mit dem Kontor-Abo (kostenlos: ${de.chc.rechnung.domain.Kostenlos.KUNDEN})"
                    } else if (cname.isNotBlank() && seen.contains("n:" + key(cname))) notes += "Kunde „$cname“ wird mit angelegt"
                    if (gross != null && paid != null && paid >= gross) notes += "schon ganz bezahlt – kommt nicht in die offenen Posten"
                    val number = v.getValue("number")
                    val stored = "Alt " + number.ifBlank { date?.toString().orEmpty() }
                    val customer = byName[key(cname)]?.firstOrNull() ?: byNumber[cname.trim()]
                    if (customer != null && date != null && gross != null) likeStored[line] = Triple(customer.id, date, cents(gross))
                    val dup = if (number.isNotBlank() && stored in invoiceNumbers) "„$stored“ ist schon übernommen"
                        else if (number.isNotBlank() && !seen.add("i:$number")) "steht in der Datei schon weiter oben" else null
                    Zeile(line, listOf(number.ifBlank { "ohne Nummer" }, cname).filter { it.isNotBlank() }.joinToString(" · "),
                        listOfNotNull(date?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")), gross?.let { Amounts.euro(it) }).joinToString(" · "),
                        v, problems, notes, dup)
                }
            }
        }
        return Vorschau(art, if (art == Art.RECHNUNGEN) known(rows, takenOver, likeStored) else rows)
    }

    /**
     * Lines that match a stored old invoice only by customer, day and amount. Lines without a number choose first, then those whose
     * number is not stored (the column was left out the last time): they can only be one that was stored without a number.
     * A line that cannot come in stands for no stored invoice: its healthy twin does, or that one would come in again.
     */
    private fun known(rows: List<Zeile>, takenOver: List<de.chc.rechnung.data.Invoice>, likeStored: Map<Int, Triple<Long, LocalDate, Long>>): List<Zeile> {
        fun count(l: List<de.chc.rechnung.data.Invoice>) = l.groupingBy { Triple(it.customerId, it.invoiceDate, cents(it.importedGrossTotal ?: 0.0)) }.eachCount().toMutableMap()
        val (without, with) = takenOver.partition { ownNumber(it.invoiceNumber, setOf("Alt ${it.invoiceDate}")) == "Alt ${it.invoiceDate}" }.let { (a, b) -> count(a) to count(b) }
        fun take(from: MutableMap<Triple<Long, LocalDate, Long>, Int>, z: Zeile): Boolean {
            val same = likeStored[z.line] ?: return false
            val left = from[same] ?: 0
            if (left > 0) from[same] = left - 1
            return left > 0
        }
        val open = rows.filter { it.problems.isEmpty() && it.duplicateOf == null }
        val (numbered, plain) = open.partition { it.values.getValue("number").isNotBlank() }
        val found = (plain.filter { take(without, it) || take(with, it) } + numbered.filter { take(without, it) }).map { it.line }.toSet()
        return rows.map { if (it.line in found) it.copy(duplicateOf = "für diesen Kunden gibt es schon eine alte Rechnung mit diesem Datum und Betrag") else it }
    }

    /** „Alt 7 (2)“ is number 7 taken over once more on purpose ([ImportedInvoices] adds the ending), so it belongs to line 7, too. */
    private fun ownNumber(stored: String?, numbered: Set<String>): String? =
        stored?.replace(Regex(" \\(\\d+\\)$"), "")?.takeIf { it in numbered } ?: stored

    private fun cents(a: Double) = Math.round(a * 100)

    private fun key(s: String) = s.trim().lowercase(Locale.GERMANY).replace(Regex("\\s+"), " ")

    private fun streetAndHouse(v: Map<String, String>): Pair<String, String> {
        val street = v.getValue("street")
        val house = v.getValue("house")
        return if (house.isNotBlank()) street to house else splitStreet(street)
    }

    // ---- apply ----

    data class Ergebnis(val created: Int, val skipped: Int, val newCustomers: Int)

    /** Stopped at a line: the lines [stored] are in, the others are not. */
    class Abgebrochen(val stored: Set<Int>, val newCustomers: Int, cause: Exception) : Exception(cause.message, cause)

    /** The preview after a stop: what is in is marked, so that the same button takes only the rest. */
    fun rest(vorschau: Vorschau, stored: Set<Int>) = vorschau.copy(rows = vorschau.rows.map { if (it.line in stored) it.copy(duplicateOf = "gerade schon übernommen") else it })

    /**
     * The customer of a line: by name, then by number. Reading and comparing all customers for every line took most of the time of a
     * long list. One that was found before is only looked up again, as it is now; for one that was not, all are read again: nobody is
     * created twice.
     */
    private class CustomersOnce(private val dao: de.chc.rechnung.data.CustomerDao) {
        private var byName = emptyMap<String, Customer>()
        private var byNumber = emptyMap<String, Customer>()
        suspend fun find(name: String): Customer? {
            val key = key(name); val number = name.trim()
            fun known() = byName[key] ?: byNumber[number]
            known()?.let { dao.getById(it.id) }?.takeIf { key(it.name) == key || it.customerNumber == number }?.let { return it }
            // Backwards: of two with the same name the first one counts.
            val all = dao.getAll().asReversed()
            byName = all.associateBy { key(it.name) }
            byNumber = all.filter { it.customerNumber != null }.associateBy { it.customerNumber!! }
            return known()
        }
        /** A new customer of this list is known at once: its name counts before the number of another one. */
        fun created(c: Customer) { byName = byName + (key(c.name) to c) }
    }

    /**
     * Saves every importable row; duplicates only when their line is in [takeDuplicates] (then as a new record,
     * never overwriting the existing one). [Abgebrochen] when a line could not be saved.
     */
    suspend fun apply(app: RechnungApp, vorschau: Vorschau, takeDuplicates: Set<Int>): Ergebnis {
        val db = app.database
        val stored = mutableSetOf<Int>()
        var skipped = 0
        var newCustomers = 0
        val customers = CustomersOnce(db.customerDao())
        for (z in vorschau.rows) {
            if (!z.importable || (z.duplicateOf != null && z.line !in takeDuplicates)) { skipped++; continue }
            val v = z.values
            var newCustomer = false
            try { when (vorschau.art) {
                Art.KUNDEN -> {
                    val (street, house) = streetAndHouse(v)
                    val number = v.getValue("number").ifBlank { null }?.takeIf { db.customerDao().getByNumber(it) == null }
                    val complete = street.isNotBlank() && v.getValue("zip").isNotBlank() && v.getValue("city").isNotBlank()
                    db.customerDao().upsert(
                        Customer(
                            name = v.getValue("name"), customerNumber = number, street = street, houseNumber = house,
                            postalCode = v.getValue("zip"), city = v.getValue("city"), email = v.getValue("email"),
                            phone = v.getValue("phone"), vatId = v.getValue("vat"), isDraft = !complete
                        )
                    )
                }
                Art.ARTIKEL -> {
                    val unit = unit(app, v.getValue("unit").ifBlank { "Stück" })
                    db.productDao().upsert(
                        Product(
                            name = v.getValue("name"), description = v.getValue("desc"), unit = unit.label, unitId = unit.id,
                            defaultUnitPriceNet = v.getValue("price").let { if (it.isBlank()) 0.0 else parseAmount(it) ?: 0.0 },
                            defaultTaxRate = parseTax(v.getValue("tax")) ?: TaxRateType.STANDARD,
                            catalogGroup = v.getValue("group")
                        )
                    )
                }
                // One line is all or nothing, a new customer included: a half invoice would count as taken over the next time.
                Art.RECHNUNGEN -> db.withTransaction {
                    val cname = v.getValue("customer")
                    val customer = customers.find(cname)
                    val customerId = customer?.id ?: Customer(name = cname.trim(), isDraft = true).let { new ->
                        db.customerDao().upsert(new).also { newCustomer = true; customers.created(new.copy(id = it)) } }
                    val date = parseDate(v.getValue("date"))!!
                    val gross = parseAmount(v.getValue("gross"))!!
                    val paid = v.getValue("paid").let { if (it.isBlank()) 0.0 else parseAmount(it) ?: 0.0 }
                    val state = when { paid <= 0.0 -> ImportedInvoices.PaidState.OPEN; paid >= gross -> ImportedInvoices.PaidState.PAID; else -> ImportedInvoices.PaidState.PARTIAL }
                    ImportedInvoices.create(
                        app, customerId, v.getValue("number"), date, gross,
                        v.getValue("terms").filter(Char::isDigit).toIntOrNull() ?: 14, state, paid, date, null
                    )
                }
            } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { throw Abgebrochen(stored, newCustomers, e) }
            stored += z.line
            if (newCustomer) newCustomers++
        }
        return Ergebnis(stored.size, skipped, newCustomers)
    }

    private suspend fun unit(app: RechnungApp, label: String): UnitEntity {
        val dao = app.database.unitDao()
        dao.findByLabel(label)?.let { return it }
        val type = when (label) {
            "Stunde", "Std.", "h", "Tag", "Monat" -> UnitType.TIME
            "m³", "l", "Ster", "Raummeter", "Festmeter", "Schüttraummeter" -> UnitType.VOLUME
            "kg", "t" -> UnitType.WEIGHT
            "m", "km" -> UnitType.LENGTH
            "m²" -> UnitType.AREA
            "pauschal" -> UnitType.FLAT
            else -> UnitType.COUNT
        }
        val sort = dao.nextSortOrder(type)
        val id = dao.upsert(UnitEntity(label = label, type = type, isCustom = true, sortOrder = sort))
        return UnitEntity(id = id, label = label, type = type, isCustom = true, sortOrder = sort)
    }
}
