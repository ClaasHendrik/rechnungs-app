package de.chc.rechnung.round724

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Tester video 09.12.2026 (Moto G7 Power, Android 10): new customer, number "2", name "fkl" -> app closes. */
@RunWith(AndroidJUnit4::class)
class FlorianCrashReproTest {
    @get:Rule val compose = createMainThreadComposeRule()

    private fun steps() {
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.CustomerEditorScreen(customerId = 0L, onDone = {}) } }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodes(hasSetTextAction() and hasText("Name")).fetchSemanticsNodes().isNotEmpty() }
        val number = compose.onNode(hasSetTextAction() and hasText("Kundennummer", substring = true))
        number.performTextClearance(); compose.waitForIdle()
        number.performTextInput("2"); compose.waitForIdle()
        val name = compose.onNode(hasSetTextAction() and hasText("Name"))
        "fkl".forEach { name.performTextInput(it.toString()); compose.waitForIdle() }
        compose.mainClock.advanceTimeBy(3_000); compose.waitForIdle()
        Thread.sleep(1500); compose.waitForIdle()
    }

    @Config(sdk = [29]) @Test fun android10() = steps()
    @Config(sdk = [34]) @Test fun android14() = steps()
}
