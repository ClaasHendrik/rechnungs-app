package de.chc.rechnung.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp

/*
 * 742 (S1, Claas 17.12.2026): style setting. Nordlicht II is the app itself (default); optional styles follow,
 * each with a light and a dark look. A style changes colours, corner shapes and the heading font only – body
 * text, numbers and amounts always stay in the app's plain font (DM Sans, or Atkinson Hyperlegible when
 * "Besonders gut lesbar" is on, which also wins over a heading font). Every look must pass the contrast check
 * in StyleContrastTest before it is added to [AppStyles.all].
 */

/** One look (light or dark) of a style. */
data class StyleLook(val colors: ColorScheme, val palette: AppPalette)

data class AppStyle(
    /** Stored in the settings – never change an id once a style has shipped. */
    val id: String,
    val name: String,
    /** One short line for the setting. */
    val description: String,
    val light: StyleLook,
    val dark: StyleLook,
    /** Headlines and large titles only; null = the app font. */
    val headingFont: FontFamily? = null,
    /** Corner radius of cards, buttons and dialogs; null = Material default. */
    val corner: Dp? = null
)

object AppStyles {
    val NORDLICHT_II = AppStyle(
        id = "NORDLICHT_II",
        name = "Nordlicht II",
        description = "Der Standard von Kontor",
        light = StyleLook(NordlichtLightColors, NordlichtLightPalette),
        dark = StyleLook(NordlichtDarkColors, NordlichtDarkPalette)
    )

    /** In the order shown in the setting. Only complete styles (both looks, contrast checked) go in here. */
    val all: List<AppStyle> = listOf(
        NORDLICHT_II,
        de.chc.rechnung.ui.theme.styles.KLARE_LINIE,
        de.chc.rechnung.ui.theme.styles.NORDLICHT_NOIR,
        de.chc.rechnung.ui.theme.styles.DRIVE_IN,
        de.chc.rechnung.ui.theme.styles.SCHUTZRAUM,
        de.chc.rechnung.ui.theme.styles.WERK_17,
        de.chc.rechnung.ui.theme.styles.ANSTOSS,
        de.chc.rechnung.ui.theme.styles.NEON_NIGHTS
    )

    fun byId(id: String): AppStyle = all.firstOrNull { it.id == id } ?: NORDLICHT_II
}

/** Setting: which style. */
object StyleChoice {
    const val KEY = "style"
    val DEFAULT = AppStyles.NORDLICHT_II.id
}

/** Setting: light or dark (742, Claas 17.12.: default follows Android, as before). */
object DarkChoice {
    const val KEY = "darkMode"
    const val SYSTEM = "SYSTEM"
    const val LIGHT = "LIGHT"
    const val DARK = "DARK"
    val all = listOf(SYSTEM, LIGHT, DARK)
    fun label(v: String) = when (v) { LIGHT -> "Immer hell"; DARK -> "Immer dunkel"; else -> "Wie Android" }
}
