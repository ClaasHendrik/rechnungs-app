package de.chc.rechnung.ui.theme.styles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.uikit.R
import de.chc.rechnung.ui.theme.AppStyle
import de.chc.rechnung.ui.theme.NordlichtDarkColors
import de.chc.rechnung.ui.theme.NordlichtDarkPalette
import de.chc.rechnung.ui.theme.NordlichtLightColors
import de.chc.rechnung.ui.theme.NordlichtLightPalette
import de.chc.rechnung.ui.theme.StyleLook
import de.chc.rechnung.ui.theme.LookExtras
import de.chc.rechnung.ui.theme.StyleSpec
import de.chc.rechnung.ui.theme.StyleShapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.sp

/*
 * Optional style "Neon Nights" (S1, Claas 17.12.2026; source: brand/styles/, style samples).
 * Neon sign at night: violet, glass-tube pink and cyan. Main action cyan; pink is the loud warning, as the interface rules suggest for this style.
 * Heading font Rajdhani Bold (SIL OFL, subset to Latin – 400 KB to 41 KB); body text and figures stay in the app font.
 * Loud warning (rule 7): pink (light C2185B, dark FF4FA8), apart from the cyan accent.
 * Every look passes StyleContrastTest (WCAG AA).
 */

val RajdhaniHeading = FontFamily(Font(R.font.rajdhani_bold, FontWeight.Bold))

val RajdhaniBody = FontFamily(
    Font(R.font.rajdhani_regular, FontWeight.Normal),
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
    Font(R.font.rajdhani_bold, FontWeight.Bold)
)

private val NeonNightsLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFF6A2BC2), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE6DAFB), onPrimaryContainer = Color(0xFF1A0B33),
        secondary = Color(0xFF5B4F73), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD3F7FC), onSecondaryContainer = Color(0xFF1A0B33),
        tertiary = Color(0xFF1E7A4C),
        background = Color(0xFFF7F3FC), onBackground = Color(0xFF1A0B33), surface = Color(0xFFF7F3FC), onSurface = Color(0xFF1A0B33),
        surfaceVariant = Color(0xFFEEE7F8), onSurfaceVariant = Color(0xFF5B4F73),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFFFFFFF),
        outline = Color(0xFF5B4F73), outlineVariant = Color(0xFFE2D8F0),
        error = Color(0xFFC2185B), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFD6116E), onErrorContainer = Color.White
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Color(0xFF18E0FF), onAccent = Color(0xFF1A0B33),
        success = Color(0xFF1E7A4C), warning = Color(0xFF7A5200), danger = Color(0xFFC2185B),
        info = Color(0xFF1F5F94), subtle = Color(0xFF5B4F73)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFC2185B), greetingGlow = Color(0xB3FF2E97),
        labelColor = Color(0xFF6A2BC2),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        cardOutline = Color(0xFF6A2BC2), // 752: card outline from the sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), chipActiveContent = Color(0xFF6A2BC2), chipActiveBorder = Color(0xFF6A2BC2),
        mainButtonBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFFC2185B)), mainButtonContent = Color.White, mainButtonBorder = Color(0xFFC2185B),
        fabBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFFC2185B)), fabContent = Color.White,
        navIndicatorBrush = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), navIndicatorRing = 2.dp to Color(0xFF6A2BC2),
        outlineColor = Color(0xFFCDBDE6), buttonBorder = Color(0xFF6A2BC2),
        barBrush = SolidColor(Color(0xFFF7F3FC)), barContent = Color(0xFF1E0B36), barTitle = Color(0xFF1E0B36),
        barRules = listOf(2.dp to Color(0xFFC2185B)),
        navColor = Color(0xFFF7F3FC), navRule = Color(0xFFCDBDE6), navIndicator = Color(0xFFE5D6FA), navActiveContent = Color(0xFF6A2BC2)
    )
)

