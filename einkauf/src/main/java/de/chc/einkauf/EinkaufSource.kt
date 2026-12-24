package de.chc.einkauf

import android.content.Context
import de.chc.verbund.KontorClient
import de.chc.verbund.KontorConnection
import de.chc.verbund.PendingRequests
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import de.chc.verbund.KontorEinkaufContract as C
import de.chc.verbund.KontorLagerContract as L

/**
 * Everything the Einkauf screens read and write, all of it in Kontor (M #47: no copy in the module).
 * A read answers null when Kontor does not answer (missing, other key, too old) and reports it
 * ([KontorConnection.reportFailedRead], the app then shows the retry notice); a write answers [C.Answer].
 */
interface EinkaufSource {
    suspend fun suppliers(): List<C.Supplier>?
    suspend fun customersOnly(): List<C.Supplier>?
    suspend fun articles(all: Boolean = false): List<C.Article>?
    suspend fun saveSupplier(s: C.Supplier): C.Answer<C.Supplier>
    suspend fun saveArticle(a: C.ArticleUse): C.Answer<C.Article>
    suspend fun saveSource(s: C.Source): C.Answer<C.Source>
    suspend fun deleteSource(id: Long): C.Answer<Long>
    suspend fun orders(): List<C.Order>?
    suspend fun nextOrderNumber(): C.NextNumber?
    suspend fun saveOrder(o: C.Order): C.Answer<C.Order>
    suspend fun setOrderStatus(c: C.StatusChange): C.Answer<C.Order>
    suspend fun receive(r: C.Receipt): C.Answer<C.Order>
    suspend fun receivedInvoices(): List<C.ReceivedInvoice>?
    suspend fun assignInvoice(a: C.Assignment): C.Answer<C.ReceivedInvoice>
    suspend fun saveSplits(s: C.Splits): C.Answer<C.ReceivedInvoice>
    /** A file opened in this app goes to Kontor's inbox (duplicate check there); never stored here. */
    suspend fun addReceivedFile(uri: android.net.Uri): C.Answer<C.ReceivedInvoice>

    /** The order as PDF in Kontor's document look, copied into this app's cache (shared from there). */
    suspend fun orderPdf(orderId: Long): C.Answer<java.io.File>

    // Lager (Part D)
    suspend fun stock(all: Boolean = false): List<L.Stock>?
    suspend fun movements(productId: Long): List<L.Movement>?
    suspend fun reorderSuggestion(): List<L.ReorderLine>?
    suspend fun setTracked(t: L.Tracking): C.Answer<L.Stock>
    suspend fun correct(c: L.Correction): C.Answer<L.Stock>
}

