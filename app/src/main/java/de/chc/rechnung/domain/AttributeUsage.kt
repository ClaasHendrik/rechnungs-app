package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.PriceMatrixGroup
import kotlinx.coroutines.flow.first

/**
 * Bug fix (found answering the KAL team's questionnaire, 23.11.2026): a product's or invoice
 * line's attribute value is a reference by category/option id inside a JSON blob
 * ([de.chc.rechnung.data.AttributeJson]), not a real foreign key — so deleting a category or
 * option it points at used to silently orphan it (the value just stopped showing, with no
 * warning before or after). This checks real usage first, so the UI can warn properly instead.
 */
object AttributeUsage {
    data class Counts(val products: Int, val invoiceLines: Int) {
        val total: Int get() = products + invoiceLines
    }

    /** Price-matrix groups that would refuse to let [categoryId] be deleted (ON DELETE RESTRICT). */
    fun groupsUsing(groups: List<PriceMatrixGroup>, categoryId: Long): List<PriceMatrixGroup> =
        groups.filter { it.axis0CategoryId == categoryId || it.axis1CategoryId == categoryId || it.axis2CategoryId == categoryId }

    suspend fun forCategory(db: AppDatabase, categoryId: Long): Counts {
        val products = db.productDao().observeAll().first().count { categoryId in AttributeJson.decode(it.attributeValuesJson).keys }
        val lines = db.invoiceLineItemDao().getAll().count { categoryId in AttributeJson.decode(it.attributeValuesJson).keys }
        return Counts(products, lines)
    }

    suspend fun forOption(db: AppDatabase, categoryId: Long, optionId: Long): Counts {
        fun matches(json: String): Boolean {
            val value = AttributeJson.decode(json)[categoryId]
            return value is AttributeValue.SelectOption && value.optionId == optionId
        }
        val products = db.productDao().observeAll().first().count { matches(it.attributeValuesJson) }
        val lines = db.invoiceLineItemDao().getAll().count { matches(it.attributeValuesJson) }
        return Counts(products, lines)
    }
}
