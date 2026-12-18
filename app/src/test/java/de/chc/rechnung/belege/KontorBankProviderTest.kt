/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.belege

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.verbund.KontorVerbundProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Step 5: the Belege app asks Kontor for open invoices and books a payment through Kontor, which checks it first. TEST data only. */
@RunWith(AndroidJUnit4::class)
class KontorBankProviderTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun openInvoicesOutCheckedPaymentIn(): Unit = runBlocking {
        GuideSeed.base(app)
        val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA))
        val number = app.invoiceRepository.finalize(id).invoiceNumber!!
        val p = KontorVerbundProvider().apply { attachInfo(app, null) }

        val open = KontorBankContract.fromJson(p.call(KontorBankContract.METHOD_OPEN_INVOICES, null, null)!!.getString(KontorBankContract.KEY_JSON))
        val inv = open.single { it.invoiceId == id }
        assertEquals(number, inv.number)
        assertEquals("TEST Maria Beispiel", inv.customerName)

        fun book(invoiceId: Long, amount: Double) = p.call(KontorBankContract.METHOD_BOOK_PAYMENT, null, Bundle().apply {
            putLong(KontorBankContract.KEY_INVOICE_ID, invoiceId); putDouble(KontorBankContract.KEY_AMOUNT, amount)
            putLong(KontorBankContract.KEY_DATE, LocalDate.of(2026, 12, 5).toEpochDay()); putString(KontorBankContract.KEY_NOTE, "Kontoauszug: TEST")
        })!!
        assertEquals("Der Betrag muss größer als 0 sein.", book(id, 0.0).getString(KontorBankContract.KEY_ERROR))
        assertEquals("Diese Rechnung ist in Kontor nicht mehr offen.", book(9999, 10.0).getString(KontorBankContract.KEY_ERROR))
        assertTrue(book(id, inv.open).getBoolean(KontorBankContract.KEY_OK))
        assertTrue(OpenInvoiceList.load(app).none { it.invoiceId == id })
        assertEquals(1, app.database.paymentDao().getForInvoice(id).size)
        // Paid now: a second booking is refused, nothing doubled.
        assertTrue(book(id, inv.open).containsKey(KontorBankContract.KEY_ERROR))
        assertEquals(1, app.database.paymentDao().getForInvoice(id).size)
    }
}
