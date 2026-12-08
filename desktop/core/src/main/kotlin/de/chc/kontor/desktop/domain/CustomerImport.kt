package de.chc.kontor.desktop.domain

import de.chc.kontor.desktop.changes.CustomerForm
import de.chc.kontor.desktop.changes.blockers
import de.chc.rechnung.data.Customer
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Verwaltung: customers from a CSV file (Excel, old program, our own „Kundenliste“). Step 1 [preview] reads and checks
 * every row with the tablet's customer rules; step 2 (the screen) creates the chosen rows as new customers on the PC –
 * they reach the tablet as a change file like any other new customer. Customer numbers are never taken over: the
 * tablet assigns them (one numbering, no clashes).
 */
object CustomerImport {

    /** Column → form field. Header names are matched loosely (case, spaces, punctuation ignored). */
    private val HEADERS: Map<String, String> = mapOf(
        "name" to "name", "kunde" to "name", "kundenname" to "name", "firma" to "name", "nameoderfirma" to "name",
        "strasse" to "street", "str" to "street", "adresse" to "street",
        "hausnummer" to "houseNumber", "hausnr" to "houseNumber", "nr" to "houseNumber",
        "plz" to "postalCode", "postleitzahl" to "postalCode",
        "ort" to "city", "stadt" to "city", "wohnort" to "city",
        "land" to "country",
        "email" to "email", "mail" to "email",
        "telefon" to "phone", "tel" to "phone", "telefonnummer" to "phone", "handy" to "phone", "mobil" to "phone",
        "ustidnr" to "vatId", "ustid" to "vatId", "umsatzsteueridnr" to "vatId",
        "leitwegid" to "buyerReference", "referenz" to "buyerReference",
        "notiz" to "notes", "notizen" to "notes", "bemerkung" to "notes", "anmerkung" to "notes",
        "kundennummer" to "customerNumber", "kdnr" to "customerNumber",
    )

    data class Row(
        /** 1-based line in the file (header = 1). */
        val line: Int,
        val form: CustomerForm,
        /** Must be fixed before the row can be taken (name missing, PLZ wrong, PLZ↔Ort does not fit). */
        val blockers: List<String>,
        /** Taken as a draft because these are missing. */
        val missing: List<String>,
        val hints: List<String>,
        /** Existing customers this row probably duplicates (with reason). */
        val duplicates: List<String>,
        /** Customer number in the file – shown, never taken over. */
        val oldNumber: String,
    ) {
        val importable: Boolean get() = blockers.isEmpty()
        val asDraft: Boolean get() = missing.isNotEmpty()
    }

    class Preview(val rows: List<Row>, val unknownColumns: List<String>, val separator: Char, val charset: String) {
        val importable: Int get() = rows.count { it.importable }
    }

    class NotReadable(msg: String) : Exception(msg)

    /** UTF-8 (with or without BOM), else Windows-1252 (Excel's „CSV (Trennzeichen-getrennt)“ on German Windows). */
    fun decode(bytes: ByteArray): Pair<String, String> {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8) to "UTF-8"
        return try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString() to "UTF-8"
        } catch (e: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252")) to "Windows-1252"
        }
    }

    /** RFC 4180 with [sep]; quotes may contain separators and line breaks. */
    fun parse(text: String, sep: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>(); val cell = StringBuilder(); var quoted = false; var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                quoted && ch == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                ch == '"' && (quoted || cell.isEmpty()) -> quoted = !quoted
                !quoted && ch == sep -> { row += cell.toString(); cell.clear() }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row += cell.toString(); cell.clear(); if (row.any { it.isNotBlank() }) rows += row; row = mutableListOf()
                }
                else -> cell.append(ch)
            }
            i++
        }
        row += cell.toString(); if (row.any { it.isNotBlank() }) rows += row
        return rows
    }

    private fun key(h: String) = h.lowercase().replace("ß", "ss").replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
        .filter { it.isLetterOrDigit() }

    fun preview(bytes: ByteArray, existing: List<Customer>): Preview {
        val (text, charset) = decode(bytes)
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: throw NotReadable("Die Datei ist leer.")
        val sep = listOf(';', ',', '\t').maxBy { c -> firstLine.count { it == c } }
        val rows = parse(text, sep)
        val header = rows.first().map { key(it) }
        val columns = header.map { HEADERS[it] }
        if ("name" !in columns) throw NotReadable("In der ersten Zeile fehlt eine Spalte „Name“ (oder „Firma“/„Kunde“). Bitte die Spaltenüberschriften prüfen.")
        val unknown = rows.first().filterIndexed { i, h -> columns[i] == null && h.isNotBlank() }
        val seen = mutableListOf<Customer>()
        val out = rows.drop(1).mapIndexed { n, cells ->
            fun v(field: String) = columns.indexOf(field).takeIf { it >= 0 }?.let { cells.getOrNull(it)?.trim() }.orEmpty()
            var street = v("street"); var house = v("houseNumber")
            if (house.isEmpty() && street.isNotEmpty()) {   // "Waldweg 3" in one column
                Regex("""^(.*\D)\s+(\d+\s*[a-zA-Z]?(?:\s*[-/]\s*\d+\s*[a-zA-Z]?)?)$""").matchEntire(street)?.let { m -> street = m.groupValues[1].trim(); house = m.groupValues[2].trim() }
            }
            val form = CustomerForm(name = v("name"), street = street, houseNumber = house, postalCode = v("postalCode"), city = v("city"),
                country = v("country").ifBlank { "Deutschland" }, email = v("email"), phone = v("phone"), vatId = v("vatId"),
                buyerReference = v("buyerReference"), notes = v("notes"))
            val asCustomer = Customer(id = -(n + 1L), name = form.name, street = form.street, houseNumber = form.houseNumber,
                postalCode = form.postalCode, city = form.city, email = form.email, phone = form.phone)
            val dup = Duplicates.matches(asCustomer, existing).map { (c, r) -> c.name + (c.customerNumber?.let { " ($it)" } ?: "") + ": " + r } +
                Duplicates.matches(asCustomer, seen).map { (c, r) -> "Zeile ${-c.id + 1} in dieser Datei: $r" }
            seen += asCustomer
            Row(line = n + 2, form = form, blockers = form.blockers(), missing = form.missing(),
                hints = listOfNotNull(de.chc.rechnung.domain.Validation.emailWarning(form.email), de.chc.rechnung.domain.Validation.phoneWarning(form.phone),
                    de.chc.rechnung.domain.Validation.vatId(form.vatId)),
                duplicates = dup, oldNumber = v("customerNumber"))
        }
        return Preview(out, unknown, sep, charset)
    }
}
