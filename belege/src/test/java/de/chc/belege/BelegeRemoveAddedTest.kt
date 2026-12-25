package de.chc.belege

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.belege.bank.BankImport.Parsed
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import org.junit.Before
import org.junit.Rule
import java.time.LocalDate

/** 771: a payment added by hand is removed through Kontor; without an answer or with an older Kontor it stays. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeRemoveAddedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @After fun reset() = KontorConnection.retry()

    @Test fun removedThroughKontor(): Unit = runBlocking {
        val kontor = FakeKontor(app).install(); val dao = kontor.db.bankLineDao()
        KontorConnection.retry()
        val p = Parsed(LocalDate.of(2026, 12, 5), -10.0, "TEST Jonas", "", "Lohn")
        BankImport.store(app, listOf(p), "CAMT")
        val added = BankImport.addAnyway(app, p, "CAMT")!!
        assertEquals(listOf(added), app.database.bankLineDao().added())
        val real = app.database.call
        fun op(m: String, a: String?) = if (m == C.DAO) JSONObject(a!!).getString("op") else ""

        app.database.call = { m, a, e -> if (op(m, a) == C.BANK_DELETE_ADDED) null else real(m, a, e) }
        assertEquals(C.NO_KONTOR, BankImport.remove(app, added))

        // A Kontor before 771: nothing to show, no „keine Antwort“ notice, and a clear sentence when asked to remove.
        app.database.call = { m, a, e -> if (op(m, a) in listOf(C.BANK_DELETE_ADDED, C.BANK_ADDED))
            android.os.Bundle().apply { putString(C.KEY_JSON, JSONObject().put("error", "Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor.").toString()) } else real(m, a, e) }
        assertTrue(app.database.bankLineDao().added().isEmpty()); assertFalse(KontorConnection.readFailed.value)
        assertEquals("Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor.", BankImport.remove(app, added))
        assertEquals(2, dao.getAll().size)

        app.database.call = real
        assertNull(BankImport.remove(app, added)); assertEquals(1, dao.getAll().size)
        assertEquals(BankImport.Result(0, 1, "CAMT"), BankImport.store(app, listOf(p), "CAMT"))
        BankImport.putBack(app, added); assertEquals(added, dao.getById(added.id))
    }
}

/** Turning the phone rebuilds the Belege app's screen: the message and what „Rückgängig“ brings back stay. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegeRemoveAndTurnTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor

    @Before fun kontorThere() {
        kontor = FakeKontor(app).install()
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        KontorConnection.retry()
        runBlocking {
            for (name in listOf("TEST Maria", "TEST Jonas")) {
                val p = Parsed(LocalDate.of(2026, 12, 5), 10.0, name, "", "Brennholz")
                BankImport.store(app, listOf(p), "CSV"); BankImport.addAnyway(app, p, "CSV")
            }
        }
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry() }

    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun waitForText(t: String) = compose.waitUntil(30_000) { there(t) }
    private fun click(t: String) { waitForText(t); compose.onAllNodes(hasText(t, substring = true)).onFirst().performClick() }
    private fun rows() = runBlocking { kontor.db.bankLineDao().getAll() }.sortedBy { it.id }

    @Test fun theMessageSurvives() {
        val before = rows()
        click("Kontoauszüge"); click("Selbst hinzugefügte Zahlungen (2)")
        for (n in 3 downTo 2) { click("Entfernen"); compose.waitUntil(30_000) { compose.waitForIdle(); rows().size == n }; compose.waitUntil(30_000) { compose.onAllNodes(hasText("Entfernen")).fetchSemanticsNodes().size == n - 2 } }
        waitForText("2 Zahlungen entfernt")
        compose.activityRule.scenario.recreate(); compose.waitForIdle()
        waitForText("2 Zahlungen entfernt"); assertTrue(there("Selbst hinzugefügt"))
        // Kontor misses the first try: said, and the message stays for another one.
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == C.BANK_INSERT) null else real(m, a, e) }
        click("Rückgängig"); waitForText(C.NO_KONTOR.take(30)); assertEquals(2, rows().size)
        app.database.call = real
        waitForText("2 Zahlungen entfernt"); click("Rückgängig"); compose.waitUntil(30_000) { compose.waitForIdle(); rows().size == 4 }
        assertEquals(before, rows())
    }

    private fun missInserts() {
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == C.BANK_INSERT) null else real(m, a, e) }
        restore = { app.database.call = real }
    }
    private var restore: () -> Unit = {}
    private fun removeBoth() {
        click("Kontoauszüge"); click("Selbst hinzugefügte Zahlungen (2)")
        for (n in 3 downTo 2) { click("Entfernen"); compose.waitUntil(30_000) { compose.waitForIdle(); rows().size == n }; compose.waitUntil(30_000) { compose.onAllNodes(hasText("Entfernen")).fetchSemanticsNodes().size == n - 2 } }
        waitForText("2 Zahlungen entfernt")
    }
    private fun press(description: String) = compose.onAllNodes(androidx.compose.ui.test.hasContentDescription(description)).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()

    /** „Rückgängig“ without an answer: the message waits, also over leaving the page, and the page can still be reached. */
    @Test fun withoutAnAnswerTheMessageWaits() {
        val before = rows()
        removeBoth(); missInserts()
        click("Rückgängig"); waitForText(C.NO_KONTOR.take(30)); waitForText("2 Zahlungen entfernt")
        compose.mainClock.advanceTimeBy(60_000); compose.waitForIdle()
        assertTrue("after a minute", there("2 Zahlungen entfernt"))
        press("Zurück"); waitForText("Selbst hinzugefügte Zahlungen (0)")
        click("Selbst hinzugefügte Zahlungen (0)"); waitForText("2 Zahlungen entfernt")
        restore(); click("Rückgängig"); compose.waitUntil(30_000) { compose.waitForIdle(); rows().size == 4 }
        assertEquals(before, rows())
        compose.waitUntil(30_000) { !there("Rückgängig") && !there(C.NO_KONTOR.take(30)) }
    }

    /** The user can go on working, each payment is counted once, and the message can be closed. */
    @Test fun theWaitingMessageCanBeClosed() {
        click("Kontoauszüge"); click("Selbst hinzugefügte Zahlungen (2)")
        click("Entfernen"); waitForText("Entfernt: TEST"); missInserts()
        click("Rückgängig"); waitForText(C.NO_KONTOR.take(30)); waitForText("Entfernt: TEST")
        click("Entfernen"); waitForText("2 Zahlungen entfernt")
        compose.mainClock.advanceTimeBy(60_000); compose.waitForIdle(); assertTrue(there("2 Zahlungen entfernt"))
        val x = compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Dismiss", substring = true) or androidx.compose.ui.test.hasContentDescription("chließen", substring = true))
        x.onFirst().performClick(); compose.waitUntil(30_000) { !there("Rückgängig") }
        assertFalse(there(C.NO_KONTOR.take(30))); assertEquals(2, rows().size)
        press("Zurück"); compose.waitForIdle(); assertFalse(there("Selbst hinzugefügte Zahlungen"))
        restore()
    }
}
