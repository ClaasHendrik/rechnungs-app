package de.chc.rechnung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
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
    // 747 (Claas 17.12.): in the optional styles a danger status ("Überfällig") is a filled badge, the same in light and dark.
    val filled = kind == StatusKind.DANGER && de.chc.rechnung.ui.theme.LocalStyleSpec.current.filledOverdue
    val fg = if (filled) MaterialTheme.colorScheme.onErrorContainer else color
    val m = if (filled) modifier.background(MaterialTheme.colorScheme.errorContainer, de.chc.rechnung.ui.theme.LocalStyleSpec.current.chipShape ?: androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp) else modifier
    // 753 (A10): the optional styles draw the other statuses as an outlined badge in capitals (sheet); semantics keep the spelling.
    val badge = de.chc.rechnung.ui.theme.LocalStyleSpec.current.badgeShape
    val mm = if (!filled && badge != null) m.border(1.5.dp, fg, badge).padding(horizontal = 6.dp, vertical = 2.dp) else m
    Row(mm, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(iconSize))
        ProvideCaps(badge != null) { Text(text, color = fg, style = style) }
    }
}
