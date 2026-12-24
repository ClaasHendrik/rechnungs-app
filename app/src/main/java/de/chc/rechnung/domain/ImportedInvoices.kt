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
        val number = uniqueNumber(app, "Alt " + originalNumber.trim().ifBlank { invoiceDate.toString() })
        val id = db.invoiceDao().upsert(
            Invoice(
                invoiceNumber = number,
                customerId = customerId,
                templateId = ensureTemplateId(app),
                invoiceDate = invoiceDate,
                performanceDate = invoiceDate,
                paymentTermsDays = paymentTermsDays,
                status = InvoiceStatus.FINALIZED,
                kleinunternehmerAtIssue = settings.isKleinunternehmer,
                taxRelevant = customer.taxRelevant,
                isImported = true,
                importedGrossTotal = grossTotal
            )
        )
        val paid = when (paidState) {
            PaidState.OPEN -> 0.0
            PaidState.PAID -> grossTotal
            PaidState.PARTIAL -> paidAmount.coerceIn(0.0, grossTotal)
        }
        if (paid > 0.0) {
            db.paymentDao().upsert(Payment(invoiceId = id, amount = paid, date = paidDate, note = "aus Import"))
        }
        if (attachment != null) {
            // 771: without its file (too large, no longer readable) nothing stays, or a second try would make a second invoice.
            val path = try { withContext(Dispatchers.IO) { saveAttachment(app, id, attachment) } } catch (e: Exception) {
                withContext(kotlinx.coroutines.NonCancellable) { db.invoiceDao().getById(id)?.let { db.invoiceDao().delete(it) } }
                throw e
            }
            db.invoiceDao().getById(id)?.let { db.invoiceDao().upsert(it.copy(attachmentPath = path)) }
        }
        return id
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
        val taken = app.database.invoiceDao().observeAll().first().mapNotNull { it.invoiceNumber }.toSet()
        if (base !in taken) return base
        var n = 2
        while ("$base ($n)" in taken) n++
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

    private fun saveAttachment(context: Context, invoiceId: Long, attachment: Attachment): String = when (attachment) {
        is Attachment.Image -> {
            val file = File(dir(context), "invoice_$invoiceId.jpg")
            FileOutputStream(file).use { attachment.bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            file.absolutePath
        }
        is Attachment.Pdf -> {
            val file = File(dir(context), "invoice_$invoiceId.pdf")
            val whole = context.contentResolver.openInputStream(attachment.uri)!!.use { input ->
                FileOutputStream(file).use { FileLimits.copyCapped(input, it, FileLimits.ATTACHMENT) }
            }
            if (!whole) { file.delete(); throw IllegalArgumentException(FileLimits.tooLarge(FileLimits.ATTACHMENT)) }
            file.absolutePath
        }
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
