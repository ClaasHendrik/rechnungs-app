package de.chc.rechnung.domain

/** Street / house number helpers (separate fields since 0.6.1). */
object Address {

    // "Hauptstraße 1", "Am Hang 12a", "Weg 3 - 5", "Str. 7/1", "Ring 4 b"
    private val trailingNumber = Regex("""^(.*?\S)\s+(\d+\s?[a-zA-Z]?(?:\s?[-/]\s?\d+\s?[a-zA-Z]?)?)$""")

    /** Splits "Hauptstraße 1a" into ("Hauptstraße", "1a"); without a recognisable number: (text, ""). */
    fun split(combined: String): Pair<String, String> {
        val t = combined.trim()
        val m = trailingNumber.matchEntire(t) ?: return t to ""
        return m.groupValues[1].trim().trimEnd(',') to m.groupValues[2].replace(" ", "")
    }

    /** "Hauptstraße 1" for printing; either part may be empty. */
    fun streetLine(street: String, houseNumber: String): String = "${street.trim()} ${houseNumber.trim()}".trim()
}
