package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * Drop-in replacement for Material 3's `AlertDialog` used by every dialog in the app
 * (same parameters; screens import this one instead).
 *
 * Why (29.11.2026): below 600 dp width (every phone), Android sizes a dialog window to a
 * minimum percentage of the screen. Together with an `OutlinedTextField` inside, Compose
 * never finished measuring — the screen froze (reproduced in `PaymentDialogPhoneTest`,
 * first seen with "Zahlung erfassen"). Here the dialog sets its own width instead of the
 * platform's: 92 % of the screen, at most 560 dp (Material's own maximum).
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties()
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = properties.decorFitsSystemWindows
        )
    )
}
