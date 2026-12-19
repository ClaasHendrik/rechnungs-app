package de.chc.rechnung.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True only in the marketing screenshot harness: long help texts and
 * notes are hidden (or shortened) so the pictures show the app itself.
 * Never set in the real app.
 */
val LocalScreenshotMode = staticCompositionLocalOf { false }
