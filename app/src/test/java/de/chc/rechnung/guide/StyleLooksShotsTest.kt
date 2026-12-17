package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.StyleChoice
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Optional styles (S1, Claas 17.12.2026): every style in light and dark, phone and tablet – Start, invoice list,
 * invoice editor – for review before the style ships. One subclass set per style; TEST data only.
 */
abstract class StyleLooksWalk : GuideHarness() {
    abstract val styleId: String
    abstract val dark: Boolean
    abstract val phone: Boolean

    @Test fun walk() {
        seedBase(); seedStyleData(app)
        runBlocking {
            app.settingsRepository.setUiChoice(StyleChoice.KEY, styleId)
            app.settingsRepository.setUiChoice(DarkChoice.KEY, if (dark) DarkChoice.DARK else DarkChoice.LIGHT)
        }
        val p = "STYLE_${styleId}_${if (dark) "dunkel" else "hell"}_${if (phone) "phone" else "tablet"}"
        startApp()
        goTo("Start"); compose.waitForIdle()
        waitForText("Belege & Ausgaben ansehen")
        shot("${p}_01_start")
        goTo("Rechnungen")
        waitFor(hasText("-001", substring = true) and hasClickAction())
        shot("${p}_02_rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Aus Katalog")
        shot("${p}_03_neue_rechnung")
        // Loud warning (rule 7): colorScheme.error as banner, border and confirm button.
        val discard = compose.onNode(hasText("Eingaben verwerfen") and hasClickAction(), useUnmergedTree = false)
        scrollTo(discard); tap(discard)
        waitForText("Alles, was Sie hier eingegeben haben", substring = true)
        shot("${p}_04_warnung")
    }
}

private const val STYLE_TAB = "w1333dp-h800dp-land-hdpi"
private const val STYLE_PHONE = "w360dp-h780dp-port-xxhdpi"

// ---------------------------------------------------------------- Klare Linie
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleKlareLinieLightTabletTest : StyleLooksWalk() { override val styleId = "KLARE_LINIE"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleKlareLinieDarkTabletTest : StyleLooksWalk() { override val styleId = "KLARE_LINIE"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleKlareLinieLightPhoneTest : StyleLooksWalk() { override val styleId = "KLARE_LINIE"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleKlareLinieDarkPhoneTest : StyleLooksWalk() { override val styleId = "KLARE_LINIE"; override val dark = true; override val phone = true }

// ---------------------------------------------------------------- Nordlicht II (default, for comparison)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleNordlichtIILightTabletTest : StyleLooksWalk() { override val styleId = "NORDLICHT_II"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleNordlichtIIDarkTabletTest : StyleLooksWalk() { override val styleId = "NORDLICHT_II"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleNordlichtIILightPhoneTest : StyleLooksWalk() { override val styleId = "NORDLICHT_II"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleNordlichtIIDarkPhoneTest : StyleLooksWalk() { override val styleId = "NORDLICHT_II"; override val dark = true; override val phone = true }

// ---------------------------------------------------------------- Nordlicht Noir
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleNordlichtNoirLightTabletTest : StyleLooksWalk() { override val styleId = "NORDLICHT_NOIR"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleNordlichtNoirDarkTabletTest : StyleLooksWalk() { override val styleId = "NORDLICHT_NOIR"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleNordlichtNoirLightPhoneTest : StyleLooksWalk() { override val styleId = "NORDLICHT_NOIR"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleNordlichtNoirDarkPhoneTest : StyleLooksWalk() { override val styleId = "NORDLICHT_NOIR"; override val dark = true; override val phone = true }

// ---------------------------------------------------------------- DRIVE_IN
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleDriveInLightTabletTest : StyleLooksWalk() { override val styleId = "DRIVE_IN"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleDriveInLightPhoneTest : StyleLooksWalk() { override val styleId = "DRIVE_IN"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleDriveInDarkTabletTest : StyleLooksWalk() { override val styleId = "DRIVE_IN"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleDriveInDarkPhoneTest : StyleLooksWalk() { override val styleId = "DRIVE_IN"; override val dark = true; override val phone = true }

// ---------------------------------------------------------------- SCHUTZRAUM
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleSchutzraumLightTabletTest : StyleLooksWalk() { override val styleId = "SCHUTZRAUM"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleSchutzraumLightPhoneTest : StyleLooksWalk() { override val styleId = "SCHUTZRAUM"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleSchutzraumDarkTabletTest : StyleLooksWalk() { override val styleId = "SCHUTZRAUM"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleSchutzraumDarkPhoneTest : StyleLooksWalk() { override val styleId = "SCHUTZRAUM"; override val dark = true; override val phone = true }

// ---------------------------------------------------------------- WERK_17
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleWerk17LightTabletTest : StyleLooksWalk() { override val styleId = "WERK_17"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleWerk17LightPhoneTest : StyleLooksWalk() { override val styleId = "WERK_17"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleWerk17DarkTabletTest : StyleLooksWalk() { override val styleId = "WERK_17"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleWerk17DarkPhoneTest : StyleLooksWalk() { override val styleId = "WERK_17"; override val dark = true; override val phone = true }

// ---------------------------------------------------------------- ANSTOSS
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleAnstossLightTabletTest : StyleLooksWalk() { override val styleId = "ANSTOSS"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleAnstossLightPhoneTest : StyleLooksWalk() { override val styleId = "ANSTOSS"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleAnstossDarkTabletTest : StyleLooksWalk() { override val styleId = "ANSTOSS"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleAnstossDarkPhoneTest : StyleLooksWalk() { override val styleId = "ANSTOSS"; override val dark = true; override val phone = true }

// ---------------------------------------------------------------- NEON_NIGHTS
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleNeonNightsLightTabletTest : StyleLooksWalk() { override val styleId = "NEON_NIGHTS"; override val dark = false; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleNeonNightsLightPhoneTest : StyleLooksWalk() { override val styleId = "NEON_NIGHTS"; override val dark = false; override val phone = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_TAB)
class StyleNeonNightsDarkTabletTest : StyleLooksWalk() { override val styleId = "NEON_NIGHTS"; override val dark = true; override val phone = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = STYLE_PHONE)
class StyleNeonNightsDarkPhoneTest : StyleLooksWalk() { override val styleId = "NEON_NIGHTS"; override val dark = true; override val phone = true }
