package de.chc.rechnung.round767

import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.round764.installExtraApps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Test-protocol screenshots (M #63, chunk 2) for TF 153 (Start: „Beleg erfassen“ with the extra apps installed) and
 * TF 141/154 (bottom bar „Mehr“, installed extra apps at the top of Mehr), phone and tablet.
 * Output: build/guide-shots/K767_*_04/05. No customer data needed.
 */
abstract class Round767ExtraAppsShots(private val device: String) : GuideHarness() {
    @Test fun shots() {
        seedBase()
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME")) }
        installExtraApps("de.chc.belege", "de.chc.zeiten", "de.chc.termine")
        startApp()
        waitForText("Beleg erfassen")
        Thread.sleep(300); compose.waitForIdle()
        shot("K767_${device}_04_start_zusatz_apps", 1, text("Beleg erfassen"))
        goTo("Mehr"); waitForText("Zusatz-Apps")
        Thread.sleep(300); compose.waitForIdle()
        shot("K767_${device}_05_mehr_zusatz_apps", 2, text("Zusatz-Apps"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Round767ExtraAppsShotsPhoneTest : Round767ExtraAppsShots("phone")

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Round767ExtraAppsShotsTabletTest : Round767ExtraAppsShots("tablet")
