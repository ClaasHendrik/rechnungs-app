package de.chc.rechnung.round722

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.guide.MARKETING_PHONE
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Visual checks for build 722 at phone size: PLZ check in the customer form, backup setup wizard. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class Round722ShotsTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val dir = "build/guide-shots/722"

    @Test fun customerFormPostalCheck() {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        PostalDirectory.init(app)
        assertTrue(PostalDirectory.isLoaded)
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.CustomerEditorScreen(customerId = 0L, onDone = {}) } }
        // The form loads asynchronously; in a full suite run it can take longer than one idle pass.
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodes(hasSetTextAction() and hasText("Name")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction() and hasText("Name")).performTextInput("TEST Kunde Muster")
        compose.onNode(hasSetTextAction() and hasText("PLZ")).performScrollTo().performTextInput("24937")
        compose.waitForIdle()
        // Ort was empty: filled in from the directory.
        compose.onNode(hasSetTextAction() and hasText("Flensburg")).assertExists()
        captureScreenRoboImage("$dir/plz_1_autofill.png")
        compose.onNode(hasSetTextAction() and hasText("Flensburg")).performTextReplacement("TEST Musterstadt")
        compose.waitForIdle()
        compose.onNodeWithText("Meine Eingabe ist richtig").performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage("$dir/plz_2_mismatch.png")
        compose.onNodeWithText("Meine Eingabe ist richtig").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Bestätigung zurücknehmen").assertExists()
        captureScreenRoboImage("$dir/plz_3_confirmed.png")
    }

    @Test fun backupWizard() {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.BackupWizardScreen(onDone = {}) } }
        compose.waitForIdle()
        captureScreenRoboImage("$dir/wizard_1_provider.png")
        compose.onNodeWithText("Weiter").performClick(); compose.waitForIdle()
        // Robolectric has no Google Drive installed: the wizard says so and offers the Play Store.
        compose.onNodeWithText("Im Play Store öffnen").assertExists()
        captureScreenRoboImage("$dir/wizard_2_appcheck.png")
        compose.onNodeWithText("Sie ist installiert – trotzdem weiter").performClick(); compose.waitForIdle()
        captureScreenRoboImage("$dir/wizard_3_password.png")
        compose.onNodeWithText("Ohne Passwort").performClick(); compose.waitForIdle()
        // 728: a cloud without password is warned about first (the user still decides).
        compose.onNodeWithText("Ohne Passwort in die Cloud?").assertExists()
        captureScreenRoboImage("$dir/wizard_3b_no_password_warning.png")
        compose.onNodeWithText("Trotzdem ohne").performClick(); compose.waitForIdle()
        compose.onAllNodesWithText("Auswahlfenster öffnen")[0].assertExists()
        captureScreenRoboImage("$dir/wizard_4_route.png")
    }
}
