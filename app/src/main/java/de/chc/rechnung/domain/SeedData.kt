package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.CategoryValueType

/**
 * One-tap example data for a firewood (Brennholz) business, offered from the
 * empty state of the Categories screen — entirely optional, everything it
 * creates is just normal, freely editable/deletable rows. Meant to give a
 * concrete starting point rather than an empty form, not to be the "correct"
 * set of categories for every business.
 */
suspend fun seedFirewoodCategories(db: AppDatabase, withDeliveryOption: Boolean = false) {
    val dao = db.attributeCategoryDao()
    val optionDao = db.attributeOptionDao()

    suspend fun addSelectCategory(name: String, options: List<String>, sortOrder: Int) {
        val categoryId = dao.upsert(AttributeCategory(name = name, valueType = CategoryValueType.SINGLE_SELECT, sortOrder = sortOrder))
        options.forEachIndexed { index, label ->
            optionDao.upsert(AttributeOption(categoryId = categoryId, label = label, sortOrder = index))
        }
    }

    addSelectCategory("Holzart", listOf("Buche", "Eiche", "Birke", "Esche", "Fichte/Kiefer"), sortOrder = 0)
    addSelectCategory("Trocknungsgrad", listOf("ofenfertig (trocken)", "lagernd (anhin)", "frisch (grün)"), sortOrder = 1)
    // 0.7.1: delivery is priced as its own line by distance (Lieferzonen); only old test setups still use the axis.
    if (withDeliveryOption) addSelectCategory("Lieferart", listOf("Abholung", "Lieferung"), sortOrder = 2)
    dao.upsert(AttributeCategory(name = "Stücklänge", valueType = CategoryValueType.NUMBER, unit = "cm", sortOrder = 3))
}
