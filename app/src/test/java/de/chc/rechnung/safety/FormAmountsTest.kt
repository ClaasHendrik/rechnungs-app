/* One test per class: each form writes to Kontor's data, and the app keeps its database per process (forkEvery = 1). */
package de.chc.rechnung.safety

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.screens.ProductEditorScreen
import de.chc.rechnung.ui.screens.absurdHint
import de.chc.rechnung.ui.screens.grossTextFromNet
import de.chc.rechnung.ui.screens.netTextFromGross
import de.chc.rechnung.ui.screens.positionsProblem
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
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

private const val CHECK = "kann nicht stimmen. Bitte prüfen Sie die Zahl."
private const val TOO_MUCH = "2.000.000.000"

/** 770: a number above one billion is refused with a message in every form; before, it was stored as 0 without a word. TEST data only. */
abstract class FormAmounts : GuideHarness() {
    protected fun seedVat() = runBlocking {
        seedBase()
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = false, pricesIncludeVat = false))
    }
    /** A stored invoice draft with one free line (2 × 10,00 €, 19 %). */
    protected fun invoiceDraft(): Long = runBlocking {
        val id = GuideSeed.draft(app, app.database.customerDao().observeAll().first().first().id)
        val i = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.invoiceRepository.saveDraft(i.invoice, listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Frei", quantity = 2.0, unit = "Stück", unitPriceNet = 10.0, taxRateType = TaxRateType.STANDARD)))
    }
    protected fun put(label: String, value: String) {
        val f = hasSetTextAction() and hasText(label, substring = true)
        waitFor(f)
        compose.onAllNodes(f)[0].performScrollTo().performTextReplacement(value)
        compose.waitForIdle()
    }
    protected fun press(label: String) {
        val b = hasText(label) and hasClickAction()
        waitFor(b)
        val n = compose.onAllNodes(b)[0]
        runCatching { n.performScrollTo() }
        n.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }
    protected fun toast(): String? = ShadowToast.getTextOfLatestToast().also { ShadowToast.reset() }
    /** [label] is refused with [problem], and the page and what is stored stay as they are. */
    protected fun refused(label: String, problem: String, stored: () -> Any?) {
        val before = stored()
        ShadowToast.reset()
        press(label)
        Thread.sleep(300); compose.waitForIdle()
        assertEquals("$problem $CHECK", toast())
        assertEquals(before, stored())
    }
    protected fun <T> until(expected: T, now: () -> T) {
        runCatching { compose.waitUntil(UI_TIMEOUT_MS) { ShadowLooper.idleMainLooper(); now() == expected } }
        assertEquals(expected, now())
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class InvoiceFormAmountsTest : FormAmounts() {
    @Test fun refusedThenSaved() {
        seedVat()
        val id = invoiceDraft()
        fun stored() = runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id)!!.let { i -> i.invoice.status to i.lineItems.sortedBy { it.position }.map { it.quantity to it.unitPriceNet } } }
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) } }
        val save = "Änderungen speichern (noch keine Nummer)"
        put("Menge", TOO_MUCH)
        waitForText("Die Menge $CHECK")
        shot("770_menge_zu_gross")
        refused(save, "Die Menge in Position 1", ::stored)
        refused("Rechnung abschließen (Nummer vergeben)", "Die Menge in Position 1", ::stored)
        assertEquals("no dialog", 0, compose.onAllNodes(isDialog()).fetchSemanticsNodes().size)
        put("Menge", "2")
        put("Preis netto", TOO_MUCH)
        waitForText("Der Preis $CHECK")
        refused(save, "Der Preis in Position 1", ::stored)
        // Switching between net and gross keeps the number and the message; it never becomes 0,00.
        press("Brutto"); waitForText("Der Preis $CHECK")
        refused(save, "Der Preis in Position 1", ::stored)
        press("Netto"); waitForText("Der Preis $CHECK")
        press("Brutto")
        put("Preis brutto", "119")
        press(save)
        until("Änderungen gespeichert") { ShadowToast.getTextOfLatestToast() }
        assertEquals(InvoiceStatus.DRAFT to (2.0 to 100.0), stored().let { it.first to it.second.first() })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class InvoiceLineAsArticleAmountTest : FormAmounts() {
    @Test fun noArticleWithSuchAPrice() {
        seedVat()
        val id = invoiceDraft()
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) } }
        press("Als Artikel speichern")
        val price = hasSetTextAction() and hasText("Preis netto (€)") and hasAnyAncestor(isDialog())
        waitFor(price)
        compose.onNode(price).performTextReplacement(TOO_MUCH); compose.waitForIdle()
        waitForText("Der Preis $CHECK")
        compose.onNode(hasText("In Katalog speichern") and hasClickAction()).assertIsNotEnabled()
        compose.onNode(price).performTextReplacement("12,50"); compose.waitForIdle()
        press("In Katalog speichern")
        until(12.5) { runBlocking { app.database.productDao().observeAll().first().firstOrNull { it.name == "TEST Frei" }?.defaultUnitPriceNet } }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OfferFormAmountsTest : FormAmounts() {
    @Test fun refusedThenSaved() {
        seedVat()
        val id = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            fun line(i: Int) = OfferLineItem(offerId = 0, position = i, description = "TEST $i", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.STANDARD)
            app.offerRepository.saveDraft(Offer(customerId = c, offerDate = LocalDate.now(), validUntil = LocalDate.now().plusDays(14)), listOf(line(0)))
        }
        fun stored() = runBlocking { app.offerRepository.getOfferWithLineItems(id)!!.let { o -> o.offer.offerNumber to o.lineItems.map { it.quantity to it.unitPriceNet } } }
        var done = 0
        compose.setContent { RechnungTheme { OfferEditorScreen(offerId = id, onDone = { done++ }, onOpenInvoice = {}, onOpenOffer = {}) } }
        val save = "Änderungen speichern (noch keine Nummer)"
        put("Menge", TOO_MUCH)
        waitForText("Die Menge $CHECK")
        refused(save, "Die Menge in Position 1", ::stored)
        refused("Angebot abschließen", "Die Menge in Position 1", ::stored)
        put("Menge", "4")
        press("Brutto"); put("Preis brutto", TOO_MUCH)
        waitForText("Der Preis $CHECK")
        refused(save, "Der Preis in Position 1", ::stored)
        press("Netto"); waitForText("Der Preis $CHECK")
        put("Preis netto", "50")
        assertEquals("still on the page", 0, done)
        press(save)
        until(1) { done }
        assertEquals(listOf(4.0 to 50.0), stored().second)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OrderFormAmountsTest : FormAmounts() {
    @Test fun refusedThenSaved() {
        seedVat()
        val id = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            fun line(i: Int) = OrderLineItem(orderId = 0, position = i, description = "TEST $i", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.STANDARD)
            app.orderRepository.save(Order(customerId = c, orderDate = LocalDate.now()), listOf(line(0)))
        }
        fun stored() = runBlocking { app.orderRepository.getOrderWithLineItems(id)!!.let { o -> o.order.bestaetigtAt to o.lineItems.map { it.quantity to it.unitPriceNet } } }
        var done = 0
        compose.setContent { RechnungTheme { OrderEditorScreen(orderId = id, onDone = { done++ }, onOpenOrder = {}, onOpenInvoice = {}, onOpenProject = {}) } }
        put("Menge", TOO_MUCH)
        waitForText("Die Menge $CHECK")
        refused("Speichern", "Die Menge in Position 1", ::stored)
        put("Menge", "4")
        put("Preis netto", TOO_MUCH)
        waitForText("Der Preis $CHECK")
        press("Brutto"); waitForText("Der Preis $CHECK")
        refused("Speichern", "Der Preis in Position 1", ::stored)
        put("Preis brutto", "119")
        assertEquals("still on the page", 0, done)
        press("Speichern")
        until(1) { done }
        assertEquals(listOf(4.0 to 100.0), stored().second)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ArticleFormAmountsTest : FormAmounts() {
    @Test fun refusedThenSaved() {
        seedVat()
        val id = runBlocking { app.database.productDao().upsert(Product(name = "TEST Artikel", unit = "Stück", defaultUnitPriceNet = 10.0, productUse = ProductUse.BEIDES, purchasePriceNet = 5.0)) }
        fun stored() = runBlocking { app.database.productDao().getById(id)!!.let { it.defaultUnitPriceNet to it.purchasePriceNet } }
        var done = 0
        compose.setContent { RechnungTheme { ProductEditorScreen(productId = id, onDone = { done++ }) } }
        put("Einkaufspreis netto", TOO_MUCH)
        waitForText("Der Einkaufspreis $CHECK")
        refused("Speichern", "Der Einkaufspreis", ::stored)
        put("Einkaufspreis netto", "6")
        put("Preis netto (€)", TOO_MUCH)
        waitForText("Der Preis $CHECK")
        refused("Speichern", "Der Preis", ::stored)
        press("Brutto"); waitForText("Der Preis $CHECK")
        refused("Speichern", "Der Preis", ::stored)
        put("Preis brutto", "23,80")
        assertEquals("still on the page", 0, done)
        press("Speichern")
        until(1) { done }
        assertEquals(20.0 to 6.0, stored())
    }
}

/** 773: a Kleinunternehmer could choose "Brutto"; the VAT of the hidden rate was taken out and 100,00 stored as 84,03. TEST data only. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class ArticlePriceWithoutVatTest : FormAmounts() {
    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    /** The list is long and builds only what is visible; the amount has a space that does not break. */
    private fun scrolledTo(text: String) {
        val line = androidx.compose.ui.test.SemanticsMatcher(text) { n -> (if (androidx.compose.ui.semantics.SemanticsProperties.Text in n.config) n.config[androidx.compose.ui.semantics.SemanticsProperties.Text] else emptyList()).any { it.text.replace('\u00a0', ' ') == text } }
        waitForText("Preistabellen")
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())[0].performScrollToNode(line)
    }
    private fun article() = runBlocking { app.database.productDao().upsert(Product(name = "TEST Artikel", unit = "Stück", defaultUnitPriceNet = 10.0, defaultTaxRate = TaxRateType.STANDARD)) }

    @Test fun onePriceAndNoVatWords() {
        seedBase(); val id = article(); var done = 0
        compose.setContent { RechnungTheme { ProductEditorScreen(productId = id, onDone = { done++ }) } }
        put("Preis je Einheit (€) – ohne USt (§ 19 UStG)", "100")
        assertEquals(false, there("Brutto") || there("Preis eingeben als") || there("Preis netto"))
        press("Speichern"); until(1) { done }
        assertEquals(100.0, runBlocking { app.database.productDao().getById(id)!!.defaultUnitPriceNet }, 0.0)
    }
    @Test fun theListToo() {
        seedBase(); article()
        compose.setContent { RechnungTheme { de.chc.rechnung.ui.screens.ProductsScreen({}, {}) } }
        scrolledTo("10,00 € / Stück"); assertEquals(false, there("steuersatz") || there("netto"))
    }
    @Test fun withVatBothStay() {
        seedVat(); article()
        compose.setContent { RechnungTheme { de.chc.rechnung.ui.screens.ProductsScreen({}, {}) } }
        scrolledTo("10,00 € netto / Stück · 19% Regelsteuersatz")
    }
}

