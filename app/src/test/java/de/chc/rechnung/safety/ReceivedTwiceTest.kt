package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.ReceivedInvoices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 770: the same e-invoice arriving several times at once is stored once, with one file. */
@RunWith(AndroidJUnit4::class)
class ReceivedTwiceTest {
    private val xml = """<?xml version="1.0" encoding="UTF-8"?>
<Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
 xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
 xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
<cbc:ID>TEST-1</cbc:ID><cbc:IssueDate>2026-12-01</cbc:IssueDate><cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>
<cac:AccountingSupplierParty><cac:Party><cac:PartyName><cbc:Name>TEST Lieferant</cbc:Name></cac:PartyName></cac:Party></cac:AccountingSupplierParty>
<cac:LegalMonetaryTotal><cbc:PayableAmount currencyID="EUR">11.90</cbc:PayableAmount></cac:LegalMonetaryTotal>
</Invoice>""".toByteArray()

    @Test fun storedOnce(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        val results = List(4) { async(Dispatchers.IO) { ReceivedInvoices.add(app, xml, "TEST.xml", now = 1_000L) } }.awaitAll()
        assertEquals(1, results.count { it is ReceivedInvoices.AddResult.Added })
        assertEquals(3, results.count { it is ReceivedInvoices.AddResult.Duplicate })
        assertEquals(1, app.database.receivedInvoiceDao().getAll().size)
        assertEquals(1, ReceivedInvoices.dir(app).listFiles()!!.size)
    }
}
