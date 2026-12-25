package de.chc.rechnung.round721

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.guide.MARKETING_PHONE
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Visual check of the reworked backup screen at phone size (721), with a missed planned backup. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class BackupScreenShotsTest {
    @get:Rule val compose = createMainThreadComposeRule()

    @Test fun backupScreenPhone() {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val day = 24L * 60 * 60 * 1000
        app.getSharedPreferences(BackupConfig.PREFS_NAME, android.content.Context.MODE_PRIVATE).edit()
            .putLong("scheduleSince", System.currentTimeMillis() - 10 * day)
            .putLong("lastSuccessAt", System.currentTimeMillis() - 3 * day)
            .putLong("lastOkAt", System.currentTimeMillis() - 3 * day).commit()
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.BackupScreen(onBack = {}) } }
        compose.waitForIdle()
        val dir = "build/guide-shots/721"
        captureScreenRoboImage("$dir/backup_1_top.png")
        compose.onNode(hasText("Wohin? (Backup-Ziel)")).performScrollTo(); compose.waitForIdle()
        captureScreenRoboImage("$dir/backup_2_target.png")
        compose.onNode(hasText("Einmalig sichern über Teilen")).performScrollTo(); compose.waitForIdle()
        captureScreenRoboImage("$dir/backup_3_share.png")
    }
}
