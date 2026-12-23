package de.chc.rechnung.domain.backup

import de.chc.rechnung.BuildConfig
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * "Für den PC bereitstellen" (build 720, request from the desktop session 06.12.2026).
 *
 * The file is a normal backup (format 2, same [BackupArchive], encrypted exactly like a backup:
 * with the backup password if one is set, otherwise a plain .zip) plus extra entries:
 *  - `pc/index.json`: pcExportVersion [VERSION], createdAt, deviceLabel, seriesCode, appVersion,
 *    dbVersion and `documents[{type, id, number, file, sha256, zugferd?, level?}]`;
 *  - `pc/pdf/<type-lowercase>-<id>.pdf`: the finished PDF of every finalised invoice and
 *    Stornorechnung (the ZUGFeRD file as the tablet shares it), finished offer, delivery note and
 *    reminder letter. No drafts, no imported old invoices.
 * A restore ignores `pc/` ([BackupArchive.read] only knows its own entries).
 *
 * The tablet re-renders PDFs from the frozen snapshots, so two renders carry the same content but
 * different bytes (timestamps). The first rendering of each document is therefore cached in
 * [CACHE_DIR] (outside every backup, cleared on restore and when practice data is deleted), so a
 * document keeps one hash across PC exports and later exports only render new documents.
 */
object PcExport {
    const val VERSION = 1
    const val CACHE_DIR = "pc_pdf_cache"
    const val ENTRY_INDEX = "pc/index.json"
    const val PDF_PREFIX = "pc/pdf/"
    const val FILE_PREFIX = "Kontor_fuer_PC_"

    enum class DocType { INVOICE, STORNO, OFFER, DELIVERY_NOTE, REMINDER }

    /** One document to put into the file. [key] identifies the rendered content for the cache. */
    data class DocRef(val type: DocType, val id: Long, val number: String, val level: Int? = null) {
        val file: String get() = "${type.name.lowercase()}-$id.pdf"
        val key: String get() = number + (level?.let { "#$it" } ?: "")
    }

    data class Rendered(val bytes: ByteArray, val zugferd: Boolean = false)

    /** Renders one document; null = could not be rendered (left out of the file). Injected so tests need no PdfDocument. */
    fun interface Renderer { suspend fun render(app: RechnungApp, doc: DocRef): Rendered? }

    data class Result(val file: File, val documents: Int, val missing: List<String>)

    private val nameFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")
    private val isoSeconds = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

    fun fileName(encrypted: Boolean, now: LocalDateTime = LocalDateTime.now()): String =
        FILE_PREFIX + now.format(nameFmt) + if (encrypted) ".rabk" else ".zip"

    fun deviceLabel(seriesCode: String): String = if (seriesCode.isBlank()) "Hauptgerät" else "Zweitgerät $seriesCode"

    fun clearCache(app: RechnungApp) { runCatching { File(app.filesDir, CACHE_DIR).deleteRecursively() } }

    /** Every finished document, in a stable order. */
    suspend fun documents(app: RechnungApp): List<DocRef> {
        val db = app.database
        val invoices = db.invoiceDao().getAll().filter { it.status != InvoiceStatus.DRAFT && !it.isImported && it.invoiceNumber != null }
        val byId = invoices.associateBy { it.id }
        val out = mutableListOf<DocRef>()
        invoices.sortedBy { it.id }.forEach { out += DocRef(if (it.isStornoInvoice) DocType.STORNO else DocType.INVOICE, it.id, it.invoiceNumber!!) }
        db.offerDao().getAll().filter { !it.isDraft }.sortedBy { it.id }.forEach { out += DocRef(DocType.OFFER, it.id, it.offerNumber!!) }
        db.orderDao().observeAll().first().filter { it.deliveryNoteNumber != null }.sortedBy { it.id }
            .forEach { out += DocRef(DocType.DELIVERY_NOTE, it.id, it.deliveryNoteNumber!!) }
        db.reminderDao().getAll().sortedBy { it.id }.forEach { r ->
            val inv = byId[r.invoiceId] ?: return@forEach
            out += DocRef(DocType.REMINDER, r.id, inv.invoiceNumber!!, r.level)
        }
        return out
    }

    /** Builds the file in the cache dir (for sharing). [password] as for a backup: null/empty = plain .zip. */
    suspend fun create(app: RechnungApp, password: String?, renderer: Renderer = AppRenderer, now: LocalDateTime = LocalDateTime.now()): Result =
        withContext(Dispatchers.IO) {
            BackupService.collect(app).use { contents ->
            val (extra, count, missing) = pcEntries(app, contents, renderer, now)
            val encrypted = !password.isNullOrEmpty()
            val name = fileName(encrypted, now)
            val file = de.chc.rechnung.ui.ShareHelper.cacheFile(app, name).also { BackupService.writeChecked(contents, it, password, extra) }
            de.chc.rechnung.domain.ExportLog.record(app, "Für den PC bereitgestellt", "$name, $count Dokumente" + if (missing.isEmpty()) "" else ", nicht erzeugt: ${missing.joinToString()}")
            Result(file, count, missing)
            }
        }

