package de.chc.zeiten

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import de.chc.verbund.KontorZeitenContract as C
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.json.JSONObject
import java.time.LocalDate

/** Check of e052caa1: an entry is deleted in Kontor in the moment the app shares the hours of an order out: it ends, and the entry stays deleted. TEST data only. For zeiten/src/test/java/de/chc/zeiten. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SharedHoursDeletedTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private var project = 0L
    private lateinit var kontor: FakeKontor

    private fun others(method: String, arg: String?): Bundle? = when (method) {
        C.ORDERS -> C.Doc(3, "LS-1", 5, "2026-12-01", "BESTAETIGT", invoiceId = 77, lines = listOf(C.Line(0, "TEST Arbeitszeit", "8", "Std.", "45.00", "STANDARD", 9)))
            .let { if (arg == null) C.bundle(C.docsJson(listOf(it))) else C.bundle(C.docJson(it).toString()) }
        C.INVOICES -> C.bundle(C.invoicesJson(listOf(C.Invoice(77, "", "DRAFT", "2026-12-01", 5))))
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Familie Kern", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY, C.OFFERS -> C.bundle("[]")
        else -> null
    }
    @Before fun setUp() {
        Unfinished.clearAll(app)
        kontor = FakeKontor(app, ::others).install()
        project = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3)) }
        val real = app.database.call
        // Kontor as it is: a key it knows gets the first answer again.
        app.database.call = { m, a, e ->
            val key = e?.getString(PendingRequests.EXTRA)
            if (key == null) real(m, a, e) else {
                val answer = synchronized(answers) { answers.getOrPut(key) { real(m, a, e)!!.also { calls += JSONObject(a!!).getString("op") } } }
                if (--lose == 0) null else answer
            }
        }
    }
    private val answers = HashMap<String, Bundle>()
    private val calls = mutableListOf<String>()
    /** 1: the answer to the next creating call gets lost. */
    @Volatile private var lose = 0
    @After fun reset() { kontor.uninstall(); Unfinished.clearAll(app) }

    private fun record(minutes: Int) = runBlocking { kontor.db.timeEntryDao().upsert(TimeEntry(projectId = project, date = day, minutes = minutes, productId = 9, hourlyRateNet = 45.0)) }
    private fun entries() = runBlocking { kontor.db.timeEntryDao().forProject(project) }
    private fun projects() = runBlocking { kontor.db.projectDao().getAll() }
    private fun total() = entries().sumOf { it.minutes }
    private fun match() = runBlocking { Zeiten.applyOrderCover(app, project) }

    private fun deleting(id: Long, times: Int = 1) { var left = times; val real = app.database.call; app.database.call = { m, a, e ->
        val op = if (a?.startsWith("{") == true) JSONObject(a).optString("op") else ""; if (op.isNotEmpty()) asked += op
        if (op == C.ENTRIES_UPSERT_ALL && left-- > 0) runBlocking { kontor.db.timeEntryDao().delete(id) }
        real(m, a, e) } }
    private val asked = mutableListOf<String>()
    private fun shared(what: String) { val r = runCatching { kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeout(60_000) { Zeiten.applyOrderCover(app, project) } } }.exceptionOrNull()
        println("ZZ $what: ${r?.let { it.javaClass.simpleName + " " + it.message } ?: "ends"}, asked upsertAll ${asked.count { it == C.ENTRIES_UPSERT_ALL }} times, entries ${entries().map { "${it.id}: ${it.minutes} min invoice ${it.invoiceId}" }}") }
    @Test fun theOnlyEntry() { val a = record(600); deleting(a); shared("the only entry"); assertEquals(0, entries().size) }
    @Test fun oneOfTwo() { val a = record(300); val b = record(300); deleting(b); shared("the one to be split"); assertEquals(300, total()); assertEquals(listOf(a), entries().map { it.id }) }
    @Test fun theOther() { val a = record(300); val b = record(300); deleting(a); shared("the one before it"); assertEquals(300, total()); assertEquals(listOf(b), entries().map { it.id }.take(1)); asked.clear(); shared("asked again"); assertEquals(300, total()) }
}
