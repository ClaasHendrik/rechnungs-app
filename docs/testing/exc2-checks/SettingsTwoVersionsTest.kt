package de.chc.rechnung.safety

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.BusinessSettingsRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * The settings library in two versions, on the same files. Run by hand, once with each version in app/build.gradle.kts: ME = its name, OTHER = the
 * other one, SETTINGS_DIR = a folder both runs share. Order: 1.1.1, 1.1.7, 1.1.1 again; then compare broken-1.1.1.txt with broken-1.1.7.txt.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class SettingsTwoVersionsTest {
    private val me = System.getenv("ME")!!; private val other = System.getenv("OTHER")!!; private val dir = File(System.getenv("SETTINGS_DIR")!!)
    private val app: Context get() = ApplicationProvider.getApplicationContext()
    private val stored get() = File(app.filesDir, "datastore/business_settings.preferences_pb")

    /** Every setting the source names, each with a value that is not its default, and every kind of value a restore can bring. */
    private fun everything() = JSONObject().apply {
        fun put(k: String, t: String, v: Any) { put(k, JSONObject().put("t", t).put("v", v)) }
        val source = File("src/main/java/de/chc/rechnung/data/BusinessSettings.kt").readText()
        for (m in Regex("(string|int|boolean)PreferencesKey\\(\"(\\w+)\"\\)").findAll(source)) { val k = m.groupValues[2]
            when (m.groupValues[1]) { "string" -> put(k, "s", "TEST $k ä€😀\nzweite"); "int" -> put(k, "i", 1000 + k.length); else -> put(k, "b", k.length % 2 == 0) } }
        put("ui_theme", "s", "TEST"); put("datev_x", "s", ""); put("zz_long", "l", Long.MAX_VALUE); put("zz_float", "f", 1.5); put("zz_double", "d", 0.1); put("zz_min", "i", Int.MIN_VALUE); put("zz_zero", "i", 0)
        put("zz_text", "s", "TEST Ä ".repeat(20_000)); put("zz_set", "ss", JSONArray(listOf("", "a", "ü"))); put("zz_none", "ss", JSONArray())
    }
    private fun same(what: String, a: JSONObject, b: JSONObject) { assertEquals(what, a.keys().asSequence().toSortedSet(), b.keys().asSequence().toSortedSet()); for (k in a.keys()) assertEquals("$what: $k", a.get(k).toString(), b.get(k).toString()) }

    /** The app's own store: what the other version wrote is read, one setting changed, everything else stays. A page that watches sees a restore at once. */
    @Test fun theAppsOwnStore(): Unit = runBlocking {
        val all = everything(); val from = File(dir, "written-by-$other.preferences_pb")
        if (from.exists()) { stored.parentFile!!.mkdirs(); from.copyTo(stored) }
        val s = BusinessSettingsRepository(app)
        if (from.exists()) {
            same("read what $other wrote", all, s.exportRaw())
            s.ensureCounterAtLeast(3000, 77); all.getJSONObject("numberSequenceYear").put("v", 3000); all.getJSONObject("nextInvoiceSequence").put("v", 77)
            same("one changed", all, s.exportRaw()); assertEquals(3000 to 77, s.currentCounter()); stored.copyTo(File(dir, "changed-by-$me.preferences_pb"), true)
        }
        File(dir, "changed-by-$other.preferences_pb").takeIf { it.exists() }?.let { f -> val x = everything(); x.getJSONObject("numberSequenceYear").put("v", 3000); x.getJSONObject("nextInvoiceSequence").put("v", 77); same("read what $other changed", x, read(f)) }
        val seen = java.util.Collections.synchronizedList(mutableListOf<String>()); val watch = launch(Dispatchers.IO) { s.settingsFlow.collect { seen += it.businessName } }
        repeat(20) { n -> s.importRaw(everything().apply { getJSONObject("businessName").put("v", "TEST $n") }); assertEquals("TEST $n", s.settingsFlow.first().businessName) }
        withTimeout(5000) { while (seen.lastOrNull() != "TEST 19") delay(10) }; watch.cancel()
        s.importRaw(everything()); same("restored", everything(), s.exportRaw()); stored.copyTo(File(dir, "written-by-$me.preferences_pb"), true)
        println("ZZ $me: own store ok, ${everything().length()} settings, read of $other ${from.exists()}, left in the folder ${stored.parentFile!!.list()!!.toList()}")
    }

    private suspend fun <R> store(f: File, block: suspend (DataStore<Preferences>) -> R): R { val job = SupervisorJob(); try { return block(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { f }) } finally { job.cancelAndJoin() } }
    private suspend fun read(f: File) = store(f) { d -> JSONObject().apply { d.data.first().asMap().forEach { (k, v) -> val (t, x) = when (v) { is Boolean -> "b" to v; is Int -> "i" to v; is Long -> "l" to v; is Float -> "f" to v.toDouble(); is Double -> "d" to v; is Set<*> -> "ss" to JSONArray(v.map { "$it" }.sorted()); else -> "s" to v }
        put(k.name, JSONObject().put("t", t).put("v", x)) } } }

    /** The same broken files for both versions: what a read says, what a change does, what is in the file afterwards. */
    @Test fun brokenFiles(): Unit = runBlocking {
        val whole = File(dir, "base.preferences_pb").also { if (!it.exists()) store(it) { d -> d.edit { p -> for (i in 0 until 40) p[stringPreferencesKey("k$i")] = "TEST $i"; p[intPreferencesKey("n")] = 5; p[booleanPreferencesKey("b")] = true } } }.readBytes()
        val cases = linkedMapOf<String, ByteArray?>("missing" to null, "empty" to ByteArray(0), "zeros" to ByteArray(whole.size), "text" to "TEST kein protobuf".toByteArray(), "rest behind" to whole + "TEST".toByteArray(), "twice" to whole + whole)
        for (n in whole.indices) cases["cut at $n"] = whole.copyOf(n)
        for (n in whole.indices step 3) for (b in listOf(0x01, 0x80)) cases["byte $n xor $b"] = whole.copyOf().also { it[n] = (it[n].toInt() xor b).toByte() }
        val out = StringBuilder(); val f = File(app.cacheDir, "broken/x.preferences_pb").also { it.parentFile!!.mkdirs() }
        fun text(p: Preferences) = p.asMap().entries.map { "${it.key.name}=${it.value}" }.sorted().let { "${it.size}:${it.hashCode()}" }
        fun why(e: Throwable) = generateSequence(e) { it.cause }.joinToString(" < ") { it.javaClass.simpleName }
        for ((name, bytes) in cases) {
            f.delete(); bytes?.let { f.writeBytes(it) }
            val r = store(f) { d -> val a = runCatching { text(d.data.first()) }.getOrElse(::why); val b = runCatching { text(d.edit { it[stringPreferencesKey("new")] = "x" }) }.getOrElse(::why); "$a | change: $b" }
            out.appendLine("$name | read: $r | file ${if (f.exists()) (if (bytes != null && f.readBytes().contentEquals(bytes)) "untouched" else "written") else "none"}")
        }
        // A directory in the way, and a left-over temporary file of a write that was cut off.
        f.delete(); f.mkdirs(); out.appendLine("a folder in the way | " + store(f) { d -> runCatching { text(d.data.first()) }.getOrElse(::why) }); f.deleteRecursively()
        f.writeBytes(whole); File(f.path + ".tmp").writeText("TEST half"); out.appendLine("left-over tmp | " + store(f) { d -> text(d.data.first()) + " | " + text(d.edit { it[stringPreferencesKey("new")] = "x" }) })
        File(dir, "broken-$me.txt").writeText("$out")
        println("ZZ $me: ${cases.size + 2} broken files; " + "$out".lines().filter { it.isNotEmpty() }.groupingBy { l -> l.substringAfter("read: ").replace(Regex("\\d+:-?\\d+"), "settings") }.eachCount())
    }
}
