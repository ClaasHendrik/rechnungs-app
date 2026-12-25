package de.chc.rechnung.look

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult

/**
 * Buttons that are narrower than the longest word on them (25.12.2026, found on a real phone: „Alle Preise ändern“ as a
 * column of single letters). The look walks had written it into their lists, but nobody reads what does not change;
 * so here it is a plain yes or no that a test can fail on.
 */
object BrokenButtons {
    /**
     * Found by the walks and left as they are for now, with the smallest text size (percent) at which each was seen. Any
     * other button, and one of these at a smaller size, turns the walks red. Nothing here is a row that forgot to wrap:
     * each has another cause, named here.
     */
    private val known: Map<String, Map<String, Int>> = mapOf(
        // alone on its line; „Nutzungsbedingungen“ is longer than a phone is wide
        "b01_zustimmung" to mapOf("Nutzungsbedingungen lesen" to 200),
        // two equal halves
        "d04_angebot_fertig" to mapOf("Angenommen" to 130, "Abgelehnt" to 200),
        // a list to pick from: the name of the customer (test data) holds the word „Forstbetriebsgemeinschaft“
        "h12_dialog_rechnung_zuordnen" to mapOf(
            "2026-001 · TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR · offen 13.750,00\u00a0€" to 150,
            "2026-002 · TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR · offen 220,00\u00a0€" to 150,
            "TEST-ALT-2025-0117 · TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR · offen 12.600,00\u00a0€" to 150),
        // two equal halves
        "h16_export_steuerberater" to mapOf("Als Datei speichern" to 200),
        // two equal halves; the second one is below the end of a page that does not scroll, so nothing is left of it
        "j09_kontakte" to mapOf("Als Datei speichern" to 200, "vCard-Datei auswählen …" to 150),
        // two equal halves
        "j15_assistent_passwort" to mapOf("Mit Passwort" to 200, "Ohne Passwort" to 200)
    )

    /** What a walk has to fail on: the broken buttons of [screen] that are not [known]. [walk] ends with its text size, „phone_dark_200“. */
    fun unknown(walk: String, screen: String, broken: Set<String>): List<String> {
        val size = walk.substringAfterLast('_').toInt()
        return broken.filter { size < (known[screen]?.get(it) ?: Int.MAX_VALUE) }.map { "$walk/$screen: „$it“" }
    }

    /** The labels of all such buttons below [root], a node of the unmerged tree. */
    fun below(root: SemanticsNode): Set<String> = labels(root, inButton = false).filter { (_, layout) -> broken(layout) }.map { it.first }.toSet()

    /** Every label on a button below [root]. */
    fun all(root: SemanticsNode): Set<String> = labels(root, inButton = false).map { it.first }.toSet()

    private fun labels(n: SemanticsNode, inButton: Boolean): List<Pair<String, TextLayoutResult>> {
        val here = inButton || n.config.getOrNull(SemanticsProperties.Role) == Role.Button
        val results = mutableListOf<TextLayoutResult>()
        if (here) n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        val own = results.firstOrNull()?.takeIf { it.layoutInput.text.text.isNotBlank() }?.let { listOf(it.layoutInput.text.text to it) }.orEmpty()
        return own + n.children.flatMap { labels(it, here) }
    }

    private fun broken(r: TextLayoutResult): Boolean {
        val text = r.layoutInput.text.text
        return r.size.width == 0 || r.size.height == 0 || (0 until r.lineCount - 1).any { line ->
            val end = r.getLineEnd(line, visibleEnd = true)
            end == r.getLineStart(line + 1) && end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
        }
    }
}
