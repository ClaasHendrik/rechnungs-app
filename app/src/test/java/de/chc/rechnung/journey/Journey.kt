package de.chc.rechnung.journey

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import de.chc.rechnung.UI_WAIT_MS
import org.json.JSONObject
import java.io.File

/** Walks through the real app by the words on screen and keeps everything it saw. */
class Journey(private val rule: ComposeTestRule) {
    private val seen = StringBuilder()

    fun rest() { Thread.sleep(1_000); rule.waitForIdle(); remember() }

    private fun remember() { seen.append(screen()).append('\n') }

    private fun await(what: String, matcher: SemanticsMatcher) {
        runCatching { rule.waitUntil(UI_WAIT_MS / 3) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() } }
            .onFailure { throw AssertionError("not on screen: „$what“\n${screen()}") }
        remember()
    }

    fun see(text: String) = await(text, shows(text, substring = true))

    fun tap(text: String, substring: Boolean = false) {
        val matcher = shows(text, substring)
        await(text, matcher)
        val node = rule.onAllNodes(matcher).onLast()
        runCatching { node.performScrollTo() }
        node.performClick()
        rest()
    }

    private fun shows(text: String, substring: Boolean) = SemanticsMatcher("shows $text") { node ->
        val shown = node.config.getOrNull(SemanticsProperties.Text).orEmpty() +
            listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText))
        shown.any { if (substring) text in plain(it.text) else text == plain(it.text) }
    }

    /** Money is written with a no-break space; testers and this test read it as a space. */
    private fun plain(text: String) = text.replace('\u00a0', ' ').replace('\u202f', ' ')

    fun icon(description: String) {
        await(description, hasContentDescription(description))
        rule.onAllNodes(hasContentDescription(description)).onLast().performClick()
        rest()
    }

    fun type(label: String, value: String, index: Int = 0) {
        val matcher = hasSetTextAction() and hasText(label, substring = true)
        await(label, matcher)
        rule.onAllNodes(matcher)[index].performTextReplacement(value)
        rest()
    }

    /** All texts, field values and icon names currently on screen. */
    fun screen(): String {
        val out = StringBuilder()
        fun walk(node: SemanticsNode) {
            val config = node.config
            val texts = config.getOrNull(SemanticsProperties.Text)?.joinToString(" | ") { it.text }
            val input = config.getOrNull(SemanticsProperties.EditableText)?.text
            val icon = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
            listOfNotNull(texts, input?.let { "[$it]" }, icon?.let { "<$it>" })
                .takeIf { it.isNotEmpty() }?.let { out.appendLine(it.joinToString(" ")) }
            node.children.forEach(::walk)
        }
        rule.onAllNodes(isRoot()).fetchSemanticsNodes().forEach(::walk)
        return plain(out.toString())
    }

    /**
     * Every name in „…“ and every value in <i>…</i> of the written chapter must have been on
     * screen while the chapter was played. The chapter texts live in tools/testprotokoll.
     */
    fun proveChapter(chapter: Int) {
        val cases = JSONObject(File("../tools/testprotokoll/reise-quelle.json").readText()).getJSONArray("cases")
        val html = (0 until cases.length()).map { cases.getJSONObject(it) }
            .filter { it.getInt("chapter") == chapter && it.optString("kind") != "info" }
            .joinToString(" ") { it.getString("html") }
        check(html.isNotEmpty()) { "chapter $chapter has no cases" }
        val named = Regex("„(.+?)“(?![^<]*</i>)|<i>(.+?)</i>").findAll(html)
            .map { m -> m.groupValues[1].ifEmpty { m.groupValues[2] }.replace("&amp;", "&") }.toSet()
        val missing = named.filterNot { it in seen }
        check(missing.isEmpty()) { "written in chapter $chapter but never seen: $missing" }
        seen.clear()
    }
}
