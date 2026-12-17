package de.chc.rechnung.pakete

import java.text.Normalizer

/**
 * C22: the user types their trade in their own words („Malermeister“, „mache Elektrik“, „Fliesn“) and gets the
 * best 1–3 packages. Works offline, against each package's [Branchenpaket.keywords] and name. The typed text is
 * not stored anywhere (C22: typed text not kept).
 *
 * Score per package = best match over all typed words × keywords:
 *  - 1.0  exact word
 *  - 0.9  one contains the other (compound words: „Malermeister“ ⊃ „maler“), keyword at least 4 letters
 *  - 0.6–0.85 small typo (edit distance ≤ 1 for words up to 6 letters, ≤ 2 for longer ones)
 * Packages below [MIN_SCORE] are not suggested.
 */
object PaketSuche {
    const val MIN_SCORE = 0.6

    data class Treffer(val paket: Branchenpaket, val score: Double)

    fun suggest(text: String, packages: List<Branchenpaket> = PaketKatalog.ALL, max: Int = 3): List<Treffer> {
        val words = words(text)
        if (words.isEmpty()) return emptyList()
        return packages.map { p -> Treffer(p, score(words, p)) }
            .filter { it.score >= MIN_SCORE }
            .sortedByDescending { it.score }
            .take(max)
    }

    private fun score(words: List<String>, p: Branchenpaket): Double {
        val keys = (p.keywords + words(p.name)).map { normalize(it) }.filter { it.length >= 3 }.distinct()
        var best = 0.0
        // Two-word keywords („gas wasser“) match against the whole typed text as well.
        val whole = words.joinToString(" ")
        for (k in keys) {
            if (' ' in k && whole.contains(k)) best = maxOf(best, 1.0)
            for (w in words) best = maxOf(best, wordScore(w, k))
        }
        return best
    }

    internal fun wordScore(w: String, k: String): Double {
        if (w == k) return 1.0
        if (w.length >= 4 && k.length >= 4 && (w.contains(k) || k.contains(w))) return 0.9
        val limit = if (maxOf(w.length, k.length) <= 6) 1 else 2
        if (kotlin.math.abs(w.length - k.length) > limit) return 0.0
        val d = distance(w, k)
        if (d > limit || w.length < 4) return 0.0
        return 0.85 - 0.125 * (d - 1)
    }

    /** Lower case, umlauts and ß spelled out, accents dropped, so „Sanitär“, „sanitaer“ and „Sanitar“ meet. */
    internal fun normalize(s: String): String {
        val t = s.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        return Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    }

    private val STOP = setOf("ich", "wir", "bin", "sind", "mache", "machen", "und", "oder", "der", "die", "das", "ein", "eine", "mit", "fuer", "von", "als", "im", "in")

    internal fun words(text: String): List<String> =
        normalize(text).split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in STOP }

    /** Damerau–Levenshtein (optimal string alignment): a swapped pair of letters counts as one typo. */
    internal fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
        return d[a.length][b.length]
    }
}
