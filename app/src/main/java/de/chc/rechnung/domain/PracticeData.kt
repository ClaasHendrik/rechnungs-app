package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.backup.BackupService

/**
 * "Übungsdaten löschen" (D3), run once before the real start: removes all
 * invoices written in the app (drafts, finalized, cancelled), their payments
 * and the PDFs the app saved, plus customers, receipts (supplier) and - since
 * 0.9.10 (F6) - products whose name starts with "TEST".
 * Kept: all other customers, imported old invoices, prices, templates,
 * settings. The invoice counter is reset, so the next number is xxxx-001.
 * A full backup is made first; if that fails, nothing is deleted.
 */
object PracticeData {

    /**
     * Set once (never cleared) by [de.chc.rechnung.domain.InvoiceRepository.finalize] the first
     * time a non-TEST customer's invoice is finalized - a pre-launch audit finding (B3): without
     * this, "Übungsdaten löschen" could wipe real finalized invoices and restart numbering at 001
     * at any time, producing duplicate invoice numbers within a year (§ 14 Abs. 4 Nr. 4 UStG) and
     * destroying records that must be kept (§ 147 AO, § 14b UStG, GoBD).
     */
    const val ECHTSTART_FLAG = "echtstart_v1"

    data class Preview(val invoices: Int, val payments: Int, val testCustomers: Int, val offers: Int = 0, val testProducts: Int = 0)
    sealed class Result {
        data class Deleted(val invoices: Int, val testCustomers: Int, val backupFile: String, val testProducts: Int = 0) : Result()
        data class BackupFailed(val message: String) : Result()
        data class Refused(val message: String) : Result()
    }

    fun isTestCustomer(name: String) = name.trim().startsWith("TEST")

    suspend fun preview(app: RechnungApp): Preview {
        val db = app.database
        val invoices = db.invoiceDao().getAll().filter { !it.isImported }
        val payments = invoices.sumOf { db.paymentDao().getForInvoice(it.id).size }
        val customers = db.customerDao().getAll().count { isTestCustomer(it.name) }
        val products = db.productDao().getAll().count { isTestCustomer(it.name) }
        return Preview(invoices.size, payments, customers, db.offerDao().getAll().size, products)
    }

    suspend fun delete(app: RechnungApp): Result {
        // Second guard on the data itself, in case the flag was ever lost (e.g. settings replaced).
        val realFinalized = app.database.invoiceDao().getAll().any { inv ->
            !inv.isImported && inv.invoiceNumber != null &&
                app.database.customerDao().getById(inv.customerId)?.let { !isTestCustomer(it.name) } == true
        }
        if (app.settingsRepository.isMarked(ECHTSTART_FLAG) || realFinalized) {
            return Result.Refused("Nicht mehr möglich: Es wurde bereits eine echte Rechnung abgeschlossen. Das war nur vor der ersten echten Rechnung vorgesehen.")
        }
        val backup = BackupService.run(app, force = true)
        val backupName = when (backup) {
            is BackupService.RunResult.Done -> backup.fileName
            // Target unreachable, but the local copy was written: good enough to go on.
            is BackupService.RunResult.Failed -> if (backup.message.contains("Lokale Kopie")) "lokale Kopie" else return Result.BackupFailed(backup.message)
            BackupService.RunResult.Unchanged -> "unverändert"
        }
        val db = app.database
        var deletedInvoices = 0
        var deletedCustomers = 0
        var deletedProducts = 0
        db.withTransaction {
          // 727: the GoBD triggers forbid deleting issued invoices – practice data before the first real invoice is the
          // one deliberate exception (checked above), so they are lifted for this transaction only.
          de.chc.rechnung.data.GobdGuards.withoutGuards(db.openHelper.writableDatabase) {
            val invoices = db.invoiceDao().getAll().filter { !it.isImported }
            // Stornorechnungen first (nothing references them), then the rest; line items and payments cascade.
            invoices.sortedByDescending { it.isStornoInvoice }.forEach { db.invoiceDao().delete(it); deletedInvoices++ }
            // Offers are written in the app too, so they are practice data like the invoices; they would also block deleting their customer.
            db.offerDao().getAll().forEach { db.offerDao().delete(it) }
            // 736: projects and their time entries are written in the app too – practice data like offers; they would also block deleting their customer.
            db.projectDao().getAll().forEach { db.projectDao().delete(it.id) }
            // 730: recurring invoices set up during practice would keep producing drafts.
            db.recurringInvoiceDao().getAll().forEach { db.recurringInvoiceDao().delete(it) }
            db.customerDao().getAll().filter { isTestCustomer(it.name) }.forEach { c ->
                if (db.invoiceDao().countForCustomer(c.id) == 0 && db.orderDao().countForCustomer(c.id) == 0) { db.customerDao().delete(c); deletedCustomers++ }
            }
            // F6 (0.9.10): practice products. Line items keep their own copy of name/price and
            // reference the product with ON DELETE SET NULL, so remaining orders stay intact.
            db.productDao().getAll().filter { isTestCustomer(it.name) }.forEach { db.productDao().delete(it); deletedProducts++ }
          }
        }
        runCatching { java.io.File(app.filesDir, IssuedArchive.DIR).deleteRecursively() }
        // 0.9.6: practice receipts (supplier starting with "TEST") go too, with their photos.
        // M #36: after the move they live in the Belege app – deleted there first, then here in the mirror.
        de.chc.rechnung.verbund.BelegeMirror.deletePractice(app)
        de.chc.rechnung.belege.BelegeExportSource.deletePracticeReceipts(app) { isTestCustomer(it) }
        app.settingsRepository.resetCounter()
        runCatching { java.io.File(app.cacheDir, "invoices").deleteRecursively() }
        runCatching { deleteSavedPdfs(app) }
        de.chc.rechnung.domain.backup.PcExport.clearCache(app)
        ExportLog.record(app, "Übungsdaten gelöscht", "$deletedInvoices Rechnungen/Entwürfe, $deletedCustomers TEST-Kunden, $deletedProducts TEST-Artikel; Sicherung vorher: $backupName")
        return Result.Deleted(deletedInvoices, deletedCustomers, backupName, deletedProducts)
    }

    /** PDFs this app saved to Downloads (Android 10+: the app only sees its own files there). */
    private fun deleteSavedPdfs(app: RechnungApp) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return
        val resolver = app.contentResolver
        val uri = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val where = "${android.provider.MediaStore.MediaColumns.MIME_TYPE} = ? AND (" +
            listOf("Rechnung_%", "Entwurf_%", "Stornorechnung_%", "Angebot_%", "Angebotsentwurf_%").joinToString(" OR ") { "${android.provider.MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?" } + ")"
        resolver.delete(uri, where, arrayOf("application/pdf", "Rechnung_%", "Entwurf_%", "Stornorechnung_%", "Angebot_%", "Angebotsentwurf_%"))
    }
}
