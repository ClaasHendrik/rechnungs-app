package de.chc.zeiten

import android.os.Bundle
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorZeitenContract as C

/**
 * The separate Zeiten app keeps its projects and hours in Kontor's database (M #41), reads Kontor's customers and
 * offers over the Verbund (faked here – Robolectric has no second app) and asks Kontor for the draft invoice.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ZeitenAppTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()

    private val requests = mutableListOf<C.DraftRequest>()

    /** A fake Kontor: one customer, one offer with an hour line, drafts get id 77. */
    private fun fakeKontor(method: String, arg: String?): Bundle? = when (method) {
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Anna", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY -> C.bundle(C.productsJson(listOf(C.Product(9, "TEST Arbeitszeit", "Std.", "45.00", "STANDARD"))))
        C.OFFERS -> if (arg == null) C.bundle(C.docsJson(listOf(C.Doc(3, "AN-1", 5, "2026-12-01", "OFFEN", validUntil = "2026-12-31"))))
            else C.bundle(C.docJson(C.Doc(3, "AN-1", 5, "2026-12-01", "OFFEN", notes = "TEST Notiz", validUntil = "2026-12-31",
                lines = listOf(C.Line(1, "TEST Arbeitszeit", "4", "Std.", "45.00", "STANDARD", 9)))).toString())
        C.ORDERS, C.INVOICES -> C.bundle("[]")
        C.DRAFT_FROM_PROJECT -> { requests += C.draftRequest(arg)!!; C.bundle(C.draftResultJson(C.DraftResult(true, 77))) }
        else -> null
    }

    private lateinit var kontor: FakeKontor

    @Before fun kontorThere() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        kontor = FakeKontor(ApplicationProvider.getApplicationContext(), ::fakeKontor).install()
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() {
        KontorStatus.probe = KontorStatus::check
        kontor.uninstall()
    }

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun dataInKontorReadsAndDraftInvoice() = runBlocking {
        waitForText("Zeiten")
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        // A project from Kontor's offer: customer, notes and the offer link come over.
        val pid = Zeiten.projectFromOffer(app, 3)
        val p = app.database.projectDao().getById(pid)!!
        assertEquals(5L, p.customerId); assertEquals(3L, p.offerId); assertEquals("TEST Notiz", p.notes)
        assertTrue(p.name.contains("AN-1") && p.name.contains("TEST Anna"))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 150, productId = 9,
            activity = "TEST Arbeitszeit", hourlyRateNet = 45.0))
        // M #41: both rows are stored in Kontor's database, nothing in the app's own.
        assertEquals(listOf(pid), kontor.db.projectDao().getAll().map { it.id })
        assertEquals(150, kontor.db.timeEntryDao().forProject(pid).single().minutes)
        assertEquals(0, app.localDatabase.timeEntryDao().getAll().size)
        // „Rechnung erstellen“: Kontor makes the draft; the entries are then billed on it.
        val invoiceId = Zeiten.createInvoice(app, pid, Zeiten.InvoiceMode.values().first())
        assertEquals(77L, invoiceId)
        assertEquals(5L, requests.single().customerId)
        assertEquals(0L, requests.single().templateId)
        // The hours go with the draft request, so Kontor links them in the same step (never a draft without its hours).
        assertEquals(kontor.db.timeEntryDao().forProject(pid).map { it.id }, requests.single().entryIds)
        assertTrue(kontor.db.timeEntryDao().forProject(pid).all { it.invoiceId == 77L })
    }

    /** Without Kontor (M #41): the data is in Kontor, so a calm full-page hint; reads are empty, a save is refused calmly. */
    @Test fun withoutKontor() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val pid = app.database.projectDao().upsert(Project(name = "TEST Werkstatt", customerId = 5))
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.MISSING }
        kontor.uninstall()
        compose.activityRule.scenario.recreate()
        waitForText("Kontor installieren")
        assertEquals(0, compose.onAllNodesWithText("TEST Werkstatt", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, app.database.customerDao().getAll().size)
        assertEquals(null, app.database.projectDao().getById(pid))
        val save = runCatching { app.database.projectDao().upsert(Project(name = "TEST Neu")) }.exceptionOrNull()
        assertTrue("$save", save is de.chc.rechnung.data.KontorRefused && save.message!!.contains("Kontor"))
        val delete = runCatching { Zeiten.deleteProject(app, pid) }.exceptionOrNull()
        assertTrue("$delete", delete is Zeiten.Locked)
    }

    /** The look follows Kontor (M #34): style, dark mode and font are copied when the app comes to the front. */
    @Test fun lookComesFromKontor() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val keys = KontorLook.CHOICES.keys.toList()
        KontorData.call = { _, m, a, _ -> if (m == KontorLook.METHOD) Bundle().apply { putString(keys[0], "TEST-Stil"); putString(keys[1], "DARK") } else fakeKontor(m, a) }
        compose.activityRule.scenario.recreate()
        fun choice(k: String): String = kotlinx.coroutines.runBlocking { app.settingsRepository.uiChoice(k, "").first() }
        compose.waitUntil(30_000) { choice(keys[0]) == "TEST-Stil" }
        // Stored one after the other, so each of them can be a moment later than the one before.
        compose.waitUntil(30_000) { choice(keys[1]) == "DARK" }
        compose.waitUntil(30_000) { choice(keys[2]) == KontorLook.CHOICES[keys[2]] }
        assertEquals("DARK", choice(keys[1]))
        // Font not sent: the default.
        assertEquals(KontorLook.CHOICES[keys[2]], choice(keys[2]))
    }

    /** The Zeiten app ships fonts and libraries: its licence list names them (licence rule). */
    @Test fun licenceListNamesFontsAndLibraries() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val t = ctx.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() }
        listOf("SIL OPEN FONT LICENSE", "Apache License", "DM Sans", "Atkinson Hyperlegible", "Titan One", "Room",
            // Carried inside DataStore: its licence asks for the text in the app.
            "Protocol Buffers – Google LLC", "Copyright 2008 Google Inc.", "Neither the name of Google Inc.").forEach {
            org.junit.Assert.assertTrue(it, t.contains(it, ignoreCase = true))
        }
    }
}
