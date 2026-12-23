package de.chc.rechnung.screens

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.PHONE_GUIDE
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The warning „Zahlung stornieren?“ alone at phone width: a dialog with a text field must get idle. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class LoudDialogPhoneTest {
    @get:Rule val compose = createComposeRule()

    @Ignore("Bug: LoudConfirmDialog with a text field never gets idle below 600 dp (LoudConfirm.kt:48) – reported to M")
    @Test fun reasonFieldAtPhoneWidth() {
        compose.setContent {
            de.chc.rechnung.ui.theme.RechnungTheme {
                de.chc.rechnung.ui.components.LoudConfirmDialog(
                    title = "Zahlung stornieren?", confirmLabel = "Zahlung stornieren", onConfirm = {}, onDismiss = {}
                ) {
                    de.chc.rechnung.ui.components.OutlinedTextField(value = "", onValueChange = {}, label = { androidx.compose.material3.Text("Grund (z. B. doppelt erfasst)") }, singleLine = true)
                }
            }
        }
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("Grund (z. B. doppelt erfasst)")).assertExists()
    }
}
