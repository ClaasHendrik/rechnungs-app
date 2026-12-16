package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.Product

/**
 * Duplicating a product never creates a new matrix cell (spec §4.2, F3): if
 * the source currently matches any [de.chc.rechnung.data.PriceMatrixGroup]'s
 * row/column/tab combination, the copy drops exactly that group's axis
 * categories from its attribute values, so it becomes an ordinary "Weitere
 * Position" instead — any other attribute values (e.g. a free-text
 * Stücklänge that isn't part of a matrix group) are kept as-is.
 */
object ProductDuplication {
    suspend fun freeStandingAttributeValues(db: AppDatabase, product: Product): Map<Long, AttributeValue> {
        var values = AttributeJson.decode(product.attributeValuesJson)
        for (group in db.priceMatrixGroupDao().getAll()) {
            val axes = PriceMatrix.axesFor(db, group) ?: continue
            if (PriceMatrix.keyOf(product, axes) != null) {
                val axisCategoryIds = axes.axes.map { it.category.id }.toSet()
                values = values.filterKeys { it !in axisCategoryIds }
            }
        }
        return values
    }
}
