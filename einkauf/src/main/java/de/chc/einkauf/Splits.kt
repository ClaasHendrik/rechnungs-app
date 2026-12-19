package de.chc.einkauf

import de.chc.verbund.KontorEinkaufContract as C

/**
 * Part E, per-line suggestion for a supplier invoice: „Ware/Material“ or „Betriebsausgabe“.
 * - Supplier not in Einkauf: never asked; everything „Betriebsausgabe“ (the user may still take it over by hand).
 * - A line is goods when it names one of this supplier's articles (its article number, or the article's name),
 *   or matches a line of the order the invoice is assigned to (article number or text). Then it carries that order.
 * - Otherwise „Betriebsausgabe“ (e.g. the coffee on a builders'-merchant invoice). Only a suggestion: one tap changes it.
 * An invoice without single lines is decided as a whole: line index 0.
 */
object Splits {
    const val WARE = "WARE"
    const val BETRIEBSAUSGABE = "BETRIEBSAUSGABE"

    fun isKnownSupplier(inv: C.ReceivedInvoice, suppliers: List<C.Supplier>) = inv.supplierId != null && suppliers.any { it.id == inv.supplierId }

    /** Line indexes to decide: the invoice's lines, or one whole-invoice entry (0) when it has none. */
    fun indexes(inv: C.ReceivedInvoice): List<Int> = if (inv.lines.isEmpty()) listOf(0) else inv.lines.map { it.index }

    fun suggest(inv: C.ReceivedInvoice, suppliers: List<C.Supplier>, articles: List<C.Article>, orders: List<C.Order>): Map<Int, C.Split> {
        if (!isKnownSupplier(inv, suppliers)) return indexes(inv).associateWith { C.Split(it, BETRIEBSAUSGABE, null, suggested = true) }
        val order = orders.firstOrNull { it.id == inv.purchaseOrderId }
        val mine = articles.mapNotNull { a -> a.sources.firstOrNull { it.supplierId == inv.supplierId }?.let { a to it } }
        fun norm(s: String) = s.lowercase().replace(Regex("\\s+"), " ").trim()
        fun goods(text: String): Boolean {
            val t = norm(text)
            if (t.isEmpty()) return false
            return mine.any { (a, src) -> (src.supplierItemNumber.isNotBlank() && t.contains(norm(src.supplierItemNumber))) || t.contains(norm(a.name)) || (t.length >= 4 && norm(a.name).contains(t)) } ||
                order?.lines.orEmpty().any { l -> (l.supplierItemNumber.isNotBlank() && t.contains(norm(l.supplierItemNumber))) || t.contains(norm(l.description)) || (t.length >= 4 && norm(l.description).contains(t)) }
        }
        if (inv.lines.isEmpty()) return mapOf(0 to C.Split(0, if (order != null) WARE else BETRIEBSAUSGABE, order?.id, suggested = true))
        return inv.lines.associate { l ->
            val ware = goods(l.description)
            l.index to C.Split(l.index, if (ware) WARE else BETRIEBSAUSGABE, if (ware) order?.id else null, suggested = true)
        }
    }

    /** Is everything decided (a split for every line)? */
    fun done(inv: C.ReceivedInvoice) = indexes(inv).all { i -> inv.splits.any { it.lineIndex == i } }
}
