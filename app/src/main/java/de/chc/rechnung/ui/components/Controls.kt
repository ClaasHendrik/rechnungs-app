package de.chc.rechnung.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Keyboard focus made visible (D32): a thick orange frame around the
 * element that has the keyboard focus (Tab / arrow keys). Touch does not
 * move the focus to buttons, so the frame only shows when working with the
 * keyboard.
 */
val FocusFrameColor = Color(0xFFC2412F)

/** 0.8.2: the frame uses the theme accent (Nordlicht II "focus ring"), also in dark mode. */
fun Modifier.focusFrame(shape: Shape = RoundedCornerShape(50)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { focused = it.hasFocus }
        .then(if (focused) Modifier.border(3.dp, color, shape) else Modifier)
}

// Drop-in replacements for the Material 3 controls (same names, imported
// explicitly by the screens), adding the focus frame and — for chips — a
// clearly visible selected state (D34).

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) = androidx.compose.material3.Button(onClick, modifier.focusFrame(), enabled, colors = colors, contentPadding = contentPadding, content = content)

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) = androidx.compose.material3.OutlinedButton(
    onClick, modifier.focusFrame(), enabled, colors = colors, contentPadding = contentPadding,
    border = androidx.compose.foundation.BorderStroke(1.5.dp, if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    content = content
)

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) = androidx.compose.material3.TextButton(onClick, modifier.focusFrame(), enabled, colors = colors, contentPadding = contentPadding, content = content)

@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    androidx.compose.material3.IconButton(onClick, modifier.focusFrame(CircleShape), enabled, content = content)

@Composable
fun FloatingActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    androidx.compose.material3.FloatingActionButton(onClick, modifier.focusFrame(RoundedCornerShape(16.dp)), containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent, content = content)

/** Selected = filled accent with a check mark; not selected = outlined. */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) = androidx.compose.material3.FilterChip(
    selected = selected,
    onClick = onClick,
    label = label,
    modifier = modifier.focusFrame(RoundedCornerShape(8.dp)),
    enabled = enabled,
    leadingIcon = if (selected) ({ Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp)) }) else null,
    colors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        disabledSelectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    ),
    border = FilterChipDefaults.filterChipBorder(
        enabled = enabled, selected = selected,
        borderColor = MaterialTheme.colorScheme.outline, borderWidth = 1.5.dp
    )
)

@Composable
fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Switch(checked, onCheckedChange, modifier.focusFrame(), enabled = enabled)

@Composable
fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Checkbox(checked, onCheckedChange, modifier.focusFrame(RoundedCornerShape(6.dp)), enabled = enabled)

@Composable
fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.RadioButton(selected, onClick, modifier.focusFrame(CircleShape), enabled = enabled)
