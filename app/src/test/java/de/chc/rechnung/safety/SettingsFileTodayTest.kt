package de.chc.rechnung.safety

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.BusinessSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 773, what happens TODAY with the settings file (DataStore). It holds values an invoice is calculated with, so M decides
 * the repair; these tests pin the present behaviour and are to be turned round with it. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class SettingsFileTodayTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val garbage = ByteArray(300) { (it * 37 + 11).toByte() }
    private val small = booleanPreferencesKey("isKleinunternehmer")
    private val gross = booleanPreferencesKey("pricesIncludeVat")
    private val next = intPreferencesKey("nextInvoiceSequence")

    private fun store(file: File) = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { file }

    private fun read(name: String, bytes: ByteArray) =
        runCatching { runBlocking { store(File(context.cacheDir, "$name.preferences_pb").apply { writeBytes(bytes) }).data.first() } }

    @Test fun empty_reads_as_nothing_and_a_cut_file_can_lose_values_without_any_error() {
        val file = File(context.cacheDir, "TEST.preferences_pb")
        runBlocking { store(file).edit { it[next] = 57; it[gross] = false; it[small] = false } }
        val good = file.readBytes()

        assertTrue(read("empty", ByteArray(0)).getOrThrow().asMap().isEmpty())
        val cuts = (1 until good.size).map { read("cut$it", good.copyOf(it)) }
        assertTrue("some cuts fail loudly", cuts.any { it.exceptionOrNull() is CorruptionException })
        // Cut exactly between two entries: no error, and the Kleinunternehmer choice is gone (the app default is „yes“).
        assertTrue(cuts.mapNotNull { it.getOrNull() }.any { it[next] == 57 && it[small] == null })
    }

    @Test fun with_a_garbage_file_the_app_can_neither_read_nor_write_its_settings() {
        context.preferencesDataStoreFile("business_settings").apply { parentFile!!.mkdirs() }.writeBytes(garbage)
        val settings = BusinessSettingsRepository(context)
        assertThrows(CorruptionException::class.java) { runBlocking { settings.settingsFlow.first() } }
        assertThrows(CorruptionException::class.java) { runBlocking { settings.save(BusinessSettings(businessName = "TEST Holzhof")) } }
        assertEquals("the damaged file is not touched", garbage.size.toLong(), context.preferencesDataStoreFile("business_settings").length())
    }
}
