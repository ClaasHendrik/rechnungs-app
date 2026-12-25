package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.UnitEntity
import kotlinx.coroutines.flow.first

/**
 * The three fixed-name catalogs the "Basisdaten" area manages (Holzarten,
 * Qualitäten, Lieferoptionen) are just ordinary [AttributeCategory] rows
 * under the hood — same mechanism as any other user-defined category — kept
 * findable by a well-known name rather than a hard-coded ID, since a Room
 * seed migration for three specific rows would be more ceremony than it's
 * worth for three strings. [ensureCategory] finds-or-creates the category by
 * name the first time its screen is opened.
 */
object CatalogCategories {
    const val WOOD_TYPE = "Holzart"
    const val QUALITY = "Qualität"
    const val DELIVERY_OPTION = "Lieferart"

    /**
     * Other names an existing category may already have for the same axis —
     * e.g. the optional Brennholz example data (see [seedFirewoodCategories])
     * creates "Trocknungsgrad", which *is* the quality axis for firewood. Matching
     * these avoids a second, competing "Qualität" category appearing next to it.
     */
    private val aliases = mapOf(
        WOOD_TYPE to listOf("Holzart", "Holzarten"),
        QUALITY to listOf("Qualität", "Qualitäten", "Trocknungsgrad"),
        DELIVERY_OPTION to listOf("Lieferart", "Lieferoption", "Lieferoptionen")
    )

    fun find(categories: List<AttributeCategory>, name: String): AttributeCategory? {
        val names = aliases[name] ?: listOf(name)
        // Respect alias order: an exact primary-name match wins over an alias.
        for (n in names) categories.find { it.name.trim().equals(n, ignoreCase = true) }?.let { return it }
        return null
    }

    suspend fun ensureCategory(db: AppDatabase, name: String): AttributeCategory {
        find(db.attributeCategoryDao().getAll(), name)?.let { return it }
        val order = db.attributeCategoryDao().nextSortOrder()
        val id = db.attributeCategoryDao().upsert(
            AttributeCategory(name = name, valueType = CategoryValueType.SINGLE_SELECT, sortOrder = order)
        )
        return AttributeCategory(id = id, name = name, valueType = CategoryValueType.SINGLE_SELECT, sortOrder = order)
    }
}

/**
 * Keeps the price list (normal [Product] rows on the "Produkte" screen) in
 * step with a [PriceMatrixGroup]'s 1–3 axis categories automatically: one
 * entry per combination of their options, matched by the option IDs stored
 * in the product's attributes — not by name — so renaming "Buche" renames
 * its entries instead of creating new ones.
 *
 * - A new option creates its missing combinations (price 0,00 € until set).
 * - A renamed option renames the matching entries; prices are kept.
 * - A deleted option deletes its entries. Invoices that used them are not
 *   affected: every invoice line keeps its own copy of description and price
 *   (the line's link to the product is simply cleared).
 * Products that don't carry all of a group's axis values are "Weitere
 * Positionen" (or belong to a different group) and are never touched.
 *
 * Generic over 1–3 [AttributeCategory] axes (0.7, F1) — any number of named
 * [PriceMatrixGroup]s can exist side by side; nothing here is hard-coded to
 * Holzart/Qualität/Lieferart any more (see [PriceMatrixGroups]).
 */
object PriceMatrix {

    data class Axis(val category: AttributeCategory, val options: List<AttributeOption>)

    data class Axes(val group: PriceMatrixGroup, val unit: UnitEntity, val axes: List<Axis>) {
        val combinations get() = axes.fold(1) { acc, a -> acc * a.options.size }
    }

    /** One option id per axis, in axis order. */
    data class Key(val optionIds: List<Long>)

    /** Null if the group's unit or any of its axis categories no longer exists. */
    suspend fun axesFor(db: AppDatabase, group: PriceMatrixGroup): Axes? {
        val unit = db.unitDao().getById(group.unitId) ?: return null
        val categoryIds = listOfNotNull(group.axis0CategoryId, group.axis1CategoryId, group.axis2CategoryId)
        val axes = categoryIds.map { id ->
            val category = db.attributeCategoryDao().getById(id) ?: return null
            Axis(category, db.attributeOptionDao().getForCategory(category.id))
        }
        return Axes(group, unit, axes)
    }

    /** The matrix cell a product belongs to under [axes], or null for a "Weitere Position". */
    fun keyOf(product: Product, axes: Axes): Key? {
        val values = AttributeJson.decode(product.attributeValuesJson)
        val ids = axes.axes.map { axis -> (values[axis.category.id] as? AttributeValue.SelectOption)?.optionId ?: return null }
        return Key(ids)
    }

    fun nameFor(options: List<AttributeOption>) = options.joinToString(" · ") { it.label }

    data class SyncResult(val created: Int, val renamed: Int, val removed: Int)

    /**
     * One transaction and no lock of its own: a caller that already writes (a new table, a package) would wait for the
     * lock while its holder waits to write, forever. The table is read again here: one deleted meanwhile gets no entries.
     */
    suspend fun sync(db: AppDatabase, table: PriceMatrixGroup): SyncResult = db.withTransaction {
        val group = db.priceMatrixGroupDao().getById(table.id) ?: return@withTransaction SyncResult(0, 0, 0)
        val axes = axesFor(db, group) ?: return@withTransaction SyncResult(0, 0, 0)
        val products = db.productDao().observeAll().first()
        val byKey = LinkedHashMap<Key, MutableList<Product>>()
        for (p in products) keyOf(p, axes)?.let { byKey.getOrPut(it) { mutableListOf() }.add(p) }

        var created = 0; var renamed = 0; var removed = 0
        val valid = HashSet<Key>()

        suspend fun combine(axisIndex: Int, chosen: List<AttributeOption>) {
            if (axisIndex == axes.axes.size) {
                val key = Key(chosen.map { it.id })
                valid += key
                val name = nameFor(chosen)
                val existing = byKey[key]?.firstOrNull()
                if (existing == null) {
                    val values = axes.axes.mapIndexed { i, axis -> axis.category.id to (AttributeValue.SelectOption(chosen[i].id) as AttributeValue) }.toMap()
                    db.productDao().upsert(
                        Product(
                            name = name, unit = axes.unit.label, unitId = axes.unit.id,
                            defaultUnitPriceNet = 0.0, defaultTaxRate = group.defaultTaxRate,
                            attributeValuesJson = AttributeJson.encode(values)
                        )
                    )
                    created++
                } else if (existing.name != name) {
                    db.productDao().upsert(existing.copy(name = name))
                    renamed++
                }
                return
            }
            for (option in axes.axes[axisIndex].options) combine(axisIndex + 1, chosen + option)
        }
        combine(0, emptyList())

        for ((key, list) in byKey) {
            if (key !in valid) list.forEach { db.productDao().delete(it); removed++ }
        }
        SyncResult(created, renamed, removed)
    }

    /** Runs [sync] for every [PriceMatrixGroup] that currently exists. */
    suspend fun syncAll(db: AppDatabase): List<SyncResult> =
        db.priceMatrixGroupDao().getAll().map { sync(db, it) }
}
