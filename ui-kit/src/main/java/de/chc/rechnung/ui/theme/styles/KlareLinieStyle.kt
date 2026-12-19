package de.chc.rechnung.ui.theme.styles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/*
 * Optional style "Klare Linie" (S1, Claas 17.12.2026; source: brand/styles/, style samples round 1).
 * Clear-line comic album: paper cream, one even black line, flat colours; Signalorange for the main action,
 * Hafenblau for links and active states. Heading font Fredoka SemiBold (SIL OFL, subset to Latin), body text and
 * figures stay in the app font. Module colours stay as in Nordlicht II.
 * Loud warning (rule 7): a true red (light C4161C, dark FF5A5F), kept apart from the orange accent.
 */

private val Ink = Color(0xFF1E1E1E)
private val Paper = Color(0xFFF6F1E4)
private val DarkInk = Color(0xFF1B1A17)

val NunitoBody = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal),
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_bold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold)
)

val FredokaHeading = FontFamily(Font(R.font.fredoka_semibold, FontWeight.SemiBold))

private val KlareLinieLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFF2A5D9A), onPrimary = Color.White,
        primaryContainer = Color(0xFFDCE7F5), onPrimaryContainer = Ink,
        secondary = Color(0xFF4A4A4A), onSecondary = Color.White,
        secondaryContainer = Color(0xFFF8D3BE), onSecondaryContainer = Ink,
        tertiary = Color(0xFF3F6B2F),
        background = Paper, onBackground = Ink, surface = Paper, onSurface = Ink,
        surfaceVariant = Color(0xFFEFE6CF), onSurfaceVariant = Color(0xFF4A4A4A),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
        outline = Ink, outlineVariant = Color(0xFFD9CFB8),
        error = Color(0xFFC4161C), onError = Color.White,
        errorContainer = Color(0xFFC8362E), onErrorContainer = Color.White
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Color(0xFFE2662A), onAccent = Ink,
        success = Color(0xFF3F6B2F), warning = Color(0xFF8A5A0E), danger = Color(0xFFC4161C),
        info = Color(0xFF2A5D9A), subtle = Color(0xFF5A5650)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFF2A5D9A),
        labelColor = Color(0xFF2A5D9A),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFF2A5D9A)), chipActiveContent = Color.White, chipActiveBorder = Color(0xFF1E1E1E), navIndicatorRing = 2.dp to Color(0xFF1E1E1E),
        outlineColor = Ink, barTitle = Color(0xFFB54A14), barRules = listOf(2.dp to Ink),
        navColor = Color.White, navRule = Ink, navIndicator = Color(0xFFE2662A), navActiveContent = Ink
    )
)

private val KlareLinieDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Color(0xFF8DB4E8), onPrimary = Color(0xFF10233D),
        primaryContainer = Color(0xFF1F3A5E), onPrimaryContainer = Paper,
        secondary = Color(0xFFCFC6B2), onSecondary = DarkInk,
        secondaryContainer = Color(0xFF5A2E18), onSecondaryContainer = Paper,
        tertiary = Color(0xFF8CC57A),
        background = DarkInk, onBackground = Paper, surface = DarkInk, onSurface = Paper,
        surfaceVariant = Color(0xFF141310), onSurfaceVariant = Color(0xFFCFC6B2),
        surfaceContainerLowest = Color(0xFF2A2823), surfaceContainerLow = Color(0xFF2A2823), surfaceContainer = Color(0xFF2A2823),
        surfaceContainerHigh = Color(0xFF2A2823), surfaceContainerHighest = Color(0xFF2A2823),
        outline = Color(0xFFCFC6B2), outlineVariant = Color(0xFF3A372F),
        error = Color(0xFFFF5A5F), onError = DarkInk,
        errorContainer = Color(0xFFC8362E), onErrorContainer = Color.White
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Color(0xFFF5A35C), onAccent = DarkInk,
        success = Color(0xFF8CC57A), warning = Color(0xFFE6B566), danger = Color(0xFFFF5A5F),
        info = Color(0xFF8DB4E8), subtle = Color(0xFFADA593)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFF8DB4E8),
        labelColor = Color(0xFF8DB4E8),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFF8DB4E8)), chipActiveContent = Color(0xFF1B1A17), chipActiveBorder = Color(0xFFD9D2C0), navIndicatorRing = 2.dp to Color(0xFFD9D2C0),
        outlineColor = Color(0xFFD9D2C0), barTitle = Color(0xFFF5A35C), barRules = listOf(2.dp to Color(0xFFD9D2C0)),
        navColor = Color(0xFF2A2823), navRule = Color(0xFFD9D2C0), navIndicator = Color(0xFFF5A35C), navActiveContent = DarkInk
    )
)

val KLARE_LINIE = AppStyle(
    id = "KLARE_LINIE",
    name = "Klare Linie",
    description = "Wie ein Comic-Album: klare Linien, flache Farben",
    light = KlareLinieLight,
    dark = KlareLinieDark,
    headingFont = FredokaHeading,
    corner = 6.dp,
    // 747: full style-sheet look (Claas 17.12.2026): one even ink line around buttons, cards, chips and fields.
    spec = StyleSpec(
        greetingFont = de.chc.rechnung.ui.theme.ComicNeueGreeting, greetingSp = 20f,
        buttonShape = RoundedCornerShape(8.dp), chipShape = StyleShapes.pill, cardShape = RoundedCornerShape(6.dp),
        inputShape = RoundedCornerShape(6.dp), outline = 2.dp, buttonFont = FredokaHeading, bodyFont = NunitoBody, labelFont = FredokaHeading, labelCaps = true, labelLetterSpacing = 0.72.sp, figuresFont = de.chc.rechnung.ui.theme.NunitoExtraBoldFigures, chipFont = FredokaHeading, badgeShape = StyleShapes.pill, filledOverdue = true
    )
)
