package de.chc.rechnung.domain

import de.chc.rechnung.data.FileLimits
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.TemplateJson
import de.chc.rechnung.data.TemplateMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * Older invoices written outside the app, entered afterwards so the billing
 * history and open/overdue totals are complete (see [Invoice.isImported]).
 *
 * Deliberately "archive + key facts", not automatic text recognition: the user
 * attaches a photo/scan/PDF of the original and types customer, number, date,
 * amount and what has been paid. Nothing leaves the device.
 */
object ImportedInvoices {

    /** What the user attached: a photo/image (already decoded) or a PDF to copy as-is. */
    sealed class Attachment {
        data class Image(val bitmap: Bitmap) : Attachment()
        data class Pdf(val uri: Uri) : Attachment()
    }

    enum class PaidState { OPEN, PAID, PARTIAL }

    suspend fun create(
        app: RechnungApp,
        customerId: Long,
        originalNumber: String,
        invoiceDate: LocalDate,
        grossTotal: Double,
        paymentTermsDays: Int,
        paidState: PaidState,
        paidAmount: Double,
        paidDate: LocalDate,
        attachment: Attachment?
    ): Long {
        val db = app.database
        val customer = db.customerDao().getById(customerId) ?: throw de.chc.rechnung.ui.components.Refusal("Kunde nicht gefunden.")
        val settings = app.settingsRepository.settingsFlow.first()
        val paid = when (paidState) {
            PaidState.OPEN -> 0.0
            PaidState.PAID -> grossTotal
            PaidState.PARTIAL -> paidAmount.coerceIn(0.0, grossTotal)
        }
        // The file first (771: too large or no longer readable = nothing is stored), then invoice and payment together. Stopped in
        // between, at most a file is left that no invoice names: never a paid invoice that looks open, and a repeat makes no second one.
        // Leaving the page no longer stops the save, the copying included: otherwise a file would be left that no invoice names.
        return withContext(kotlinx.coroutines.NonCancellable) {
            val path = attachment?.let { withContext(Dispatchers.IO) { saveAttachment(app, it) } }
            try {
                db.withTransaction {
                    val id = db.invoiceDao().upsert(
                        Invoice(
                            invoiceNumber = uniqueNumber(app, "Alt " + originalNumber.trim().ifBlank { invoiceDate.toString() }),
                            customerId = customerId,
                            templateId = ensureTemplateId(app),
                            invoiceDate = invoiceDate,
                            performanceDate = invoiceDate,
                            paymentTermsDays = paymentTermsDays,
                            status = InvoiceStatus.FINALIZED,
                            kleinunternehmerAtIssue = settings.isKleinunternehmer,
                            taxRelevant = customer.taxRelevant,
                            isImported = true,
                            importedGrossTotal = grossTotal,
                            attachmentPath = path
                        )
                    )
                    if (paid > 0.0) db.paymentDao().upsert(Payment(invoiceId = id, amount = paid, date = paidDate, note = "aus Import"))
                    id
                }
            } catch (e: Exception) {
                path?.let { File(it).delete() }
                throw e
            }
        }
    }

    /**
     * M4 (pre-launch audit): conservative estimate of the statutory retention period for
     * business records in Germany (8 years, § 147 Abs. 3 AO since the "Vierte Bürokratie-
     * entlastungsgesetz" shortened it from 10; the clock legally starts at the end of that
     * calendar year, not the invoice date itself - the extra year here covers that). Not a
     * legal determination, just the threshold for the extra confirmation in [delete]'s caller;
     * the retention obligation is on the original document itself, not on this app's copy of
     * it, but deleting the only digital record kept here (scan + payment status) is still
     * something the user should do deliberately, not by an easily-missed single tap.
     */
    private const val RETENTION_YEARS = 8
    fun isWithinRetentionPeriod(invoice: Invoice, today: LocalDate = LocalDate.now()): Boolean =
        invoice.invoiceDate.plusYears(RETENTION_YEARS.toLong() + 1).isAfter(today)

    /** Imported invoices are not part of the app's legal number series, so deleting them
     * doesn't leave a gap there - but see [isWithinRetentionPeriod] for the separate question
     * of whether it's still too early to delete the only digital record of one. */
    suspend fun delete(app: RechnungApp, invoice: Invoice) {
        require(invoice.isImported) { "Only imported invoices can be deleted this way" }
        invoice.attachmentPath?.let { withContext(Dispatchers.IO) { File(it).delete() } }
        app.database.invoiceDao().delete(invoice)
    }

    private suspend fun uniqueNumber(app: RechnungApp, base: String): String {
        // Asks for the one number, not for all invoices: a list with 2,000 lines would read all of them 2,000 times.
        suspend fun taken(number: String) = app.database.invoiceDao().countWithNumber(number) > 0
        if (!taken(base)) return base
        var n = 2
        while (taken("$base ($n)")) n++
        return "$base ($n)"
    }

    /** Every invoice row needs a template (foreign key). Use the default one, or create a plain layout if none exists yet. */
    private suspend fun ensureTemplateId(app: RechnungApp): Long {
        val dao = app.database.invoiceTemplateDao()
        dao.getDefault()?.let { return it.id }
        dao.observeAll().first().firstOrNull()?.let { return it.id }
        return dao.upsert(
            InvoiceTemplate(
                name = "Standard-Rechnung (eigenes Layout)",
                mode = TemplateMode.FULL_LAYOUT,
                fieldPositionsJson = TemplateJson.encodeFieldPositions(TemplateJson.defaultOverlayFieldPositions()),
                lineItemColumnsJson = TemplateJson.encodeColumns(TemplateJson.defaultColumns()),
                isDefault = true
            )
        )
    }

    private fun dir(context: Context) = File(context.filesDir, "imported_invoices").apply { mkdirs() }

    /** Stores the file under a name of its own (it is there before the invoice has an id); a file that fails half way is removed. */
    private fun saveAttachment(context: Context, attachment: Attachment): String {
        val name = "invoice_" + java.util.UUID.randomUUID()
        val file = File(dir(context), name + if (attachment is Attachment.Pdf) ".pdf" else ".jpg")
        try {
            when (attachment) {
                is Attachment.Image -> FileOutputStream(file).use { attachment.bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                is Attachment.Pdf -> {
                    val whole = context.contentResolver.openInputStream(attachment.uri)!!.use { input ->
                        FileOutputStream(file).use { FileLimits.copyCapped(input, it, FileLimits.ATTACHMENT) }
                    }
                    if (!whole) throw IllegalArgumentException(FileLimits.tooLarge(FileLimits.ATTACHMENT))
                }
            }
        } catch (e: Exception) { file.delete(); throw e }
        return file.absolutePath
    }

    fun isPdf(path: String) = path.endsWith(".pdf", ignoreCase = true)

    /** A picture of the stored original for showing in the app (first page for a PDF). */
    fun loadPreview(path: String): Bitmap? = runCatching {
        if (!isPdf(path)) return@runCatching BitmapFactory.decodeFile(path)
        ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 0) return@use null
                renderer.openPage(0).use { page ->
                    val scale = 150f / 72f
                    val bmp = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
    }.getOrNull()

    /** content:// Uri for opening the stored original in another app (gallery, PDF viewer). */
    fun shareUri(context: Context, path: String): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".fileprovider", File(path))
}
