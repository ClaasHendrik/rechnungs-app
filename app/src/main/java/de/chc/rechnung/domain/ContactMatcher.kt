package de.chc.rechnung.domain

import java.text.Normalizer

/**
 * Finds the customers/suppliers a scanned (or e-invoice) name and address most likely belong to (M #48.2, Claas
 * 20.12.2026: "as many data fields as we can sensibly compare, both in terms of speed and … data needed"). It compares
 * only what Kontor already stores – tax id (USt-IdNr./Steuernummer), IBAN, e-mail, phone, name + PLZ, street – with no
 * extra data files. Linear over all contacts with cheap string work: a few thousand contacts take milliseconds.
 *
 * It only suggests (best 1–3 with plain reasons); taking anything over is the user's decision (generosity rule: rather
 * one suggestion too many than a missed one, but never anything automatic).
 */
object ContactMatcher {
    data class Address(val street: String = "", val houseNumber: String = "", val postalCode: String = "", val city: String = "")
    data class Contact(
        val id: Long, val number: String = "", val name: String, val address: Address = Address(),
        val phone: String = "", val email: String = "", val vatId: String = "", val iban: String = "",
        val isCustomer: Boolean = true, val isSupplier: Boolean = false,
        /** Further addresses (schema 43 customer_addresses); compared like the main one. */
        val more: List<Address> = emptyList(),
    )
    data class Query(
        val name: String = "", val address: Address = Address(), val phone: String = "", val email: String = "",
        val vatId: String = "", val iban: String = "",
        /** CUSTOMER · SUPPLIER · "" – the expected role only breaks ties, it never hides a contact. */
        val role: String = "",
    )
    data class Hit(val contact: Contact, val score: Int, val reasons: List<String>)

    const val MIN_SCORE = 50

    fun match(q: Query, contacts: List<Contact>, max: Int = 3): List<Hit> {
        val nq = Prepared(q)
        if (nq.empty) return emptyList()
        return contacts.mapNotNull { c -> score(nq, c) }
            .sortedWith(compareByDescending<Hit> { it.score }.thenByDescending { roleFits(q.role, it.contact) }.thenBy { it.contact.name.lowercase() })
            .take(max)
    }

    private fun roleFits(role: String, c: Contact) = when (role) { "CUSTOMER" -> c.isCustomer; "SUPPLIER" -> c.isSupplier; else -> true }

    private class Prepared(q: Query) {
        val vat = taxId(q.vatId); val iban = iban(q.iban); val email = q.email.trim().lowercase()
        val phone = phone(q.phone); val name = name(q.name); val plz = q.address.postalCode.filter(Char::isDigit)
        val street = street(q.address.street, q.address.houseNumber)
        val empty = vat.isEmpty() && iban.isEmpty() && email.isEmpty() && phone.isEmpty() && name.isEmpty()
    }

    private fun score(q: Prepared, c: Contact): Hit? {
        val signals = ArrayList<Pair<Int, String>>()
        if (q.vat.isNotEmpty() && q.vat == taxId(c.vatId)) signals += 100 to "USt-IdNr./Steuernummer stimmt überein"
        if (q.iban.isNotEmpty() && q.iban == iban(c.iban)) signals += 100 to "IBAN stimmt überein"
        if (q.email.isNotEmpty() && q.email == c.email.trim().lowercase()) signals += 85 to "E-Mail stimmt überein"
        if (q.phone.isNotEmpty() && q.phone == phone(c.phone)) signals += 75 to "Telefon stimmt überein"
        val sim = if (q.name.isEmpty()) 0.0 else similarity(q.name, name(c.name))
        val addresses = listOf(c.address) + c.more
        val samePlz = q.plz.length >= 4 && addresses.any { it.postalCode.filter(Char::isDigit) == q.plz }
        val sameStreet = samePlz && q.street.isNotEmpty() && addresses.any { it.postalCode.filter(Char::isDigit) == q.plz && street(it.street, it.houseNumber) == q.street }
        when {
            sameStreet && sim >= 0.5 -> signals += (70 + (25 * sim).toInt()) to "Gleiche Anschrift, ähnlicher Name"
            samePlz && sim >= 0.75 -> signals += (55 + (30 * sim).toInt()) to "Name ähnlich, gleiche PLZ"
            sameStreet -> signals += 55 to "Gleiche Anschrift"
            sim >= 0.92 -> signals += (40 + (15 * sim).toInt()) to "Name fast gleich"
        }
        if (signals.isEmpty()) return null
        val best = signals.maxOf { it.first }
        val total = minOf(100, best + 5 * (signals.size - 1))
        if (total < MIN_SCORE) return null
        return Hit(c, total, signals.sortedByDescending { it.first }.map { it.second })
    }

    // ---- normalising -------------------------------------------------------------------------------------------------
    /** „DE 123 456 789“, „de123456789“ → „DE123456789“; a Steuernummer keeps only its digits. */
    fun taxId(s: String): String {
        val a = s.uppercase().filter(Char::isLetterOrDigit)
        return if (a.length < 8) "" else a
    }
    fun iban(s: String): String = s.uppercase().filter(Char::isLetterOrDigit).takeIf { it.length >= 15 }.orEmpty()
    /** Digits only, +49 / 0049 → 0; shorter than 6 digits counts as none. */
    fun phone(s: String): String {
        var d = s.filter(Char::isDigit)
        if (s.trim().startsWith("+")) d = if (d.startsWith("49")) "0" + d.drop(2) else "00$d"
        else if (d.startsWith("0049")) d = "0" + d.drop(4)
        return if (d.length < 6) "" else d
    }

    private val LEGAL = setOf("gmbh", "mbh", "ug", "haftungsbeschrankt", "ag", "kg", "ohg", "gbr", "ek", "ev", "inh", "inhaber",
        "co", "und", "firma", "fa", "e", "k", "v", "herr", "frau", "familie")

    /** Lower case, umlauts/accents folded, legal forms and filler words dropped, tokens sorted. */
    fun name(s: String): String = fold(s).split(' ').filter { it.isNotEmpty() && it !in LEGAL }.sorted().joinToString(" ")

    fun street(s: String, no: String): String {
        // „Hauptstraße 5“, „Hauptstr. 5“, „Haupt-Straße 5“ → „hauptstr5“
        return fold("$s $no").replace(Regex("""strasse\b"""), "str").replace(" ", "")
    }

    private fun fold(s: String): String {
        val t = s.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        return Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "")
            .replace(Regex("""[^a-z0-9]+"""), " ").trim()
    }

    /** 0–1: the better of edit-distance ratio (typos) and token overlap (word order, missing words). */
    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val lev = 1.0 - levenshtein(a, b).toDouble() / maxOf(a.length, b.length)
        val ta = a.split(' ').toSet(); val tb = b.split(' ').toSet()
        val dice = 2.0 * ta.intersect(tb).size / (ta.size + tb.size)
        return maxOf(lev, dice)
    }

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }
}
