package de.chc.rechnung.verbund

import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.ContactRole
import de.chc.verbund.VerbundPaging
import org.json.JSONObject
import de.chc.verbund.KontorEinkaufContract as C

/**
 * The long Einkauf lists in pages ([VerbundPaging]); queries and row mapping as in [KontorEinkaufHandlers]. Orders and
 * received invoices are not shown in id order, so their rows carry [VerbundPaging.KEY_SORT] (Kontor's order: highest first).
 * Articles are sorted by name and only a few hundred: built as before and cut into pages ([VerbundPaging.pageOf]).
 */
internal object KontorEinkaufPages {
    /** Null for every other call, which is answered in full. */
    suspend fun page(app: RechnungApp, method: String, arg: String?, p: VerbundPaging.Request): Bundle? {
        val db = app.database
        val h = KontorEinkaufHandlers
        if (method == C.ARTICLES) {
            val sources = db.einkaufDao().allSources().groupBy { it.productId }
            val all = db.productDao().getAll()
            return VerbundPaging.pageOf(p, if (arg == "all") all else all.filter { it.productUse.isBought }, { it.id },
                { JSONObject(C.articleJson(h.article(it, sources[it.id].orEmpty()))) })
        }
        if (arg != null) return null
        val pages = db.verbundPageDao()
        return when (method) {
            C.SUPPLIERS -> {
                val details = db.einkaufDao().allSupplierDetails().associateBy { it.contactId }
                val suppliers = ContactRole.entries.filter { it.isSupplier }
                VerbundPaging.page(p, pages.customers(suppliers, p.after, p.limit + 1), { it.id },
                    { JSONObject(C.supplierJson(h.supplier(it, details[it.id]))) })
            }
            C.CUSTOMERS_ONLY -> VerbundPaging.page(p, pages.savedCustomers(ContactRole.KUNDE, p.after, p.limit + 1), { it.id },
                { JSONObject(C.supplierJson(h.supplier(it, null))) })
            C.ORDERS -> VerbundPaging.page(p, pages.purchaseOrders(p.after, p.limit + 1), { it.id },
                { JSONObject(C.orderJson(h.order(app, it))).put(VerbundPaging.KEY_SORT, it.year * 1_000_000L + it.seq) })
            C.RECEIVED_INVOICES -> VerbundPaging.page(p, pages.receivedInvoices(p.after, p.limit + 1), { it.id },
                { JSONObject(C.receivedInvoiceJson(h.received(app, it))).put(VerbundPaging.KEY_SORT, it.receivedAt) })
            else -> null
        }
    }
}