/** The shared helpers: what is right is worked out as before, what cannot be right stays as typed. */
class PriceTextTest {
    @Test fun netAndGross() {
        assertEquals("8,4034", netTextFromGross("10", TaxRateType.STANDARD, false))
        assertEquals("100,00", netTextFromGross("119,00", TaxRateType.STANDARD, false))
        assertEquals("119,00", grossTextFromNet("100", TaxRateType.STANDARD, false))
        assertEquals("0,00", netTextFromGross("", TaxRateType.STANDARD, false))
        assertEquals("0,00", grossTextFromNet("abc", TaxRateType.STANDARD, false))
        for (t in listOf(TOO_MUCH, "1e999", "-2000000000")) {
            assertEquals(t, netTextFromGross(t, TaxRateType.STANDARD, false))
            assertEquals(t, grossTextFromNet(t, TaxRateType.REDUCED, false))
        }
        assertNull(absurdHint("1.000.000.000", "Der Preis")); assertNull(absurdHint("", "Der Preis")); assertNull(absurdHint("abc", "Der Preis"))
        assertNull(positionsProblem(emptyList())); assertNull(positionsProblem(listOf("1" to "2", "" to "x")))
        assertEquals("Der Preis in Position 2 $CHECK", positionsProblem(listOf("1" to "2", "1" to TOO_MUCH, TOO_MUCH to "1")))
    }
}
