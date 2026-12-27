package de.chc.rechnung.safety

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.guide.TABLET
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 772: an invoice in a customer's history opens as it does from an order. No number yet: the editor, where it can be finished
 * (before: the preview, where it cannot). With a number: the preview. „Zurück“ leads to the history. In one test, because
 * Kontor's first data can be made only once per process.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class HistoryOpensInvoiceTest : GuideHarness() {
    private val inEditor = hasText("Rechnung abschließen", substring = true) and hasClickAction()
    private val draftLine = hasText("Entwurf — noch nicht abgeschlossen", substring = true) and hasClickAction()
    private fun count(m: androidx.compose.ui.test.SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size
    private fun open(m: androidx.compose.ui.test.SemanticsMatcher) { waitFor(m); compose.onAllNodes(m)[0].let { scrollTo(it); tap(it) } }
    private fun back() = tap(compose.onAllNodes(hasContentDescription("Zurück")).let { it[it.fetchSemanticsNodes().size - 1] })

    @Test fun editorWithoutANumberPreviewWithOne() {
        seedBase()
        val (draft, number) = runBlocking {
            val c = app.database.customerDao().upsert(Customer(name = "TEST Verlauf", street = "Testweg", houseNumber = "1", postalCode = "24937", city = "Flensburg", customerNumber = "T-1"))
            GuideSeed.draft(app, c, qty = 2.0) to app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 3.0)).invoiceNumber!!
        }
        startApp()
        goTo("Kunden"); open(hasText("TEST Verlauf")); open(hasText("Rechnungshistorie anzeigen"))

        open(draftLine); waitFor(inEditor)
        back(); waitFor(draftLine)
        assertEquals("the draft is as it was", InvoiceStatus.DRAFT, runBlocking { app.database.invoiceDao().getById(draft) }!!.status)

        open(hasText(number, substring = true) and hasClickAction())
        waitFor(hasText("Rechnung $number")); assertEquals("no editor", 0, count(inEditor))
        back(); waitFor(draftLine)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class HistoryOpensInvoicePhoneTest : HistoryOpensInvoiceTest() { override val phonePrefix = true }
