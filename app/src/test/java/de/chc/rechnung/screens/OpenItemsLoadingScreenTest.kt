package de.chc.rechnung.screens

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.screens.openItemsWhenLoaded
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** „Offene Posten“ shows no amount and offers no payment before everything it needs has loaded. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class OpenItemsLoadingScreenTest : ScreenWalk() {

    @Test fun nothingToBookBeforeLoaded() {
        val maria = seedCustomer()
        val id = invoice(maria, daysAgo = 3)
        runBlocking { app.invoiceRepository.addPayment(id, 20.0, LocalDate.now(), "TEST bar") }

        // Each list missing on its own is enough to show nothing yet.
        runBlocking {
            val db = app.database
            val invoices = db.invoiceDao().observeAll().first()
            val items = db.invoiceLineItemDao().observeAll().first()
            val payments = db.paymentDao().observeAll().first()
            val today = LocalDate.now()
            assertNull(openItemsWhenLoaded(null, items, payments, emptyList(), emptyMap(), today))
            assertNull(openItemsWhenLoaded(invoices, null, payments, emptyList(), emptyMap(), today))
            assertNull(openItemsWhenLoaded(invoices, items, null, emptyList(), emptyMap(), today))
            assertNotNull(openItemsWhenLoaded(invoices, items, payments, emptyList(), emptyMap(), today))
        }

        // The very first frame, before any database answer: the clock is held.
        compose.mainClock.autoAdvance = false
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { OffenePostenScreen(onBack = {}, onOpenInvoice = {}) } }
        assertEquals(0, count("€"))
        assertEquals(0, count("Zahlung erfassen"))
        assertEquals(0, count("Alles bezahlt."))

        compose.mainClock.autoAdvance = true
        waitForText("Zahlung erfassen")
        waitForText("Offen: ${eur.format(gross(id) - 20.0)}")
    }

    private fun count(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size
}
