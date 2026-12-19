package de.chc.einkauf

import com.github.takahirom.roborazzi.captureScreenRoboImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Screenshots for the web test protocol (tools/testprotokoll, app chip „Einkauf & Lager“), phone and tablet.
 * Writes `build/protocol-shots/<device>/EK_*.png`. TEST data only (FakeEinkaufSource).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class EinkaufShotsBase(private val device: String) {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()

    @Before fun setUp() {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }

    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(50); rule.waitForIdle()
        captureScreenRoboImage("build/protocol-shots/$device/$name.png")
    }
    private fun tap(t: String) { rule.onAllNodesWithText(t, useUnmergedTree = true).onFirst().performClick(); rule.waitForIdle() }
    /** Area chips scroll sideways on phones: scroll the chip into view before tapping (see dev-environment-setup.md). */
    private fun area(t: String) { rule.onNodeWithText(t).performScrollTo().performClick(); rule.waitForIdle() }
    private fun back() { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }

    @Test fun shots() {
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }
        rule.waitForIdle()
        shot("EK_01_lieferanten")
        tap("TEST Sägewerk"); shot("EK_02_lieferant"); back()
        area("Artikel"); shot("EK_03_artikel")
        tap("TEST Kettenöl"); shot("EK_04_bezugsquellen"); back()
        area("Bestellungen"); shot("EK_05_bestellungen")
        tap("Neue Bestellung"); shot("EK_06_neue_bestellung"); back()
        area("Rechnungen"); shot("EK_07_rechnungen")
        tap("TEST Ölhandel"); shot("EK_08_rechnung_aufteilen"); back()
        area("Lager"); shot("EK_09_lager")
        tap("TEST Rundholz Buche"); shot("EK_10_bestand")
    }
}

@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class EinkaufShotsPhoneTest : EinkaufShotsBase("phone")

@Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class EinkaufShotsTabletTest : EinkaufShotsBase("tablet")
