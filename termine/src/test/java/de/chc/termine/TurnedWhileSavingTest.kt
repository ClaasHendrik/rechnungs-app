package de.chc.termine

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Bundle
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.CompletableDeferred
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

/** One „Speichern“ is one appointment, also when the phone is turned before Kontor's answer is there. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class TurnedWhileSavingTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val restore = StateRestorationTester(rule)
    private val fake = FakeTermineSource()
    private val store = FakeCalendarStore()
    private lateinit var app: TermineApp

    /** Kontor as it is: a key it knows gets the first answer again. */
    private val answers = HashMap<String, String>()
    @Volatile private var asked = 0
    @Volatile private var onTheWay = CountDownLatch(0)
    @Volatile private var lost = false
    @Volatile private var refusal: String? = null
    private fun kontor(arg: String?, extras: Bundle): Bundle? {
        val json = synchronized(answers) {
            refusal?.let(C::errorJson) ?: answers.getOrPut(extras.getString(PendingRequests.EXTRA)!!) {
                C.okJson(C.terminJson(runBlocking { fake.save(C.termin(arg)!!) }.value!!))
            }
        }
        val answer = Bundle().apply { putString(C.KEY_JSON, json) }.takeIf { !lost }
        val wait = onTheWay
        asked++
        wait.await()
        return answer
    }
    /** Reading one appointment waits for this (Kontor busy). */
    @Volatile private var reading = CompletableDeferred(Unit)

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val pm = shadowOf(app.packageManager)
        val key = arrayOf(Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(app.packageName).signatures = key
        pm.installPackage(PackageInfo().apply { packageName = "de.chc.rechnung"; signatures = key; @Suppress("DEPRECATION") run { versionCode = 770 }
            applicationInfo = ApplicationInfo().apply { packageName = "de.chc.rechnung" } })
        val real = KontorTermineSource(app) { _, _, arg, extras -> kontor(arg, extras) }
        app.source = object : TermineSource by fake {
            override suspend fun save(t: C.Termin) = real.save(t)
            override suspend fun find(id: Long): Found { reading.await(); return fake.find(id) }
            override suspend fun get(id: Long): C.Termin? = (find(id) as? Found.There)?.termin
        }
        app.kontor = { KontorState.CONNECTED }; app.view = null
        app.changes = { kotlinx.coroutines.flow.flowOf(Unit) }
        app.calendarStore = store; app.calendarAllowed = { true }; app.calendarThread = kotlinx.coroutines.Dispatchers.Unconfined
        app.clock = { LocalDate.of(2026, 12, 21) }
        restore.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }
        rule.waitForIdle()
    }

    private val title = hasSetTextAction() and hasText("Titel", substring = true)
    private fun shown(m: androidx.compose.ui.test.SemanticsMatcher) = rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    private fun save() = rule.onNodeWithText("Speichern").performScrollTo()
    private fun fillNew() {
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNode(title).performTextInput("TEST Ofen abnehmen"); rule.waitForIdle()
    }
    private fun tapSave() { val before = asked; save().performClick(); rule.waitUntil(WAIT) { asked > before } }
    private fun turn() { restore.emulateSavedInstanceStateRestore(); rule.waitForIdle() }
    private fun closed() = rule.waitUntil(WAIT) { !shown(title) }
    private fun back() { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
    private fun total() = synchronized(answers) { fake.termine.count { it.title == "TEST Ofen abnehmen" } }

    @Test fun turnedWhileSavingIsOneAppointment() {
        fillNew()
        onTheWay = CountDownLatch(1)
        tapSave()
        turn()
        save().assertIsNotEnabled() // nothing to change or save again in what is stored already
        onTheWay.countDown()
        closed()
        assertEquals(1, total())
        back()
        fillNew(); tapSave(); closed()
        assertEquals("the same typed again on purpose", 2, total())
    }

    @Test fun answerLostAfterTheTurnGivesTheFormBack() {
        fillNew()
        onTheWay = CountDownLatch(1); lost = true
        tapSave()
        turn()
        onTheWay.countDown()
        rule.waitUntil(WAIT) { shown(hasText("Speichern") and isEnabled()) }
        rule.onNode(title).performScrollTo().assert(hasText("TEST Ofen abnehmen"))
        rule.onNodeWithText(C.NO_ANSWER).assertExists()
        lost = false
        tapSave(); closed()
        assertEquals("stored the first time, only the answer was lost", 1, total())
    }

    @Test fun refusalAfterTheTurnGivesTheFormBack() {
        fillNew()
        onTheWay = CountDownLatch(1); refusal = "TEST So geht es nicht."
        tapSave()
        turn()
        onTheWay.countDown()
        rule.waitUntil(WAIT) { shown(hasText("TEST So geht es nicht.")) }
        rule.onNode(title).performScrollTo().assert(hasText("TEST Ofen abnehmen"))
        save().assertIsEnabled()
        refusal = null
        tapSave(); closed()
        assertEquals(1, total())
    }

    /** The phone calendar on „immer“ reads the new appointment from Kontor again; the form must not wait for that. */
    @Test fun theFormDoesNotWaitForThePhoneCalendar() {
        app.calendarMode = PhoneCalendar.ALWAYS
        reading = CompletableDeferred()
        fillNew()
        tapSave()
        rule.waitUntil(WAIT) { !shown(title) || shown(hasText("Speichern") and isEnabled()) }
        if (shown(title)) { tapSave(); rule.waitForIdle() } // what anybody would do
        assertEquals("appointments", 1, total())
        assertEquals("closed", false, shown(title))
        reading.complete(Unit)
        rule.waitUntil(WAIT) { rule.waitForIdle(); store.events.isNotEmpty() } // written on the main thread
        assertEquals("calendar entries", 1, store.events.size)
    }

    private companion object { const val WAIT = 90_000L }
}