    /** The `pc/…` entries: index plus PDFs. Public for the tests and the fixture generator. */
    suspend fun pcEntries(app: RechnungApp, contents: BackupContents, renderer: Renderer, now: LocalDateTime = LocalDateTime.now()): Triple<Map<String, BackupBlob>, Int, List<String>> {
        val settings = app.settingsRepository.settingsFlow.first()
        val entries = linkedMapOf<String, BackupBlob>()
        val docs = JSONArray()
        val missing = mutableListOf<String>()
        for (d in documents(app)) {
            val r = cached(app, d) ?: renderer.render(app, d)?.also { store(app, d, it) }
            if (r == null) { missing += d.number; continue }
            // From the cache on disk; only if it could not be stored there, from memory.
            entries[PDF_PREFIX + d.file] = cacheFile(app, d).takeIf { it.length() == r.bytes.size.toLong() }?.let { FileBlob(it) } ?: MemoryBlob(r.bytes)
            docs.put(JSONObject().apply {
                put("type", d.type.name); put("id", d.id); put("number", d.number); put("file", PDF_PREFIX + d.file); put("sha256", sha256(r.bytes))
                if (d.type == DocType.INVOICE || d.type == DocType.STORNO) put("zugferd", r.zugferd)
                d.level?.let { put("level", it) }
            })
        }
        val index = JSONObject().apply {
            put("pcExportVersion", VERSION)
            put("createdAt", now.format(isoSeconds))
            put("deviceLabel", deviceLabel(settings.numberSeriesCode))
            put("seriesCode", settings.numberSeriesCode)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("dbVersion", contents.manifest.dbVersion)
            put("documents", docs)
        }
        val all = linkedMapOf<String, BackupBlob>(ENTRY_INDEX to MemoryBlob(index.toString(2).toByteArray()))
        all.putAll(entries)
        return Triple(all, docs.length(), missing)
    }

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    // ------------------------------------------------------------- cache

    private fun cacheFile(app: RechnungApp, d: DocRef) = File(File(app.filesDir, CACHE_DIR), d.file)
    private fun metaFile(app: RechnungApp, d: DocRef) = File(File(app.filesDir, CACHE_DIR), d.file + ".json")

    private fun cached(app: RechnungApp, d: DocRef): Rendered? = runCatching {
        val pdf = cacheFile(app, d); val meta = metaFile(app, d)
        if (!pdf.isFile || !meta.isFile) return null
        val m = JSONObject(meta.readText())
        // Only valid for the same document (number, level) — anything else is rendered again.
        if (m.optString("key") != d.key) return null
        Rendered(pdf.readBytes(), m.optBoolean("zugferd"))
    }.getOrNull()

    private fun store(app: RechnungApp, d: DocRef, r: Rendered) {
        runCatching {
            cacheFile(app, d).apply { parentFile?.mkdirs(); writeBytes(r.bytes) }
            metaFile(app, d).writeText(JSONObject().put("key", d.key).put("zugferd", r.zugferd).toString())
        }
    }

    // ------------------------------------------------------------- real rendering

    /** The renderers the app uses everywhere else (needs android.graphics.pdf — not available in unit tests). */
    val AppRenderer = Renderer { app, d ->
        runCatching {
            when (d.type) {
                DocType.INVOICE, DocType.STORNO -> de.chc.rechnung.einvoice.EInvoiceExport.pdfFor(app, d.id)?.let { Rendered(it.bytes, it.isEInvoice) }
                DocType.OFFER -> de.chc.rechnung.print.OfferRenderDataLoader.load(app, d.id)?.let { Rendered(bytes(de.chc.rechnung.print.OfferPdfRenderer.render(it))) }
                // The order already has its number here, so load() does not assign a new one.
                DocType.DELIVERY_NOTE -> de.chc.rechnung.print.DeliveryNotePdfRenderer.load(app, d.id)?.let { Rendered(bytes(de.chc.rechnung.print.DeliveryNotePdfRenderer.render(it))) }
                DocType.REMINDER -> app.database.reminderDao().getById(d.id)?.let { Rendered(bytes(de.chc.rechnung.print.ReminderPdfRenderer.render(app, it))) }
            }
        }.getOrNull()
    }

    private fun bytes(doc: android.graphics.pdf.PdfDocument): ByteArray =
        try { ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray() } finally { doc.close() }
}
