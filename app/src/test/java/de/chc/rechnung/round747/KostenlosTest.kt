/* 747 (Claas 17.12.2026): free version – 3 customers, 3 invoices per customer, counted generously. Fictional test data:
 * names start with „Testkunde“ (not „TEST…“, which marks practice data and is deliberately never counted). */
package de.chc.rechnung.round747

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.Abo
import de.chc.rechnung.domain.Entitlement
import de.chc.rechnung.domain.Kostenlos
import de.chc.rechnung.ui.screens.kostenlosText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KostenlosTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()

    @Before fun fresh() = runBlocking {
        AppDatabase.closeAndReset()
        de.chc.rechnung.round742.ensureTestTemplate(app.database)
        Abo.setDebug(app, Entitlement.Stand.KOSTENLOS)
    }
    @After fun back() { Abo.setDebug(app, Entitlement.Stand.AKTIV) }

    private suspend fun customer(name: String) = app.database.customerDao().upsert(Customer(name = name))
    private suspend fun invoice(customerId: Long, n: Int, status: InvoiceStatus = InvoiceStatus.FINALIZED, imported: Boolean = false, cancels: Long? = null) {
        val t = app.database.invoiceTemplateDao().getDefault()!!.id
        app.database.invoiceDao().upsert(Invoice(invoiceNumber = if (status == InvoiceStatus.DRAFT) null else "K-$customerId-$n", customerId = customerId,
            templateId = t, status = status, isImported = imported, cancelsInvoiceId = cancels))
    }

    @Test fun threeCustomersPracticeDataNotCounted() = runBlocking {
        customer("TEST Übungskunde")
        customer("Testkunde A"); customer("Testkunde B")
        assertEquals(1, Kostenlos.freieKunden(app))
        assertTrue(Kostenlos.kundeMoeglich(app))
        customer("Testkunde C")
        assertFalse(Kostenlos.kundeMoeglich(app))
        Abo.setDebug(app, Entitlement.Stand.AKTIV)
        assertTrue("the subscription lifts the limit", Kostenlos.kundeMoeglich(app))
    }

    @Test fun threeInvoicesPerCustomerCountedGenerously() = runBlocking {
        val a = customer("Testkunde A")
        invoice(a, 1); invoice(a, 2)
        invoice(a, 3, status = InvoiceStatus.DRAFT)        // „Zum Prüfen“ does not count
        invoice(a, 4, imported = true)                     // old invoice from before Kontor
        invoice(a, 5, cancels = 1L)                        // a cancellation invoice
        assertTrue(Kostenlos.rechnungMoeglich(app, a))
        invoice(a, 6)
        assertFalse(Kostenlos.rechnungMoeglich(app, a))
        val b = customer("Testkunde B")
        assertTrue("each customer has its own three", Kostenlos.rechnungMoeglich(app, b))
        val practice = customer("TEST Übungskunde")
        repeat(5) { invoice(practice, 10 + it) }
        assertTrue("practice customers never count", Kostenlos.rechnungMoeglich(app, practice))
    }

    @Test fun startPageWording() {
        assertEquals("Kostenloses Kontor: noch 3 von 3 Kunden frei, je Kunde 3 Rechnungen.", kostenlosText(0))
        assertEquals("Kostenloses Kontor: noch 1 von 3 Kunden frei, je Kunde 3 Rechnungen.", kostenlosText(2))
        assertEquals("Kostenloses Kontor: 3 von 3 Kunden angelegt, je Kunde 3 Rechnungen.", kostenlosText(5))
    }
}
