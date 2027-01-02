package de.chc.rechnung.safety

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.CheckedPreferences
import de.chc.rechnung.ui.components.DamagedFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 773: the settings file and its checked second copy. Each „start“ below is a fresh store on the bytes a stop or a fault
 * would leave behind. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class SettingsCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val small = booleanPreferencesKey("isKleinunternehmer")
    private val next = intPreferencesKey("nextInvoiceSequence")
    private val name = stringPreferencesKey("businessName")
    private val sets = stringSetPreferencesKey("TEST_set")
    private val garbage = ByteArray(300) { (it * 37 + 11).toByte() }
    private var starts = 0

    private class Start(val values: Preferences, val told: List<String>, val main: File, val copy: File)

    private fun store(file: String) = CheckedPreferences(context, file, "restored", "lost")
    private fun main(file: String) = context.preferencesDataStoreFile(file).apply { parentFile!!.mkdirs() }
    private fun copy(file: String) = File(main(file).path + ".copy")

    private fun start(mainBytes: ByteArray?, copyBytes: ByteArray?): Start {
        val file = "TEST_start${starts++}"
        DamagedFiles.told(context)
        mainBytes?.let { main(file).writeBytes(it) }
        copyBytes?.let { copy(file).writeBytes(it) }
        val values = runBlocking { store(file).data.first() }
        return Start(values, DamagedFiles.pending(context), main(file), copy(file))
    }

    private fun kept() = File(context.filesDir, "damaged").listFiles().orEmpty().filter { it.name != "to-tell" }

    /** Two writes; the bytes of both files after each. */
    private class Written(val main1: ByteArray, val copy1: ByteArray, val main2: ByteArray, val copy2: ByteArray)

    private fun written(): Written = runBlocking {
        val s = store("TEST_written")
        s.edit { it[name] = "TEST Holzhof"; it[next] = 57; it[small] = false; it[sets] = setOf("TEST a", "TEST b") }
        val main1 = main("TEST_written").readBytes()
        val copy1 = copy("TEST_written").readBytes()
        s.edit { it[next] = 58 }
        Written(main1, copy1, main("TEST_written").readBytes(), copy("TEST_written").readBytes())
    }

    private fun check(s: Start, number: Int) {
        assertEquals(number, s.values[next]); assertEquals(false, s.values[small]); assertEquals("TEST Holzhof", s.values[name])
        assertEquals(setOf("TEST a", "TEST b"), s.values[sets]); assertEquals(null, s.values[CheckedPreferences.TO_CONFIRM])
        assertTrue("check fields stay inside", s.values.asMap().keys.none { it.name.startsWith("check_") })
    }

    @Test fun a_stop_between_any_two_write_steps_is_not_damage() {
        val w = written()
        val half = { b: ByteArray -> b.copyOf(b.size / 2) }
        // 1. before anything of the second write, and while its temporary file is only half there
        start(w.main1, w.copy1).let { check(it, 57); assertTrue(it.told.isEmpty()) }
        File(main("TEST_start${starts}").path + ".tmp").writeBytes(half(w.main2))
        start(w.main1, w.copy1).let { check(it, 57); assertTrue(it.told.isEmpty()) }
        // 2. the file is renamed, the copy still old: the newer whole file wins and the copy follows
        start(w.main2, w.copy1).let { check(it, 58); assertTrue(it.told.isEmpty()); assertArrayEquals(w.copy2, it.copy.readBytes()) }
        // 3. the same with a half-written temporary copy
        copy("TEST_start${starts}").let { File(it.path + ".tmp").writeBytes(half(w.copy2)) }
        start(w.main2, w.copy1).let { check(it, 58); assertTrue(it.told.isEmpty()) }
        // 4. both written
        start(w.main2, w.copy2).let { check(it, 58); assertTrue(it.told.isEmpty()) }
        // No copy yet, or a broken one, beside a whole file: nothing to tell.
        start(w.main2, null).let { check(it, 58); assertTrue(it.told.isEmpty()); assertArrayEquals(w.copy2, it.copy.readBytes()) }
        start(w.main2, garbage).let { check(it, 58); assertTrue(it.told.isEmpty()); assertArrayEquals(w.copy2, it.copy.readBytes()) }
        assertTrue("only the broken copy was kept aside", kept().single().name.endsWith(".copy"))
    }

    @Test fun a_damaged_file_is_kept_and_the_copy_is_loaded() {
        val w = written()
        val cuts = (1 until w.main2.size).map { w.main2.copyOf(it) }
        for ((i, bytes) in (cuts + listOf(ByteArray(0), garbage)).withIndex()) {
            val s = start(bytes, w.copy2)
            check(s, 58)
            assertEquals("case $i", listOf("restored"), s.told)
            assertTrue("case $i: the damaged file is kept", kept().any { it.name.endsWith(s.main.name) && it.readBytes().contentEquals(bytes) })
        }
        start(null, w.copy2).let { check(it, 58); assertEquals(listOf("restored"), it.told) }
        // The older copy only because the newer file is not whole.
        start(garbage, w.copy1).let { check(it, 57); assertEquals(listOf("restored"), it.told) }
        // Both files are whole again afterwards, and it is said only once.
        start(garbage, w.copy2).let { first -> start(first.main.readBytes(), first.copy.readBytes()).let { check(it, 58); assertTrue(it.told.isEmpty()) } }
    }

    @Test fun without_a_readable_copy_the_defaults_apply_and_are_to_be_confirmed() {
        val w = written()
        val halfCopy = w.copy2.copyOf(w.copy2.size / 2)
        val cases = listOf(ByteArray(0) to null, ByteArray(0) to garbage, garbage to null, garbage to halfCopy,
            w.main2.copyOf(w.main2.size / 2) to halfCopy, null to garbage)
        for ((i, case) in cases.withIndex()) {
            val s = start(case.first, case.second)
            assertEquals("case $i", true, s.values[CheckedPreferences.TO_CONFIRM])
            assertEquals("case $i", null, s.values[next])
            assertEquals("case $i", listOf("lost"), s.told)
            val again = start(s.main.readBytes(), s.copy.readBytes())
            assertEquals("case $i: still to be confirmed at the next start", true, again.values[CheckedPreferences.TO_CONFIRM])
            assertTrue("case $i: told once", again.told.isEmpty())
        }
    }

    @Test fun a_new_installation_and_a_file_from_the_version_before_are_taken_as_they_are() {
        start(null, null).let { assertTrue(it.values.asMap().isEmpty()); assertTrue(it.told.isEmpty()) }
        val old = File(context.cacheDir, "TEST_old.preferences_pb")
        runBlocking { PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { old }.edit { it[next] = 57; it[small] = false } }
        val s = start(old.readBytes(), null)
        assertEquals(57, s.values[next]); assertEquals(false, s.values[small]); assertTrue(s.told.isEmpty()); assertTrue(s.copy.exists())
        assertTrue(kept().isEmpty())
    }

    @Test fun a_save_that_changes_nothing_writes_nothing() = runBlocking {
        val s = store("TEST_same")
        s.edit { it[next] = 57 }
        val before = main("TEST_same").readBytes()
        s.edit { it[next] = 57 }
        assertArrayEquals(before, main("TEST_same").readBytes())
    }
}
