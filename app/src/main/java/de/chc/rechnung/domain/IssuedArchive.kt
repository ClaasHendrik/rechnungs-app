package de.chc.rechnung.domain

import android.content.Context
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 727 (external code review H1, § 14b UStG / GoBD): every invoice this app issues – at finalize and every
 * Stornorechnung – is rendered **once** and kept unchanged in `filesDir/issued/`:
 *  - `<id>.pdf`: the PDF as it left the device (ZUGFeRD PDF/A-3 if the e-invoice setting was on, else plain);
 *  - `<id>.xml`: the XML e-invoice (EN 16931 / XRechnung) of the same moment.
 *
 * Their SHA-256 goes into the invoice row (write-once, guarded by [de.chc.rechnung.data.GobdGuards]) and into the
 * export log. Sharing, saving, e-mail, printing a full-layout invoice and the tax-advisor export serve these files
 * ([de.chc.rechnung.einvoice.EInvoiceExport]), so a later change to a template, the renderer, a tax rate in the code
 * or the rounding can no longer change an issued invoice. The folder is part of every backup.
 *
 * Invoices issued before 727 are archived on first use, or by [archiveMissing] at app start ("nachträglich
 * archiviert" in the log) – their archived copy reflects the renderer of that moment, which is the best that is
 * possible after the fact.
 */
object IssuedArchive {
    const val DIR = "issued"
    private val mutex = Mutex()

    /**
     * The renderer used at issue time. Replaceable only because Robolectric cannot write real PDF files
     * (`PdfDocument` is a stub there); the tests swap in a stand-in to check the archive logic itself.
     */
    @androidx.annotation.VisibleForTesting
    var pdfRenderer: suspend (RechnungApp, Long) -> de.chc.rechnung.einvoice.EInvoiceExport.Result? =
        { app, id -> de.chc.rechnung.einvoice.EInvoiceExport.renderPdf(app, id) }

    fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }
    fun pdfFile(context: Context, invoiceId: Long) = File(dir(context), "$invoiceId.pdf")
    fun xmlFile(context: Context, invoiceId: Long) = File(dir(context), "$invoiceId.xml")

    /** An invoice the app issued itself (not a draft, not an imported old invoice). */
    fun isIssued(inv: Invoice) = inv.status != InvoiceStatus.DRAFT && !inv.isImported && inv.invoiceNumber != null

    /** Archives [invoiceId] if it is issued and not archived yet. Returns the (re-read) invoice. Never throws. */
    suspend fun ensure(app: RechnungApp, invoiceId: Long, late: Boolean = false): Invoice? = mutex.withLock {
        val inv = app.database.invoiceDao().getById(invoiceId) ?: return@withLock null
        if (!isIssued(inv) || inv.issuedPdfSha256 != null) return@withLock inv
        runCatching {
            val pdf = pdfRenderer(app, invoiceId) ?: return@withLock inv
            val xml = de.chc.rechnung.einvoice.EInvoiceExport.renderXml(app, invoiceId)?.xml?.toByteArray(Charsets.UTF_8)
            withContext(Dispatchers.IO) {
                writeAtomically(pdfFile(app, invoiceId), pdf.bytes)
                xml?.let { writeAtomically(xmlFile(app, invoiceId), it) }
            }
            val pdfHash = ExportLog.sha256(pdf.bytes)
            app.database.invoiceDao().setIssued(invoiceId, pdfHash, xml?.let { ExportLog.sha256(it) }, pdf.isEInvoice)
            ExportLog.record(app, if (late) "Rechnung nachträglich archiviert" else "Rechnung archiviert",
                inv.invoiceNumber + (if (pdf.isEInvoice) " (E-Rechnung)" else "") + (pdf.eInvoiceError?.let { " – E-Rechnung nicht möglich: $it" } ?: ""), pdf.bytes)
        }.onFailure {
            ExportLog.record(app, "Archivierung fehlgeschlagen", "${inv.invoiceNumber}: ${de.chc.rechnung.ui.components.ownReason(it) ?: "Das PDF ließ sich nicht erzeugen oder speichern."}")
        }
        app.database.invoiceDao().getById(invoiceId)
    }

    /** Archives every issued invoice that has no archived copy yet (invoices issued before 727). */
    suspend fun archiveMissing(app: RechnungApp) {
        app.database.invoiceDao().idsWithoutArchive().forEach { ensure(app, it, late = true) }
    }

    /** The archived PDF, or null if it is missing or does not match the stored hash. */
    suspend fun readPdf(context: Context, inv: Invoice): ByteArray? = read(pdfFile(context, inv.id), inv.issuedPdfSha256)

    /** The archived XML, or null if it is missing or does not match the stored hash. */
    suspend fun readXml(context: Context, inv: Invoice): ByteArray? = read(xmlFile(context, inv.id), inv.issuedXmlSha256)

    private suspend fun read(f: File, hash: String?): ByteArray? = withContext(Dispatchers.IO) {
        if (hash == null || !f.exists()) return@withContext null
        f.readBytes().takeIf { ExportLog.sha256(it) == hash }
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) { target.writeBytes(bytes); tmp.delete() }
    }
}
