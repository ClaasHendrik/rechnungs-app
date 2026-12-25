package de.chc.rechnung.safety

import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAnswer
import android.print.PrintDocumentAdapter
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.bank.BankLinesReview
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.PaymentBooking
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.BytesPrintDocumentAdapter
import de.chc.rechnung.print.InvoicePrintDocumentAdapter
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.umstieg.TabellenImport.Art
import de.chc.rechnung.umstieg.ui.TabellenImportScreen
import de.chc.rechnung.umstieg.ui.TabellenImportTestHook
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.rechnung.belege.KontorBankContract
import de.chc.verbund.KontorBelegeContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.LocalDate

/** When something fails, the user reads a German sentence of this app, never the system's own English words. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OwnReasonsTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val sql get() = app.database.openHelper.writableDatabase
    private val day = LocalDate.of(2026, 12, 5)
    private val renderer = IssuedArchive.pdfRenderer

    @Before fun seed() = runBlocking(Dispatchers.IO) { GuideSeed.base(app); Unit }
    @After fun clean() { IssuedArchive.pdfRenderer = renderer; sql.execSQL("DROP TRIGGER IF EXISTS test_stop") }

    private fun refuse(table: String) = sql.execSQL("CREATE TRIGGER test_stop BEFORE INSERT ON $table BEGIN SELECT RAISE(ABORT, 'TEST disk I/O'); END")
    /** The database outlives a test of this class, so the customer may be there already. */
    private fun draft(): Long = runBlocking {
        val maria = app.database.customerDao().getAll().firstOrNull { it.name == GuideSeed.TEST_MARIA.name }?.id ?: GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        GuideSeed.draft(app, maria)
    }
    private fun issued(): Long = draft().also { runBlocking { app.invoiceRepository.finalize(it) } }
    private fun open(id: Long) = runBlocking { OpenInvoiceList.load(app).single { it.invoiceId == id } }

    // ---- a payment booked for the Belege app
    @Test fun aPaymentThatCannotBeStored() {
        val id = issued(); val inv = open(id)
        val p = KontorVerbundProvider().apply { attachInfo(app, null) }
        fun book(amount: Double) = p.call(KontorBankContract.METHOD_BOOK_PAYMENT, null, Bundle().apply {
            putLong(KontorBankContract.KEY_INVOICE_ID, id); putDouble(KontorBankContract.KEY_AMOUNT, amount)
            putLong(KontorBankContract.KEY_DATE, day.toEpochDay())
        })!!.getString(KontorBankContract.KEY_ERROR)
        refuse("payments")
        assertEquals("Kontor konnte die Zahlung nicht buchen. Bitte versuchen Sie es noch einmal.", book(inv.open))
        assertEquals("our own reasons stay", "Der Betrag muss größer als 0 sein.", book(0.0))
    }

    @Test fun aBankLineThatCannotBeBooked() {
        val id = issued(); val inv = open(id)
        runBlocking { app.database.bankLineDao().insert(BankLine(bookingDate = day, amount = inv.open, counterparty = "TEST Maria Beispiel",
            reference = runBlocking { app.database.invoiceDao().getById(id)!!.invoiceNumber!! }, dedupeKey = "TEST-1", source = "CAMT")) }
        compose.setContent { RechnungTheme { BankLinesReview({}) } }
        fun there(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
        compose.waitUntil(20_000) { compose.waitForIdle(); compose.onAllNodes(hasText("Buchen")).fetchSemanticsNodes().isNotEmpty() }
        refuse("payments")
        compose.onNodeWithText("Buchen").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.waitForIdle(); there("Die Zahlung konnte nicht gebucht werden. Bitte versuchen Sie es noch einmal.") }
        assertTrue(!there("TEST disk"))
    }

    // ---- receipts of the Belege app
    @Test fun aReceiptKontorCannotRead() {
        fun answer(arg: String) = JSONObject(KontorBelegeHandlers.call(app, KontorBelegeContract.DAO, arg, null)!!.getString(KontorBelegeContract.KEY_JSON)!!).getString("error")
        val calm = "Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal."
        val row = de.chc.rechnung.belege.BelegeJson.expense(de.chc.rechnung.belege.Expense(date = day, supplier = "TEST Tankstelle", gross = 50.0))
        fun save(key: String, value: Any) = answer(JSONObject().put("op", KontorBelegeContract.EXPENSE_UPSERT).put("row", JSONObject(row.toString()).put(key, value)).toString())
        assertEquals(calm, save("taxRate", "TEST"))
        assertEquals(calm, save("date", "TEST"))
        refuse("expenses")
        assertEquals(calm, save("supplier", "TEST"))
        assertEquals("our own reasons stay", KontorBelegeContract.UNKNOWN_CALL, answer("""{"op":"TEST"}"""))
        val handback = JSONObject(KontorBelegeHandlers.call(app, KontorBelegeContract.HANDBACK, "{}", null)!!.getString(KontorBelegeContract.KEY_JSON)!!)
        assertEquals("Die Übergabe ist unvollständig.", handback.getString("error"))
    }

    // ---- printing
    private fun write(a: PrintDocumentAdapter) = PrintAnswer().also { cb ->
        val f = File(app.cacheDir, "TEST.pdf").apply { writeText("") }
        // Only for reading, so that nothing can be written.
        a.onWrite(arrayOf(PageRange.ALL_PAGES), ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY), null, cb)
    }
    @Test fun printingThatFails() {
        val calm = "Das Dokument ließ sich nicht drucken. Bitte versuchen Sie es noch einmal."
        assertEquals(calm, write(BytesPrintDocumentAdapter("TEST", ByteArray(10))).failed)
        assertEquals(calm, write(InvoicePrintDocumentAdapter("TEST") { throw IOException("write failed: ENOSPC (No space left on device)") }).failed)
        assertEquals("our own reasons stay", "Der Kunde fehlt.", write(InvoicePrintDocumentAdapter("TEST") { error("Der Kunde fehlt.") }).failed)
    }

    // ---- the archived copy and the e-invoice
    @Test fun anInvoiceThatCannotBeArchived() {
        IssuedArchive.pdfRenderer = { _, _ -> throw IOException("write failed: ENOSPC (No space left on device)") }
        val id = issued()
        runBlocking { IssuedArchive.ensure(app, id) }
        val line = ExportLog.entries(app).last { it.action == "Archivierung fehlgeschlagen" }.detail
        assertTrue(line, line.endsWith(": Das PDF ließ sich nicht erzeugen oder speichern."))
    }

    @Test fun anEInvoiceThatCannotBeMade() {
        val id = issued(); val plain = "%PDF-TEST".toByteArray()
        val data = runBlocking { InvoiceRenderDataLoader.load(app, id) }!!.second
        val r = EInvoiceExport.orPlain(data, plain) { throw IOException("write failed: ENOSPC (No space left on device)") }
        assertEquals("Das Umwandeln hat nicht geklappt.", r.eInvoiceError)
        assertTrue("the plain PDF still goes out", r.bytes === plain && !r.isEInvoice)
        assertEquals("our own reasons stay", "Der Kunde fehlt.", EInvoiceExport.orPlain(data, plain) { error("Der Kunde fehlt.") }.eInvoiceError)
    }

    // ---- lists
    @Test fun aListThatCannotBeTakenOver() {
        TabellenImportTestHook.nextFile = "TEST.csv" to "Name;PLZ;Ort\nTEST Kunde;12345;TEST Ort\n".toByteArray()
        compose.setContent { RechnungTheme { TabellenImportScreen(Art.KUNDEN, {}, {}) } }
        fun tap(t: String) { compose.waitUntil(20_000) { compose.waitForIdle(); compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty() }; compose.onNodeWithText(t).performScrollTo().performClick() }
        tap("Datei wählen"); tap("Weiter zur Vorschau")
        compose.waitUntil(20_000) { compose.waitForIdle(); compose.onAllNodes(hasText("1 übernehmen")).fetchSemanticsNodes().isNotEmpty() }
        refuse("customers")
        tap("1 übernehmen")
        compose.waitUntil(20_000) { compose.waitForIdle(); compose.onAllNodes(hasText("Das Übernehmen hat nicht geklappt. Bitte versuchen Sie es noch einmal.")).fetchSemanticsNodes().isNotEmpty() }
    }
}
