package de.chc.rechnung.domain

import java.math.BigInteger

/**
 * Input checks (D20). Hard rules return an error text (the form cannot be
 * saved); soft checks (warnings) can be saved anyway. Texts are plain German
 * and say what is expected.
 */
object Validation {

    /** Countries offered in the selection list; PLZ, phone prefix and IBAN rules follow it. */
    data class Country(val name: String, val isoCode: String, val phonePrefix: String, val postalRule: Regex?, val postalExample: String)

    val countries = listOf(
        Country("Deutschland", "DE", "+49", Regex("""\d{5}"""), "5 Ziffern, z. B. 67471"),
        Country("Österreich", "AT", "+43", Regex("""\d{4}"""), "4 Ziffern, z. B. 1010"),
        Country("Schweiz", "CH", "+41", Regex("""\d{4}"""), "4 Ziffern, z. B. 8001"),
        Country("Frankreich", "FR", "+33", Regex("""\d{5}"""), "5 Ziffern, z. B. 67000"),
        Country("Luxemburg", "LU", "+352", Regex("""(L-)?\d{4}"""), "4 Ziffern, z. B. 1009"),
        Country("Belgien", "BE", "+32", Regex("""\d{4}"""), "4 Ziffern, z. B. 1000"),
        Country("Niederlande", "NL", "+31", Regex("""\d{4} ?[A-Z]{2}"""), "z. B. 1234 AB"),
        Country("Dänemark", "DK", "+45", Regex("""\d{4}"""), "4 Ziffern, z. B. 1050"),
        Country("Polen", "PL", "+48", Regex("""\d{2}-\d{3}"""), "z. B. 00-950"),
        Country("Tschechien", "CZ", "+420", Regex("""\d{3} ?\d{2}"""), "z. B. 110 00"),
        Country("Italien", "IT", "+39", Regex("""\d{5}"""), "5 Ziffern, z. B. 00184"),
        Country("Anderes Land", "", "", null, "")
    )

    fun country(name: String): Country = countries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        ?: countries.firstOrNull { it.isoCode.equals(name.trim(), ignoreCase = true) && it.isoCode.isNotEmpty() }
        ?: countries.last()

    // ---------------------------------------------------------------- hard rules

    /** PLZ by country. Blank is allowed here (old customers without PLZ get a warning instead, see [postalCodeWarning]). */
    fun postalCode(code: String, countryName: String): String? {
        val c = code.trim()
        if (c.isEmpty()) return null
        val country = country(countryName)
        val rule = country.postalRule ?: return null
        return if (rule.matches(c.uppercase())) null else "PLZ ${country.postalExample}"
    }

    fun postalCodeWarning(code: String): String? = if (code.isBlank()) "PLZ fehlt – bitte nachtragen, wenn bekannt." else null

    fun customerNumber(n: String): String? = when {
        n.isEmpty() -> null
        !n.all { it.isDigit() } -> "Nur Ziffern, z. B. 10044"
        n.length > CustomerNumbers.MAX_LENGTH -> "Höchstens ${CustomerNumbers.MAX_LENGTH} Ziffern"
        else -> null
    }

    /** IBAN with check digits (ISO 13616, mod 97). Blank allowed. */
    fun iban(raw: String): String? {
        val iban = raw.replace(" ", "").uppercase()
        if (iban.isEmpty()) return null
        if (!Regex("""[A-Z]{2}\d{2}[A-Z0-9]{10,30}""").matches(iban)) return "IBAN: 2 Buchstaben + Ziffern, z. B. DE02 1203 0000 0000 2020 51"
        if (iban.startsWith("DE") && iban.length != 22) return "Deutsche IBAN hat 22 Zeichen (DE + 20 Ziffern)"
        val rearranged = iban.substring(4) + iban.substring(0, 4)
        val digits = rearranged.map { if (it.isLetter()) (it - 'A' + 10).toString() else it.toString() }.joinToString("")
        return if (BigInteger(digits).mod(BigInteger.valueOf(97)) == BigInteger.ONE) null else "IBAN-Prüfziffer stimmt nicht – bitte Tippfehler prüfen"
    }

    fun bic(raw: String): String? {
        val bic = raw.replace(" ", "").uppercase()
        if (bic.isEmpty()) return null
        return if (Regex("""[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?""").matches(bic)) null else "BIC hat 8 oder 11 Zeichen, z. B. GENODE61NS1"
    }

    /** German Steuernummer: 10–13 digits, separators "/" or spaces allowed. */
    fun taxNumber(raw: String): String? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        if (!Regex("""[\d/ ]+""").matches(t)) return "Steuernummer: nur Ziffern und /, z. B. 12/345/67890"
        val digits = t.count { it.isDigit() }
        return if (digits in 10..13) null else "Steuernummer hat 10 bis 13 Ziffern, z. B. 12/345/67890"
    }

    /** USt-IdNr.: for Germany "DE" + 9 digits; other EU countries: 2 letters + 2–13 characters. */
    fun vatId(raw: String): String? {
        val v = raw.replace(" ", "").uppercase()
        if (v.isEmpty()) return null
        if (v.startsWith("DE")) return if (Regex("""DE\d{9}""").matches(v)) null else "Deutsche USt-IdNr.: DE + 9 Ziffern, z. B. DE123456789"
        return if (Regex("""[A-Z]{2}[A-Z0-9]{2,13}""").matches(v)) null else "USt-IdNr.: Länderkürzel + Nummer, z. B. ATU12345678"
    }

    // ---------------------------------------------------------------- soft warnings

    fun emailWarning(raw: String): String? {
        val e = raw.trim()
        if (e.isEmpty()) return null
        return if (Regex("""[^@\s]+@[^@\s]+\.[^@\s]{2,}""").matches(e)) null else "E-Mail-Adresse sieht unvollständig aus"
    }

    fun phoneWarning(raw: String): String? {
        val p = raw.trim()
        if (p.isEmpty()) return null
        return if (p.count { it.isDigit() } in 6..15 && Regex("""[+\d][\d /()-]*""").matches(p)) null else "Telefonnummer sieht unvollständig aus"
    }

    // ---------------------------------------------------------------- phone format (D37)

    /**
     * Stores a phone number in international form: "0123 456789" → "+49 123 456789"
     * (prefix from the country), "0043 …" → "+43 …". Numbers already starting
     * with "+" and anything unclear stay as typed.
     */
    fun internationalPhone(raw: String, countryName: String): String {
        val p = raw.trim().replace(Regex("""\s+"""), " ")
        if (p.isEmpty() || p.startsWith("+")) return p
        if (p.startsWith("00")) return "+" + p.removePrefix("00").trimStart()
        val prefix = country(countryName).phonePrefix
        if (p.startsWith("0") && prefix.isNotEmpty()) return "$prefix " + p.removePrefix("0").trimStart()
        return p
    }
}
