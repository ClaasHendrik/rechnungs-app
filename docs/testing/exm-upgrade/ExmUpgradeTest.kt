package de.chc.rechnung.exm

import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.ui.components.Unfinished
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The new version installed over an old one: the old data folder is there before the app starts for the first time. */
class ExmUpdatedApp : RechnungApp() {
    override fun onCreate() {
        System.getProperty("exm.old")?.let { v ->
            val from = File(BASE, "$v/data")
            from.listFiles()!!.forEach { d -> File(dataDir, d.name).let { it.deleteRecursively(); d.copyRecursively(it) } }
        }
        super.onCreate()
    }
    companion object { val BASE = File("/home/user/claashendrik/olddata") }
}

/** TEST data only. Compares what the old version stored and computed with what the new one has and computes. */
abstract class ExmUpgrade(private val v: String) {
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    protected val old = File(ExmUpdatedApp.BASE, v)

    protected fun compare(how: String) = runBlocking {
        val db = app.database.openHelper.writableDatabase
        val problems = mutableListOf<String>(); var n = 0; var tables = 0
        for (f in File(old, "rows").listFiles()!!.sorted()) {
            val t = f.name.removeSuffix(".txt"); val lines = f.readText().split("\n"); val cols = lines[0].split(",")
            val before = lines.drop(1).filter { it.isNotEmpty() }; val after = rows(db, t, cols)
            n += before.size; tables++
            if (t == "device_info" && how != "updated") continue // this installation's own number, on another device another one (ChangeStampsCore)
            val gone = before.groupingBy { it }.eachCount().toMutableMap(); val more = mutableListOf<String>()
            after.forEach { r -> val c = gone[r] ?: 0; if (c > 0) gone[r] = c - 1 else more += r }
            val lost = gone.filterValues { it > 0 }.keys
            if (lost.isNotEmpty() || more.isNotEmpty()) problems += "$t: ${lost.size} not found, ${more.size} other, e.g. ${lost.firstOrNull()?.take(300)} -> ${more.firstOrNull()?.take(300)}"
        }
        val figs = figures(app); var fl = 0
        for (f in File(old, "figures").listFiles()!!.sorted()) {
            val k = f.name.removeSuffix(".txt"); val a = lines(f.readText()); val b = lines(withoutOverpaid(k, figs.getValue(k), problems)); fl += a.size
            if (a != b) problems += "figures $k: ${a.size} -> ${b.size} lines, different: ${a.zip(b).filter { it.first != it.second }.take(5)}"
        }
        val oldFiles = File(old, "files.txt").readText().split("\n").filter { it.isNotBlank() }.associate { it.substringBeforeLast(' ') to it.substringAfterLast(' ') }
        val now = files(app.filesDir)
        oldFiles.filter { !it.key.startsWith(KEPT) && now[it.key] != it.value }.keys.let { if (it.isNotEmpty()) problems += "files not the same: $it" }
        // Unfinished input gets a file name of its own per record since 772: the same content must be there, and the form must offer it.
        fun kept(m: Map<String, String>) = m.filterKeys { it.startsWith(KEPT) }.values.sorted()
        val offered = Unfinished.TYPES.keys.associateWith { t -> Unfinished.list(app, t).map { it.recordId }.distinct().sumOf { Unfinished.offered(app, t, it).size } }.filterValues { it > 0 }
        if (kept(oldFiles) != kept(files(app.filesDir))) problems += "unfinished input not the same: ${oldFiles.keys.filter { it.startsWith(KEPT) }} -> ${files(app.filesDir).keys.filter { it.startsWith(KEPT) }}"
        val wanted = oldFiles.keys.filter { it.startsWith(KEPT) }.map { it.removePrefix(KEPT).substringBefore('.') }.associateWith { 1 }
        if (offered != wanted) problems += "unfinished input offered: $offered instead of $wanted"
        val s0 = JSONObject(File(old, "settings.json").readText()); val s1 = app.settingsRepository.exportRaw()
        s0.keys().asSequence().filter { !it.contains("restored", true) }.filter { s0.get(it).toString() != s1.opt(it)?.toString() }.toList().let { if (it.isNotEmpty()) problems += "settings changed: " + it.joinToString { k -> "$k ${s0.get(k)} -> ${s1.opt(k)}" }.take(600) }
        val ok = db.query("PRAGMA integrity_check").use { it.moveToFirst(); it.getString(0) }
        println("EXM $v $how: schema ${db.version}, $tables tables, $n rows, $fl lines of figures, ${oldFiles.size} files, unfinished offered ${offered.keys}, integrity $ok; ${figs["home"]}")
        problems.forEach { println("EXM $v $how DIFFERENT $it") }
        assertEquals("ok", ok); assertTrue(n > 5000); assertTrue(fl > 5000)
        assertEquals("", problems.joinToString("\n"))
    }
}

private const val KEPT = "unfinished/"

/** Only the moment the overview was made may differ. */
private fun lines(s: String) = s.split("\n").filterNot { it.startsWith("Erstellt am;") }

