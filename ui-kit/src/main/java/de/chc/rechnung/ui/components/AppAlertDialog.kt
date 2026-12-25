package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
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
 * platform's: 92 % of the screen, at most 560 dp (Material's own maximum). [ownWidth] = false
 * keeps the platform's width, for the few dialogs that always had it.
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
    properties: DialogProperties = DialogProperties(),
    ownWidth: Boolean = true
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        // Both answers in one slot, laid out below: see [Answers].
        confirmButton = { Answers { dismissButton?.invoke(); confirmButton() } },
        modifier = if (ownWidth) modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f) else modifier,
        icon = icon,
        title = title,
        text = text,
        properties = if (!ownWidth) properties else DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = properties.decorFitsSystemWindows
        )
    )
}

/**
 * The dialog's answers, placed as Material places them: side by side at the end of the line, „no“ before „yes“; when
 * they do not fit, „yes“ above „no“. The difference: each line is as high as what stands in it. Material (1.3) takes
 * those heights in the wrong order, so a two-line „yes“ lay over a one-line „no“, and a tap meant for „yes“ answered
 * „no“ (24.12.2026). The distances are Material's own, so nothing moves where it was right before.
 */
@Composable
private fun Answers(content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val beside = 8.dp.roundToPx()
        val below = 12.dp.roundToPx()
        val lines = mutableListOf<MutableList<Placeable>>()
        var used = 0
        measurables.forEach { measurable ->
            val button = measurable.measure(constraints)
            if (lines.isEmpty() || used + beside + button.width > constraints.maxWidth) {
                lines.add(mutableListOf(button))
                used = button.width
            } else {
                lines.last().add(button)
                used += beside + button.width
            }
        }
        lines.reverse()
        val widths = lines.map { line -> line.sumOf { it.width } + beside * (line.size - 1) }
        val heights = lines.map { line -> line.maxOf { it.height } }
        val width = maxOf(widths.maxOrNull() ?: 0, constraints.minWidth)
        val height = maxOf(heights.sum() + below * maxOf(lines.size - 1, 0), constraints.minHeight)
        layout(width, height) {
            var y = 0
            lines.forEachIndexed { i, line ->
                var x = width - widths[i]
                line.forEach { it.placeRelative(x, y); x += it.width + beside }
                y += heights[i] + below
            }
        }
    }
}