/** The real one: calls Kontor's Verbund provider (signature permission), off the main thread. */
class KontorEinkaufSource(
    private val context: Context,
    private val send: (String, String, String?, android.os.Bundle) -> android.os.Bundle? = { pkg, method, arg, extras -> Verbund.call(context, pkg, method, arg, extras) },
) : EinkaufSource {
    private suspend fun call(method: String, arg: String? = null): String? = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        runCatching { C.json(Verbund.call(context, pkg, method, arg)) }.getOrNull()
    }
    /** A new record ([id] 0): the same save after a lost answer does not make a second one ([PendingRequests]). */
    private suspend fun save(method: String, id: Long, arg: String): String? = if (id > 0L) call(method, arg) else withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        runCatching { C.json(PendingRequests.send(context, method + arg) { Verbund.call(context, pkg, method, arg, it) }) }.getOrNull()
    }
    /** A read without an answer is said on screen („Noch einmal versuchen“); it never counts as „nothing there“. */
    private fun <T : Any> T?.said(): T? = also { if (it == null) KontorConnection.reportFailedRead() }

    /** A long list in pages ([VerbundPaging]). One page without an answer: no list at all, never a part as if it were all. */
    private suspend fun <T> paged(method: String, rows: Int, decode: (String?) -> List<T>, arg: String? = null): List<T>? = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        runCatching {
            VerbundPaging.inOrder(VerbundPaging.all(rows) { extras ->
                val answer = send(pkg, method, arg, extras)!!
                val json = C.json(answer)!!
                VerbundPaging.sortable(json, decode(json)) to VerbundPaging.next(answer)
            })
        }.getOrNull()
    }

    override suspend fun suppliers() = paged(C.SUPPLIERS, VerbundPaging.ROWS, C::suppliers).said()
    override suspend fun customersOnly() = paged(C.CUSTOMERS_ONLY, VerbundPaging.ROWS, C::suppliers).said()
    override suspend fun articles(all: Boolean) = paged(C.ARTICLES, VerbundPaging.ROWS_WITH_LINES, C::articles, if (all) "all" else null).said()
    override suspend fun saveSupplier(s: C.Supplier) = C.answer(save(C.SAVE_SUPPLIER, s.id, C.supplierJson(s)), C::supplier)
    override suspend fun saveArticle(a: C.ArticleUse) = C.answer(save(C.SAVE_ARTICLE, a.id, C.articleUseJson(a)), C::article)
    override suspend fun saveSource(s: C.Source) = C.answer(save(C.SAVE_SOURCE, s.id, C.sourceJson(s)), C::source)
    override suspend fun deleteSource(id: Long) = C.answer(call(C.DELETE_SOURCE, id.toString()), C::deleted)
    override suspend fun orders() = paged(C.ORDERS, VerbundPaging.ROWS_WITH_LINES, C::orders).said()
    override suspend fun nextOrderNumber() = call(C.NEXT_ORDER_NUMBER).said()?.let(C::nextNumber)
    override suspend fun saveOrder(o: C.Order) = C.answer(save(C.SAVE_ORDER, o.id, C.orderJson(o)), C::order)
    override suspend fun setOrderStatus(c: C.StatusChange) = C.answer(call(C.SET_ORDER_STATUS, C.statusChangeJson(c)), C::order)
    override suspend fun receive(r: C.Receipt) = C.answer(call(C.RECEIVE, C.receiptJson(r)), C::order)
    override suspend fun receivedInvoices() = paged(C.RECEIVED_INVOICES, VerbundPaging.ROWS_WITH_LINES, C::receivedInvoices).said()
    override suspend fun assignInvoice(a: C.Assignment) = C.answer(call(C.ASSIGN_INVOICE, C.assignmentJson(a)), C::receivedInvoice)
    override suspend fun saveSplits(s: C.Splits) = C.answer(call(C.SAVE_SPLITS, C.splitsJson(s)), C::receivedInvoice)
    override suspend fun orderPdf(orderId: Long): C.Answer<java.io.File> = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext C.Answer(null, C.NO_ANSWER)
        val b = Verbund.call(context, pkg, C.ORDER_PDF, orderId.toString()) ?: return@withContext C.Answer(null, C.NO_ANSWER)
        @Suppress("DEPRECATION")
        val pfd = b.getParcelable<android.os.ParcelFileDescriptor>(C.EXTRA_FILE)
            ?: return@withContext C.Answer(null, C.answer<Any>(b.getString(C.KEY_JSON)) { null }.error ?: C.UNCLEAR)
        runCatching {
            val name = (b.getString(C.EXTRA_FILE_NAME) ?: "Bestellung.pdf").replace(Regex("[^A-Za-z0-9ÄÖÜäöüß._-]"), "_")
            val dir = java.io.File(context.cacheDir, "pdf").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val out = java.io.File(dir, name)
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input -> out.outputStream().use { input.copyTo(it) } }
            C.Answer<java.io.File>(out, null)
        }.getOrElse { C.Answer<java.io.File>(null, C.NO_ANSWER) }
    }
    override suspend fun stock(all: Boolean) = paged(L.STOCK, VerbundPaging.ROWS, L::stocks, if (all) "all" else null).said()
    override suspend fun movements(productId: Long) = paged(L.MOVEMENTS, VerbundPaging.ROWS, L::movements, productId.toString()).said()
    override suspend fun reorderSuggestion() = paged(L.REORDER_SUGGESTION, VerbundPaging.ROWS, L::reorder).said()
    override suspend fun setTracked(t: L.Tracking) = C.answer(call(L.SET_TRACKED, L.trackingJson(t)), L::stock)
    override suspend fun correct(c: L.Correction) = C.answer(call(L.CORRECT, L.correctionJson(c)), L::stock)
    override suspend fun addReceivedFile(uri: android.net.Uri): C.Answer<C.ReceivedInvoice> = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext C.Answer(null, C.NO_ANSWER)
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()
        val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
            ?: return@withContext C.Answer(null, "Die Datei ließ sich nicht öffnen.")
        // Kontor's limit (FileLimits.DOCUMENT); said here before the file is read at all.
        if (pfd.statSize > 20L * 1024 * 1024) {
            pfd.close()
            return@withContext C.Answer(null, "Die Datei ist zu groß (mehr als 20 MB). Bitte wählen Sie eine kleinere Datei.")
        }
        val extras = android.os.Bundle().apply { putParcelable(C.EXTRA_FILE, pfd); putString(C.EXTRA_FILE_NAME, name) }
        val what = "${C.ADD_RECEIVED_FILE}|$name|${fileMark(context, uri)}"
        val json = pfd.use { runCatching { C.json(PendingRequests.send(context, what, extras) { Verbund.call(context, pkg, C.ADD_RECEIVED_FILE, null, it) }) }.getOrNull() }
        C.answer(json, C::receivedInvoice)
    }
}

/** Tells received files apart by content: two invoices are often both called "rechnung.xml". Unreadable = never taken for a repeat. */
internal fun fileMark(context: Context, uri: android.net.Uri): String = runCatching {
    context.contentResolver.openInputStream(uri)!!.use { s ->
        val d = java.security.MessageDigest.getInstance("SHA-256")
        val b = ByteArray(64 * 1024)
        while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) }
        d.digest().joinToString("") { "%02x".format(it) }
    }
}.getOrElse { java.util.UUID.randomUUID().toString() }

/** Is Kontor there for us? Drives the calm notice at the top. */
typealias KontorState = de.chc.verbund.KontorConnection.State

fun kontorState(context: Context): KontorState = de.chc.verbund.KontorConnection.check(context)
