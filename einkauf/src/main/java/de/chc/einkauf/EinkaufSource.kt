package de.chc.einkauf

import android.content.Context
import de.chc.verbund.KontorClient
import de.chc.verbund.Verbund
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import de.chc.verbund.KontorEinkaufContract as C

/**
 * Everything the Einkauf screens read and write, all of it in Kontor (M #47: no copy in the module).
 * A read answers null when Kontor does not answer (missing, other key, too old); a write answers [C.Answer].
 */
interface EinkaufSource {
    suspend fun suppliers(): List<C.Supplier>?
    suspend fun customersOnly(): List<C.Supplier>?
    suspend fun articles(all: Boolean = false): List<C.Article>?
    suspend fun saveSupplier(s: C.Supplier): C.Answer<C.Supplier>
    suspend fun saveArticle(a: C.ArticleUse): C.Answer<C.Article>
    suspend fun saveSource(s: C.Source): C.Answer<C.Source>
    suspend fun deleteSource(id: Long): C.Answer<Long>
}

/** The real one: calls Kontor's Verbund provider (signature permission), off the main thread. */
class KontorEinkaufSource(private val context: Context) : EinkaufSource {
    private suspend fun call(method: String, arg: String? = null): String? = withContext(Dispatchers.IO) {
        val pkg = KontorClient.kontorPackage(context) ?: return@withContext null
        runCatching { C.json(Verbund.call(context, pkg, method, arg)) }.getOrNull()
    }
    private suspend fun <T> read(method: String, arg: String? = null, decode: (String?) -> List<T>): List<T>? =
        call(method, arg)?.let(decode)

    override suspend fun suppliers() = read(C.SUPPLIERS, decode = C::suppliers)
    override suspend fun customersOnly() = read(C.CUSTOMERS_ONLY, decode = C::suppliers)
    override suspend fun articles(all: Boolean) = read(C.ARTICLES, if (all) "all" else null, C::articles)
    override suspend fun saveSupplier(s: C.Supplier) = C.answer(call(C.SAVE_SUPPLIER, C.supplierJson(s)), C::supplier)
    override suspend fun saveArticle(a: C.ArticleUse) = C.answer(call(C.SAVE_ARTICLE, C.articleUseJson(a)), C::article)
    override suspend fun saveSource(s: C.Source) = C.answer(call(C.SAVE_SOURCE, C.sourceJson(s)), C::source)
    override suspend fun deleteSource(id: Long) = C.answer(call(C.DELETE_SOURCE, id.toString()), C::deleted)
}

/** Is Kontor there for us? Drives the calm notice at the top. */
enum class KontorState { CONNECTED, MISSING, OTHER_KEY }

fun kontorState(context: Context): KontorState = when {
    KontorClient.kontorPackage(context) != null -> KontorState.CONNECTED
    Verbund.KONTOR_PACKAGES.any { Verbund.isInstalled(context, it) } -> KontorState.OTHER_KEY
    else -> KontorState.MISSING
}
