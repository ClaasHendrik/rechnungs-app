package de.chc.rechnung.safety

import android.net.Uri
import android.provider.DocumentsContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.backup.BackupConfig
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Check of fcfcc5ca: the page never names a copy that is not at the target, also when the target changes while a real backup is written. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BackupPlaceBreakTest : WithOddStorage() {
    private fun one(id: String): Uri { if (OddStorage.all.none { it.id == id }) OddStorage.all += OddStorage.E(id, "$id.zip", File(OddStorage.dir, id).apply { createNewFile() }); return DocumentsContract.buildDocumentUri("test.odd", id) }
    private fun choose(id: String) = config.setTarget(BackupConfig.TargetKind.FILE, one(id), id)
    private fun lies(id: String) = OddStorage.all.any { it.id == id && whole(it.f) }
    private fun honest(id: String, what: String) { println("ZZ $what: there ${lies(id)}, page says nothing there ${config.nothingAtTarget}"); assertEquals(what, !lies(id), config.nothingAtTarget) }
    private fun during(what: () -> Unit) { var once = true; OddStorage.onOpen = { if (once) { once = false; what() } } }

    @Test fun changedOnceDuringARun() { choose("a"); during { choose("b") }; hand(); honest("b", "a, b during the run"); hand(); honest("b", "next run") }
    @Test fun changedTwiceDuringARun() { choose("a"); during { choose("b"); choose("c") }; hand(); honest("c", "a, then b and c during the run") }
    @Test fun thereAndBackDuringARun() { choose("a"); during { choose("b"); choose("a") }; hand(); honest("a", "a, b, a during the run") }
    @Test fun removedDuringARun() { choose("a"); during { config.clearTarget() }; hand(); assertEquals(false, config.nothingAtTarget); choose("b"); honest("b", "removed during the run, then b") }
    @Test fun changedBetweenRuns() { choose("a"); hand(); choose("b"); choose("c"); honest("c", "a written, b, c"); hand(); honest("c", "c written"); choose("b"); honest("b", "b again") }
    @Test fun aFolder() { folder(); hand(); assertEquals(false, config.nothingAtTarget); choose("a"); honest("a", "folder written, then a file"); hand(); honest("a", "file written"); folder(); println("ZZ back to the folder that has a copy of before: nothing there ${config.nothingAtTarget}") }
    @Test fun quietEveningAfterAChange() { choose("a"); hand(); choose("b"); auto(System.currentTimeMillis() + 3_600_000); honest("b", "quiet evening after the change"); auto(System.currentTimeMillis() + 90_000_000); honest("b", "one more quiet evening") }
    @Test fun firstCopyFails() { choose("a"); hand(); choose("b"); OddStorage.all.removeAll { it.id == "b" }; println("ZZ ${hand()}"); assertEquals(true, config.nothingAtTarget) }
    /** 771: another place chosen, its first evening not yet come, then the update. */
    @Test fun updatedBetweenChoosingAndTheFirstCopy() {
        val b = one("b"); app.getSharedPreferences(BackupConfig.PREFS_NAME, 0).edit().clear().putString("targetKind", "FILE").putString("targetUri", "$b").putString("targetLabel", "b").putLong("lastSuccessAt", 5).commit()
        println("ZZ update before the first copy at the new place: there ${lies("b")}, page says nothing there ${config.nothingAtTarget}")
    }
}
