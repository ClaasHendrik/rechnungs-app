package de.chc.rechnung.ui.theme.styles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.R
import de.chc.rechnung.ui.theme.AppStyle
import de.chc.rechnung.ui.theme.NordlichtDarkColors
import de.chc.rechnung.ui.theme.NordlichtDarkPalette
import de.chc.rechnung.ui.theme.NordlichtLightColors
import de.chc.rechnung.ui.theme.NordlichtLightPalette
import de.chc.rechnung.ui.theme.StyleLook

/*
 * Optional style "Anstoß" (S1, Claas 17.12.2026; source: brand/styles/, style samples).
 * Football game menus under floodlights: stadium navy, cyan light, trophy gold for the main action. Own name and artwork only – no marks of the game the poster quotes.
 * Heading font Titillium Web Bold Italic (SIL OFL, subset to Latin); body text and figures stay in the app font.
 * Loud warning (rule 7): neon pink-red (light C8004A, dark FF5CA8), apart from the gold accent.
 * Every look passes StyleContrastTest (WCAG AA).
 */

val TitilliumHeading = FontFamily(Font(R.font.titillium_web_bold_italic, FontWeight.Bold))

private val AnstossLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFF00697F), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD2F6FC), onPrimaryContainer = Color(0xFF0A1126),
        secondary = Color(0xFF44506E), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFF0C2), onSecondaryContainer = Color(0xFF0A1126),
        tertiary = Color(0xFF0B7A55),
        background = Color(0xFFF2F5FA), onBackground = Color(0xFF0A1126), surface = Color(0xFFF2F5FA), onSurface = Color(0xFF0A1126),
        surfaceVariant = Color(0xFFE4EAF3), onSurfaceVariant = Color(0xFF44506E),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFFFFFFF),
        outline = Color(0xFF44506E), outlineVariant = Color(0xFFD5DDEA),
        error = Color(0xFFC8004A), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFBD9E6), onErrorContainer = Color(0xFF5A0A2E)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Color(0xFFF3B61F), onAccent = Color(0xFF0A1126),
        success = Color(0xFF0B7A55), warning = Color(0xFF7A5200), danger = Color(0xFFC8004A),
        info = Color(0xFF1F5F94), subtle = Color(0xFF4F5B78)
    )
)

private val AnstossDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Color(0xFF00E5FF), onPrimary = Color(0xFF0A1126),
        primaryContainer = Color(0xFF0E3A55), onPrimaryContainer = Color(0xFFFFFFFF),
        secondary = Color(0xFFA9B6D6), onSecondary = Color(0xFF0A1126),
        secondaryContainer = Color(0xFF22305A), onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFF10B981),
        background = Color(0xFF0A1126), onBackground = Color(0xFFFFFFFF), surface = Color(0xFF0A1126), onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF070C1C), onSurfaceVariant = Color(0xFFA9B6D6),
        surfaceContainerLowest = Color(0xFF111B3A), surfaceContainerLow = Color(0xFF111B3A), surfaceContainer = Color(0xFF111B3A),
        surfaceContainerHigh = Color(0xFF111B3A), surfaceContainerHighest = Color(0xFF111B3A),
        outline = Color(0xFF6A7AA9), outlineVariant = Color(0xFF22305A),
        error = Color(0xFFFF5CA8), onError = Color(0xFF0A1126),
        errorContainer = Color(0xFF5A0A2E), onErrorContainer = Color(0xFFFFD6E8)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Color(0xFFF3B61F), onAccent = Color(0xFF0A1126),
        success = Color(0xFF10B981), warning = Color(0xFFFFC94D), danger = Color(0xFFFF5CA8),
        info = Color(0xFF6FB8F0), subtle = Color(0xFF8E9BBD)
    )
)

val ANSTOSS = AppStyle(
    id = "ANSTOSS",
    name = "Anstoß",
    description = "Fußball unter Flutlicht: Navy, Cyan und Pokalgold",
    light = AnstossLight,
    dark = AnstossDark,
    headingFont = TitilliumHeading,
    corner = 12.dp
)
