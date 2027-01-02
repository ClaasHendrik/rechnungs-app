package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Seit Sie das Formular geöffnet haben, wurde hier etwas geändert. Was soll gelten?", style = MaterialTheme.typography.bodyLarge)
                clashes.forEach { clash ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(clash.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ChoiceRow(
                            listOf(false, true), chosen[clash.key],
                            { mine -> if (mine) "Ihre Eingabe: ${clash.entered.ifBlank { "leer" }}" else "Gespeichert: ${clash.stored.ifBlank { "leer" }}" },
                            { chosen[clash.key] = it }, maxPerRow = 1
                        )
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
