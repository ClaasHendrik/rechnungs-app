package de.chc.rechnung.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import de.chc.rechnung.R
import kotlinx.coroutines.flow.flowOf

/*
 * Nordlicht II (Coors · CHC brand system v3.0), "UI tokens — light and dark", applied to the
 * app from 0.8.2 (Claas, 29.11.2026). Standing rule: ease of use and legibility win over the
 * guide; every deviation is listed in docs/decisions-log.md.
 */

/** Colours the Material scheme has no slot for. */
data class AppPalette(
    /** Primary button background (guide: accent-fill). */
    val accentFill: Color,
    /** Text/icons on [accentFill] — Midnight, never white (guide). */
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    /** "In progress / on the way" — not in the guide; Sky, darkened for contrast on light. */
    val info: Color,
    /** Captions, placeholders, neutral status (guide: ink-subtle). */
    val subtle: Color,
    /** Module colours (approved 28.11.): only as small, muted markers. */
    val moduleInvoices: Color,
    val moduleOffers: Color,
    val moduleOrders: Color,
    val moduleNeutral: Color,
    /** 740: module "Zeiten" – Purple (brand Nordlicht II). Graphic only, never text on Snow. */
    val moduleZeiten: Color = Color(0xFFB6A7F2)
)

internal val NordlichtLightPalette = AppPalette(
    accentFill = Color(0xFFE85A4A), onAccent = Color(0xFF101A33),
    success = Color(0xFF2B7449), warning = Color(0xFF8A5A12), danger = Color(0xFFC8102E),
    info = Color(0xFF1F5F94), subtle = Color(0xFF5D677C),
    moduleInvoices = Color(0xFFE85A4A), moduleOffers = Color(0xFFF28DB2), moduleOrders = Color(0xFF6FB8F0),
    moduleNeutral = Color(0xFFA9B2C3)
)

internal val NordlichtDarkPalette = AppPalette(
    accentFill = Color(0xFFF2826F), onAccent = Color(0xFF101A33),
    success = Color(0xFF86C79B), warning = Color(0xFFE6B566), danger = Color(0xFFFF5A6E),
    info = Color(0xFF6FB8F0), subtle = Color(0xFF8C96A8),
    moduleInvoices = Color(0xFFF2826F), moduleOffers = Color(0xFFF28DB2), moduleOrders = Color(0xFF6FB8F0),
    moduleNeutral = Color(0xFF4C566B)
)

val LocalAppPalette = staticCompositionLocalOf { NordlichtLightPalette }

/** Shorthand: `AppColors.success` etc. inside composables. */
object AppColors {
    val current: AppPalette @Composable get() = LocalAppPalette.current
}

internal val NordlichtLightColors = lightColorScheme(
    primary = Color(0xFFC2412F),            // accent: active state, links, focus
    onPrimary = Color.White,                // on the darker accent (5.5:1); the guide's "never white" is for accent-fill
    primaryContainer = Color(0xFFFBE3DE),   // muted coral tint (selection, FAB)
    onPrimaryContainer = Color(0xFF101A33),
    secondary = Color(0xFF4C566B),          // ink-muted
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE3DE), // selected list entry / nav indicator: muted coral
    onSecondaryContainer = Color(0xFF101A33),
    tertiary = Color(0xFF2B7449),
    background = Color(0xFFF5F6F8),         // surface (Snow)
    onBackground = Color(0xFF101A33),       // ink (Midnight)
    surface = Color(0xFFF5F6F8),
    onSurface = Color(0xFF101A33),
    surfaceVariant = Color(0xFFECEEF2),     // surface-sunken
    onSurfaceVariant = Color(0xFF4C566B),
    surfaceContainerLowest = Color.White,   // surface-raised: cards, dialogs, inputs
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    outline = Color(0xFF4C566B),            // line-strong (inputs, 3:1+)
    outlineVariant = Color(0xFFDDE1E8),     // hairlines
    // 743 (rule 7, Claas 17.12.2026): a loud red for warnings before anything that can't be undone, and for
    // overdue money – clearly different from the coral accent. Was the muted brick A8322A.
    error = Color(0xFFC8102E),
    onError = Color.White,
    errorContainer = Color(0xFFFFE3E8),
    onErrorContainer = Color(0xFF5A0A16)
)