private val NeonNightsDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Color(0xFF18E0FF), onPrimary = Color(0xFF12061F),
        primaryContainer = Color(0xFF3B1673), onPrimaryContainer = Color(0xFFF5EEFF),
        secondary = Color(0xFFC3B6DB), onSecondary = Color(0xFF12061F),
        secondaryContainer = Color(0xFF4A1640), onSecondaryContainer = Color(0xFFF5EEFF),
        tertiary = Color(0xFF4BE38F),
        background = Color(0xFF12061F), onBackground = Color(0xFFF5EEFF), surface = Color(0xFF12061F), onSurface = Color(0xFFF5EEFF),
        surfaceVariant = Color(0xFF0B0314), onSurfaceVariant = Color(0xFFC3B6DB),
        surfaceContainerLowest = Color(0xFF1E0B36), surfaceContainerLow = Color(0xFF1E0B36), surfaceContainer = Color(0xFF1E0B36),
        surfaceContainerHigh = Color(0xFF1E0B36), surfaceContainerHighest = Color(0xFF1E0B36),
        outline = Color(0xFF8A78AD), outlineVariant = Color(0xFF3B1673),
        error = Color(0xFFFF4FA8), onError = Color(0xFF12061F),
        errorContainer = Color(0xFFD6116E), onErrorContainer = Color.White
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Color(0xFF18E0FF), onAccent = Color(0xFF12061F),
        success = Color(0xFF4BE38F), warning = Color(0xFFFFC266), danger = Color(0xFFFF4FA8),
        info = Color(0xFF7FC8FF), subtle = Color(0xFFA898C4)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFFF2E97), greetingGlow = Color(0xB3FF2E97),
        labelColor = Color(0xFF18E0FF),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        cardOutline = Color(0xFF18E0FF), // 752
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), chipActiveContent = Color(0xFF18E0FF), chipActiveBorder = Color(0xFF18E0FF),
        mainButtonBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFFFF2E97)), mainButtonContent = Color(0xFF12002B), mainButtonBorder = Color(0xFFFF2E97),
        fabBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFFFF2E97)), fabContent = Color(0xFF12002B),
        navIndicatorBrush = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), navIndicatorRing = 2.dp to Color(0xFF18E0FF),
        outlineColor = Color(0xFF3B1673), buttonBorder = Color(0xFF18E0FF), glow = Color(0x7318E0FF), glowCards = true, glowOutlined = true, glowNav = true, glowBar = true,
        barBrush = SolidColor(Color(0xFF12002B)), barContent = Color(0xFFFFF1F8), barTitle = Color(0xFFFFF1F8),
        barRules = listOf(2.dp to Color(0xFFFF2E97)),
        navColor = Color(0xFF12002B), navRule = Color(0xFF3B1673), navIndicator = Color(0xFF3B1673), navActiveContent = Color(0xFF18E0FF)
    )
)

val NEON_NIGHTS = AppStyle(
    id = "NEON_NIGHTS",
    name = "Neon Nights",
    description = "Neonlicht bei Nacht: Violett, Pink und Cyan",
    light = NeonNightsLight,
    dark = NeonNightsDark,
    headingFont = RajdhaniHeading,
    corner = 14.dp,
    // 747: full style-sheet look (Claas 17.12.2026): neon lines, glow on actions and active chips in the dark
    // look, Rajdhani throughout. Overdue: filled magenta in both looks.
    spec = StyleSpec(
        greetingFont = de.chc.rechnung.ui.theme.MonotonGreeting, greetingSp = 34f,
        buttonShape = RoundedCornerShape(12.dp), chipShape = StyleShapes.pill, cardShape = RoundedCornerShape(14.dp),
        inputShape = RoundedCornerShape(12.dp), fabShape = StyleShapes.circle, outline = 2.dp,
        buttonFont = RajdhaniHeading, buttonLetterSpacing = 1.5.sp, bodyFont = RajdhaniBody, labelFont = RajdhaniHeading, labelCaps = true, labelLetterSpacing = 1.68.sp, chipFont = RajdhaniHeading, buttonCaps = true, barTitleCaps = true, badgeShape = StyleShapes.pill, filledOverdue = true
    )
)
