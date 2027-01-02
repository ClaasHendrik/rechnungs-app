package de.chc.rechnung.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 743 (interface rule 7, Claas 17.12.2026): the loud warning before anything that can't be undone. Red frame, red
 * header with „!“, the consequence in plain words, a red button that names the action, a calm „Abbrechen“.
 * Use it only where the action really can't be undone; undoable actions get a „Rückgängig“ message instead.
 * The colour comes from the theme's `error` slot, so every app style brings its own loud colour.
 */
@Composable
fun LoudConfirmDialog(
    title: String,
    /** Names the action, e.g. „Rechnung stornieren“ – never „OK“ or „Ja“ (rule 6). */
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    /** Rule 22: what is still missing before the action may be taken (null = nothing). The button then looks grey. */
    missing: String? = null,
    dismissLabel: String = "Abbrechen",
    /** The consequence, e.g. „Dieser Vorgang lässt sich nicht rückgängig machen.“ plus what happens. */
    content: @Composable () -> Unit
) {
    val red = MaterialTheme.colorScheme.error
    // Own width instead of the platform's (same reason as [AlertDialog]): below 600 dp a text field inside a
    // platform-sized dialog window never finishes measuring and the screen freezes.
    val width = (LocalConfiguration.current.screenWidthDp * 0.92f).dp.coerceAtMost(560.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            border = BorderStroke(3.dp, red),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.width(width)
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(red).padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.onError, CircleShape), contentAlignment = Alignment.Center) {
                        Text("!", color = red, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        title, color = MaterialTheme.colorScheme.onError, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }
                    )
                }
                Column(
                    // The weight makes the buttons be measured first: with large text the message scrolls, „Abbrechen“ stays.
                    Modifier.weight(1f, fill = false).heightIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    content()
                }
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MissingLine(listOfNotNull(missing?.let { OpenPoint(it) }))
                    Button(
                        onClick = { if (missing == null) onConfirm() }, enabled = confirmEnabled,
                        colors = if (missing != null) ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        ) else ButtonDefaults.buttonColors(containerColor = red, contentColor = MaterialTheme.colorScheme.onError),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(confirmLabel, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(dismissLabel) }
                }
            }
        }
    }
}

/** The standard first sentence of a loud warning. */
@Composable
fun CannotBeUndone() {
    Text("Dieser Vorgang lässt sich nicht rückgängig machen.", fontWeight = FontWeight.Bold)
}