internal val NordlichtDarkColors = darkColorScheme(
    primary = Color(0xFFF2826F),
    onPrimary = Color(0xFF101A33),
    primaryContainer = Color(0xFF4A2E3A),
    onPrimaryContainer = Color(0xFFF5F6F8),
    secondary = Color(0xFFA9B2C3),
    onSecondary = Color(0xFF101A33),
    secondaryContainer = Color(0xFF4A2E3A),
    onSecondaryContainer = Color(0xFFF5F6F8),
    tertiary = Color(0xFF86C79B),
    background = Color(0xFF101A33),
    onBackground = Color(0xFFF5F6F8),
    surface = Color(0xFF101A33),
    onSurface = Color(0xFFF5F6F8),
    surfaceVariant = Color(0xFF0B1226),
    onSurfaceVariant = Color(0xFFA9B2C3),
    surfaceContainerLowest = Color(0xFF1A2647),
    surfaceContainerLow = Color(0xFF1A2647),
    surfaceContainer = Color(0xFF1A2647),
    surfaceContainerHigh = Color(0xFF1A2647),
    surfaceContainerHighest = Color(0xFF1A2647),
    outline = Color(0xFFA9B2C3),
    outlineVariant = Color(0xFF2A3658),
    error = Color(0xFFFF5A6E),               // 743: loud red, dark look
    onError = Color(0xFF101A33),
    errorContainer = Color(0xFF4A0F1C),
    onErrorContainer = Color(0xFFFFE3E8)
)

val DmSans = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_medium, FontWeight.SemiBold),
    Font(R.font.dm_sans_bold, FontWeight.Bold)
)

val DmMono = FontFamily(
    Font(R.font.dm_mono_regular, FontWeight.Normal),
    Font(R.font.dm_mono_medium, FontWeight.Medium)
)

/** "Besonders gut lesbar": Atkinson Hyperlegible (Braille Institute) — clearly distinct letters. */
val Hyperlegible = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_regular, FontWeight.Medium),
    Font(R.font.atkinson_bold, FontWeight.SemiBold),
    Font(R.font.atkinson_bold, FontWeight.Bold)
)

/** 756 (A8): figure fonts. One weight each; every weight maps to it, so a bold amount is never synthesised. */
private fun singleWeight(res: Int) = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { Font(res, it) })
val RobotoMonoFigures = singleWeight(R.font.roboto_mono_medium)
val ShareTechMonoFigures = singleWeight(R.font.share_tech_mono_regular)
val TekoFigures = singleWeight(R.font.teko_medium)
val NunitoExtraBoldFigures = singleWeight(R.font.nunito_extrabold)
// 757 (A16): greeting fonts – one line on Start only, never for data.
val ComicNeueGreeting = singleWeight(R.font.comic_neue_bold)
val YellowtailGreeting = singleWeight(R.font.yellowtail_regular)
val SairaStencilGreeting = singleWeight(R.font.saira_stencil_one_regular)
val MonotonGreeting = singleWeight(R.font.monoton_regular)
val CinzelGreeting = singleWeight(R.font.cinzel_semibold)
val PassionOneGreeting = singleWeight(R.font.passion_one_bold)
val Exo2Greeting = singleWeight(R.font.exo2_black_italic)

/**
 * 756 (A8): [base] for an amount or key figure – in the style's figures font when it has one and the text is big enough;
 * unchanged with „Besonders gut lesbar“ (Atkinson for all text, spec rule 5).
 */
@Composable
fun figures(base: TextStyle): TextStyle {
    val spec = LocalStyleSpec.current
    val f = spec.figuresFont ?: return base
    if (MaterialTheme.typography.bodyLarge.fontFamily == Hyperlegible) return base
    if (spec.figuresMinSp > 0f && (!base.fontSize.isSp || base.fontSize.value < spec.figuresMinSp)) return base
    return base.copy(fontFamily = f)
}

/** Setting key and values for Optionen → App → Schrift. */
object FontChoice {
    const val KEY = "font"
    const val STANDARD = "STANDARD"
    const val LEGIBLE = "LEGIBLE"
}

