package de.chc.rechnung

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.PaymentType
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import de.chc.rechnung.domain.firstDue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 773: „Bar bei Lieferung“ stays open until the money is confirmed; „Bar erhalten“ is what „Bar bei Lieferung“ was before. TEST data only. */
@RunWith(AndroidJUnit4::class)
class CashInTwoChoicesTest : GuideHarness() {
    private val db get() = app.database
    private val today = LocalDate.now()

    private var number = 0
    private suspend fun customer() = GuideSeed.addCustomer(app, de.chc.rechnung.data.Customer(name = "TEST Kunde ${++number}", customerNumber = "TEST-${System.nanoTime()}",
        street = "Dorfstraße", houseNumber = "1", postalCode = "10115", city = "Berlin"))
    @org.junit.Before fun seed(): Unit = runBlocking { GuideSeed.base(app) }

    private suspend fun issued(terms: PaymentTerms = PaymentTerms.CASH_DUE, supply: LocalDate? = null, end: LocalDate? = null): Long {
        val id = GuideSeed.draft(app, customer(), qty = 2.0)
        db.invoiceDao().upsert(db.invoiceDao().getById(id)!!.copy(paymentTerms = terms, paymentType = PaymentType.CASH, performanceDate = supply, performanceEndDate = end))
        app.invoiceRepository.finalize(id, today)
        return id
    }

    @Test fun staysOpenAndIsDueOnTheDayOfDelivery(): Unit = runBlocking {
        suspend fun due(id: Long) = db.invoiceDao().getById(id)!!.firstDueDate
        val later = issued(supply = today.plusDays(3))
        assertEquals(emptyList<Any>(), db.paymentDao().getForInvoice(later))
        assertEquals(today.plusDays(3), due(later))
        assertEquals("the end of a period", today.plusDays(5), due(issued(supply = today.plusDays(3), end = today.plusDays(5))))
        assertEquals("delivered already", today, due(issued(supply = today.minusDays(3))))
        assertEquals(today, due(issued()))
        assertEquals("the other terms as before", today, due(issued(PaymentTerms.IMMEDIATE, supply = today.plusDays(3))))
    }

    @Test fun oneTapStoresWhatIsOpenOnce(): Unit = runBlocking {
        val id = issued()
        app.invoiceRepository.addPayment(id, 20.0, today, "TEST Anzahlung")
        (1..4).map { async(Dispatchers.IO) { app.invoiceRepository.cashReceived(id, today) } }.awaitAll()
        assertEquals(listOf(20.0, 200.0), db.paymentDao().getForInvoice(id).map { it.amount }.sorted())
        assertNull(app.invoiceRepository.cashReceived(id, today))
        // Reversed by mistake: it can be confirmed again.
        app.invoiceRepository.reversePayment(db.paymentDao().getForInvoice(id).single { it.amount == 200.0 }, "TEST vertippt")
        assertEquals(200.0, app.invoiceRepository.cashReceived(id, today)!!.toDouble(), 0.001)
    }

    @Test fun nothingForOtherInvoices(): Unit = runBlocking {
        val other = issued(PaymentTerms.IMMEDIATE)
        assertNull(app.invoiceRepository.cashReceived(other, today))
        val cancelled = issued()
        app.invoiceRepository.cancelWithStornoInvoice(cancelled)
        assertNull(app.invoiceRepository.cashReceived(cancelled, today))
        val draft = GuideSeed.draft(app, db.invoiceDao().getById(other)!!.customerId, qty = 1.0)
        db.invoiceDao().upsert(db.invoiceDao().getById(draft)!!.copy(paymentTerms = PaymentTerms.CASH_DUE))
        assertNull(app.invoiceRepository.cashReceived(draft, today))
        assertEquals(0, db.paymentDao().getForInvoice(other).size + db.paymentDao().getForInvoice(draft).size)
    }

    @Test fun theEInvoiceAsksForTheMoney(): Unit = runBlocking {
        val xml = EInvoiceExport.xmlFor(app, issued(supply = today.plusDays(3)))!!.xml
        assertTrue(xml, "Zahlbar bar bei Lieferung." in xml && "<ram:TypeCode>10</ram:TypeCode>" in xml)
        assertFalse("TotalPrepaidAmount" in xml)
        assertTrue("<ram:DuePayableAmount>220.00</ram:DuePayableAmount>" in xml)
        val due = today.plusDays(3).toString().replace("-", "")
        assertTrue(xml.substringAfter("<ram:DueDateDateTime>").substringBefore("</ram:DueDateDateTime>").contains(due))
        val before = EInvoiceExport.xmlFor(app, issued(PaymentTerms.CASH_ON_DELIVERY))!!.xml
        assertTrue("as before", "Betrag bar bei Lieferung erhalten." in before && "<ram:TotalPrepaidAmount>220.00</ram:TotalPrepaidAmount>" in before)
    }

    @Test fun aDraftFromAnOrderTakesTheDefault(): Unit = runBlocking {
        suspend fun draft(terms: PaymentTerms, days: Int = 14): de.chc.rechnung.data.Invoice {
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(defaultPaymentTerms = terms, defaultPaymentTermsDays = days))
            val order = de.chc.rechnung.data.Order(customerId = customer(), orderDate = today)
            val id = de.chc.rechnung.domain.InvoiceFromOrderCreator(app.invoiceRepository).create(order, emptyList(),
                db.customerDao().getById(order.customerId)!!, db.invoiceTemplateDao().observeAll().first().first().id)
            return db.invoiceDao().getById(id)!!
        }
        draft(PaymentTerms.DAYS, 30).let { assertEquals(PaymentTerms.DAYS, it.paymentTerms); assertEquals(today.plusDays(30), it.firstDue()) }
        assertEquals(PaymentTerms.IMMEDIATE, draft(PaymentTerms.IMMEDIATE).paymentTerms)
        // „Bar erhalten“ as the default: the app doesn't claim money nobody has confirmed.
        draft(PaymentTerms.CASH_ON_DELIVERY).let { assertEquals(PaymentTerms.CASH_DUE, it.paymentTerms); assertEquals(PaymentType.CASH, it.paymentType) }
    }

    @Test fun storedNamesKeepTheirMeaning() {
        assertEquals("Bar erhalten", PaymentTerms.parse("CASH_ON_DELIVERY").label)
        assertEquals("Bar bei Lieferung", PaymentTerms.parse("CASH_DUE").label)
    }

    @Test fun theButtonOnThePage() {
        val id = runBlocking { issued() }
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}) } }
        val button = hasText("bar erhalten", substring = true) and hasClickAction()
        waitFor(button)
        compose.onNode(button).performScrollTo().performClick()
        waitForText("Vollständig bezahlt")
        assertEquals(1, runBlocking { db.paymentDao().getForInvoice(id) }.size)
        assertEquals(0, compose.onAllNodes(button).fetchSemanticsNodes().size)
    }
}
