package de.chc.zeiten

import android.os.Bundle
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.Verbund
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorZeitenContract as C

/**
 * Step 1 proof: the separate Zeiten app runs on its own database (zeiten.db), reads Kontor's customers and offers
 * over the Verbund (faked here – Robolectric has no second app), asks Kontor for the draft invoice, and answers
 * Kontor's live reads (projects with totals, open hours).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ZeitenAppTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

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

    @Before fun kontorThere() {
        KontorStatus.probe = { KontorStatus.State.CONNECTED }
        KontorData.call = { _, m, a -> fakeKontor(m, a) }
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() {
        KontorStatus.probe = KontorStatus::check
        KontorData.call = { _, _, _ -> null }
    }

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun ownDatabaseKontorReadsAndDraftInvoice() = runBlocking {
        waitForText("Zeiten")
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        assertEquals(AppDatabase.NAME, app.database.openHelper.databaseName)
        // A project from Kontor's offer: customer, notes and the offer link come over.
        val pid = Zeiten.projectFromOffer(app, 3)
        val p = app.database.projectDao().getById(pid)!!
        assertEquals(5L, p.customerId); assertEquals(3L, p.offerId); assertEquals("TEST Notiz", p.notes)
        assertTrue(p.name.contains("AN-1") && p.name.contains("TEST Anna"))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 150, productId = 9,
            activity = "TEST Arbeitszeit", hourlyRateNet = 45.0))
        // Kontor reads it live (Z #38.2).
        val provider = Robolectric.setupContentProvider(ZeitenVerbundProvider::class.java, Verbund.authority(app.packageName))
        val projects = C.projects(C.json(provider.call(C.ZEITEN_PROJECTS, "5", null)))
        assertEquals(listOf(pid), projects.map { it.id })
        assertEquals(150, projects.single().billableOpenMinutes)
        assertEquals(150, C.openMinutes(C.json(provider.call(C.ZEITEN_OPEN_MINUTES, null, null))))
        // „Rechnung erstellen“: Kontor makes the draft; the entries are then billed on it.
        val invoiceId = Zeiten.createInvoice(app, pid, Zeiten.InvoiceMode.values().first())
        assertEquals(77L, invoiceId)
        assertEquals(5L, requests.single().customerId)
        assertEquals(0L, requests.single().templateId)
        assertTrue(app.database.timeEntryDao().forProject(pid).all { it.invoiceId == 77L })
        assertEquals(0, C.openMinutes(C.json(provider.call(C.ZEITEN_OPEN_MINUTES, null, null))))
    }

    /** Without Kontor: hours stay possible, invoicing answers calmly, the install hint shows. */
    @Test fun withoutKontor() = runBlocking {
        KontorStatus.probe = { KontorStatus.State.MISSING }
        KontorData.call = { _, _, _ -> null }
        compose.activityRule.scenario.recreate()
        waitForText("Kontor installieren")
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        assertEquals(0, app.database.customerDao().getAll().size)
        val pid = app.database.projectDao().upsert(Project(name = "TEST Werkstatt", customerId = 5))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 60, hourlyRateNet = 40.0))
        val error = runCatching { Zeiten.createInvoice(app, pid, Zeiten.InvoiceMode.values().first()) }.exceptionOrNull()
        assertTrue(error is Zeiten.Locked)
        assertTrue(app.database.timeEntryDao().forProject(pid).none { it.isBilled })
    }

    /** The take-over: Kontor's part is imported and checked, then confirmed; the app remembers the pairing. */
    @Test fun takeOverFromKontor() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val db = app.database.openHelper.writableDatabase
        // Build "Kontor's" part from rows here, then empty this app again.
        val pid = app.database.projectDao().upsert(Project(name = "TEST Altbau", customerId = 5))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 11, 30), minutes = 240, hourlyRateNet = 45.0, invoiceId = 12))
        val part = java.io.ByteArrayOutputStream().also { de.chc.rechnung.zeiten.ZeitenTransfer.write(db, it) }.toByteArray()
        val kontor = de.chc.rechnung.zeiten.ZeitenTransfer.summary(db)
        db.execSQL("DELETE FROM time_entries"); db.execSQL("DELETE FROM projects")
        ZeitenHandover.info = { ZeitenHandover.Info("de.chc.rechnung", kontor, 0L) }
        ZeitenHandover.openPart = { _, _ -> part.inputStream() }
        ZeitenHandover.confirm = { _, _ -> 4242L }
        try {
            val offer = ZeitenHandover.offer(app)
            assertTrue(offer is ZeitenHandover.Offer.Take)
            ZeitenHandover.take(app, (offer as ZeitenHandover.Offer.Take).info)
            val e = app.database.timeEntryDao().forProject(pid).single()
            assertEquals(240, e.minutes); assertEquals(12L, e.invoiceId)
            assertEquals(4242L, ZeitenHandover.tookOverAt(app))
            // Kontor now reports the move with the same time: nothing more to offer.
            ZeitenHandover.info = { ZeitenHandover.Info("de.chc.rechnung", kontor, 4242L) }
            assertEquals(ZeitenHandover.Offer.None, ZeitenHandover.offer(app))
        } finally {
            ZeitenHandover.info = ZeitenHandover::askKontor
        }
    }

    /** Z review 06:04: the import worked but Kontor's confirmation got lost → offered again, confirmed without a second import. */
    @Test fun lostConfirmationIsRetriedWithoutSecondImport() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val db = app.database.openHelper.writableDatabase
        val pid = app.database.projectDao().upsert(Project(name = "TEST Dach"))
        app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 1), minutes = 45))
        val part = java.io.ByteArrayOutputStream().also { de.chc.rechnung.zeiten.ZeitenTransfer.write(db, it) }.toByteArray()
        val kontor = de.chc.rechnung.zeiten.ZeitenTransfer.summary(db)
        db.execSQL("DELETE FROM time_entries"); db.execSQL("DELETE FROM projects")
        val info = ZeitenHandover.Info("de.chc.rechnung", kontor, 0L)
        ZeitenHandover.info = { info }
        var opened = 0; var confirmed = 0
        ZeitenHandover.openPart = { _, _ -> opened++; part.inputStream() }
        ZeitenHandover.confirm = { _, _ -> error("Kontor hat die Übernahme nicht bestätigt.") }
        try {
            assertTrue(runCatching { ZeitenHandover.take(app, info) }.isFailure)
            assertEquals(1, opened)
            assertEquals(0L, ZeitenHandover.tookOverAt(app))
            // Same data here as in Kontor, not confirmed: the take-over is offered again (not "both").
            assertTrue(ZeitenHandover.offer(app) is ZeitenHandover.Offer.Take)
            ZeitenHandover.confirm = { _, _ -> confirmed++; 77L }
            ZeitenHandover.take(app, info)
            assertEquals(1, opened)
            assertEquals(1, confirmed)
            assertEquals(77L, ZeitenHandover.tookOverAt(app))
            assertEquals(1, app.database.timeEntryDao().getAll().size)
        } finally {
            ZeitenHandover.info = ZeitenHandover::askKontor
        }
    }

    /** The look follows Kontor (M #34): style, dark mode and font are copied when the app comes to the front. */
    @Test fun lookComesFromKontor() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val keys = KontorLook.CHOICES.keys.toList()
        KontorData.call = { _, m, a -> if (m == KontorLook.METHOD) Bundle().apply { putString(keys[0], "TEST-Stil"); putString(keys[1], "DARK") } else fakeKontor(m, a) }
        compose.activityRule.scenario.recreate()
        fun choice(k: String): String = kotlinx.coroutines.runBlocking { app.settingsRepository.uiChoice(k, "").first() }
        compose.waitUntil(30_000) { choice(keys[0]) == "TEST-Stil" }
        assertEquals("DARK", choice(keys[1]))
        // Font not sent: the default.
        assertEquals(KontorLook.CHOICES[keys[2]], choice(keys[2]))
    }

    /** The Zeiten app ships fonts and libraries: its licence list names them (licence rule). */
    @Test fun licenceListNamesFontsAndLibraries() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val t = ctx.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() }
        listOf("SIL OPEN FONT LICENSE", "Apache License", "DM Sans", "Atkinson Hyperlegible", "Titan One", "Room").forEach {
            org.junit.Assert.assertTrue(it, t.contains(it, ignoreCase = true))
        }
    }
}
