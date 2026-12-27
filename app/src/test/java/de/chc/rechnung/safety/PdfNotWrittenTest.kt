package de.chc.rechnung.safety

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.LocalDate

/**
 * 772: a PDF that cannot be written (storage full) is said in words. Before, Kontor closed. The page stays, nothing is handed
 * on, and the next try works. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", shadows = [CountedPdf::class, CountedPdfPage::class])
class PdfNotWrittenTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val sentence = "PDF konnte nicht erstellt werden. Bitte versuchen Sie es noch einmal."
    private var customer = 0L

    @Before fun seed() = runBlocking {
        // The folders are looked up once per process; here each test has folders of its own.
        androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").run { isAccessible = true; (get(null) as MutableMap<*, *>).clear() }
        CountedPdf.reset(); ShadowToast.reset(); Unfinished.clearAll(app); GuideSeed.base(app)
        customer = app.database.customerDao().upsert(Customer(name = "TEST Kunde", street = "Testweg", houseNumber = "1", postalCode = "24937", city = "Flensburg", email = "test@example.de", customerNumber = "T-${System.nanoTime()}"))
    }
    @After fun clear() { CountedPdf.reset(); Unfinished.clearAll(app) }

    private fun idle() = Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun until(c: () -> Boolean) = compose.waitUntil(30_000) { idle(); c() }
    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun said(t: String) = ShadowToast.getTextOfLatestToast() == t || there(t)
    private fun handedOn() = Shadows.shadowOf(compose.activity).nextStartedActivity
    private fun tap(t: String) { until { there(t) }; compose.onNodeWithText(t).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun icon(t: String) { until { compose.onAllNodes(hasContentDescription(t)).fetchSemanticsNodes().isNotEmpty() }; compose.onNode(hasContentDescription(t)).performClick(); compose.waitForIdle() }
    /** [stays]: something of the page. [act] fails first, then works. */
    private fun check(stays: String, page: @Composable () -> Unit, worked: () -> Boolean = { handedOn() != null }, says: String = sentence, act: () -> Unit) {
        compose.setContent { RechnungTheme { page() } }; until { there(stays) }
        full(true); act(); until { said(says) }
        assertNull("nothing is handed on", handedOn()); assertEquals("the page stays", true, there(stays)); assertEquals("closed", 0, CountedPdf.open.size)
        full(false); act(); until(worked)
    }
    private fun full(yes: Boolean) {
        CountedPdf.writingFails = yes
        for (d in listOf("invoices", "exports")) File(app.cacheDir, d).let { it.deleteRecursively(); if (yes) it.writeText("TEST in the way") }
    }
    private fun issued() = runBlocking { app.invoiceRepository.finalize(draft()) }
    private val file = "Datei konnte nicht erstellt werden. Bitte versuchen Sie es noch einmal."

    @Test fun eInvoiceShared() { val inv = issued(); check("Rechnung ${inv.invoiceNumber}", { InvoicePreviewScreen(inv.id, {}) }, says = file) { icon("Weitere Aktionen"); tap("E-Rechnung (XML) teilen") } }
    /** Drawing fails before there is anything to save. */
    @Test fun saved() {
        val notSaved = "Nicht gespeichert. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort."
        val id = draft(); check("Entwurf – Vorschau", { InvoicePreviewScreen(id, {}) }, { true }, notSaved) { icon("Weitere Aktionen"); tap("Als PDF speichern") }
    }
    @Test fun exportLog() { de.chc.rechnung.domain.ExportLog.record(app, "TEST", "TEST"); check("Export-Protokoll", { de.chc.rechnung.ui.screens.ExportLogScreen {} }, says = file) { icon("Protokoll teilen") } }
    @Test fun receivedInvoiceToRead() {
        val id = runBlocking { de.chc.rechnung.domain.ReceivedInvoices.add(app, javaClass.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes(), "TEST.xml"); app.database.receivedInvoiceDao().getAll().last().id }
        check("Habe ich bezahlt (nur als Merkhilfe für Sie)", { de.chc.rechnung.ui.screens.ReceivedInvoiceScreen(id) {} }) { icon("Lesefassung (PDF)") }
    }

    @Test fun offerShared() {
        val id = runBlocking { app.offerRepository.saveDraft(app.offerRepository.newDraft(customer, LocalDate.of(2026, 12, 1)),
            listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))) }
        check("Teilen", { OfferEditorScreen(id, {}, {}, {}) }) { tap("Teilen") }
    }
    /** The number of the delivery note is given by then. The next try keeps it. */
    @Test fun deliveryNote() {
        val id = runBlocking { app.orderRepository.save(Order(customerId = customer, notes = "TEST alt"),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))) }
        val numbers = mutableListOf<String?>()
        check("TEST alt", { OrderEditorScreen(id, {}) }) { icon("Lieferschein"); idle(); numbers += runBlocking { app.database.orderDao().getById(id)!!.deliveryNoteNumber } }
        assertNotNull(numbers[1]); assertEquals(numbers[1], numbers[0] ?: numbers[1]); assertEquals(numbers[1], runBlocking { app.database.orderDao().getById(id)!!.deliveryNoteNumber })
    }
    private fun draft() = runBlocking { GuideSeed.draft(app, customer, qty = 2.0) }
    @Test fun invoiceShared() { val id = draft(); check("Entwurf – Vorschau", { InvoicePreviewScreen(id, {}) }) { icon("Teilen/Exportieren") } }
    @Test fun invoiceByEmail() { val id = draft(); check("Entwurf – Vorschau", { InvoicePreviewScreen(id, {}) }) {
        icon("Weitere Aktionen"); tap("Per E-Mail senden"); until { there("Senden") }
        compose.onNode(hasSetTextAction() and hasText("Empfänger", substring = true)).performTextReplacement("test@example.de"); tap("Senden") } }
    /** Issued, and its archived copy is missing: the PDF is made afresh, and that fails. */
    @Test fun invoicePrinted() {
        val inv = runBlocking { app.invoiceRepository.finalize(draft()) }; IssuedArchive.pdfFile(app, inv.id).delete()
        check("Rechnung ${inv.invoiceNumber}", { InvoicePreviewScreen(inv.id, {}) }, { true }) { icon("Drucken") }
    }
}
