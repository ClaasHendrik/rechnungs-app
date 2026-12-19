package de.chc.rechnung.guide

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.StyleChoice
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/*
 * Build 751 (style gap audit A12, Claas 17.12.): overdue cards are filled in the style's alert colour, the same in
 * light and dark – Start page „Überfällig“ group and „Offene Posten“. Also shows the new chips, main button, „+“ and
 * nav pill per style. Nordlicht II must stay as it was (no fill). TEST data only. Shots: N751_<ID>_<look>_NN_*.
 */
private const val PHONE_751 = "w360dp-h780dp-port-xxhdpi"

abstract class Overdue751Walk : GuideHarness() {
    abstract val styleId: String
    abstract val dark: Boolean

    @Test fun walk() {
        seedBase()
        runBlocking {
            GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val maria = app.database.customerDao().getAll().first { it.name == GuideSeed.TEST_MARIA.name }.id
            app.invoiceRepository.finalize(GuideSeed.draft(app, maria, qty = 3.0), LocalDate.now().minusDays(40))
            app.invoiceRepository.finalize(GuideSeed.draft(app, maria, qty = 1.0))
            app.settingsRepository.setUiChoice(StyleChoice.KEY, styleId)
            app.settingsRepository.setUiChoice(DarkChoice.KEY, if (dark) DarkChoice.DARK else DarkChoice.LIGHT)
        }
        val p = "N751_${styleId}_${if (dark) "dunkel" else "hell"}"
        startApp()
        goTo("Start"); waitForText("To Do")
        shot("${p}_01_start")
        goTo("Geld"); waitForText("Offene Posten")
        goTo("Offene Posten"); waitForText("Überfällig – älteste zuerst")
        waitForText("Noch nicht gemahnt")
        shot("${p}_02_offene_posten")
        goTo("Rechnungen"); waitForText("Alle", substring = true)
        shot("${p}_03_rechnungen")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751NordlichtIILightTest : Overdue751Walk() { override val styleId = "NORDLICHT_II"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751KlareLinieLightTest : Overdue751Walk() { override val styleId = "KLARE_LINIE"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751NoirLightTest : Overdue751Walk() { override val styleId = "NORDLICHT_NOIR"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751NoirDarkTest : Overdue751Walk() { override val styleId = "NORDLICHT_NOIR"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751DriveInLightTest : Overdue751Walk() { override val styleId = "DRIVE_IN"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751SchutzraumLightTest : Overdue751Walk() { override val styleId = "SCHUTZRAUM"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751SchutzraumDarkTest : Overdue751Walk() { override val styleId = "SCHUTZRAUM"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751Werk17LightTest : Overdue751Walk() { override val styleId = "WERK_17"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751AnstossLightTest : Overdue751Walk() { override val styleId = "ANSTOSS"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751AnstossDarkTest : Overdue751Walk() { override val styleId = "ANSTOSS"; override val dark = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751NeonLightTest : Overdue751Walk() { override val styleId = "NEON_NIGHTS"; override val dark = false }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_751)
class Overdue751NeonDarkTest : Overdue751Walk() { override val styleId = "NEON_NIGHTS"; override val dark = true }
