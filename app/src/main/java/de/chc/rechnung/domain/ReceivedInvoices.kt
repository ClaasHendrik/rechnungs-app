package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.einvoice.EInvoiceReader
import kotlinx.coroutines.flow.first
import java.io.File
import java.time.LocalDate

/**
 * Received e-invoices (0.9.1). Since 01.01.2025 every German business must be able to *receive*
 * e-invoices from other businesses — including Kleinunternehmer. This keeps the original file
 * unchanged in `filesDir/received/` (GoBD: the e-invoice itself is the original, a printout is not)
 * and lets the user read it in plain German.
 */
object ReceivedInvoices {
    const val DIR = "received"
    /** § 147 AO: invoices are kept for 8 years (since 2025), counted from the end of the year. */
    const val RETENTION_YEARS = 8L

    sealed interface AddResult {
        data class Added(val id: Long, val invoice: EInvoiceReader.Invoice) : AddResult
        data class Duplicate(val existingId: Long) : AddResult
        data class NotAnEInvoice(val reason: String) : AddResult
    }

    /**
     * 761 (A5): the seller's VAT-ID, else the tax number, without spaces/dots/slashes and in capitals – so
     * "DE 123 456 789" and "de123456789" are the same seller. "" when the invoice names neither.
     */
    fun taxKey(vatId: String, taxNumber: String): String =
        (vatId.ifBlank { taxNumber }).uppercase().filter { it.isLetterOrDigit() }

    /**
     * 761 (A5): the same received invoice = same invoice number from the same seller. The seller is recognised by
     * VAT-ID / tax number when both invoices carry one, else by name (as before; older rows have no tax id stored).
     */
    fun sameInvoice(existing: ReceivedInvoice, sellerName: String, taxKey: String, number: String): Boolean {
        if (existing.number.trim() != number.trim()) return false
        return if (existing.sellerTaxId.isNotBlank() && taxKey.isNotBlank()) existing.sellerTaxId == taxKey
        else existing.sellerName.trim().equals(sellerName.trim(), ignoreCase = true)
    }

    fun dir(app: RechnungApp): File = File(app.filesDir, DIR).apply { mkdirs() }
    fun file(app: RechnungApp, r: ReceivedInvoice): File = File(dir(app), r.storedName)

    suspend fun add(app: RechnungApp, bytes: ByteArray, originalName: String, now: Long = System.currentTimeMillis()): AddResult {
        val inv = try { EInvoiceReader.read(bytes) } catch (e: EInvoiceReader.NotAnEInvoice) {
            return AddResult.NotAnEInvoice(e.message.orEmpty())
        } catch (e: Exception) {
            return AddResult.NotAnEInvoice("Die Datei konnte nicht gelesen werden.")
        }
        val dao = app.database.receivedInvoiceDao()
        val taxKey = taxKey(inv.seller.vatId, inv.seller.taxNumber)
        dao.getAll().firstOrNull { sameInvoice(it, inv.seller.name, taxKey, inv.number) }
            ?.let { return AddResult.Duplicate(it.id) }
        val ext = if (inv.sourceKind.startsWith("PDF")) "pdf" else "xml"
        val stored = "${now}_" + safe(inv.number.ifBlank { "rechnung" }) + ".$ext"
        File(dir(app), stored).writeBytes(bytes)
        val row = ReceivedInvoice(
            storedName = stored, originalName = originalName.ifBlank { stored }, receivedAt = now,
            sellerName = inv.seller.name, number = inv.number, issueDate = inv.issueDate, dueDate = inv.dueDate,
            grandTotal = (inv.duePayable ?: inv.grandTotal)?.toDouble(), currency = inv.currency, syntax = inv.syntax,
            sourceKind = if (ext == "pdf") "PDF" else "XML", isCreditNote = inv.isCreditNote, sellerTaxId = taxKey
        )
        val id = dao.upsert(row)
        ExportLog.record(app, "E-Rechnung empfangen", "${inv.seller.name}, Nr. ${inv.number}, Datei ${originalName.ifBlank { stored }}", bytes)
        return AddResult.Added(id, inv)
    }

    /** Parses the stored original again (nothing but the file is the source of truth). */
    fun read(app: RechnungApp, r: ReceivedInvoice): EInvoiceReader.Invoice = EInvoiceReader.read(file(app, r).readBytes())

    /** 722: plausibility findings (warnings only) – against the own business data under Optionen → Betrieb. */
    suspend fun findings(app: RechnungApp, inv: EInvoiceReader.Invoice): List<de.chc.rechnung.einvoice.EInvoicePlausibility.Finding> {
        PostalDirectory.init(app)
        val own = runCatching { app.settingsRepository.settingsFlow.first() }.getOrNull()
        return de.chc.rechnung.einvoice.EInvoicePlausibility.check(inv, own)
    }

    /** 722: the print view ("Lesefassung") as PDF bytes, or null when the original cannot be read. */
    suspend fun printView(app: RechnungApp, r: ReceivedInvoice): ByteArray? = runCatching {
        val inv = read(app, r)
        de.chc.rechnung.print.ReceivedInvoicePdfRenderer.renderBytes(inv, r.originalName, findings(app, inv))
    }.getOrNull()

    /** Last day of the retention period: 31.12. of (year of the invoice + 8). */
    fun keepUntil(r: ReceivedInvoice): LocalDate {
        val base = r.issueDate ?: LocalDate.ofEpochDay(r.receivedAt / 86_400_000L)
        return LocalDate.of(base.year, 12, 31).plusYears(RETENTION_YEARS)
    }

    suspend fun delete(app: RechnungApp, r: ReceivedInvoice) {
        ExportLog.record(app, "Empfangene E-Rechnung gelöscht", "${r.sellerName}, Nr. ${r.number}", file(app, r))
        file(app, r).delete()
        app.database.receivedInvoiceDao().delete(r.id)
    }

    suspend fun setPaid(app: RechnungApp, r: ReceivedInvoice, paid: Boolean) {
        app.database.receivedInvoiceDao().upsert(r.copy(paid = paid))
    }

    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40)
}
