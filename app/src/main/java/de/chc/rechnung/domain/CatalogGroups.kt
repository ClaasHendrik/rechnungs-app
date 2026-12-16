package de.chc.rechnung.domain

import de.chc.rechnung.data.Product

/** 0.9.10 (F2): helpers for the product "Warengruppe" ([Product.catalogGroup]). */
object CatalogGroups {
    /** Offered in the product editor even before any product uses them. */
    val PRESETS = listOf("Lieferung", "Dienstleistung")

    /** Groups in use (most used first), then the presets not yet in use. Case-insensitive unique. */
    fun suggestions(products: List<Product>): List<String> {
        val used = inUse(products)
        return used + PRESETS.filter { p -> used.none { it.equals(p, ignoreCase = true) } }
    }

    fun inUse(products: List<Product>): List<String> =
        products.map { it.catalogGroup.trim() }.filter { it.isNotEmpty() }
            .groupBy { it.lowercase() }.values
            .sortedWith(compareByDescending<List<String>> { it.size }.thenBy { it.first().lowercase() })
            .map { it.first() }

    /** List sections: named groups alphabetically, then products without a group (key ""). */
    fun sections(products: List<Product>): List<Pair<String, List<Product>>> {
        val byKey = products.groupBy { it.catalogGroup.trim().lowercase() }
        val named = byKey.filterKeys { it.isNotEmpty() }.entries.sortedBy { it.key }
            .map { (_, list) -> list.first().catalogGroup.trim() to list }
        val none = byKey[""].orEmpty()
        return named + (if (none.isNotEmpty()) listOf("" to none) else emptyList())
    }
}
