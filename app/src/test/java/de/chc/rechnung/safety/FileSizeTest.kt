package de.chc.rechnung.safety

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentNameDictionary
import com.tom_roush.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.data.FileLimits
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.umstieg.TabellenLeser
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorEinkaufHandlers
import de.chc.verbund.KontorBelegeContract
import de.chc.verbund.KontorEinkaufContract
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 770: size limits for files from outside – just below, just above, size unknown, packed small and large inside. TEST data only. */
@RunWith(AndroidJUnit4::class)
class FileSizeTest {
    private val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp

    /** [size] bytes of line breaks, produced while read: no stated size. */
    private fun stream(size: Long): InputStream = object : InputStream() {
        var left = size
        override fun read(): Int = if (left-- > 0) '\n'.code else -1
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (left <= 0) return -1
            val n = minOf(len.toLong(), left).toInt()
            b.fill('\n'.code.toByte(), off, off + n); left -= n
            return n
        }
    }

    private fun uri(name: String, content: () -> InputStream): Uri = Uri.parse("content://test.files/$name")
        .also { shadowOf(app.contentResolver).registerInputStreamSupplier(it, content) }

    private fun failure(block: () -> Unit): String? = runCatching(block).exceptionOrNull()?.message

    @Test fun whileReading() {
        assertEquals(100, FileLimits.readCapped(stream(100), 100)!!.size)
        assertNull(FileLimits.readCapped(stream(101), 100))
        assertFalse(FileLimits.exceeds(app, uri("a") { stream(100) }, 100))
        assertTrue(FileLimits.exceeds(app, uri("b") { stream(101) }, 100))
    }

    @Test fun bankStatement(): Unit = runBlocking {
        val csv = "Buchungstag;Betrag;Name\n01.12.2026;5,00;TEST Kunde\n".toByteArray()
        fun padded(size: Long) = uri("s$size") { java.io.SequenceInputStream(ByteArrayInputStream(csv), stream(size - csv.size)) }
        assertTrue(BankImport.openFrom(app, padded(FileLimits.DOCUMENT)) is BankImport.Opened.NeedsMapping)
        assertEquals(FileLimits.tooLarge(FileLimits.DOCUMENT), runCatching { BankImport.openFrom(app, padded(FileLimits.DOCUMENT + 1)) }.exceptionOrNull()?.message)
        val xml = "<?xml version=\"1.0\"?><!DOCTYPE Document [<!ENTITY a \"b\">]><Document>&a;</Document>"
        for (cs in listOf(Charsets.UTF_8, Charsets.UTF_16, Charsets.UTF_16LE)) assertNotNull(failure { BankImport.parseCamt(xml.toByteArray(cs)) })
    }

    private fun xlsx(sheet: (ZipOutputStream) -> Unit): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { z -> z.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml")); sheet(z); z.closeEntry() }
    }.toByteArray()

    private fun cell(ref: String, text: String) = "<c r=\"$ref\" t=\"inlineStr\"><is><t>$text</t></is></c>"

    @Test fun table() {
        val csv = "Name;Ort\nTEST Anna;TEST-Dorf\n".toByteArray()
        fun padded(size: Long) = csv + ByteArray((size - csv.size).toInt()) { '\n'.code.toByte() }
        assertEquals(1, TabellenLeser.read(padded(FileLimits.DOCUMENT), "TEST.csv").rows.size)
        assertEquals(FileLimits.tooLarge(FileLimits.DOCUMENT), failure { TabellenLeser.read(padded(FileLimits.DOCUMENT + 1), "TEST.csv") })

        val small = xlsx { it.write("<worksheet><sheetData><row r=\"1\">${cell("A1", "Name")}</row><row r=\"2\">${cell("A2", "TEST Anna")}</row></sheetData></worksheet>".toByteArray()) }
        assertEquals(1, TabellenLeser.read(small, "TEST.xlsx").rows.size)
        val huge = xlsx { z -> val block = ByteArray(1 shl 20) { ' '.code.toByte() }; repeat((FileLimits.UNPACKED / block.size).toInt() + 1) { z.write(block) } }
        assertTrue(huge.size < 1_000_000)
        assertTrue(failure { TabellenLeser.read(huge, "TEST.xlsx") }!!.startsWith("Die Tabelle ist zu groß"))
        val farDown = xlsx { it.write("<worksheet><sheetData><row r=\"1\">${cell("A1", "Name")}</row><row r=\"2000000000\">${cell("A2000000000", "x")}</row></sheetData></worksheet>".toByteArray()) }
        assertTrue(failure { TabellenLeser.read(farDown, "TEST.xlsx") }!!.startsWith("Die Tabelle ist zu groß"))
        val dtd = xlsx { it.write("<!DOCTYPE x [<!ENTITY a \"b\">]><worksheet/>".toByteArray()) }
        assertNotNull(failure { TabellenLeser.read(dtd, "TEST.xlsx") })
    }

    @Test fun filesKeptWithAReceipt(): Unit = runBlocking {
        suspend fun save(size: Long) = Belege.saveStatement(app, BankStatement(year = 2026, month = 12, fileName = ""),
            Belege.Attachment.FileUri(uri("k$size") { stream(size) }, "pdf"))
        fun files() = Belege.dir(app).listFiles().orEmpty().map { it.length() }
        save(FileLimits.ATTACHMENT)
        assertEquals(listOf(FileLimits.ATTACHMENT), files())
        assertEquals(FileLimits.tooLarge(FileLimits.ATTACHMENT), runCatching { save(FileLimits.ATTACHMENT + 1) }.exceptionOrNull()?.message)
        assertEquals("nothing half stored", listOf(FileLimits.ATTACHMENT), files())
    }

    /** 771: a file that cannot be stored (too large, not readable) leaves nothing behind; the second try makes exactly one entry. */
    @Test fun refusedFileLeavesNoEntry(): Unit = runBlocking {
        de.chc.rechnung.guide.GuideSeed.base(app)
        val customer = de.chc.rechnung.guide.GuideSeed.addCustomer(app, de.chc.rechnung.guide.GuideSeed.TEST_MARIA)
        val day = java.time.LocalDate.of(2026, 12, 1)
        val large = uri("TEST-large") { stream(FileLimits.ATTACHMENT + 1) }
        val broken = uri("TEST-broken") { object : InputStream() { override fun read(): Int = throw java.io.IOException("TEST") } }
        val good = uri("TEST-good") { stream(100) }
        val invoices = app.database.invoiceDao().getAll().size
        suspend fun invoice(u: Uri) = runCatching {
            de.chc.rechnung.domain.ImportedInvoices.create(app, customer, "TEST-7", day, 50.0, 14, de.chc.rechnung.domain.ImportedInvoices.PaidState.PAID, 0.0, day, de.chc.rechnung.domain.ImportedInvoices.Attachment.Pdf(u))
        }
        suspend fun receipt(u: Uri) = runCatching {
            Belege.saveExpense(app, de.chc.rechnung.belege.Expense(date = day, supplier = "TEST Lieferant", gross = 50.0), Belege.Attachment.FileUri(u, "pdf"))
        }
        for (u in listOf(large, broken)) {
            assertTrue(invoice(u).isFailure); assertTrue(receipt(u).isFailure)
            assertEquals(invoices, app.database.invoiceDao().getAll().size)
            assertEquals(0, app.database.expenseDao().getAll().size)
        }
        val id = invoice(good).getOrThrow()
        assertEquals("Alt TEST-7", app.database.invoiceDao().getById(id)!!.invoiceNumber)
        val r = receipt(good).getOrThrow()
        assertEquals(invoices + 1, app.database.invoiceDao().getAll().size)
        // An existing receipt stays as it was, with its file.
        val before = app.database.expenseDao().getById(r)!!
        assertTrue(runCatching { Belege.saveExpense(app, before, Belege.Attachment.FileUri(large, "pdf")) }.isFailure)
        assertEquals(before.fileName, app.database.expenseDao().getById(r)!!.fileName)
        assertTrue(Belege.file(app, before.fileName!!).exists())
    }

    private fun packed(size: Long): ParcelFileDescriptor {
        val f = File(app.cacheDir, "TEST-$size.bin").apply { outputStream().use { stream(size).copyTo(it) } }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    @Test fun fromTheOtherApps() {
        fun einkauf(size: Long) = KontorEinkaufContract.json(KontorEinkaufHandlers.call(app, KontorEinkaufContract.ADD_RECEIVED_FILE, null,
            Bundle().apply { putParcelable(KontorEinkaufContract.EXTRA_FILE, packed(size)); putString(KontorEinkaufContract.EXTRA_FILE_NAME, "TEST.xml") }))!!
        assertFalse(einkauf(FileLimits.DOCUMENT).contains("zu groß"))
        assertTrue(einkauf(FileLimits.DOCUMENT + 1).contains("zu groß"))
        fun belege(size: Long) = KontorBelegeHandlers.call(app, KontorBelegeContract.ADD_FILE, "TEST-$size.pdf",
            Bundle().apply { putParcelable(KontorBelegeContract.KEY_FILE, packed(size)) })!!.getString(KontorBelegeContract.KEY_JSON)!!
        assertFalse(belege(FileLimits.ATTACHMENT).contains("zu groß"))
        assertTrue(belege(FileLimits.ATTACHMENT + 1).contains("zu groß"))
    }

    private fun pdfWith(size: Long): ByteArray = PDDocument().use { doc ->
        doc.addPage(PDPage())
        val spec = PDComplexFileSpecification().apply { file = "factur-x.xml"; embeddedFile = PDEmbeddedFile(doc, stream(size), COSName.FLATE_DECODE) }
        val names = PDDocumentNameDictionary(doc.documentCatalog)
        names.embeddedFiles = PDEmbeddedFilesNameTreeNode().apply { this.names = mapOf("factur-x.xml" to spec) }
        doc.documentCatalog.names = names
        ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
    }

    @Test fun invoiceThatUnpacksLarge(): Unit = runBlocking {
        PDFBoxResourceLoader.init(app)
        for (size in listOf(FileLimits.DOCUMENT + 1, FileLimits.UNPACKED + 1)) {
            val pdf = pdfWith(size)
            assertTrue(pdf.size < 1_000_000)
            assertTrue(ReceivedInvoices.add(app, pdf, "TEST.pdf") is ReceivedInvoices.AddResult.NotAnEInvoice)
        }
    }
}
