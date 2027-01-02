package de.chc.rechnung.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/*
 * 773: a form saves only what the user has changed. It used to write the whole record as it stood when the form was opened, so a
 * price raised elsewhere in the meantime went back to the old one without a word.
 */

/**
 * One thing the user sees as one: a field, or fields that belong together (price with its tax rate, street with town).
 *
 * @param value its content as plain text, to compare and to keep on disk. Not the class itself: that could not be read after an
 *   update that changes it.
 * @param show what the user reads when asked.
 * @param group parts that must fit each other (customer and delivery address): one changed here and another one elsewhere is a question,
 *   too, or an order for one customer would go to the address of the other.
 * @param take [T] with this part from the second one.
 */
class FormPart<T>(val key: String, val label: String, val value: (T) -> String, val show: (T) -> String, val group: String? = null, val take: (into: T, from: T) -> T)

fun <T> List<FormPart<T>>.valuesOf(record: T): HashMap<String, String> = associateTo(HashMap()) { it.key to it.value(record) }

/**
 * What the form started from. [stored] is the record as it was read, [inForm] what the form would have saved without a single
 * change. They can differ (a price of 1,005 € is shown as 1,01 €), and only the second one says whether the user touched a field.
 * Both null for input that 772 or older left on the disk: then nobody knows, and every difference is asked.
 */
class FormStart(val stored: Map<String, String>?, val inForm: Map<String, String>?) {
    /**
     * After a save on a page that stays open. Where something else is stored than the form shows, the old start stays: untouched, the
     * part is left alone again; changed now, it is asked.
     */
    fun afterSave(entered: Map<String, String>, storedNow: Map<String, String>) =
        FormStart(storedNow.mapValues { (k, now) -> if (entered[k] == now) now else stored?.get(k) ?: "" }, entered)
}

/** What a form sends along when it saves, for the apps that share their forms with Kontor. */
class FormEntry(val start: FormStart, val answers: Map<String, ClashAnswer> = emptyMap())

/** Nothing was saved: the user has to decide [clashes] first. The page shows [ChangedMeanwhileDialog]. */
class NeedsAnswer(val clashes: List<Clash>) : Exception()

/** The same thing was changed here and elsewhere. [stored] and [entered] are texts for the user. */
data class Clash(val key: String, val label: String, val stored: String, val entered: String, val storedValue: String, val enteredValue: String? = null)

/** An answer counts only for the two values the user has seen; if one of them changes again, the question comes again. */
class ClashAnswer(val storedValue: String, val takeEntered: Boolean, val enteredValue: String? = null)

/** [record] is complete only if [clashes] is empty; otherwise it must not be written. */
class Merged<T>(val record: T, val clashes: List<Clash>)

/** To be called in the same transaction as the write: [stored] is the record as it is now. */
fun <T> List<FormPart<T>>.merge(start: FormStart, entered: T, stored: T, answers: Map<String, ClashAnswer> = emptyMap()): Merged<T> {
    var record = stored
    val clashes = mutableListOf<Clash>()
    fun touched(part: FormPart<T>) = start.inForm?.get(part.key)?.let { it != part.value(entered) } ?: true
    fun changedElsewhere(part: FormPart<T>) = start.stored?.get(part.key) != part.value(stored)
    val differing = filter { it.value(entered) != it.value(stored) }
    val mixed = differing.groupBy { it.group }.filter { (group, parts) -> group != null && parts.any(::touched) && parts.any(::changedElsewhere) }.keys
    for (part in differing) {
        val ask = part.group in mixed && (touched(part) || changedElsewhere(part))
        if (!touched(part) && !ask) continue
        val now = part.value(stored)
        val mine = part.value(entered)
        val answer = answers[part.key]?.takeIf { it.storedValue == now && (it.enteredValue == null || it.enteredValue == mine) }
        when {
            !ask && !changedElsewhere(part) -> record = part.take(record, entered)
            answer == null -> clashes += Clash(part.key, part.label, part.show(stored), part.show(entered), now, mine)
            answer.takeEntered -> record = part.take(record, entered)
        }
    }
    return Merged(record, clashes)
}

