package de.chc.rechnung.safety

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.MainActivity
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.UI_WAIT_MS
import de.chc.rechnung.ui.components.DamagedFiles
import de.chc.rechnung.ui.components.Unfinished
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 773: a small file that is empty, cut off or garbage is kept aside, and the user is told once. TEST data only. */
@RunWith(AndroidJUnit4::class)
class DamagedFilesTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val shared get() = File(context.applicationInfo.dataDir, "shared_prefs").apply { mkdirs() }
    private val aside get() = File(context.filesDir, "damaged")
    private val garbage = ByteArray(200) { (it * 31 + 7).toByte() }

    private fun goodPrefs(name: String): ByteArray {
        context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().putString("head", "TEST").putBoolean("flag", true).commit()
        return File(shared, "$name.xml").readBytes()
    }

    private fun kept(name: String) = aside.listFiles().orEmpty().single { it.name.endsWith("-$name") }.readBytes()

    @Test fun empty_garbage_and_every_cut_are_kept_aside_and_a_good_file_stays() {
        val good = goodPrefs("TEST_good")
        val end = String(good).indexOf("</map>") + "</map>".length
        val damaged = (0 until end).associate { "TEST_cut$it.xml" to good.copyOf(it) } + ("TEST_garbage.xml" to garbage)
        damaged.forEach { (name, bytes) -> File(shared, name).writeBytes(bytes) }

        DamagedFiles.setAside(context)

        assertArrayEquals(good, File(shared, "TEST_good.xml").readBytes())
        assertEquals(emptyList<String>(), damaged.keys.filter { File(shared, it).exists() })
        assertArrayEquals(garbage, kept("TEST_garbage.xml"))
        assertArrayEquals(good.copyOf(end - 1), kept("TEST_cut${end - 1}.xml"))
        assertEquals(damaged.keys, DamagedFiles.pending(context).toSet())

        DamagedFiles.told(context)
        DamagedFiles.setAside(context)
        assertTrue("told once", DamagedFiles.pending(context).isEmpty())
    }

    @Test fun an_interrupted_write_that_android_repairs_itself_is_no_damage() {
        val good = goodPrefs("TEST_good")
        File(shared, "TEST_bak.xml").writeBytes(good.copyOf(20))
        File(shared, "TEST_bak.xml.bak").writeBytes(good)
        DamagedFiles.setAside(context)
        assertTrue(File(shared, "TEST_bak.xml").exists() && File(shared, "TEST_bak.xml.bak").exists())
        assertTrue(DamagedFiles.pending(context).isEmpty())
    }

    @Test fun what_the_guard_cannot_judge_stays_and_so_do_odd_but_valid_values() {
        context.getSharedPreferences("TEST_odd", Context.MODE_PRIVATE).edit()
            .putString("text", "TEST ä € <map> & \"Zeile\"\n\u0001 😀").putStringSet("set", setOf("TEST a", "TEST b")).putFloat("f", 1.5f).commit()
        File(shared, "TEST_binary.xml").writeBytes("ABX".toByteArray() + byteArrayOf(0, 1, 2))
        DamagedFiles.setAside(context)
        assertTrue(File(shared, "TEST_odd.xml").exists() && File(shared, "TEST_binary.xml").exists())
        assertTrue(DamagedFiles.pending(context).isEmpty())
    }

    @Test fun damaged_unfinished_input_is_kept_and_new_input_cannot_overwrite_it() {
        val dir = File(context.filesDir, "unfinished")
        Unfinished.write(context, Unfinished.Slot("customer", 5, 1000, byteArrayOf(1, 2, 3)))
        val good = File(dir, "customer.5.bin").readBytes()
        val damaged = mapOf("customer.1.bin" to ByteArray(0), "customer.2.bin" to good.copyOf(good.size - 2), "customer.3.bin" to garbage)
        damaged.forEach { (name, bytes) -> File(dir, name).writeBytes(bytes) }

        DamagedFiles.setAside(context)
        Unfinished.write(context, Unfinished.Slot("customer", 3, 2000, byteArrayOf(9)))

        assertEquals(listOf("customer.3.bin", "customer.5.bin"), dir.list().orEmpty().sorted())
        assertArrayEquals(good, File(dir, "customer.5.bin").readBytes())
        damaged.forEach { (name, bytes) -> assertArrayEquals(name, bytes, kept(name)) }
    }

    @Test fun one_sentence_says_what_to_check() {
        assertTrue("Datensicherung" in DamagedFiles.message(listOf("customer.3.bin", "backup_config.xml")))
        assertTrue("Belege oder Zeiten" in DamagedFiles.message(listOf("verbund.xml")))
        assertTrue("Ihre Einstellungen" in DamagedFiles.message(listOf("erster_start.xml")))
        assertTrue("Eintrag" in DamagedFiles.message(listOf("customer.3.bin")))
    }

    @Test fun kontor_starts_with_damaged_files_and_says_so_until_read() {
        File(shared, "backup_config.xml").writeBytes(garbage)
        File(shared, "verbund.xml").writeBytes(ByteArray(0))
        File(shared, "export_log.xml").writeText("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"head\">TE")
        (context as RechnungApp).onCreate()
        assertFalse(File(shared, "backup_config.xml").exists())

        val sentence = DamagedFiles.message(listOf("backup_config.xml"))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(UI_WAIT_MS) { compose.onAllNodesWithText(sentence).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("OK").performClick()
            compose.onAllNodesWithText(sentence).assertCountEquals(0)
        }
        assertTrue(DamagedFiles.pending(context).isEmpty())
    }
}