/** 772 has one new column at the end of Rechnungen.csv: taken off here, and every value in it worked out again from „Brutto“ and „Bezahlt“. */
private fun withoutOverpaid(k: String, s: String, problems: MutableList<String>): String {
    if (!k.endsWith("-invoices")) return s
    val l = s.split("\n"); if (!l[0].trimEnd().endsWith(";Überzahlt")) { problems += "$k: no column Überzahlt"; return s }
    fun cents(x: String) = x.replace(".", "").replace(",", "").toLong()
    return l.mapIndexed { i, line ->
        if (line.isBlank()) return@mapIndexed line
        val end = line.trimEnd(); val c = end.split(";").takeLast(5) // Brutto, Bezahlt, Offen, Letzte Zahlung, Überzahlt
        if (i > 0) { val more = if (end.split(";")[3].startsWith("Storn") || cents(c[0]) < 0) 0L else (cents(c[1]) - cents(c[0])).coerceAtLeast(0)
            if (cents(c[4]) != more) problems += "$k: Überzahlt ${c[4]} instead of $more cents in ${end.take(60)}" }
        end.substringBeforeLast(";") + line.substring(end.length)
    }.joinToString("\n")
}

abstract class ExmUpdateOver(v: String) : ExmUpgrade(v) {
    @Test fun updatedOverTheOldOne() { app.database.openHelper.writableDatabase; Thread.sleep(3000); compare("updated") }
}
abstract class ExmFromBackup(v: String, private val file: String, private val password: String?) : ExmUpgrade(v) {
    @Test fun restored() = runBlocking {
        val c = BackupService.inspect(app, File(old, file), password)
        BackupService.restore(app, (c as? BackupService.Inspection.Ok ?: error("$c")).contents)
        compare(file)
    }
}

private const val X = "exm.old"
@RunWith(Runner768::class) @Config(application = ExmUpdatedApp::class, sdk = [34]) class ExmUpdate768Test : ExmUpdateOver("768")
@RunWith(Runner769::class) @Config(application = ExmUpdatedApp::class, sdk = [34]) class ExmUpdate769Test : ExmUpdateOver("769")
@RunWith(Runner770::class) @Config(application = ExmUpdatedApp::class, sdk = [34]) class ExmUpdate770Test : ExmUpdateOver("770")
@RunWith(Runner771::class) @Config(application = ExmUpdatedApp::class, sdk = [34]) class ExmUpdate771Test : ExmUpdateOver("771")
class Runner768(c: Class<*>) : RobolectricTestRunner(c) { init { System.setProperty(X, "768") } }
class Runner769(c: Class<*>) : RobolectricTestRunner(c) { init { System.setProperty(X, "769") } }
class Runner770(c: Class<*>) : RobolectricTestRunner(c) { init { System.setProperty(X, "770") } }
class Runner771(c: Class<*>) : RobolectricTestRunner(c) { init { System.setProperty(X, "771") } }
@RunWith(RobolectricTestRunner::class) class ExmBackup768Test : ExmFromBackup("768", "backup.zip", null)
@RunWith(RobolectricTestRunner::class) class ExmBackup769Test : ExmFromBackup("769", "backup.zip", null)
@RunWith(RobolectricTestRunner::class) class ExmBackup770Test : ExmFromBackup("770", "backup.zip", null)
@RunWith(RobolectricTestRunner::class) class ExmBackup771Test : ExmFromBackup("771", "backup.zip", null)
@RunWith(RobolectricTestRunner::class) class ExmBackupLocked768Test : ExmFromBackup("768", "backup.rabk", "TEST-passwort-123")
@RunWith(RobolectricTestRunner::class) class ExmBackupLocked769Test : ExmFromBackup("769", "backup.rabk", "TEST-passwort-123")
@RunWith(RobolectricTestRunner::class) class ExmBackupLocked770Test : ExmFromBackup("770", "backup.rabk", "TEST-passwort-123")
@RunWith(RobolectricTestRunner::class) class ExmBackupLocked771Test : ExmFromBackup("771", "backup.rabk", "TEST-passwort-123")

/** The comparison must find one cent in one row and one cent in one line of the sums: 770x is 770 with exactly these two changed. */
@RunWith(RobolectricTestRunner::class) class ExmBackupControlTest : ExmUpgrade("770x") {
    @Test fun oneCentIsFound() = runBlocking {
        val c = BackupService.inspect(app, File(old, "backup.zip"), null)
        BackupService.restore(app, (c as? BackupService.Inspection.Ok ?: error("$c")).contents)
        val e = runCatching { compare("control") }.exceptionOrNull()
        val said = e?.message.orEmpty(); println("EXM control said: ${said.take(900)}")
        assertTrue("row", "payments: 1 not found, 1 other" in said); assertTrue("figures", "figures 2024-" in said)
        assertEquals("nothing else", 2, Regex("(not found|different:)").findAll(said).count())
    }
}
