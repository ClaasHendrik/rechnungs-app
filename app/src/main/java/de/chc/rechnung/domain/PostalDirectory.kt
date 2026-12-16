package de.chc.rechnung.domain

import android.content.Context
import java.io.InputStream
import java.text.Normalizer
import java.util.Locale

/**
 * Bundled PLZ directory for DE/AT/CH (build 722, Claas 07.12.2026, decisions D-3/D-4/D-6).
 *
 * Data: union of GeoNames (CC BY 4.0) and OpenPLZ API (DE: OpenStreetMap/ODbL, AT: Statistik Austria,
 * CH: swisstopo), built by `tools/plz/build_plz.py` into `assets/plz/{DE,AT,CH}.tsv`. A PLZ–Ort pair counts as
 * correct when either source lists it – the check must never call a correct address wrong more often than needed.
 *
 * Rules:
 *  - The PLZ format is checked elsewhere ([Validation.postalCode]); this only looks at known/unknown and PLZ↔Ort.
 *  - PLZ and Ort must fit together. When they don't (or the PLZ is not in the directory) the form asks the user to
 *    check it; the user can always answer „Meine Eingabe ist richtig“ – the app never forces a value.
 *  - The Ort is filled in only when the Ort field is empty and the PLZ has exactly one place; otherwise places are
 *    offered as suggestions.
 *  - Countries other than DE/AT/CH are not checked.
 */
object PostalDirectory {

    val COUNTRIES = setOf("DE", "AT", "CH")

    sealed interface Result {
        /** Country not covered, PLZ or Ort empty, or PLZ format wrong (other checks report that). */
        data object NotChecked : Result
        data class Match(val places: List<String>) : Result
        /** PLZ known, Ort does not fit. */
        data class Mismatch(val places: List<String>) : Result
        /** PLZ has the right format but is not in the directory. */
        data object UnknownPostalCode : Result
    }

    @Volatile private var loaded: Map<String, Map<String, List<String>>>? = null

    /** Loads the bundled data once (≈ 0.9 MB of text, a few hundred ms on a slow phone – call off the main thread first). */
    fun init(context: Context) {
        if (loaded != null) return
        synchronized(this) {
            if (loaded != null) return
            loaded = COUNTRIES.associateWith { cc ->
                runCatching { context.assets.open("plz/$cc.tsv").use { parse(it) } }.getOrDefault(emptyMap())
            }
        }
    }

    /** For tests and the desktop: load from streams. */
    fun initFrom(streams: Map<String, InputStream>) {
        synchronized(this) { loaded = streams.mapValues { (_, s) -> s.use { parse(it) } } }
    }

    val isLoaded: Boolean get() = loaded != null

    private fun parse(input: InputStream): Map<String, List<String>> {
        val map = HashMap<String, List<String>>(12000)
        input.bufferedReader(Charsets.UTF_8).forEachLine { line ->
            val tab = line.indexOf('\t')
            if (tab > 0) map[line.substring(0, tab)] = line.substring(tab + 1).split('|').filter { it.isNotBlank() }
        }
        return map
    }

    /** ISO code for a country as stored on customers ("Deutschland", "DE", …). */
    fun isoOf(country: String): String = Validation.country(country).isoCode

    /** Places for a PLZ, or null when the country is not covered / data not loaded / PLZ unknown. */
    fun places(country: String, postalCode: String): List<String>? {
        val cc = isoOf(country)
        if (cc !in COUNTRIES) return null
        return loaded?.get(cc)?.get(postalCode.trim())
    }

    fun check(country: String, postalCode: String, city: String): Result {
        val cc = isoOf(country)
        val plz = postalCode.trim()
        val data = loaded?.get(cc)
        if (cc !in COUNTRIES || data.isNullOrEmpty() || plz.isEmpty() || city.isBlank()) return Result.NotChecked
        if (Validation.postalCode(plz, country) != null) return Result.NotChecked
        val places = data[plz] ?: return Result.UnknownPostalCode
        // Large-customer PLZ without a usable place name in the sources: known, any Ort is accepted.
        if (places.isEmpty()) return Result.Match(places)
        return if (places.any { fits(city, it) }) Result.Match(places) else Result.Mismatch(places)
    }

    /**
     * Lenient comparison: case, umlauts/ß, accents, punctuation, "St."/"Sankt" and a leading "Stadt"/"Markt" don't
     * matter, and one name may continue the other ("Frankfurt" ↔ "Frankfurt am Main", "Hamburg-Bergedorf" ↔ "Hamburg").
     */
    fun fits(typed: String, known: String): Boolean {
        val t = normalize(typed)
        val k = normalize(known)
        if (t.isEmpty() || k.isEmpty()) return false
        return t == k || t.startsWith("$k ") || k.startsWith("$t ")
    }

    fun normalize(s: String): String {
        var x = s.lowercase(Locale.GERMAN)
            .replace("ß", "ss").replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
        x = Normalizer.normalize(x, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val words = x.replace(Regex("[^a-z0-9]+"), " ").trim().split(' ').filter { it.isNotEmpty() }
            .map { if (it == "st") "sankt" else it }
            .toMutableList()
        while (words.size > 1 && words.first() in LEADING) words.removeAt(0)
        return words.joinToString(" ")
    }

    private val LEADING = setOf("stadt", "markt", "gemeinde", "hansestadt", "flecken")

    /** Key stored when the user confirms an address the directory does not know ("Meine Eingabe ist richtig"). */
    fun confirmationKey(country: String, postalCode: String, city: String): String =
        "${isoOf(country)}|${postalCode.trim()}|${normalize(city)}"

    /** The suggestion to fill in automatically: only when the Ort is empty and the PLZ has exactly one place. */
    fun autoFill(country: String, postalCode: String, currentCity: String): String? {
        if (currentCity.isNotBlank()) return null
        if (Validation.postalCode(postalCode, country) != null) return null
        return places(country, postalCode)?.singleOrNull()
    }

    /** Places offered as buttons (at most [max]; the directory may list many Ortsteile for one PLZ). */
    fun suggestions(country: String, postalCode: String, max: Int = 6): List<String> =
        places(country, postalCode).orEmpty().take(max)

    /** User-facing message for a failed check, or null when nothing needs attention. */
    fun message(result: Result, postalCode: String): String? = when (result) {
        is Result.Mismatch -> "PLZ ${postalCode.trim()} gehört laut Verzeichnis zu: " +
            result.places.take(3).joinToString(", ") + (if (result.places.size > 3) " …" else "") + ". Bitte prüfen."
        Result.UnknownPostalCode -> "PLZ ${postalCode.trim()} steht nicht im PLZ-Verzeichnis. Bitte prüfen."
        else -> null
    }
}
