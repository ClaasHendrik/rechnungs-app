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
 * Style comparison sheet (S, 17.12.2026): ten-odd phone screens per style and look, for Claas to compare the
 * styles side by side (brand/tools/style_samples_sheet.py builds the PDF). Shots: SAMPLE_<ID>_<hell|dunkel>_NN_*.
 */
private const val SAMPLE_PHONE = "w360dp-h780dp-port-xxhdpi"

abstract class StyleSampleWalk : GuideHarness() {
    abstract val styleId: String
    abstract val dark: Boolean

    @Test fun walk() {
        seedBase(); seedStyleData(app)
        runBlocking {
            app.settingsRepository.setUiChoice(StyleChoice.KEY, styleId)
            app.settingsRepository.setUiChoice(DarkChoice.KEY, if (dark) DarkChoice.DARK else DarkChoice.LIGHT)
        }
        val p = "SAMPLE_${styleId}_${if (dark) "dunkel" else "hell"}"
        startApp()
        // M #10: the app opens on Start (landing page HOME, seedStyleData); tapping „Start“ first timed out in long runs
        // (area not yet selectable), so wait for the page itself and only navigate if it is not there.
        if (runCatching { waitForText("To Do", timeoutMs = 15_000) }.isFailure) { goTo("Start"); waitForText("To Do") }
        shot("${p}_01_start")
        goTo("Verkauf"); waitForText("Wiederkehrende Rechnungen")
        shot("${p}_02_verkauf")
        goTo("Rechnungen")
        waitFor(hasText("-001", substring = true) and hasClickAction())
        shot("${p}_03_rechnungen")
        tap(compose.onAllNodes(hasText("-001", substring = true) and hasClickAction())[0])
        waitForText("Zahlungserinnerung & Mahnung")
        shot("${p}_04_rechnung")
        goTo("Rechnungen")
        waitFor(hasContentDescription("Neue Rechnung")); tap(desc("Neue Rechnung"))
        waitForText("Aus Katalog")
        shot("${p}_05_neue_rechnung")
        val discard = compose.onNode(hasText("Eingaben verwerfen") and hasClickAction())
        scrollTo(discard); tap(discard)
        waitForText("Alles, was Sie hier eingegeben haben", substring = true)
        shot("${p}_06_warnung")
        tap(text("Abbrechen"))
        goTo("Kunden"); waitForText("TEST Maria Beispiel")
        shot("${p}_07_kunden")
        tap(text("TEST Maria Beispiel")); waitForText("Rechnungshistorie anzeigen")
        shot("${p}_08_kunde")
        goTo("Geld"); waitForText("Export für Steuerberater")
        shot("${p}_09_geld")
        goTo("Betrieb"); waitForText("Firmendaten & Steuer")
        shot("${p}_10_betrieb")
        goTo("Darstellung"); waitForText("Stil der App")
        shot("${p}_11_darstellung")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleNordlichtIILightTest : StyleSampleWalk() { override val styleId = "NORDLICHT_II"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleNordlichtIIDarkTest : StyleSampleWalk() { override val styleId = "NORDLICHT_II"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleKlareLinieLightTest : StyleSampleWalk() { override val styleId = "KLARE_LINIE"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleKlareLinieDarkTest : StyleSampleWalk() { override val styleId = "KLARE_LINIE"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleNordlichtNoirLightTest : StyleSampleWalk() { override val styleId = "NORDLICHT_NOIR"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleNordlichtNoirDarkTest : StyleSampleWalk() { override val styleId = "NORDLICHT_NOIR"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleDriveInLightTest : StyleSampleWalk() { override val styleId = "DRIVE_IN"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleDriveInDarkTest : StyleSampleWalk() { override val styleId = "DRIVE_IN"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleSchutzraumLightTest : StyleSampleWalk() { override val styleId = "SCHUTZRAUM"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleSchutzraumDarkTest : StyleSampleWalk() { override val styleId = "SCHUTZRAUM"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleWerk17LightTest : StyleSampleWalk() { override val styleId = "WERK_17"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleWerk17DarkTest : StyleSampleWalk() { override val styleId = "WERK_17"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleAnstossLightTest : StyleSampleWalk() { override val styleId = "ANSTOSS"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleAnstossDarkTest : StyleSampleWalk() { override val styleId = "ANSTOSS"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleNeonNightsLightTest : StyleSampleWalk() { override val styleId = "NEON_NIGHTS"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = SAMPLE_PHONE)
class SampleNeonNightsDarkTest : StyleSampleWalk() { override val styleId = "NEON_NIGHTS"; override val dark = true }
