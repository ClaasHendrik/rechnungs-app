package de.chc.rechnung.domain

import de.chc.rechnung.data.Customer
import java.io.ByteArrayOutputStream

/**
 * Contacts exchange with Google Contacts, Outlook and Apple via vCard (.vcf),
 * the one format all three import and export. Only contact data travels —
 * name, address, phone, e-mail. Billing data, tax status and notes stay in the app.
 */
object VCard {

    data class Contact(
        val name: String,
        val street: String = "",
        val postalCode: String = "",
        val city: String = "",
        val country: String = "",
        val email: String = "",
        val phone: String = ""
    )

    private val companyHints = listOf(
        "gmbh", " ug", " kg", " ag", " ohg", " gbr", "e.k.", "e. k.", "e.v.", "e. v.", "firma", "betrieb", "verwaltung",
        "gemeinde", "stadt ", "hotel", "gasthaus", "restaurant", "bäckerei", "hof "
    )

    fun looksLikeCompany(name: String): Boolean {
        val n = " ${name.lowercase()} "
        return companyHints.any { n.contains(it) }
    }

    // ------------------------------------------------------------ export

    /** vCard 3.0, UTF-8, CRLF line ends, long lines folded. */
    fun export(customers: List<Customer>): String = buildString {
        for (c in customers) {
            val name = c.name.trim()
            if (name.isEmpty()) continue
            line("BEGIN:VCARD")
            line("VERSION:3.0")
            if (looksLikeCompany(name)) {
                line("N:;;;;")
                line("FN:${esc(name)}")
                line("ORG:${esc(name)}")
            } else {
                val parts = name.split(Regex("\\s+"))
                val family = if (parts.size > 1) parts.last() else name
                val given = if (parts.size > 1) parts.dropLast(1).joinToString(" ") else ""
                line("N:${esc(family)};${esc(given)};;;")
                line("FN:${esc(name)}")
            }
            if (c.phone.isNotBlank()) line("TEL;TYPE=VOICE:${esc(c.phone.trim())}")
            if (c.email.isNotBlank()) line("EMAIL;TYPE=INTERNET:${esc(c.email.trim())}")
            if (listOf(c.street, c.postalCode, c.city).any { it.isNotBlank() }) {
                line("ADR;TYPE=HOME:;;${esc(c.streetLine)};${esc(c.city.trim())};;${esc(c.postalCode.trim())};${esc(c.country.trim())}")
            }
            line("END:VCARD")
        }
    }

    private fun StringBuilder.line(text: String) {
        // Fold at 75 characters: continuation lines start with a space.
        var rest = text
        var first = true
        while (rest.length > 75) {
            append(if (first) "" else " ").append(rest.substring(0, if (first) 75 else 74)).append("\r\n")
            rest = rest.substring(if (first) 75 else 74)
            first = false
        }
        append(if (first) "" else " ").append(rest).append("\r\n")
    }

    private fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")

    // ------------------------------------------------------------ import

    /**
     * Reads vCard 2.1 / 3.0 / 4.0 as written by Android, Google, Outlook and
     * Apple: folded lines, item groups ("item1.EMAIL"), QUOTED-PRINTABLE
     * (Android exports umlauts like that) and CHARSET parameters.
     */
    fun parse(text: String): List<Contact> {
        val lines = unfold(text.removePrefix("\uFEFF"))
        val result = mutableListOf<Contact>()
        var props: MutableList<Pair<String, String>>? = null
        for (raw in lines) {
            val l = raw.trimEnd()
            if (l.isEmpty()) continue
            val upper = l.uppercase()
            when {
                upper == "BEGIN:VCARD" -> props = mutableListOf()
                upper == "END:VCARD" -> {
                    props?.let { toContact(it)?.let(result::add) }
                    props = null
                }
                props != null -> {
                    val colon = indexOfUnquotedColon(l)
                    if (colon > 0) props.add(l.substring(0, colon) to l.substring(colon + 1))
                }
            }
        }
        return result
    }

    private fun unfold(text: String): List<String> {
        val physical = text.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        val out = mutableListOf<String>()
        for (line in physical) {
            val last = out.lastOrNull()
            when {
                (line.startsWith(" ") || line.startsWith("\t")) && last != null -> out[out.size - 1] = last + line.substring(1)
                // vCard 2.1 quoted-printable soft line break: "=" at the end continues on the next line
                last != null && last.endsWith("=") && isQuotedPrintable(last) -> out[out.size - 1] = last.dropLast(1) + line
                else -> out.add(line)
            }
        }
        return out
    }

    private fun isQuotedPrintable(line: String): Boolean {
        val colon = indexOfUnquotedColon(line)
        return colon > 0 && line.substring(0, colon).uppercase().contains("QUOTED-PRINTABLE")
    }

