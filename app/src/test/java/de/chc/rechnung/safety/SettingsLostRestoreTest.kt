package de.chc.rechnung.safety

import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.CheckedPreferences
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.restore.backupFile
import de.chc.rechnung.restore.opened
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 773: restoring works after the settings were lost, and it writes the settings file and its copy. TEST data only. */
@RunWith(AndroidJUnit4::class)
class SettingsLostRestoreTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun a_restore_brings_the_settings_back_into_both_files(): Unit = runBlocking {
        app.settingsRepository.save(BusinessSettings(businessName = "TEST Holzhof", numberSeriesCode = "B"))
        app.database.customerDao().upsert(Customer(name = "TEST Familie Kern"))
        val backup = backupFile(app, null)

        app.settingsRepository.importRaw(JSONObject("""{"check_to_confirm":{"t":"b","v":true}}"""))
        File(app.filesDir, "damaged").apply { mkdirs() }.resolve("1-TEST.preferences_pb").writeText("TEST")
        BackupService.restore(app, opened(app, backup, null))

        val settings = app.settingsRepository.settingsFlow.first()
        assertEquals("TEST Holzhof", settings.businessName)
        assertEquals("B", settings.numberSeriesCode)
        assertEquals(false, settings.toConfirm)
        assertEquals("set-aside files stay", "TEST", File(app.filesDir, "damaged/1-TEST.preferences_pb").readText())

        // The second copy alone holds the restored settings.
        val alone = app.preferencesDataStoreFile("TEST_alone")
        File(app.preferencesDataStoreFile("business_settings").path + ".copy").copyTo(File(alone.path + ".copy"))
        val copy = CheckedPreferences(app, "TEST_alone", "restored", "lost").data.first()
        assertEquals("TEST Holzhof", copy[stringPreferencesKey("businessName")])
    }
}
