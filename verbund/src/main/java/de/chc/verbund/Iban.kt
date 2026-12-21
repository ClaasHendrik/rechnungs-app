package de.chc.verbund

import java.math.BigInteger

/**
 * IBAN help for the extra apps (Claas 20.12.2026): grouping in fours and a calm check once the IBAN looks complete.
 * Never blocks saving – it only explains. Kontor's own editor uses `Validation.iban` with the same rules.
 */
object Iban {
    fun compact(s: String) = s.uppercase().filter(Char::isLetterOrDigit)
    fun grouped(s: String) = compact(s).chunked(4).joinToString(" ")

    /** Typing keeps the text as typed (the cursor must not jump); a paste (several characters at once) is grouped. */
    fun onType(old: String, new: String): String = if (compact(new).length - compact(old).length >= 5) grouped(new) else new

    fun valid(s: String): Boolean {
        val c = compact(s)
        if (!Regex("[A-Z]{2}\\d{2}[A-Z0-9]{10,30}").matches(c) || (c.startsWith("DE") && c.length != 22)) return false
        val digits = (c.substring(4) + c.substring(0, 4)).map { if (it.isLetter()) (it - 'A' + 10).toString() else it.toString() }.joinToString("")
        return BigInteger(digits).mod(BigInteger.valueOf(97)) == BigInteger.ONE
    }

    /** null while typing; once long enough a short German sentence. */
    fun feedback(s: String): String? {
        val c = compact(s)
        if (c.length < (if (c.startsWith("DE")) 22 else 15)) return null
        return if (valid(c)) "Die IBAN sieht richtig aus." else "Die Prüfziffer stimmt nicht – bitte auf Tippfehler prüfen. Speichern geht trotzdem."
    }
}
