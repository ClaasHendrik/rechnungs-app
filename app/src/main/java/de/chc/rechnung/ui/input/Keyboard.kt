package de.chc.rechnung.ui.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Hardware-keyboard shortcuts (tablet + Bluetooth keyboard):
 * Ctrl+S save · Ctrl+N new · Ctrl+P preview/print · Ctrl+F search · Esc back.
 *
 * Screens register what a shortcut does while they are visible via
 * [OnShortcut]; the most recently registered handler wins (in a two-pane
 * layout the detail pane registers after the list). Unhandled Esc falls back
 * to the normal back action.
 */
enum class Shortcut { SAVE, NEW, PRINT, SEARCH, ESCAPE }

class ShortcutRegistry {
    private class Entry(val shortcut: Shortcut, val action: () -> Unit)
    private val entries = mutableStateListOf<Entry>()

    internal fun add(shortcut: Shortcut, action: () -> Unit): Any = Entry(shortcut, action).also { entries.add(it) }
    internal fun remove(handle: Any) { entries.remove(handle) }

    /** Runs the newest handler for [shortcut]; false if none is registered. */
    fun dispatch(shortcut: Shortcut): Boolean {
        val e = entries.lastOrNull { it.shortcut == shortcut } ?: return false
        e.action()
        return true
    }

    fun isRegistered(shortcut: Shortcut) = entries.any { it.shortcut == shortcut }

    /**
     * Called from Activity.dispatchKeyEvent, i.e. before Compose sees the key —
     * so shortcuts work no matter which element has the focus (or none).
     * Returns true if the event was used. Esc is only used here if a screen
     * registered something for it (e.g. "close the detail pane"); otherwise it
     * returns false and the caller performs the normal back action.
     */
    fun handleKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.action != android.view.KeyEvent.ACTION_DOWN) return false
        val ctrl = event.isCtrlPressed || event.isMetaPressed
        return when {
            ctrl && event.keyCode == android.view.KeyEvent.KEYCODE_S -> dispatch(Shortcut.SAVE) || true
            ctrl && event.keyCode == android.view.KeyEvent.KEYCODE_N -> dispatch(Shortcut.NEW) || true
            ctrl && event.keyCode == android.view.KeyEvent.KEYCODE_P -> dispatch(Shortcut.PRINT) || true
            ctrl && event.keyCode == android.view.KeyEvent.KEYCODE_F -> dispatch(Shortcut.SEARCH) || true
            event.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE -> dispatch(Shortcut.ESCAPE)
            else -> false
        }
    }
}

val LocalShortcuts = staticCompositionLocalOf { ShortcutRegistry() }

/** Registers [action] for [shortcut] while this composable is on screen (and [enabled]). */
@Composable
fun OnShortcut(shortcut: Shortcut, enabled: Boolean = true, action: () -> Unit) {
    val registry = LocalShortcuts.current
    val current by rememberUpdatedState(action)
    DisposableEffect(registry, shortcut, enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val handle = registry.add(shortcut) { current() }
        onDispose { registry.remove(handle) }
    }
}
