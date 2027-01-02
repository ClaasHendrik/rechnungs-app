package de.chc.rechnung.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 773 (A3): the start page of an extra app puts its group „Eingaben noch nicht gespeichert“ here. */
val LocalStartGroup = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

class Waiting(val slot: Unfinished.Slot, val title: String, val detail: String)

/** „Neue Rechnung“ for a new one, „Rechnung“ for changes to a stored one. */
private val NEW_ONES = mapOf(
    "invoice" to "Neue Rechnung", "offer" to "Neues Angebot", "order" to "Neuer Auftrag", "customer" to "Neuer Kunde",
    "product" to "Neuer Artikel", "expense" to "Neuer Beleg", "project" to "Neues Projekt", "timeentry" to "Neuer Zeiteintrag"
)

private fun line(slot: Unfinished.Slot, name: String): Waiting {
    val noun = if (slot.recordId == 0L) NEW_ONES[slot.type] else Unfinished.TYPES[slot.type]
    val at = Instant.ofEpochMilli(slot.savedAt).atZone(ZoneId.systemDefault())
    val pattern = if (at.toLocalDate() == LocalDate.now()) "HH:mm" else "dd.MM.yyyy, HH:mm"
    return Waiting(slot, noun.orEmpty() + if (name.isBlank()) "" else " · ${name.trim()}", "von " + DateTimeFormatter.ofPattern(pattern).format(at))
}

/**
 * What waits, the newest first; null until it has been looked up. [about] says who or what one input is about ("" if it
 * does not say) and returns null for one that is not offered (its record is locked or gone).
 */
@Composable
fun rememberWaiting(types: Set<String>, again: Any? = null, about: suspend (Unfinished.Slot) -> String?): List<Waiting>? {
    val context = LocalContext.current.applicationContext
    var lines by remember { mutableStateOf<List<Waiting>?>(null) }
    LaunchedEffect(Unfinished.changes, again) {
        lines = withContext(Dispatchers.IO) {
            Unfinished.waiting(context).filter { it.type in types }.mapNotNull { slot ->
                // Lenient: if the record cannot be asked for right now (Kontor does not answer), the line stays.
                runCatching { about(slot) }.fold({ name -> name?.let { line(slot, it) } }, { line(slot, "") })
            }
        }
    }
    return lines
}

/** The group, like the others in „To Do“. Nothing waiting: nothing is drawn. A tap opens exactly this input. */
@Composable
fun WaitingGroup(lines: List<Waiting>, onOpen: (Unfinished.Slot) -> Unit) {
    if (lines.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val inset = Gap.cardBleed
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().bleed(Gap.cardBleed)
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                "Eingaben noch nicht gespeichert: ${lines.size}",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = inset, vertical = 4.dp)
            )
            (if (expanded) lines else lines.take(3)).forEach { w ->
                Column(Modifier.fillMaxWidth().clickable { Unfinished.want(w.slot); onOpen(w.slot) }.padding(horizontal = inset, vertical = 8.dp)) {
                    Text(w.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(w.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (lines.size > 3) TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(horizontal = inset, vertical = 8.dp)) {
                Text(if (expanded) "Weniger anzeigen" else "Alle ${lines.size} anzeigen")
            }
        }
    }
}
