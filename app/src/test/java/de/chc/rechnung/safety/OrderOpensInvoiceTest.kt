package de.chc.rechnung.safety

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.guide.TABLET
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate

/**
 * 772: „Rechnung öffnen“ in an order. No number yet: the editor, where it can be finished (before: the preview, where it
 * cannot). With a number: the preview, as before. „Zurück“ leads to the order each time. In one test, because Kontor's
 * first data can be made only once per process.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class OrderOpensInvoiceTest : GuideHarness() {
    private val inEditor = hasText("Rechnung abschließen", substring = true) and hasClickAction()
    private val open = hasText("Rechnung öffnen") and hasClickAction()

    /** A confirmed order of a customer of its own, with the invoice Kontor made from it. */
    private fun order(customer: String): Pair<Long, Long> = runBlocking {
        val c = app.database.customerDao().upsert(Customer(name = customer, street = "Testweg", houseNumber = "1", postalCode = "24937", city = "Flensburg", customerNumber = "T-$customer"))
        val id = app.orderRepository.save(Order(customerId = c), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED)))
        id to app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now(), unterwegsAt = null, geliefertAt = null).invoiceId!!
    }

    private fun openOrder(customer: String) {
        goTo("Aufträge")
        waitFor(hasContentDescription("Neuer Auftrag")); waitFor(hasText(customer))
        scrollTo(text(customer)); tap(text(customer))
        waitFor(open)
    }

    private fun openInvoice() { waitFor(open); compose.onAllNodes(open)[0].let { scrollTo(it); tap(it) } }
    private fun count(m: androidx.compose.ui.test.SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size
    private fun back() { tap(compose.onAllNodes(hasContentDescription("Zurück")).let { it[it.fetchSemanticsNodes().size - 1] }); waitFor(open) }

    @Test fun editorWithoutANumberPreviewWithOne() {
        seedBase()
        val draft = order("TEST Entwurf")
        val issued = order("TEST Fertig"); val cancelled = order("TEST Storno"); val imported = order("TEST Import"); val deleted = order("TEST Weg")
        val (number, cancelledNumber) = runBlocking {
            val n = app.invoiceRepository.finalize(issued.second).invoiceNumber!!
            val c = app.invoiceRepository.finalize(cancelled.second).invoiceNumber!!
            app.invoiceRepository.cancelWithStornoInvoice(cancelled.second)
            val dao = app.database.invoiceDao()
            dao.upsert(dao.getById(imported.second)!!.copy(isImported = true, invoiceNumber = "TEST-ALT-1", status = InvoiceStatus.FINALIZED))
            n to c
        }
        startApp()

        openOrder("TEST Entwurf"); openInvoice()
        waitFor(inEditor)
        shot("ORDER_05_rechnung_ohne_nummer")
        back()
        assertEquals("the draft is as it was", InvoiceStatus.DRAFT, runBlocking { app.database.invoiceDao().getById(draft.second) }!!.status)

        openOrder("TEST Fertig"); openInvoice()
        waitFor(hasText("Rechnung $number")); assertEquals("no editor", 0, count(inEditor))
        back()

        openOrder("TEST Storno"); openInvoice()
        waitFor(hasText("Rechnung $cancelledNumber")); assertEquals("no editor", 0, count(inEditor))
        back()

        openOrder("TEST Import"); openInvoice()
        waitFor(hasText("TEST-ALT-1")); assertEquals("no editor", 0, count(inEditor))
        back()

        // Deleted in the editor: the page of the order still knows it. It says so instead of opening an empty invoice.
        openOrder("TEST Weg"); openInvoice()
        waitFor(inEditor)
        compose.onAllNodes(hasText("Rechnung löschen") and hasClickAction())[0].let { scrollTo(it); tap(it) }
        waitFor(hasText("Rechnung löschen?"))
        tap(compose.onAllNodes(hasText("Rechnung löschen") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1] })
        waitFor(open)
        assertNull("deleted", runBlocking { app.database.invoiceDao().getById(deleted.second) })
        ShadowToast.reset()
        openInvoice()
        compose.waitUntil(UI_TIMEOUT_MS) { ShadowLooper.idleMainLooper(); ShadowToast.getTextOfLatestToast() != null }
        assertEquals("Diese Rechnung gibt es nicht mehr.", ShadowToast.getTextOfLatestToast())
        assertEquals("still the order", 1, count(open)); assertEquals("no empty invoice", 0, count(inEditor))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OrderOpensInvoicePhoneTest : OrderOpensInvoiceTest() { override val phonePrefix = true }
