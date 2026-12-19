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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.sp

/*
 * Optional style "Nordlicht Noir" (S1, Claas 17.12.2026; source: brand/styles/, style samples round 2).
 * Nordlicht II in a dinner jacket: tuxedo black, gold, midnight navy. Gold is the main action (accent fill) and,
 * in dark, the active colour; in light the active colour is Midnight Navy (gold text on white would fail contrast).
 * Heading font Cormorant SC Bold (SIL OFL, subset to Latin), body text and figures stay in the app font. Sharp corners.
 * Loud warning (rule 7): red (light C1121F, dark FF4D4F), clearly apart from the gold accent.
 */

private val Tuxedo = Color(0xFF0A0A0A)
private val Ivory = Color(0xFFF7F4EC)
private val IceWhite = Color(0xFFF9F9FB)
private val Gold = Color(0xFFD4AF37)

/** Cormorant SC Bold instead of Cinzel (style sample): Cinzel is ~23 % wider than the app font and broke phone titles. */
val JostBody = FontFamily(
    Font(R.font.jost_regular, FontWeight.Normal),
    Font(R.font.jost_medium, FontWeight.Medium),
    Font(R.font.jost_bold, FontWeight.SemiBold),
    Font(R.font.jost_bold, FontWeight.Bold)
)

val CormorantHeading = FontFamily(Font(R.font.cormorant_sc_bold, FontWeight.Bold))

private val NoirLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFF0B1D33), onPrimary = IceWhite,
        primaryContainer = Color(0xFFE4E8EF), onPrimaryContainer = Tuxedo,
        secondary = Color(0xFF4A525A), onSecondary = Color.White,
        secondaryContainer = Color(0xFFEFE3BF), onSecondaryContainer = Tuxedo,
        tertiary = Color(0xFF2B6E45),
        background = Ivory, onBackground = Tuxedo, surface = Ivory, onSurface = Tuxedo,
        surfaceVariant = Color(0xFFEEEAE0), onSurfaceVariant = Color(0xFF4A525A),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
        outline = Color(0xFF4A525A), outlineVariant = Color(0xFFDCD6C8),
        error = Color(0xFFC1121F), onError = Color.White,
        errorContainer = Color(0xFF8E1B24), onErrorContainer = Color(0xFFF9F9FB)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Gold, onAccent = Tuxedo,
        success = Color(0xFF2B6E45), warning = Color(0xFF7A5A0E), danger = Color(0xFFC1121F),
        info = Color(0xFF1F4F8A), subtle = Color(0xFF5A6068)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFF7A5C10),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), chipActiveContent = Color(0xFF7A5C10), chipActiveBorder = Color(0xFFA8862A),
        mainButtonBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFEBCB66), Color(0xFFA8862A), Color(0xFFA8862A))), mainButtonContent = Color(0xFF0A0A0A), mainButtonBorder = Color(0xFFEBCB66),
        fabBrush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFF0D474), Color(0xFFA8862A), Color(0xFF9A7A22))), fabContent = Color(0xFF0A0A0A), fabRing = 1.dp to Color(0xFFF0D474),
        navIndicatorBrush = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), navIndicatorRing = 1.dp to Color(0xFFA8862A), navIndicatorRadius = 2.dp, navActiveContent = Color(0xFF7A5C10), overdueInnerLine = Color(0xFFD9A0A5),
        outlineColor = Color(0xFFA08A5C), buttonBorder = Color(0xFFA8862A), cardRing = Color(0xFFDCD6C8), kpiBrush = SolidColor(Color(0xFF0B1D33)), kpiContent = Color(0xFFF9F9FB), kpiLabel = Color(0xFFD4AF37),
        // 753 (audit B): light bar as on the sheet – ivory with a dark-gold title and a double rule.
        barBrush = SolidColor(Color(0xFFF7F4EC)), barContent = Color(0xFF0A0A0A), barTitle = Color(0xFF7A5C10),
        barRules = listOf(1.dp to Color(0xFFA8862A), 3.dp to Color(0xFFF7F4EC), 1.dp to Color(0xFFA08A5C)),
        navColor = Color.White, navRule = Color(0xFFA08A5C), navIndicator = Color(0xFFEFE3BF)
    )
)

