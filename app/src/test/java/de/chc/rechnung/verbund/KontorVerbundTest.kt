package de.chc.rechnung.verbund

import de.chc.verbund.KontorZeitenContract as C
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.verbund.Entitlements
import de.chc.verbund.ScannerHandover
import de.chc.verbund.Verbund
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** App-Verbund, Kontor side (S, 18.12.2026): provider methods and the Scanner hand-over receiver. */
@RunWith(AndroidJUnit4::class)
class KontorVerbundTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun providerAnswersContractEntitlementsAndTaxStatus() {
        val p = Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(context.packageName))
        assertEquals(Verbund.CONTRACT_VERSION, p.call(Verbund.METHOD_CONTRACT, null, null)!!.getInt(Verbund.KEY_CONTRACT))
        val e = Entitlements.fromBundle(p.call(Verbund.METHOD_ENTITLEMENTS, null, null))
        assertNotNull(e); assertTrue(e!!.basePaid())
        // Default business settings: Kleinunternehmer.
        assertEquals(true, p.call(Verbund.METHOD_TAX_STATUS, null, null)!!.getBoolean(Verbund.KEY_KLEINUNTERNEHMER))
    }

    @Test fun providerAndReceiverAreSignatureProtected() {
        val pm = context.packageManager
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS or PackageManager.GET_ACTIVITIES)
        val prov = info.providers!!.first { it.name.endsWith("KontorVerbundProvider") }
        assertTrue(prov.readPermission.startsWith("de.chc.kontor.permission.VERBUND"))
        val act = info.activities!!.first { it.name.endsWith("ScannerHandoverActivity") }
        assertTrue(act.permission.startsWith("de.chc.kontor.permission.VERBUND"))
        val open = info.activities!!.first { it.name.endsWith("OpenRecordActivity") }
        assertTrue(open.permission.startsWith("de.chc.kontor.permission.VERBUND"))
    }

    @Test fun customerListBecomesAnIncomingCsv() {
        val h = ScannerHandover(ScannerHandover.Art.KUNDEN, customers = listOf(ScannerHandover.Party("TEST Anna", "Birkenweg 3", "12345", "TEST-Dorf")))
        val intent = Intent(ScannerHandover.ACTION).putExtra(ScannerHandover.EXTRA_JSON, h.toJson())
        val a = Robolectric.buildActivity(ScannerHandoverActivity::class.java, intent).create().get()
        val next = shadowOf(a).nextStartedActivity
        assertEquals(Intent.ACTION_SEND, next.action)
        assertEquals("text/csv", next.type)
        assertEquals(h, ScannerHandoverActivity.lastHandover)
        @Suppress("DEPRECATION") val uri = next.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)!!
        val text = context.contentResolver.openInputStream(uri)!!.bufferedReader().readText()
        assertTrue(text.contains("TEST Anna;Birkenweg 3;12345;TEST-Dorf"))
        assertTrue(a.isFinishing)
    }

    @Test fun brokenPayloadIsRefusedCalmly() {
        val a = Robolectric.buildActivity(ScannerHandoverActivity::class.java, Intent(ScannerHandover.ACTION).putExtra(ScannerHandover.EXTRA_JSON, "{nope")).create().get()
        assertEquals(null, shadowOf(a).nextStartedActivity)
        assertTrue(a.isFinishing)
    }

    @Test fun zeitenReadsCustomersAndDraftsInvoices() = kotlinx.coroutines.runBlocking {
        val app = context as de.chc.rechnung.RechnungApp
        // No Vordruck yet: a calm refusal, nothing created.
        val p0 = Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(context.packageName))
        if (app.database.invoiceTemplateDao().getDefault() == null) {
            val r0 = C.draftResult(C.json(p0.call(C.DRAFT_FROM_PROJECT, C.draftRequestJson(C.DraftRequest(1, "TEST", 1, "2026-12-01", "2026-12-18", 0, emptyList())), null)))
            assertEquals(false, r0.ok)
        }
        de.chc.rechnung.round742.ensureTestTemplate(app.database)
        val cid = app.database.customerDao().upsert(de.chc.rechnung.data.Customer(name = "TEST Anna", city = "TEST-Dorf"))
        val p = p0
        val customers = C.customers(C.json(p.call(C.CUSTOMERS, null, null)))
        assertTrue(customers.any { it.id == cid && it.name == "TEST Anna" && it.city == "TEST-Dorf" })
        val line = C.Line(1, "TEST Arbeitszeit", "2.5", "Std.", "45.00", "STANDARD", null)
        val ok = C.draftResult(C.json(p.call(C.DRAFT_FROM_PROJECT, C.draftRequestJson(C.DraftRequest(1, "TEST Baustelle", cid, "2026-12-01", "2026-12-18", 0, listOf(line))), null)))
        assertTrue(ok.error ?: "", ok.ok)
        val inv = app.database.invoiceDao().getById(ok.invoiceId!!)!!
        assertEquals(de.chc.rechnung.data.InvoiceStatus.DRAFT, inv.status)
        assertTrue(C.invoices(C.json(p.call(C.INVOICES, null, null))).any { it.id == inv.id && it.status == "DRAFT" })
        // Refusals are calm German messages, nothing is created.
        val noCustomer = C.draftResult(C.json(p.call(C.DRAFT_FROM_PROJECT, C.draftRequestJson(C.DraftRequest(1, "TEST", 999_999, "2026-12-01", "2026-12-18", 0, listOf(line))), null)))
        assertEquals(false, noCustomer.ok); assertEquals("Der Kunde wurde in Kontor nicht gefunden.", noCustomer.error)
        val badLine = C.draftResult(C.json(p.call(C.DRAFT_FROM_PROJECT, C.draftRequestJson(C.DraftRequest(1, "TEST", cid, "2026-12-01", "2026-12-18", 0, listOf(line.copy(quantity = "0")))), null)))
        assertEquals(false, badLine.ok)
    }

    /** The Zeiten move, Kontor's side: info, the part, confirm, then the mirror follows the Zeiten app (only the paired one). */
    @Test fun zeitenMoveAndMirror() = kotlinx.coroutines.runBlocking {
        val app = context as de.chc.rechnung.RechnungApp
        ZeitenMoved.reset(app)
        val pid = app.database.projectDao().upsert(de.chc.rechnung.zeiten.Project(name = "TEST Baustelle"))
        app.database.timeEntryDao().upsert(de.chc.rechnung.zeiten.TimeEntry(projectId = pid, date = java.time.LocalDate.of(2026, 12, 2), minutes = 90))
        val p = Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(context.packageName))
        val H = de.chc.rechnung.zeiten.ZeitenHandoverContract
        val info = p.call(H.METHOD_INFO, null, null)!!
        val summary = de.chc.rechnung.zeiten.ZeitenTransfer.Summary.fromJson(org.json.JSONObject(info.getString(H.KEY_SUMMARY)!!))
        assertEquals(1, summary.projects); assertEquals(1, summary.entries); assertEquals(90L, summary.minutes)
        assertEquals(0L, info.getLong(H.KEY_MOVED_AT))
        val part = p.openFile(android.net.Uri.parse("content://x/" + H.PATH_PART), "r")!!
        val bytes = android.os.ParcelFileDescriptor.AutoCloseInputStream(part).readBytes()
        val movedAt = p.call(H.METHOD_CONFIRM, null, null)!!.getLong(H.KEY_MOVED_AT)
        assertTrue(movedAt > 0)
        // The Zeiten app then has one more entry; its part carries the pairing (Kontor's confirm time).
        val db = app.database.openHelper.writableDatabase
        app.database.timeEntryDao().upsert(de.chc.rechnung.zeiten.TimeEntry(projectId = pid, date = java.time.LocalDate.of(2026, 12, 3), minutes = 30))
        val zeitenPart = java.io.ByteArrayOutputStream().also { de.chc.rechnung.zeiten.ZeitenTransfer.write(db, it, tookOverAt = movedAt) }.toByteArray()
        // Back to Kontor's state at the move, then refresh from the Zeiten app.
        de.chc.rechnung.zeiten.ZeitenTransfer.read(db, bytes.inputStream(), replace = true)
        assertEquals(90L, de.chc.rechnung.zeiten.ZeitenTransfer.summary(db).minutes)
        ZeitenMirror.zeitenApp = { "de.chc.zeiten" }
        ZeitenMirror.openPart = { _, _ -> zeitenPart.inputStream() }
        assertTrue(ZeitenMirror.refresh(app))
        assertEquals(120L, de.chc.rechnung.zeiten.ZeitenTransfer.summary(db).minutes)
        // A part from another take-over (e.g. a reinstalled Zeiten app) never overwrites the mirror.
        val other = java.io.ByteArrayOutputStream().also { de.chc.rechnung.zeiten.ZeitenTransfer.write(db, it, tookOverAt = movedAt + 1) }.toByteArray()
        ZeitenMirror.openPart = { _, _ -> other.inputStream() }
        assertEquals(false, ZeitenMirror.refresh(app))
        ZeitenMoved.reset(app)
    }

    /** After the move, ZeitenSource reads the Zeiten app live (Z #39 (b)); with the app missing: empty, never Kontor's copy. */
    @Test fun zeitenSourceReadsLiveAfterMove() = kotlinx.coroutines.runBlocking {
        val app = context as de.chc.rechnung.RechnungApp
        ZeitenMoved.reset(app)
        val wasOn = de.chc.rechnung.Modules.zeiten
        de.chc.rechnung.Modules.zeiten = true
        // Kontor's own (soon frozen) copy holds one open project for customer 5 – visible before the move.
        val cid = app.database.customerDao().upsert(de.chc.rechnung.data.Customer(name = "TEST Kunde"))
        app.database.projectDao().upsert(de.chc.rechnung.zeiten.Project(name = "TEST Alt", customerId = cid))
        assertEquals(listOf("TEST Alt"), de.chc.rechnung.zeiten.ZeitenSource.openProjectNames(app, cid))
        ZeitenMoved.confirm(app)
        try {
            ZeitenLiveReads.call = { _, m, a -> when (m) {
                C.ZEITEN_PROJECTS -> { assertEquals(cid.toString(), a); C.bundle(C.projectsJson(listOf(
                    C.ProjectInfo(7, " TEST Neu ", cid, 3, null, false, minutes = 120, billableOpenMinutes = 60, createdAt = 200),
                    C.ProjectInfo(8, "TEST Neu", cid, null, null, false, createdAt = 100),
                    C.ProjectInfo(9, "TEST Fertig", cid, null, null, true, closedAt = "2026-12-01", createdAt = 300)))) }
                C.ZEITEN_OPEN_MINUTES -> C.bundle(C.openMinutesJson(60))
                else -> null } }
            assertEquals(listOf("TEST Neu"), de.chc.rechnung.zeiten.ZeitenSource.openProjectNames(app, cid))
            val summary = de.chc.rechnung.zeiten.ZeitenSource.forCustomer(app, cid)
            assertEquals(listOf(7L, 8L, 9L), summary.map { it.project.id })
            assertEquals(60, summary.first().totals.billableOpenMinutes)
            assertEquals(java.time.LocalDate.of(2026, 12, 1), summary.last().project.closedAt)
            assertEquals(60, de.chc.rechnung.zeiten.ZeitenSource.openBillableMinutes(app))
            // The Zeiten app is gone: empty and 0.
            ZeitenLiveReads.call = { _, _, _ -> null }
            assertEquals(emptyList<String>(), de.chc.rechnung.zeiten.ZeitenSource.openProjectNames(app, cid))
            assertEquals(0, de.chc.rechnung.zeiten.ZeitenSource.openBillableMinutes(app))
        } finally {
            ZeitenMoved.reset(app)
            de.chc.rechnung.Modules.zeiten = wasOn
        }
    }

    /** „Öffnen“ from the Zeiten app: an existing record is queued for the UI and Kontor opens; an unknown one only opens Kontor. */
    @Test fun openRecordOpensOnlyExistingRecords() = kotlinx.coroutines.runBlocking {
        val app = context as de.chc.rechnung.RechnungApp
        de.chc.rechnung.round742.ensureTestTemplate(app.database)
        val cid = app.database.customerDao().upsert(de.chc.rechnung.data.Customer(name = "TEST Offen"))
        val tid = app.database.invoiceTemplateDao().getDefault()!!.id
        val iid = app.database.invoiceDao().upsert(de.chc.rechnung.data.Invoice(customerId = cid, templateId = tid))
        fun open(kind: String, id: Long): Intent? {
            OpenRecordActivity.pending.value = null
            val a = Robolectric.buildActivity(OpenRecordActivity::class.java,
                Intent(C.ACTION_OPEN_RECORD).putExtra(C.EXTRA_KIND, kind).putExtra(C.EXTRA_ID, id)).create().get()
            assertTrue(a.isFinishing)
            val next = shadowOf(a).nextStartedActivity
            Thread.sleep(500) // the existence check runs on a background thread
            return next
        }
        val started = open(C.KIND_INVOICE, iid)
        assertEquals(de.chc.rechnung.MainActivity::class.java.name, started?.component?.className)
        assertEquals(C.KIND_INVOICE to iid, OpenRecordActivity.pending.value)
        open(C.KIND_OFFER, 999_999)
        assertEquals(null, OpenRecordActivity.pending.value)
        open("customer", iid)
        assertEquals(null, OpenRecordActivity.pending.value)
    }
}
