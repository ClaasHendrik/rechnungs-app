package de.chc.rechnung.round728

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.ui.screens.BackupProvider
import de.chc.rechnung.ui.screens.backupCloudWithoutPassword
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Claas 10.12.2026: a cloud backup without password stays allowed (user decides) but is warned about. */
@RunWith(AndroidJUnit4::class)
class CloudWithoutPasswordTest {
    @Test fun warnsOnlyForCloudTargetsWithoutPassword() {
        val config = BackupConfig(ApplicationProvider.getApplicationContext())
        assertFalse("no target yet", backupCloudWithoutPassword(config))

        config.setTarget(BackupConfig.TargetKind.FOLDER, Uri.parse("content://test/tree/1"), "TEST Ordner")
        config.provider = BackupProvider.GOOGLE_DRIVE.name
        assertTrue("cloud, no password", backupCloudWithoutPassword(config))

        config.password = "TEST-geheim-123"
        assertFalse("cloud with password", backupCloudWithoutPassword(config))

        config.password = null
        config.provider = BackupProvider.DEVICE.name
        assertFalse("device/SD card", backupCloudWithoutPassword(config))

        config.provider = null
        assertTrue("unknown target counts as cloud", backupCloudWithoutPassword(config))
    }
}
