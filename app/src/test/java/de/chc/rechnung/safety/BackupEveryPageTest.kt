package de.chc.rechnung.safety

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.domain.SampleData
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 772: looking at pages and opening new forms without typing is no change: the evening writes no backup for it. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class BackupEveryPageTest : GuideHarness() {
    override val zeitenModule = true
    private fun run() = runBlocking { BackupService.run(app, force = false, manual = false) }
    private fun content() = runBlocking { BackupService.collect(app).use { c ->
        c.files.filterKeys { it != "protokoll/export-protokoll.txt" }.mapValues { (_, b) -> b.open().use { it.readBytes().contentHashCode().toString() } } +
            org.json.JSONObject(c.settingsJson).let { j -> j.keys().asSequence().associate { "setting $it" to j.get(it).toString() } }
    } }
    private var before = emptyMap<String, String>()
    private fun unchanged(what: String) {
        compose.waitForIdle(); Thread.sleep(200); compose.waitForIdle()
        val r = run(); val now = content()
        assertEquals("$what, changed: ${(before.keys + now.keys).filter { before[it] != now[it] }.ifEmpty { listOf("rows in the database") }}", BackupService.RunResult.Unchanged, r)
    }

    private fun started() {
        AppDatabase.closeAndReset() // each test has its own files folder
        seedBase(); runBlocking { SampleData.load(app) }; startApp()
        compose.waitForIdle(); Thread.sleep(500); compose.waitForIdle()
        // The very first start notes one setting.
        assertTrue(run() is BackupService.RunResult.Done); before = content(); unchanged("nothing done")
    }

    @Test fun pages() {
        started()
        // goTo fails if a page's entry is not there.
        for (p in listOf("Start", "Kunden", "Verkauf", "Geld", "Mehr", "Rechnungen", "Angebote", "Wiederkehrende Rechnungen", "Aufträge", "Zeiten & Projekte", "Artikel & Leistungen", "Vordrucke",
            "Optionen", "Darstellung", "Branchenpaket", "Datensicherung", "Testbereich", "Preistabellen & Merkmale", "Rechtliches & Lizenzen", "DATEV-Einstellungen", "Kontor am PC", "Nummernformate",
            "Kontakte exportieren / importieren", "Zusatzbereiche", "Umstieg auf Kontor", "Erste Schritte", "Belege & Ausgaben", "Empfangene E-Rechnungen", "Export für Steuerberater", "Offene Posten")) { goTo(p); unchanged(p) }
    }

    // „Beleg erfassen“ and „Zeit erfassen“ follow as soon as an untouched form no longer counts as unfinished input there.
    @Test fun formsOpenedAndLeft() {
        started()
        for ((button, shows) in listOf("Neue Rechnung" to "Positionen", "Neues Angebot" to "Positionen", "Neuer Auftrag" to "Positionen", "Neuer Kunde" to "Name")) {
            goTo("Start"); val b = hasText(button) and hasClickAction(); waitFor(b); compose.onAllNodes(b)[0].let { scrollTo(it); tap(it) }
            waitForText(shows, substring = true, timeoutMs = 20_000) // the form is really open
            assertEquals("$button: still on the start page", 0, compose.onAllNodes(hasText("Zahlung erfassen")).fetchSemanticsNodes().size)
            unchanged("$button opened"); goTo("Start"); unchanged("$button left again")
        }
    }
}
