package de.chc.verbund

import org.json.JSONArray
import org.json.JSONObject

/**
 * Scanner → Kontor hand-over (Verbund decision 9). The Scanner starts Kontor's signature-protected activity with
 * action [ACTION], the scan PDF as the intent's data Uri (FileProvider, FLAG_GRANT_READ_URI_PERMISSION) and this
 * payload as JSON in [EXTRA_JSON]. Every value is a suggestion: Kontor opens the matching editor/import as a draft and
 * the user confirms („Übernehmen“). Amounts are in euro as decimal strings („1234.50“) to avoid float rounding.
 * Without a trusted Kontor the Scanner falls back to the public „Teilen“ (PDF / CSV).
 */
data class ScannerHandover(
    val art: Art,
    val pages: Int = 1,
    /** Mean OCR word confidence was low: values were typed by the user, not read. */
    val handwriting: Boolean = false,
    // Invoice / receipt header (RECHNUNG_ALT = own old invoice: party = customer; BELEG = received: party = supplier).
    val party: Party? = null,
    val date: String? = null,          // ISO yyyy-MM-dd
    val number: String? = null,
    val dueDate: String? = null,
    val serviceDate: String? = null,
    val net: String? = null,
    val gross: String? = null,
    val vat: List<VatPart> = emptyList(),
    val paid: Boolean? = null,
    val lines: List<Line> = emptyList(),
    // Lists
    val customers: List<Party> = emptyList(),
    val products: List<Product> = emptyList(),
) {
    enum class Art { RECHNUNG_ALT, BELEG, KUNDEN, ARTIKEL }

    data class Party(
        val name: String, val street: String = "", val postalCode: String = "", val city: String = "",
        val phone: String = "", val email: String = "",
        /** 20.12. (M #48.2): read from a supplier's receipt for matching; [contactId] = the Kontor contact the user picked. */
        val vatId: String = "", val iban: String = "", val contactId: Long? = null,
    )
    /** One VAT rate: rate in percent („19“, „7“, „0“). */
    data class VatPart(val rate: String, val net: String? = null, val vat: String? = null, val gross: String? = null)
    data class Line(
        val description: String, val quantity: String? = null, val unit: String? = null,
        val unitPrice: String? = null, val total: String? = null, val rate: String? = null,
    )
    data class Product(val name: String, val unit: String = "", val price: String? = null)

    fun toJson(): String = JSONObject().apply {
        put("v", VERSION); put("art", art.name); put("pages", pages); put("handwriting", handwriting)
        party?.let { put("party", it.json()) }
        opt("date", date); opt("number", number); opt("dueDate", dueDate); opt("serviceDate", serviceDate)
        opt("net", net); opt("gross", gross); paid?.let { put("paid", it) }
        if (vat.isNotEmpty()) put("vat", JSONArray(vat.map { v -> JSONObject().apply { put("rate", v.rate); opt("net", v.net); opt("vat", v.vat); opt("gross", v.gross) } }))
        if (lines.isNotEmpty()) put("lines", JSONArray(lines.map { l -> JSONObject().apply {
            put("description", l.description); opt("quantity", l.quantity); opt("unit", l.unit)
            opt("unitPrice", l.unitPrice); opt("total", l.total); opt("rate", l.rate) } }))
        if (customers.isNotEmpty()) put("customers", JSONArray(customers.map { it.json() }))
        if (products.isNotEmpty()) put("products", JSONArray(products.map { p -> JSONObject().apply { put("name", p.name); put("unit", p.unit); opt("price", p.price) } }))
    }.toString()

    /**
     * Lists as CSV (semicolon, CRLF, German header) – the same file the Scanner offers via „Teilen“ and Kontor's table
     * import reads. Cells starting with = + @ get a leading apostrophe (spreadsheet formula guard). Null for documents.
     */
    fun toCsv(): String? {
        fun row(vararg c: String) = c.joinToString(";") { v ->
            val s = if (v.isNotEmpty() && v[0] in "=+@") "'$v" else v
            if (s.any { it == ';' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
        }
        val rows = when (art) {
            Art.ARTIKEL -> listOf(row("Bezeichnung", "Einheit", "Preis")) + products.map { row(it.name, it.unit, it.price?.replace('.', ',').orEmpty()) }
            Art.KUNDEN -> listOf(row("Name", "Straße", "PLZ", "Ort", "Telefon", "E-Mail")) + customers.map { row(it.name, it.street, it.postalCode, it.city, it.phone, it.email) }
            else -> return null
        }
        return rows.joinToString("\r\n", postfix = "\r\n")
    }

    companion object {
        const val VERSION = 1
        const val ACTION = "de.chc.kontor.action.SCANNER_HANDOVER"
        const val EXTRA_JSON = "de.chc.kontor.extra.SCANNER_JSON"

        private fun JSONObject.opt(k: String, v: String?) { if (!v.isNullOrBlank()) put(k, v) }
        private fun Party.json() = JSONObject().apply {
            put("name", name); put("street", street); put("postalCode", postalCode); put("city", city); put("phone", phone); put("email", email)
            if (vatId.isNotBlank()) put("vatId", vatId); if (iban.isNotBlank()) put("iban", iban); contactId?.let { put("contactId", it) }
        }
        private fun JSONObject.s(k: String): String? = if (has(k) && !isNull(k)) getString(k).takeIf { it.isNotBlank() } else null
        private fun JSONObject.party() = Party(
            optString("name"), optString("street"), optString("postalCode"), optString("city"), optString("phone"), optString("email"),
            optString("vatId"), optString("iban"), if (has("contactId") && !isNull("contactId")) getLong("contactId") else null)
        private fun <T> JSONObject.list(k: String, f: (JSONObject) -> T): List<T> =
            optJSONArray(k)?.let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } }.orEmpty()

        /** Parses a payload; null if it is not ours or from a newer, incompatible version. */
        fun fromJson(json: String?): ScannerHandover? = runCatching {
            val o = JSONObject(json ?: return null)
            if (o.optInt("v", 0) !in 1..VERSION) return null
            ScannerHandover(
                art = Art.valueOf(o.getString("art")), pages = o.optInt("pages", 1), handwriting = o.optBoolean("handwriting"),
                party = o.optJSONObject("party")?.party(),
                date = o.s("date"), number = o.s("number"), dueDate = o.s("dueDate"), serviceDate = o.s("serviceDate"),
                net = o.s("net"), gross = o.s("gross"), paid = if (o.has("paid")) o.getBoolean("paid") else null,
                vat = o.list("vat") { VatPart(it.getString("rate"), it.s("net"), it.s("vat"), it.s("gross")) },
                lines = o.list("lines") { Line(it.getString("description"), it.s("quantity"), it.s("unit"), it.s("unitPrice"), it.s("total"), it.s("rate")) },
                customers = o.list("customers") { it.party() },
                products = o.list("products") { Product(it.getString("name"), it.optString("unit"), it.s("price")) },
            )
        }.getOrNull()
    }
}
