package de.chc.termine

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
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Typed input survives a rebuilt screen (rotation, split screen, stopped in the background). TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class TermineInputKeptTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()
    private var width by mutableIntStateOf(411)
    private val restore = StateRestorationTester(rule)

    @Before fun setUp() {
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
        app.view = null
        app.changes = { kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) } }
        restore.setContent {
            val c = android.content.res.Configuration(LocalConfiguration.current).also { it.screenWidthDp = width }
            CompositionLocalProvider(LocalConfiguration provides c) {
                RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) }
            }
        }
        rule.waitForIdle()
    }

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))
    private fun openNew() { rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle() }
    private fun rebuild() { restore.emulateSavedInstanceStateRestore(); rule.waitForIdle() }

    @Test fun typedAppointmentSurvivesARebuild() {
        openNew()
        field("Titel").performTextInput("TEST Ofen abnehmen")
        field("Beginn").performScrollTo().performTextInput("9:15")
        rebuild()
        field("Titel").performScrollTo().assert(hasText("TEST Ofen abnehmen"))
        field("Beginn").performScrollTo().assert(hasText("9:15"))
    }

    @Test fun typedAppointmentSurvivesTurningATablet() {
        width = 800; rule.waitForIdle()
        openNew()
        field("Titel").performTextInput("TEST Ofen abnehmen")
        width = 1280
        rebuild()
        field("Titel").performScrollTo().assert(hasText("TEST Ofen abnehmen"))
    }
}
