package de.chc.rechnung.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Primary = Color(0xFF1B4332)
private val PrimaryLight = Color(0xFF52796F)
private val Background = Color(0xFFF7F7F5)

// Containers in clear greens instead of Material's default lilac, so selections
// and highlighted list entries stand out from the white background (D34).
private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7DFC4),
    onPrimaryContainer = Color(0xFF0B2A1E),
    secondary = PrimaryLight,
    secondaryContainer = Color(0xFFCFE6D6),
    onSecondaryContainer = Color(0xFF0B2A1E),
    background = Background,
    surface = Color.White,
    outline = Color(0xFF5F6B66)
)

private val DarkColors = darkColorScheme(
    primary = PrimaryLight,
    secondary = Primary
)

@Composable
fun RechnungTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, content = content)
}
