/* One test per class: the app keeps its database per process (forkEvery = 1 gives each class a fresh one). TEST data only. */
package de.chc.rechnung.round770

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ausgang.OutgoingMatch.Kind
import de.chc.rechnung.ausgang.OutgoingPayments
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.belege.BelegeDaoCalls
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.belege.bank.BankImport.Parsed
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.PaymentBooking
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.guide.GuideSeed
import de.chc.verbund.KontorBelegeContract
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

abstract class BankReviewBase {
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    protected val day: LocalDate = LocalDate.of(2026, 12, 5)
    protected val dao get() = app.database.bankLineDao()
}

@RunWith(AndroidJUnit4::class)
class BankSameReferenceTest : BankReviewBase() {
    @Test fun paymentsSharingABankReferenceAreAllKeptAndNoneTwice(): Unit = runBlocking {
        fun p(amount: Double, name: String = "TEST Maria", text: String = "Lohn", date: LocalDate = day) = Parsed(date, amount, name, "", text, "TEST-R")
        // Stored by an app before this change: the key is the reference alone.
        dao.insert(BankLine(bookingDate = day, amount = -10.0, counterparty = "TEST Maria", reference = "Lohn", dedupeKey = "BANK:TEST-R", source = "CAMT"))
        assertEquals("the old line is recognised", BankImport.Result(0, 1, "CAMT"), BankImport.store(app, listOf(p(-10.0)), "CAMT"))

        val others = listOf(p(-20.0), p(-10.0, text = "Miete"), p(-10.0, date = day.plusDays(1)), p(-10.0, name = "TEST Jonas"))
        assertEquals(BankImport.Result(4, 1, "CAMT"), BankImport.store(app, listOf(p(-10.0)) + others, "CAMT"))
        // Overlapping statements, any order, also the same entry twice in one file.
        assertEquals(BankImport.Result(0, 6, "CAMT"), BankImport.store(app, others.reversed() + p(-10.0) + p(-20.0), "CAMT"))
        assertEquals(5, dao.getAll().size)

        // A new reference used twice within one file.
        val twice = listOf(p(1.0), p(2.0), p(1.0)).map { it.copy(bankRef = "TEST-S") }
        assertEquals(BankImport.Result(2, 1, "CAMT"), BankImport.store(app, twice, "CAMT"))
        assertEquals(BankImport.Result(0, 3, "CAMT"), BankImport.store(app, twice, "CAMT"))
    }
}

@RunWith(AndroidJUnit4::class)
class BankBookedStaysBookedTest : BankReviewBase() {
    @Test fun noStatusCallReopensOrMovesABooking(): Unit = runBlocking {
        val db = app.database
        val id = dao.insert(BankLine(bookingDate = day, amount = 50.0, dedupeKey = "TEST-1", source = "CAMT"))
        val before = dao.getById(id)!!
        suspend fun remote(status: String, invoice: Any = JSONObject.NULL) = BelegeDaoCalls.run(db.expenseDao(), db.bankStatementDao(), db.expenseLineDao(), dao, db.bankCsvMappingDao(),
            JSONObject().put("op", KontorBelegeContract.BANK_SET_STATUS).put("id", id).put("status", status).put("invoiceId", invoice))
        // Ignore and undo still work.
        remote("IGNORED"); assertEquals(BankLineStatus.IGNORED, dao.getById(id)!!.statusEnum)
        remote("NEW"); assertEquals(BankLineStatus.NEW, dao.getById(id)!!.statusEnum)
        assertTrue("an unknown status is refused", remote("TEST").has("error"))

        remote("BOOKED", 7L)
        remote("NEW"); remote("IGNORED"); remote("BOOKED", 8L)
        BankImport.ignore(app, before); BankImport.restore(app, before) // a screen that still shows the line as open
        assertEquals(BankLineStatus.BOOKED, dao.getById(id)!!.statusEnum)
        assertEquals(7L, dao.getById(id)!!.invoiceId)
    }
}

@RunWith(AndroidJUnit4::class)
class ReceivedInvoiceColumnsTest : BankReviewBase() {
    @Test fun anOlderCopyDoesNotUndoOtherChanges(): Unit = runBlocking {
        val d = app.database.receivedInvoiceDao()
        val id = d.upsert(ReceivedInvoice(storedName = "TEST.xml", originalName = "TEST.xml", receivedAt = 0, sellerName = "TEST Holzhof", number = "TEST-1",
            issueDate = day, dueDate = null, grandTotal = 100.0, currency = "EUR", syntax = "CII", sourceKind = "XML"))
        val old = d.getById(id)!!
        GuideSeed.base(app)
        val supplier = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        d.setSupplier(id, supplier); d.setPurchaseOrder(id, 4)
        ReceivedInvoices.setPaid(app, old, true)
        assertEquals(old.copy(paid = true, supplierId = supplier, purchaseOrderId = 4), d.getById(id))

        // A mark the user set again by hand belongs to the user: taking the match back leaves it.
        ReceivedInvoices.setPaid(app, old, false)
        val line = dao.insert(BankLine(bookingDate = day, amount = -100.0, dedupeKey = "TEST-1", source = "CAMT"))
        val links = OutgoingPayments.link(app, line, listOf(OutgoingPayments.Share(Kind.RECEIVED_INVOICE, id, 10_000)))
        OutgoingPayments.setPaidByHand(app, old, false); OutgoingPayments.setPaidByHand(app, old, true)
        OutgoingPayments.unlink(app, links)
        assertEquals(old.copy(paid = true, supplierId = supplier, purchaseOrderId = 4), d.getById(id))
    }
}

@RunWith(AndroidJUnit4::class)
class BankFiniteAmountTest : BankReviewBase() {
    @Test fun onlyRealAmountsAreReadStoredAndBooked(): Unit = runBlocking {
        fun ntry(a: String) = "<Ntry><Amt Ccy=\"EUR\">$a</Amt><CdtDbtInd>CRDT</CdtDbtInd><BookgDt><Dt>2026-12-05</Dt></BookgDt></Ntry>"
        val camt = "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.08\"><BkToCstmrStmt><Stmt>${listOf("NaN", "Infinity", "1e999", "1000000000.01", "12.50").joinToString("", transform = ::ntry)}</Stmt></BkToCstmrStmt></Document>"
        assertEquals(listOf(12.5), BankImport.parseCamt(camt.toByteArray()).map { it.amount })
        val csv = BankImport.parseCsv("Buchungstag;Betrag\n05.12.2026;NaN\n05.12.2026;-Infinity\n05.12.2026;1e999\n05.12.2026;1.000.000.000,01\n05.12.2026;12,50".toByteArray())
        assertEquals(listOf(12.5), BankImport.rows(csv, BankImport.guessMapping(csv.header)!!).map { it.amount })

        val row = BelegeJson.bankLine(BankLine(bookingDate = day, amount = 1.0, dedupeKey = "TEST-1", source = "CAMT")).put("amount", "NaN")
        assertFalse(runCatching { BelegeJson.bankLine(row) }.isSuccess)

        GuideSeed.base(app)
        val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)); app.invoiceRepository.finalize(id)
        val open = OpenInvoiceList.load(app).single { it.invoiceId == id }
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, 1_000_000_001.0))
            assertFalse(runCatching { PaymentBooking.requireOpen(app, open.invoiceId, bad) }.isSuccess)
        PaymentBooking.requireOpen(app, open.invoiceId, 1.0)
    }
}
