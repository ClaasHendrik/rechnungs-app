package de.chc.termine

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Bundle
import android.provider.CalendarContract.Events
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import de.chc.verbund.KontorTermineContract as C

/** „Immer“: whatever changes an appointment, the phone calendar has exactly one entry for it, or none once it is deleted. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class CalendarFollowsKontorTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()
    private val store = FakeCalendarStore()
    private val changes = MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 8).apply { tryEmit(Unit) }
    private lateinit var app: TermineApp
    private val today = LocalDate.of(2026, 12, 21)
    /** Kontor answers a save only after this. */
    @Volatile private var onTheWay = CountDownLatch(0)
    @Volatile private var asked = 0
    private var writes = 0

    @Before fun setUp() {
        KontorConnection.retry()
        app = ApplicationProvider.getApplicationContext()
        val pm = shadowOf(app.packageManager)
        val key = arrayOf(Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(app.packageName).signatures = key
        pm.installPackage(PackageInfo().apply { packageName = "de.chc.rechnung"; signatures = key
            applicationInfo = ApplicationInfo().apply { packageName = "de.chc.rechnung" } })
        // Saves go the real way: Kontor stores, reports the change, and the answer comes later.
        val real = KontorTermineSource(app) { _, _, arg, _ ->
            val json = C.okJson(C.terminJson(runBlocking { fake.save(C.termin(arg)!!) }.value!!))
            changes.tryEmit(Unit)
            val wait = onTheWay
            asked++
            wait.await()
            Bundle().apply { putString(C.KEY_JSON, json) }
        }
        app.source = object : TermineSource by fake {
            override suspend fun save(t: C.Termin) = if (t.id == 0L) real.save(t) else fake.save(t).also { changes.tryEmit(Unit) }
        }
        app.kontor = { KontorState.CONNECTED }; app.view = null
        app.changes = { changes }
        app.calendarStore = object : CalendarStore by store {
            override fun upsert(eventId: Long?, values: android.content.ContentValues): Long? { writes++; return store.upsert(eventId, values) }
        }
        app.calendarAllowed = { true }; app.clock = { today }
        app.calendarMode = PhoneCalendar.ALWAYS
    }

    private fun start() { rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = today) } }; rule.waitForIdle() }
    /** As Kontor does after a change of its own. */
    private fun inKontor(change: () -> Unit) { change(); changes.tryEmit(Unit); rule.waitForIdle() }
    private fun entries(title: String) = synchronized(store.events) { store.events.values.toList() }.count { it.getAsString(Events.TITLE) == title }
    private fun termin(id: Long, title: String, date: String = "2026-12-28") = C.Termin(id, title, "EINSATZ", date, startMinute = 600, endMinute = 660)
    /** Written off the main thread, and its number remembered right after. */
    private fun comes(title: String, n: Int = 1) = rule.waitUntil(WAIT) { rule.waitForIdle(); entries(title) == n && synchronized(store.events) { store.events.keys.toList() }.all { e -> (1L..60L).any { app.eventId(it) == e } } }

    @Test fun enteredInKontorWhileOpen() {
        start()
        inKontor { fake.termine += termin(50, "TEST aus Kontor") }
        comes("TEST aus Kontor")
        inKontor { } // told once more
        assertEquals(1, entries("TEST aus Kontor"))
    }

    @Test fun enteredChangedAndDeletedInKontorWhileClosed() {
        fake.termine += termin(50, "TEST aus Kontor")
        start()
        comes("TEST aus Kontor")
        val event = app.eventId(50)
        inKontor { fake.termine.replaceAll { if (it.id == 50L) it.copy(title = "TEST verschoben", date = "2026-12-29") else it } }
        comes("TEST verschoben")
        assertEquals("the same entry, not a second one", event, app.eventId(50))
        assertEquals(0, entries("TEST aus Kontor"))
        inKontor { fake.termine.removeAll { it.id == 50L } }
        comes("TEST verschoben", 0)
        rule.waitUntil(WAIT) { rule.waitForIdle(); app.eventId(50) == null }
    }

    @Test fun movedIntoThePastInKontor() {
        fake.termine += termin(50, "TEST aus Kontor")
        start(); comes("TEST aus Kontor")
        inKontor { fake.termine.replaceAll { if (it.id == 50L) it.copy(date = "2026-12-14") else it } }
        rule.waitUntil(WAIT) { rule.waitForIdle(); store.events[app.eventId(50)]!!.getAsLong(Events.DTSTART) < today.toEpochDay() * 86_400_000L }
        assertEquals(1, entries("TEST aus Kontor"))
    }

    @Test fun aCancelledDateInKontor() {
        start()
        rule.waitUntil(WAIT) { rule.waitForIdle(); app.eventId(3) != null }
        inKontor { fake.skips += C.Skip(3, "2026-12-28") }
        rule.waitUntil(WAIT) { rule.waitForIdle(); store.events[app.eventId(3)]!!.getAsString(Events.EXDATE)?.startsWith("20261228T") == true }
    }

    @Test fun noAnswerDeletesNothingAndFollowsLater() {
        fake.termine += termin(50, "TEST aus Kontor")
        start(); comes("TEST aus Kontor")
        fake.silent += setOf("week", "get")
        inKontor { fake.termine.removeAll { it.id == 50L } }
        assertEquals(1, entries("TEST aus Kontor"))
        fake.silent.clear(); rule.runOnUiThread { KontorConnection.retry() }
        comes("TEST aus Kontor", 0)
    }

    /** Only what is different is written: the phone's calendar is not rewritten with every change, and an entry somebody deleted there stays away. */
    @Test fun whatIsUnchangedIsNotWrittenAgain() {
        fake.termine += termin(50, "TEST aus Kontor")
        start(); comes("TEST aus Kontor")
        rule.waitUntil(WAIT) { rule.waitForIdle(); store.events.size == 4 }
        repeat(20) { Thread.sleep(20); rule.waitForIdle() } // the start is through, it writes off the main thread
        store.events.remove(app.eventId(50))
        val before = writes
        inKontor { fake.termine += termin(51, "TEST noch einer") }
        comes("TEST noch einer")
        assertEquals("only the new one", before + 1, writes)
        assertEquals(0, entries("TEST aus Kontor"))
    }

    private fun fillNew() {
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Titel", substring = true)).performTextInput("TEST Ofen abnehmen"); rule.waitForIdle()
    }

    /** The form and Kontor's report both bring it: still one entry. */
    @Test fun savedHereIsOneEntry() {
        start(); fillNew()
        rule.onNodeWithText("Speichern").performScrollTo().performClick()
        comes("TEST Ofen abnehmen")
        repeat(20) { Thread.sleep(20); rule.waitForIdle() }
        assertEquals(1, entries("TEST Ofen abnehmen"))
        assertEquals("the three from the start and this one", 4, store.events.size)
    }

    @Test fun pageLeftWhileSaving() {
        start(); fillNew()
        onTheWay = CountDownLatch(1)
        rule.onNodeWithText("Speichern").performScrollTo().performClick()
        rule.waitUntil(WAIT) { asked > 0 }
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle()
        onTheWay.countDown()
        comes("TEST Ofen abnehmen")
        assertEquals(1, fake.termine.count { it.title == "TEST Ofen abnehmen" })
        assertEquals("the three from the start and this one", 4, store.events.size)
    }

    private companion object { const val WAIT = 10_000L }
}
