package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset

/**
 * The whole app ends where the on-screen keyboard begins (772): every page then scrolls to its last button while someone types,
 * and the field being typed in stays in sight. Needed because with targetSdk 36 the window keeps its size from Android 15 on and
 * `adjustResize` alone makes no room; before, Android makes the window smaller itself and nothing arrives here, so there is no
 * second gap. Sits in `RechnungTheme`, once for all six apps; what a page does itself (`imePadding`, the bar at the bottom) finds
 * the room already taken. Dialogs have a window of their own and are not reached by this.
 */
@Composable
internal fun AboveKeyboard(content: @Composable () -> Unit) {
    val keyboard = WindowInsets.ime
    val color = MaterialTheme.colorScheme.background
    // While the keyboard slides in or out, the page's own colour shows beside it, not the window's, which is always light.
    Box(Modifier.drawBehind {
        val covered = keyboard.getBottom(this)
        if (covered > 0) drawRect(color, topLeft = Offset(0f, size.height - covered))
    }.imePadding(), propagateMinConstraints = true) { content() }
}
