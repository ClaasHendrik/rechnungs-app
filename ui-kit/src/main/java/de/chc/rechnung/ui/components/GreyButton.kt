package de.chc.rechnung.ui.components

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

// Rule 22 „a grey button says why“: the button stays tappable, a line next to it names everything that is still
// missing, and a tap goes to the first gap. Same wording and look as Kontor's SaveButton + MissingCounter.

/** One thing still missing: the name shown to the user and, if it is a field, the way there. */
class OpenPoint(val what: String, val field: FocusRequester? = null)

/** The points of [pairs] whose condition says „missing“, in the order given (= order on the page). */
fun openPoints(vararg pairs: Pair<Boolean, OpenPoint>): List<OpenPoint> = pairs.filter { it.first }.map { it.second }

/** „Noch offen: …“ – nothing when nothing is missing. [alert] = the user has just tapped the grey button. */
@Composable
fun MissingLine(open: List<OpenPoint>, alert: Boolean = false, modifier: Modifier = Modifier) {
    if (open.isEmpty()) return
    Text(
        "Noch offen: " + open.joinToString(", ") { it.what }, modifier, style = MaterialTheme.typography.bodyMedium,
        color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun Modifier.incomplete(yes: Boolean): Modifier =
    if (yes) semantics { stateDescription = "unvollständig – antippen zeigt, was fehlt" } else this

/**
 * A main button with its line below (put it into a Column). [enabled] = false is only for „busy“ or „still
 * loading“, never for a gap the user can fill: that is what [open] is for.
 */
@Composable
fun GreyButton(
    label: String, open: List<OpenPoint>, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var tapped by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val grey = open.isNotEmpty()
    Button(
        onClick = {
            focus.clearFocus()
            if (open.isEmpty()) onClick() else { tapped = true; goTo(open) }
        },
        enabled = enabled, modifier = modifier.incomplete(grey),
        colors = if (grey) ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        ) else ButtonDefaults.buttonColors(
            containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill,
            contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent
        )
    ) { Text(label) }
    MissingLine(open, alert = tapped)
}

/** The same for a dialog's text button; put a [MissingLine] with the same points into the dialog's text. */
@Composable
fun GreyTextButton(label: String, open: List<OpenPoint>, onClick: () -> Unit, enabled: Boolean = true) {
    val grey = open.isNotEmpty()
    TextButton(
        onClick = { if (open.isEmpty()) onClick() else goTo(open) }, enabled = enabled, modifier = Modifier.incomplete(grey),
        colors = if (grey) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        else ButtonDefaults.textButtonColors()
    ) { Text(label) }
}

private fun goTo(open: List<OpenPoint>) {
    val field = open.firstNotNullOfOrNull { it.field } ?: return
    runCatching { field.requestFocus() }
}
