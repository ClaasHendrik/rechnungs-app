package de.chc.belege.safety

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.belege.MainActivity
import de.chc.rechnung.data.CheckedPreferences
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ui.components.DamagedFiles
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** 773: the app starts with an empty, a cut-off and a garbage preferences file, keeps them and says so once. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DamagedStartTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun starts_with_damaged_files_and_says_so_until_read() {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val shared = File(app.applicationInfo.dataDir, "shared_prefs").apply { mkdirs() }
        val damaged = mapOf(
            "kontor_handover.xml" to ByteArray(200) { (it * 31 + 7).toByte() },
            "TEST_empty.xml" to ByteArray(0),
            "TEST_cut.xml" to "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"a\">TE".toByteArray(),
        )
        damaged.forEach { (name, bytes) -> File(shared, name).writeBytes(bytes) }
        app.onCreate()
        assertTrue(DamagedFiles.pending(app).containsAll(damaged.keys))

        val sentence = DamagedFiles.message(listOf("kontor_handover.xml"))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(90_000) { compose.onAllNodesWithText(sentence).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("OK").performClick()
            compose.onAllNodesWithText(sentence).assertCountEquals(0)
        }
        assertTrue(DamagedFiles.pending(app).isEmpty())
    }

    /**
     * The settings file and its copy in this app (the shared class is compiled into it). A name of its own: the app's own
     * store is one per process, so another test may already have read it.
     */
    @Test fun a_garbage_settings_file_does_not_stop_the_app() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        app.preferencesDataStoreFile("TEST_settings").apply { parentFile!!.mkdirs() }.writeBytes(ByteArray(300) { (it * 37 + 11).toByte() })
        val store = CheckedPreferences(app, "TEST_settings", DamagedFiles.APP_SETTINGS_RESTORED, DamagedFiles.APP_SETTINGS_LOST)
        val key = booleanPreferencesKey("kleinunternehmer")
        store.edit { it[key] = true }
        assertTrue(store.data.first()[key] == true)
        assertTrue(DamagedFiles.APP_SETTINGS_LOST in DamagedFiles.pending(app))
    }
}