    private fun indexOfUnquotedColon(line: String): Int {
        var quoted = false
        line.forEachIndexed { i, ch ->
            if (ch == '"') quoted = !quoted
            if (ch == ':' && !quoted) return i
        }
        return -1
    }

    private fun toContact(props: List<Pair<String, String>>): Contact? {
        fun decoded(key: String): List<Pair<String, String>> = props.mapNotNull { (left, value) ->
            val parts = left.split(';')
            val name = parts.first().substringAfterLast('.').uppercase()
            if (name != key) return@mapNotNull null
            val params = parts.drop(1).joinToString(";").uppercase()
            val qp = params.contains("QUOTED-PRINTABLE")
            val charset = Regex("CHARSET=([A-Z0-9_-]+)").find(params)?.groupValues?.get(1) ?: "UTF-8"
            params to (if (qp) decodeQp(value, charset) else value)
        }
        val fn = decoded("FN").firstOrNull()?.second?.let(::unesc)?.trim().orEmpty()
        val n = decoded("N").firstOrNull()?.second?.let { splitComponents(it) }
        val org = decoded("ORG").firstOrNull()?.second?.let { splitComponents(it).firstOrNull() }?.trim().orEmpty()
        val nameFromN = n?.let { c -> listOf(c.getOrNull(3), c.getOrNull(1), c.getOrNull(2), c.getOrNull(0), c.getOrNull(4)).filter { !it.isNullOrBlank() }.joinToString(" ") }.orEmpty()
        val name = fn.ifBlank { nameFromN }.ifBlank { org }
        if (name.isBlank()) return null

        val phones = decoded("TEL")
        val phone = (phones.firstOrNull { it.first.contains("CELL") } ?: phones.firstOrNull())?.second?.let(::unesc)?.removePrefix("tel:")?.trim().orEmpty()
        val email = decoded("EMAIL").firstOrNull()?.second?.let(::unesc)?.trim().orEmpty()
        val adr = decoded("ADR").firstOrNull()?.second?.let { splitComponents(it) }
        return Contact(
            name = name,
            street = adr?.getOrNull(2)?.replace("\n", ", ")?.trim().orEmpty(),
            city = adr?.getOrNull(3)?.trim().orEmpty(),
            postalCode = adr?.getOrNull(5)?.trim().orEmpty(),
            country = adr?.getOrNull(6)?.trim().orEmpty(),
            email = email,
            phone = phone
        )
    }

    /** Splits "a;b\;c;d" into components and unescapes each. */
    private fun splitComponents(value: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) { cur.append(ch).append(value[i + 1]); i += 2; continue }
            if (ch == ';') { out.add(unesc(cur.toString())); cur.clear() } else cur.append(ch)
            i++
        }
        out.add(unesc(cur.toString()))
        return out
    }

    private fun unesc(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '\\' && i + 1 < s.length) {
                when (val next = s[i + 1]) {
                    'n', 'N' -> sb.append('\n')
                    else -> sb.append(next)
                }
                i += 2
            } else { sb.append(ch); i++ }
        }
        return sb.toString()
    }

    private fun decodeQp(value: String, charset: String): String {
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '=' && i + 2 < value.length) {
                val b = value.substring(i + 1, i + 3).toIntOrNull(16)
                if (b != null) { out.write(b); i += 3; continue }
            }
            out.write(ch.code and 0xFF)
            i++
        }
        return runCatching { String(out.toByteArray(), charset(charset)) }.getOrElse { String(out.toByteArray(), Charsets.UTF_8) }
    }

    // ------------------------------------------------------------ duplicates

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9äöüß@.]"), "")
    /** Phone number reduced to comparable digits: "+49 6328 123", "0049…" and "06328 123" become the same. */
    private fun digits(s: String): String {
        var d = s.filter { it.isDigit() || it == '+' }
        if (d.startsWith("+49")) d = "0" + d.removePrefix("+49")
        if (d.startsWith("0049")) d = "0" + d.removePrefix("0049")
        return d.filter { it.isDigit() }.trimStart('0').takeLast(9)
    }

    /** True if [contact] probably already exists among [customers] (same name, e-mail or phone). */
    fun isDuplicate(contact: Contact, customers: List<Customer>): Boolean = customers.any { c ->
        (norm(c.name).isNotEmpty() && norm(c.name) == norm(contact.name)) ||
            (contact.email.isNotBlank() && c.email.isNotBlank() && c.email.trim().equals(contact.email.trim(), ignoreCase = true)) ||
            (digits(contact.phone).length >= 6 && digits(c.phone) == digits(contact.phone))
    }

    fun toCustomer(contact: Contact): Customer = Customer(
        name = contact.name.trim(),
        street = Address.split(contact.street).first,
        houseNumber = Address.split(contact.street).second,
        postalCode = contact.postalCode,
        city = contact.city,
        country = contact.country.ifBlank { "Deutschland" },
        email = contact.email,
        phone = contact.phone
    )
}
