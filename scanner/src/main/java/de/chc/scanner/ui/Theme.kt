package de.chc.scanner.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Scanner colours: Nordlicht-like defaults with the app colour sky #6FB8F0 (icon family v3). No style picker in v1. */
object ScannerColors {
    val Sky = Color(0xFF6FB8F0)
    val SkyDeep = Color(0xFF1F6497)   // sky darkened for text/buttons on white (≈ 6:1)
    val Midnight = Color(0xFF101A33)
    val Paper = Color(0xFFF5F7FA)
}

private val Light = lightColorScheme(
    primary = ScannerColors.SkyDeep, onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EAFA), onPrimaryContainer = Color(0xFF0B2B45),
    secondary = ScannerColors.Midnight, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E8F0), onSecondaryContainer = ScannerColors.Midnight,
    tertiaryContainer = Color(0xFFFFF1D6), onTertiaryContainer = Color(0xFF4A3200),
    background = ScannerColors.Paper, surface = Color.White, onSurface = Color(0xFF1A1F2B),
)

private val Dark = darkColorScheme(
    primary = ScannerColors.Sky, onPrimary = Color(0xFF0B2B45),
    primaryContainer = Color(0xFF1B3F5E), onPrimaryContainer = Color(0xFFD6EAFA),
    secondary = Color(0xFFC9D3E3), onSecondary = ScannerColors.Midnight,
    secondaryContainer = Color(0xFF26324A), onSecondaryContainer = Color(0xFFE3E8F0),
    tertiaryContainer = Color(0xFF4A3A14), onTertiaryContainer = Color(0xFFFFE6B0),
    background = Color(0xFF0B1224), surface = Color(0xFF141D33), onSurface = Color(0xFFE6EAF2),
)

@Composable
fun ScannerTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