/** All questions of one save on one page. Without an answer to each nothing is stored; going back keeps the form as it is. */
@Composable
fun ChangedMeanwhileDialog(clashes: List<Clash>, onBack: () -> Unit, onAnswered: (Map<String, ClashAnswer>) -> Unit) {
    val chosen = remember(clashes) { mutableStateMapOf<String, Boolean>() }
    AlertDialog(
        onDismissRequest = onBack,
        title = { Text("Inzwischen geändert") },
        text = {
            // No height of its own: the dialog gives the text all the room the screen has above the answers, and it scrolls.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Seit Sie das Formular geöffnet haben, wurde hier etwas geändert. Was soll gelten?", style = MaterialTheme.typography.bodyLarge)
                clashes.forEach { clash ->
                    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(clash.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val stored = clash.stored.ifBlank { "leer" }
                        val entered = clash.entered.ifBlank { "leer" }
                        if (stored == entered) Text(SAME_TO_READ, style = MaterialTheme.typography.bodyMedium)
                        // Sums and their order belong to the positions only; in free text a line like "Gesamt: 12 Paletten" stays where it was typed.
                        val positions = clash.key == POSITIONS
                        val totals = listOf(stored, entered).map { if (positions) total(it) else null }
                        // The two totals side by side, before the long lists: what differs in money is seen without scrolling.
                        if (totals.all { it != null } && totals[0] != totals[1]) Text("Gesamtbetrag: gespeichert ${totals[0]}, Ihre ${totals[1]}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        if (stored != entered && ('\n' in stored || '\n' in entered)) {
                            val marked = stored.lines().sorted() != entered.lines().sorted()
                            Text(if (marked) "≠ steht so nicht in der anderen Fassung" else "Nur die Reihenfolge ist anders.", style = MaterialTheme.typography.bodySmall)
                        }
                        VersionCard(versionText("Gespeichert: ", stored, entered, positions), chosen[clash.key] == false) { chosen[clash.key] = false }
                        VersionCard(versionText("Ihre Eingabe: ", entered, stored, positions), chosen[clash.key] == true) { chosen[clash.key] = true }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAnswered(clashes.associate { it.key to ClashAnswer(it.storedValue, chosen.getValue(it.key), it.enteredValue) }) },
                enabled = clashes.all { it.key in chosen }
            ) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onBack) { Text("Zurück zum Formular") } }
    )
}

private const val SAME_TO_READ = "Beide Fassungen sehen hier gleich aus, unterscheiden sich aber in einer Angabe, die hier nicht gezeigt wird."

/** The key of the part with the positions of an offer, order or invoice. */
private const val POSITIONS = "lines"

private fun total(version: String) = version.lines().lastOrNull { it.startsWith("Gesamt: ") }?.removePrefix("Gesamt: ")

/**
 * One version as the user reads it, every line of it. Of several lines, those the [other] version does not have are marked with a
 * sign and in bold. With [positions], discount and total stand first, so that they are not behind a long list.
 */
private fun versionText(start: String, version: String, other: String, positions: Boolean): AnnotatedString {
    val lines = version.lines()
    if (lines.size == 1 && '\n' !in other) return AnnotatedString(start + version)
    val left = other.lines().groupingBy { it }.eachCount().toMutableMap()
    val (sums, rest) = lines.partition { positions && (it.startsWith("Rabatt: ") || it.startsWith("Gesamt: ")) }
    return buildAnnotatedString {
        append(start)
        (sums + rest).forEach { line ->
            val n = left[line] ?: 0
            if (n > 0) { left[line] = n - 1; append(if (line.isEmpty()) "\n" else "\n•  $line") }
            else withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("\n≠  $line") }
        }
    }
}

/** A full-width choice that wraps whatever is in it; to screen readers and tests a radio button like the choice rows. */
@Composable
private fun VersionCard(text: AnnotatedString, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        selected = selected, onClick = onClick, shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(if (selected) 2.5.dp else 1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().focusFrame(shape).semantics { role = Role.RadioButton }
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RadioButton(selected = selected, onClick = null)
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
}
