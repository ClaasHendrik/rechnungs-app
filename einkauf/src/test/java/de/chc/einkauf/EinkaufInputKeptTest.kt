package de.chc.einkauf

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Typed input survives a rebuilt screen (rotation, split screen, stopped in the background). TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EinkaufInputKeptTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()
    private var width by mutableIntStateOf(411)
    private val restore = StateRestorationTester(rule)

    @Before fun setUp() {
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
        restore.setContent {
            val c = android.content.res.Configuration(LocalConfiguration.current).also { it.screenWidthDp = width }
            CompositionLocalProvider(LocalConfiguration provides c) {
                RechnungTheme { EinkaufRoot(onExit = {}) }
            }
        }
        rule.waitForIdle()
    }

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun openNew() { rule.onNodeWithText("Neuer Lieferant", useUnmergedTree = true).performClick(); rule.waitForIdle() }
    private fun rebuild() { restore.emulateSavedInstanceStateRestore(); rule.waitForIdle() }

    @Test fun typedSupplierSurvivesARebuild() {
        openNew()
        field("Name").performTextInput("TEST Kaffeerösterei")
        field("Ansprechpartner").performScrollTo().performTextInput("TEST Frau Muster")
        rebuild()
        field("Name").performScrollTo().assert(hasText("TEST Kaffeerösterei"))
        field("Ansprechpartner").performScrollTo().assert(hasText("TEST Frau Muster"))
    }

    @Test fun changedSupplierIsNotOverwrittenByTheReload() {
        rule.onNodeWithText("TEST Sägewerk").performClick(); rule.waitForIdle()
        field("Ansprechpartner").performScrollTo().performTextReplacement("TEST Herr Neu")
        rebuild()
        field("Ansprechpartner").performScrollTo().assert(hasText("TEST Herr Neu"))
    }

    @Test fun typedOrderLineSurvivesARebuild() {
        rule.onNodeWithText("Bestellungen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Neue Bestellung", useUnmergedTree = true).performClick(); rule.waitForIdle()
        field("Notiz").performScrollTo().performTextInput("TEST bitte vormittags")
        rebuild()
        field("Notiz").performScrollTo().assert(hasText("TEST bitte vormittags"))
    }

    @Test fun typedSupplierSurvivesTurningATablet() {
        width = 800; rule.waitForIdle()
        openNew()
        field("Name").performTextInput("TEST Kaffeerösterei")
        width = 1280
        rebuild()
        field("Name").performScrollTo().assert(hasText("TEST Kaffeerösterei"))
    }
}
