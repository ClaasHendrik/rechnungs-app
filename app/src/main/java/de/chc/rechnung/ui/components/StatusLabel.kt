package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.theme.AppColors

/** Kinds of status, mapped to the Nordlicht II status tokens. */
/** OPEN (724): something that still needs a step from the user, e.g. an order not yet confirmed. */
enum class StatusKind { SUCCESS, WARNING, DANGER, INFO, OPEN, NEUTRAL }

/**
 * A status word with its colour and — as the guide requires for status colours — an icon, so the
 * colour is never the only signal (0.8.2). Neutral statuses ("Entwurf", "Offen") have no icon.
 */
@Composable
fun StatusLabel(text: String, kind: StatusKind, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelSmall, iconSize: androidx.compose.ui.unit.Dp = 14.dp) {
    val p = AppColors.current
    val (color, icon) = when (kind) {
        StatusKind.SUCCESS -> p.success to Icons.Filled.CheckCircle
        StatusKind.WARNING -> p.warning to Icons.Filled.Schedule
        StatusKind.DANGER -> p.danger to Icons.Filled.Error
        StatusKind.INFO -> p.info to Icons.Filled.LocalShipping
        StatusKind.OPEN -> MaterialTheme.colorScheme.primary to Icons.Filled.Edit
        StatusKind.NEUTRAL -> p.subtle to null
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(iconSize))
        Text(text, color = color, style = style)
    }
}