private fun TextStyle.withFamily(family: FontFamily, legible: Boolean): TextStyle =
    if (!legible) copy(fontFamily = family)
    // More space between letters and lines (what measurably helps reading) — Material sizes kept,
    // so the text still follows the Android text-size setting.
    else copy(fontFamily = family, letterSpacing = 0.02.em, lineHeight = if (fontSize.isSp) (fontSize.value * 1.5f).let { androidx.compose.ui.unit.TextUnit(it, androidx.compose.ui.unit.TextUnitType.Sp) } else lineHeight)

internal fun typographyFor(legible: Boolean, headingFont: FontFamily? = null, bodyFont: FontFamily? = null): Typography {
    val base = Typography()
    // 747: a style's body font (full look); „Besonders gut lesbar“ always wins.
    val f = if (legible) Hyperlegible else bodyFont ?: DmSans
    // 742: a style's heading font only for display/headline/titleLarge, never when "Besonders gut lesbar" is on.
    val h = if (legible || headingFont == null) f else headingFont
    return Typography(
        displayLarge = base.displayLarge.withFamily(h, legible), displayMedium = base.displayMedium.withFamily(h, legible), displaySmall = base.displaySmall.withFamily(h, legible),
        headlineLarge = base.headlineLarge.withFamily(h, legible), headlineMedium = base.headlineMedium.withFamily(h, legible), headlineSmall = base.headlineSmall.withFamily(h, legible),
        titleLarge = base.titleLarge.withFamily(h, legible), titleMedium = base.titleMedium.withFamily(f, legible), titleSmall = base.titleSmall.withFamily(f, legible),
        bodyLarge = base.bodyLarge.withFamily(f, legible), bodyMedium = base.bodyMedium.withFamily(f, legible), bodySmall = base.bodySmall.withFamily(f, legible),
        labelLarge = base.labelLarge.withFamily(f, legible), labelMedium = base.labelMedium.withFamily(f, legible), labelSmall = base.labelSmall.withFamily(f, legible)
    )
}

@Composable
fun RechnungTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme() // Claas: follow the device setting (default of DarkChoice)
    val app = LocalContext.current.applicationContext as? de.chc.rechnung.RechnungApp
    val fontFlow = remember(app) { app?.settingsRepository?.uiChoice(FontChoice.KEY, FontChoice.STANDARD) ?: flowOf(FontChoice.STANDARD) }
    val styleFlow = remember(app) { app?.settingsRepository?.uiChoice(StyleChoice.KEY, StyleChoice.DEFAULT) ?: flowOf(StyleChoice.DEFAULT) }
    val darkFlow = remember(app) { app?.settingsRepository?.uiChoice(DarkChoice.KEY, DarkChoice.SYSTEM) ?: flowOf(DarkChoice.SYSTEM) }
    val font by fontFlow.collectAsState(initial = FontChoice.STANDARD)
    val styleId by styleFlow.collectAsState(initial = StyleChoice.DEFAULT)
    val darkMode by darkFlow.collectAsState(initial = DarkChoice.SYSTEM)
    val dark = when (darkMode) { DarkChoice.LIGHT -> false; DarkChoice.DARK -> true; else -> systemDark }
    val style = AppStyles.byId(styleId)
    val look = if (dark) style.dark else style.light
    val legible = font == FontChoice.LEGIBLE
    val typography = remember(legible, style) { typographyFor(legible, style.headingFont, style.spec.bodyFont) }
    val shapes = remember(style) {
        val r = style.corner
        if (r == null) androidx.compose.material3.Shapes()
        else androidx.compose.material3.Shapes(
            extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(r / 3),
            small = androidx.compose.foundation.shape.RoundedCornerShape(r / 2),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(r),
            large = androidx.compose.foundation.shape.RoundedCornerShape(r),
            extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(r * 2)
        )
    }
    CompositionLocalProvider(
        LocalAppPalette provides look.palette, LocalDarkTheme provides dark,
        LocalStyleSpec provides style.spec, LocalLookExtras provides look.extras
    ) {
        MaterialTheme(colorScheme = look.colors, typography = typography, shapes = shapes, content = content)
    }
}

/** 742: true when the app shows its dark look (Android setting or the in-app choice). Use instead of isSystemInDarkTheme(). */
val LocalDarkTheme = staticCompositionLocalOf { false }
