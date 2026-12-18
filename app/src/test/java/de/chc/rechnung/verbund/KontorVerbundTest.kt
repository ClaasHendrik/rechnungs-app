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
}
