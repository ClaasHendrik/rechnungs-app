package de.chc.rechnung.safety

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.PracticeData
import de.chc.rechnung.domain.SampleData
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.BackupService.RunResult
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDateTime

/** 772: „nothing has changed“ in unusual moments. Cases found in the second check. */
@RunWith(AndroidJUnit4::class)
class BackupOddUnchangedTest : WithOddStorage() {
    private fun unchanged(what: String, r: RunResult = auto()) = assertEquals(what, RunResult.Unchanged, r)
    private fun writes(what: String, r: RunResult = auto()) = assertTrue("$what: $r", r is RunResult.Done)
    private fun news() = OddStorage.all.filter { "new" in it.id }
    private fun during(what: () -> Unit) { OddStorage.onOpen = { OddStorage.onOpen = {}; what() } }

    @Test fun olderBackupRestored() {
        writes("first"); val a = local.listFiles()!!.single(); customer("TEST 2"); writes("second"); unchanged("before")
        runBlocking { BackupService.restore(app, (BackupService.inspect(app, a, null) as BackupService.Inspection.Ok).contents) }; AppDatabase.closeAndReset()
        writes("evening after restoring"); unchanged("one later")
    }
    @Test fun files() {
        val d = File(app.filesDir, "photos-test").apply { mkdirs() }; val f = File(d, "TEST.jpg").apply { writeText("aaaa"); setLastModified(1_700_000_000_000) }
        writes("first"); f.writeText("bbbb"); f.setLastModified(1_700_000_000_000); writes("other content, same size and time")
        val g = File(d, "TEST2.jpg").apply { writeText("x") }; writes("photo added"); g.delete(); writes("photo removed"); unchanged("nothing")
        File(d, "A").writeText("BC"); writes("A"); File(d, "A").delete(); File(d, "AB").writeText("C"); writes("name and content shifted")
        f.setLastModified(1_800_000_000_000); unchanged("only the time of a file")
    }
    @Test fun rowsInTheDatabase() {
        repeat(3) { customer("TEST o$it") }; writes("first"); val db = app.database.openHelper.writableDatabase
        db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }; db.execSQL("VACUUM"); unchanged("packed anew")
        db.execSQL("UPDATE customers SET name = CASE name WHEN 'TEST o1' THEN 'TEST o2' WHEN 'TEST o2' THEN 'TEST o1' ELSE name END"); writes("two names swapped")
    }
    @Test fun twoPhonesOneFolder() {
        put("other", BackupService.fileName(false, LocalDateTime.now(), manual = false)); OddStorage.size = { null }
        OddStorage.rename = { if (OddStorage.all.any { x -> x.name == it }) it.replace(".zip", " (1).zip") else it }
        writes("first"); unchanged("before"); OddStorage.all.removeAll { "new" in it.id }; writes("ours gone, the other phone's has our name, no sizes")
    }
    @Test fun twoPhonesOneFile() {
        file(); writes("first"); unchanged("before"); File(OddStorage.dir, "one").writeText("TEST other phone"); writes("written by another phone")
        OddStorage.size = { null }; File(OddStorage.dir, "one").writeText("TEST other phone"); writes("the same, no size named")
    }

    /** The setting is changed while the backup is being written: that copy does not fit any more. */
    @Test fun passwordSetDuringARun() {
        during { config.password = "TEST-Passwort-1234" }; writes("first"); assertTrue(news().single().name.endsWith(".zip"))
        writes("the next evening"); assertTrue(news().last().name.endsWith(".rabk")); unchanged("then")
        during { config.password = "TEST-Passwort-5678" }; customer("TEST 2"); writes("other password during a run"); writes("the next evening"); unchanged("then")
        during { config.password = null }; customer("TEST 3"); writes("password taken away during a run"); writes("the next evening"); assertTrue(news().last().name.endsWith(".zip")); unchanged("then")
    }
    @Test fun targetChangedDuringARun() {
        OddStorage.size = { null }; during { file() }; writes("first"); writes("the next evening"); assertTrue(whole(File(OddStorage.dir, "one")))
    }
    @Test fun targetTakenAwayAndSetAgainDuringARun() {
        during { config.clearTarget() }; writes("first"); writes("the next evening"); unchanged("then")
        folder(); writes("set again"); during { folder() }; customer("TEST 2"); writes("the same set again during a run"); writes("the next evening"); unchanged("then")
    }
    /** The user does not wait for a running backup when changing a setting. */
    @Test fun settingsDoNotWaitForARun() {
        var took = -1L
        during { val t = Thread { val s = System.nanoTime(); config.password = "TEST-Passwort-1234"; took = (System.nanoTime() - s) / 1_000_000 }; t.start(); t.join(10_000) }
        writes("first"); assertTrue("$took ms", took in 0..5_000)
    }
    @Test fun customerAddedDuringARun() { during { customer("TEST while writing") }; writes("first"); writes("the next evening"); unchanged("then") }

    @Test fun clock() {
        val n = System.currentTimeMillis(); val d = 86_400_000L
        writes("a year ahead", auto(n + 400 * d)); writes("right again", auto(n)); unchanged("next evening", auto(n + d))
        writes("a year back", auto(n - 365 * d)); writes("right again", auto(n + 2 * d)); unchanged("next", auto(n + 3 * d))
    }
    @Test fun halfACopy() {
        writes("first"); news().last().f.let { x -> x.writeBytes(x.readBytes().let { it.copyOf(it.size / 2) }) }; writes("size named"); unchanged("then")
        news().last().f.writeBytes(ByteArray(10)); OddStorage.size = { null }; unchanged("known limit: same address, no size named")
        OddStorage.size = { 0L }; writes("size 0")
    }
    @Test fun practiceData() {
        runBlocking { GuideSeed.base(app) }; writes("first"); runBlocking { SampleData.load(app) }; writes("practice data on"); unchanged("quiet")
        runBlocking { PracticeData.delete(app) }; writes("practice data deleted"); unchanged("quiet")
    }
}
