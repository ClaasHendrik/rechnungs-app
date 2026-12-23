/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.round770

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.belege.KontorBankContract
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.verbund.KontorVerbundProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val day = LocalDate.of(2026, 12, 5)

private suspend fun line(app: RechnungApp, amount: Double, key: String): BankLine {
    val id = app.database.bankLineDao().insert(BankLine(bookingDate = day, amount = amount, counterparty = "TEST Maria Beispiel", dedupeKey = key, source = "CAMT"))
    return app.database.bankLineDao().getById(id)!!
}

private suspend fun invoice(app: RechnungApp, customerId: Long): OpenInvoiceList.Entry {
    val id = GuideSeed.draft(app, customerId)
    app.invoiceRepository.finalize(id)
    return OpenInvoiceList.load(app).single { it.invoiceId == id }
}

/** Suite map gap 1: a payment the Belege app sends again (lost answer) is booked once. TEST data only. */
@RunWith(AndroidJUnit4::class)
class Round770BankOnceProviderTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun sameLineSentAgainIsBookedOnce(): Unit = runBlocking {
        GuideSeed.base(app)
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val a = invoice(app, customer); val b = invoice(app, customer)
        // Part payments: the invoice stays open, so the „not open any more“ check alone would not catch the repeat.
        val l = line(app, a.open / 4, "TEST-1")
        val p = KontorVerbundProvider().apply { attachInfo(app, null) }
        fun send(lineId: Long, invoiceId: Long, amount: Double) = p.call(KontorBankContract.METHOD_BOOK_PAYMENT, null, Bundle().apply {
            putLong(KontorBankContract.KEY_LINE_ID, lineId); putLong(KontorBankContract.KEY_INVOICE_ID, invoiceId)
            putDouble(KontorBankContract.KEY_AMOUNT, amount); putLong(KontorBankContract.KEY_DATE, day.toEpochDay())
        })!!
        suspend fun payments(id: Long) = app.database.paymentDao().getForInvoice(id).size

        // Refused: nothing is written, the line stays open.
        assertEquals("Der Betrag muss größer als 0 sein.", send(l.id, a.invoiceId, 0.0).getString(KontorBankContract.KEY_ERROR))
        assertEquals("Diese Zahlung gibt es in Kontor nicht mehr.", send(9999, a.invoiceId, 1.0).getString(KontorBankContract.KEY_ERROR))
        assertEquals(BankLineStatus.NEW, app.database.bankLineDao().getById(l.id)!!.statusEnum)

        repeat(3) { send(l.id, a.invoiceId, l.amount).let { assertTrue(it.getBoolean(KontorBankContract.KEY_OK)); assertTrue(it.getBoolean(KontorBankContract.KEY_LINE_MARKED)) } }
        assertEquals(1, payments(a.invoiceId))
        assertEquals(a.invoiceId, app.database.bankLineDao().getById(l.id)!!.invoiceId)
        assertEquals("Diese Zahlung ist schon auf eine andere Rechnung gebucht.", send(l.id, b.invoiceId, l.amount).getString(KontorBankContract.KEY_ERROR))
        assertEquals(0, payments(b.invoiceId))

        // Paid in full by its own line: the repeat still gets its OK, not „nicht mehr offen“.
        val full = line(app, b.open, "TEST-2")
        repeat(2) { assertTrue(send(full.id, b.invoiceId, full.amount).getBoolean(KontorBankContract.KEY_OK)) }
        assertEquals(1, payments(b.invoiceId))
    }
}

/** The same in Kontor itself: double tap, and a payment that fails leaves the line open. */
@RunWith(AndroidJUnit4::class)
class Round770BankOnceKontorTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun doubleTapBooksOnceAndFailureLeavesTheLineOpen(): Unit = runBlocking {
        GuideSeed.base(app)
        val a = invoice(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA))
        val l = line(app, a.open / 4, "TEST-1")
        val db = app.database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER test_fail BEFORE INSERT ON payments BEGIN SELECT RAISE(ABORT, 'TEST'); END")
        assertFalse(runCatching { BankImport.book(app, l, a.invoiceId) }.isSuccess)
        assertEquals(BankLineStatus.NEW, app.database.bankLineDao().getById(l.id)!!.statusEnum)
        db.execSQL("DROP TRIGGER test_fail")

        List(4) { async(kotlinx.coroutines.Dispatchers.IO) { BankImport.book(app, l, a.invoiceId) } }.awaitAll()
        assertEquals(1, app.database.paymentDao().getForInvoice(a.invoiceId).size)
        assertEquals(BankLineStatus.BOOKED, app.database.bankLineDao().getById(l.id)!!.statusEnum)
    }
}