private val NoirDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Gold, onPrimary = Tuxedo,
        primaryContainer = Color(0xFF2E2714), onPrimaryContainer = IceWhite,
        secondary = Color(0xFFA9AEB4), onSecondary = Tuxedo,
        secondaryContainer = Color(0xFF1E2A3D), onSecondaryContainer = IceWhite,
        tertiary = Color(0xFF8FC9A2),
        background = Tuxedo, onBackground = IceWhite, surface = Tuxedo, onSurface = IceWhite,
        surfaceVariant = Color(0xFF050505), onSurfaceVariant = Color(0xFFA9AEB4),
        surfaceContainerLowest = Color(0xFF15171B), surfaceContainerLow = Color(0xFF15171B), surfaceContainer = Color(0xFF15171B),
        surfaceContainerHigh = Color(0xFF15171B), surfaceContainerHighest = Color(0xFF15171B),
        outline = Color(0xFF8C7853), outlineVariant = Color(0xFF2A2E33),
        error = Color(0xFFFF4D4F), onError = Tuxedo,
        errorContainer = Color(0xFF8E1B24), onErrorContainer = Color(0xFFF9F9FB)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Gold, onAccent = Tuxedo,
        success = Color(0xFF8FC9A2), warning = Color(0xFFF0B860), danger = Color(0xFFFF4D4F),
        info = Color(0xFF7FA6D9), subtle = Color(0xFF9AA0A8)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFD4AF37),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), chipActiveContent = Color(0xFFD4AF37), chipActiveBorder = Color(0xFFD4AF37),
        mainButtonBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFEBCB66), Color(0xFFD4AF37), Color(0xFFA8862A))), mainButtonContent = Color(0xFF0A0A0A), mainButtonBorder = Color(0xFFEBCB66),
        fabBrush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFF0D474), Color(0xFFD4AF37), Color(0xFF9A7A22))), fabContent = Color(0xFF0A0A0A), fabRing = 1.dp to Color(0xFFF0D474),
        navIndicatorBrush = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent), navIndicatorRing = 1.dp to Color(0xFFD4AF37), navIndicatorRadius = 2.dp, overdueInnerLine = Color(0xFFD9A0A5),
        outlineColor = Color(0xFF8C7853), buttonBorder = Gold, cardRing = Color(0xFF2E2A20), kpiBrush = SolidColor(Color(0xFF0B1D33)), kpiContent = Color(0xFFF9F9FB), kpiLabel = Color(0xFFD4AF37),
        barBrush = SolidColor(Color(0xFF050505)), barContent = IceWhite, barTitle = Gold,
        barRules = listOf(1.dp to Gold, 3.dp to Color(0xFF050505), 1.dp to Color(0xFF8C7853)),
        navColor = Color(0xFF050505), navRule = Color(0xFF8C7853), navIndicator = Color(0xFF2E2714), navActiveContent = Gold
    )
)

val NORDLICHT_NOIR = AppStyle(
    id = "NORDLICHT_NOIR",
    name = "Nordlicht Noir",
    description = "Schwarz und Gold, edel und ruhig",
    light = NoirLight,
    dark = NoirDark,
    headingFont = CormorantHeading,
    corner = 2.dp,
    // 747: full style-sheet look (Claas 17.12.2026): hairline frames, a second ring around cards, engraved capitals
    // on buttons, a round gold "+" and a black bar with a double gold rule. Inputs get a hairline box (tweak).
    spec = StyleSpec(
        greetingFont = de.chc.rechnung.ui.theme.CinzelGreeting, greetingSp = 15f, greetingCaps = true, greetingLetterSpacing = 3.3.sp,
        buttonShape = RoundedCornerShape(2.dp), chipShape = RoundedCornerShape(2.dp), cardShape = RoundedCornerShape(2.dp),
        inputShape = RoundedCornerShape(2.dp), fabShape = CircleShape, outline = 1.dp,
        buttonFont = CormorantHeading, buttonLetterSpacing = 0.8.sp, buttonFontScale = 1.2f, bodyFont = JostBody, labelFont = JostBody, labelCaps = true, labelLetterSpacing = 2.64.sp, badgeShape = RoundedCornerShape(2.dp), filledOverdue = true
    )
)
