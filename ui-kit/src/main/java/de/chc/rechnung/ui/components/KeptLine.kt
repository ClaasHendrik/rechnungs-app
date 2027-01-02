package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.theme.AppColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Only for the pictures of 773, from which the owner picks the colour: true = amber instead of the information colour. */
val LocalKeptLineAmber = staticCompositionLocalOf { false }

/**
 * Says which button of the form saves it, so that the line for kept input can offer „Speichern“ too. Give it exactly what
 * the button does and when it can be tapped: there is never a second way of saving. Put it next to the button.
 */
@Composable
fun KeptSave(enabled: Boolean, onSave: () -> Unit) {
    val store = LocalDraftStore.current ?: return
    SideEffect { store.saveAction = onSave; store.saveEnabled = enabled }
    DisposableEffect(store) { onDispose { store.saveAction = null; store.saveEnabled = null } }
}

private fun time(at: Long): String {
    val t = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    val pattern = if (t.toLocalDate() == LocalDate.now()) "HH:mm" else "dd.MM.yyyy, HH:mm"
    return DateTimeFormatter.ofPattern(pattern).format(t)
}

/** 773 (A2, #86.1): the line under the title bar of a form. Nothing kept and nothing written yet: nothing is drawn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeptLine() {
    val store = LocalDraftStore.current ?: return
    val slot = store.kept
    if (slot == null) {
        val written = store.writtenAt
        val text = when {
            store.writeFailed -> "Die Eingaben konnten nicht gemerkt werden."
            written != null -> "Eingaben gemerkt um ${time(written)}"
            else -> return
        }
        Text(text, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), style = MaterialTheme.typography.bodySmall,
            color = if (store.writeFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val isNew = slot.recordId == 0L
    var confirm by remember { mutableStateOf(false) }
    val colour = if (LocalKeptLineAmber.current) AppColors.current.warning else AppColors.current.info
    Surface(color = colour.copy(alpha = 0.14f).compositeOver(MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth().testTag("keptLine")) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = colour)
                Text("Noch nicht gespeichert, Eingaben von ${time(slot.savedAt)}", style = MaterialTheme.typography.bodyLarge)
            }
            remember(slot) { Unfinished.missingText(slot) }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                store.saveEnabled?.let { enabled -> FilledTonalButton(onClick = { store.saveAction?.invoke() }, enabled = enabled) { Text("Speichern") } }
                TextButton(onClick = { confirm = true }) { Text(if (isNew) "Neu beginnen" else "Verwerfen") }
            }
            if (store.more > 0) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Weitere nicht gespeicherte Eingaben: ${store.more}", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { store.onNext() }) { Text("Die nächste ansehen") }
            }
        }
    }
    if (confirm) LoudConfirmDialog(
        title = if (isNew) "Eingaben verwerfen?" else "Änderungen verwerfen?",
        confirmLabel = if (isNew) "Verwerfen und neu beginnen" else "Änderungen verwerfen",
        onConfirm = { confirm = false; store.onDrop() },
        onDismiss = { confirm = false }
    ) {
        CannotBeUndone()
        Text(if (isNew) "Was Sie hier angefangen haben, wird gelöscht." else "Es gilt wieder der zuletzt gespeicherte Stand.")
    }
}
