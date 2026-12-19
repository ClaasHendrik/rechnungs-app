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
 * Optional style "Werk 17" (S1, Claas 17.12.2026; source: brand/styles/, style samples).
 * Industrial workshop: concrete and steel, signal orange for the main action, terminal green for "done".
 * Heading font Saira Condensed Bold, shipped UNMODIFIED (its OFL reserves the name "Saira"); body text and figures stay in the app font.
 * Loud warning (rule 7): a pinkish red (light C8102E, dark FF5C7A), kept apart from the signal orange by hue; in dark the two have the same brightness, so the warning always comes with its icon and "!" header.
 * Every look passes StyleContrastTest (WCAG AA).
 */

val SairaHeading = FontFamily(Font(R.font.saira_condensed_bold, FontWeight.Bold))

val SairaCondensedText = FontFamily(
    Font(R.font.saira_condensed_regular, FontWeight.Normal),
    Font(R.font.saira_condensed_medium, FontWeight.Medium),
    Font(R.font.saira_condensed_bold, FontWeight.SemiBold),
    Font(R.font.saira_condensed_bold, FontWeight.Bold)
)

private val Werk17Light = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFFA84300), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFE0CC), onPrimaryContainer = Color(0xFF121417),
        secondary = Color(0xFF4A5058), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDDE0E4), onSecondaryContainer = Color(0xFF121417),
        tertiary = Color(0xFF1E7A3C),
        background = Color(0xFFECEDEE), onBackground = Color(0xFF121417), surface = Color(0xFFECEDEE), onSurface = Color(0xFF121417),
        surfaceVariant = Color(0xFFE0E2E5), onSurfaceVariant = Color(0xFF4A5058),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFFFFFFF),
        outline = Color(0xFF4A5058), outlineVariant = Color(0xFFD0D4D9),
        error = Color(0xFFC8102E), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFF6B00), onErrorContainer = Color(0xFF121417)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Color(0xFFFF6B00), onAccent = Color(0xFF121417),
        success = Color(0xFF1E7A3C), warning = Color(0xFF7A5200), danger = Color(0xFFC8102E),
        info = Color(0xFF1F5F94), subtle = Color(0xFF555B63)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFA84300),
        labelColor = Color(0xFF7A5A00),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        cardOutline = Color(0xFFB07F00), // 752: yellow card border from the sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFFFF6B00)), chipActiveContent = Color(0xFF121417), chipActiveBorder = Color(0xFFFF6B00),
        fabShadowColor = Color(0xFFB07F00), fabRing = 2.dp to Color(0xFFECEDEE), navIndicatorRadius = 3.dp,
        outlineColor = Color(0xFF8A9098), shadowColor = Color.Black, buttonBorder = Color(0xFFB07F00),
        barBrush = Brush.verticalGradient(listOf(Color(0xFF2A2E33), Color(0xFF1C1F23))), barContent = Color(0xFFF6EEDC), barTitle = Color(0xFFE8E4DC),
        barStripes = Color(0xFFE5A910) to Color(0xFF1C1F23),
        navColor = Color.White, navRule = Color(0xFFD5D8DC), navIndicator = Color(0xFFFF6B00), navActiveContent = Color(0xFF121417)
    )
)

private val Werk17Dark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Color(0xFFFF8A3D), onPrimary = Color(0xFF121417),
        primaryContainer = Color(0xFF4A2410), onPrimaryContainer = Color(0xFFE8EAED),
        secondary = Color(0xFFA7ADB5), onSecondary = Color(0xFF121417),
        secondaryContainer = Color(0xFF2A2E33), onSecondaryContainer = Color(0xFFE8EAED),
        tertiary = Color(0xFF3DDC84),
        background = Color(0xFF121417), onBackground = Color(0xFFE8EAED), surface = Color(0xFF121417), onSurface = Color(0xFFE8EAED),
        surfaceVariant = Color(0xFF0C0E10), onSurfaceVariant = Color(0xFFA7ADB5),
        surfaceContainerLowest = Color(0xFF1C1F23), surfaceContainerLow = Color(0xFF1C1F23), surfaceContainer = Color(0xFF1C1F23),
        surfaceContainerHigh = Color(0xFF1C1F23), surfaceContainerHighest = Color(0xFF1C1F23),
        outline = Color(0xFF7A828C), outlineVariant = Color(0xFF2A2E33),
        error = Color(0xFFFF5C7A), onError = Color(0xFF121417),
        errorContainer = Color(0xFFFF6B00), onErrorContainer = Color(0xFF121417)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Color(0xFFFF6B00), onAccent = Color(0xFF121417),
        success = Color(0xFF3DDC84), warning = Color(0xFFE5A910), danger = Color(0xFFFF5C7A),
        info = Color(0xFF6FB8F0), subtle = Color(0xFF959CA6)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFFF6B00),
        labelColor = Color(0xFFE5A910),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        cardOutline = Color(0xFFE5A910), // 752
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFFFF6B00)), chipActiveContent = Color(0xFF121417), chipActiveBorder = Color(0xFFFF6B00),
        fabShadowColor = Color(0xFFE5A910), fabRing = 2.dp to Color(0xFF121417), navIndicatorRadius = 3.dp,
        outlineColor = Color(0xFF6C727A), shadowColor = Color.Black, buttonBorder = Color(0xFFE5A910),
        barBrush = Brush.verticalGradient(listOf(Color(0xFF2A2E33), Color(0xFF1C1F23))), barContent = Color(0xFFF6EEDC), barTitle = Color(0xFFF6EEDC),
        barStripes = Color(0xFFE5A910) to Color(0xFF1C1F23),
        navColor = Color(0xFF1C1F23), navRule = Color(0xFF2A2E33), navIndicator = Color(0xFFFF6B00), navActiveContent = Color(0xFF121417)
    )
)

val WERK_17 = AppStyle(
    id = "WERK_17",
    name = "Werk 17",
    description = "Werkstatt: Stahl, Signalorange, Warnstreifen",
    light = Werk17Light,
    dark = Werk17Dark,
    headingFont = SairaHeading,
    corner = 2.dp,
    // 747: full style-sheet look (Claas 17.12.2026): steel bar with hazard stripes, rivets on cards, hard black
    // shadows, square corners, Saira on buttons. Overdue: signal orange with dark text (both looks).
    spec = StyleSpec(
        greetingFont = de.chc.rechnung.ui.theme.SairaStencilGreeting, greetingSp = 30f, greetingCaps = true,
        buttonShape = RoundedCornerShape(2.dp), chipShape = RoundedCornerShape(2.dp), cardShape = RoundedCornerShape(4.dp),
        inputShape = RoundedCornerShape(2.dp), fabShape = RoundedCornerShape(6.dp), outline = 2.dp, shadowOffset = 3.dp,
        buttonFont = SairaHeading, buttonLetterSpacing = 1.3.sp, bodyFont = SairaCondensedText, labelFont = de.chc.rechnung.ui.theme.ShareTechMonoFigures, labelCaps = true, labelLetterSpacing = 1.2.sp, figuresFont = de.chc.rechnung.ui.theme.ShareTechMonoFigures, chipFont = SairaHeading, buttonCaps = true, chipCaps = true, barTitleCaps = true, badgeShape = RoundedCornerShape(2.dp), headingCaps = true, filledOverdue = true, rivets = true
    )
)
