package de.chc.rechnung.ui.components

import android.os.Build
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView

/**
 * The whole app ends where the on-screen keyboard begins (772): every page then scrolls to its last button while someone types,
 * and the field being typed in stays in sight. Needed because with targetSdk 36 the window keeps its size from Android 15 on and
 * `adjustResize` alone makes no room. Sits in `RechnungTheme`, once for all six apps; what a page does itself (`imePadding`, the
 * bar at the bottom) finds the room already taken. Dialogs have a window of their own and are not reached by this.
 *
 * Before Android 15 the window of an app that is not drawn edge to edge gets smaller by itself. Then usually no keyboard is
 * reported in here, but Android 9 and 10 do report it (found by a test with the window frame of each version): there the room is
 * only marked as taken, or the page would end one keyboard too high.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboveKeyboard(content: @Composable () -> Unit) {
    val keyboard = WindowInsets.ime
    val color = MaterialTheme.colorScheme.background
    val room = if (windowMakesRoom(LocalView.current)) Modifier.consumeWindowInsets(keyboard)
        // While the keyboard slides in or out, the page's own colour shows beside it, not the window's, which is always light.
        else Modifier.drawBehind {
            val covered = keyboard.getBottom(this)
            if (covered > 0) drawRect(color, topLeft = Offset(0f, size.height - covered))
        }.imePadding()
    Box(room, propagateMinConstraints = true) { content() }
}

/** Before Android 11, when the window is not drawn behind Android's bars (`enableEdgeToEdge` sets this flag there). */
@Suppress("DEPRECATION")
private fun windowMakesRoom(view: View): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R && view.rootView.systemUiVisibility and View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION == 0
