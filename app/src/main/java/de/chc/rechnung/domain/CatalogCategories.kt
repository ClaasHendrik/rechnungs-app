package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
 * step with the three catalogs automatically: one entry per combination of
 * Holzart × Qualität × Lieferart, matched by the option IDs stored in the
 * product's attributes — not by name — so renaming "Buche" renames its
 * entries instead of creating new ones.
 *
 * - A new option creates its missing combinations (price 0,00 € until set).
 * - A renamed option renames the matching entries; prices are kept.
 * - A deleted option deletes its entries. Invoices that used them are not
 *   affected: every invoice line keeps its own copy of description and price
 *   (the line's link to the product is simply cleared).
 * Products that don't carry all three values are "Weitere Positionen" and
 * are never touched.
 */
object PriceMatrix {

    data class Axes(
        val wood: AttributeCategory, val quality: AttributeCategory, val delivery: AttributeCategory,
        val woods: List<AttributeOption>, val qualities: List<AttributeOption>, val deliveries: List<AttributeOption>
    ) {
        val combinations get() = woods.size * qualities.size * deliveries.size
    }

    data class Key(val wood: Long, val quality: Long, val delivery: Long)

    private val mutex = Mutex()

    /** Null if one of the three catalogs doesn't exist yet (option lists may be empty). */
    suspend fun axes(db: AppDatabase): Axes? {
        val categories = db.attributeCategoryDao().getAll()
        val wood = CatalogCategories.find(categories, CatalogCategories.WOOD_TYPE) ?: return null
        val quality = CatalogCategories.find(categories, CatalogCategories.QUALITY) ?: return null
        val delivery = CatalogCategories.find(categories, CatalogCategories.DELIVERY_OPTION) ?: return null
        val options = db.attributeOptionDao()
        return Axes(wood, quality, delivery, options.getForCategory(wood.id), options.getForCategory(quality.id), options.getForCategory(delivery.id))
    }

    /** The matrix cell a product belongs to, or null for a "Weitere Position". */
    fun keyOf(product: Product, axes: Axes): Key? {
        val values = AttributeJson.decode(product.attributeValuesJson)
        val w = (values[axes.wood.id] as? AttributeValue.SelectOption)?.optionId ?: return null
        val q = (values[axes.quality.id] as? AttributeValue.SelectOption)?.optionId ?: return null
        val d = (values[axes.delivery.id] as? AttributeValue.SelectOption)?.optionId ?: return null
        return Key(w, q, d)
    }

    fun nameFor(w: AttributeOption, q: AttributeOption, d: AttributeOption) = "${w.label}, ${q.label}, ${d.label}"

    data class SyncResult(val created: Int, val renamed: Int, val removed: Int)

    suspend fun sync(db: AppDatabase): SyncResult = mutex.withLock {
        val axes = axes(db) ?: return@withLock SyncResult(0, 0, 0)
        val products = db.productDao().observeAll().first()
        val byKey = LinkedHashMap<Key, MutableList<Product>>()
        for (p in products) keyOf(p, axes)?.let { byKey.getOrPut(it) { mutableListOf() }.add(p) }

        var created = 0; var renamed = 0; var removed = 0
        val valid = HashSet<Key>()
        for (w in axes.woods) for (q in axes.qualities) for (d in axes.deliveries) {
            val key = Key(w.id, q.id, d.id)
            valid += key
            val name = nameFor(w, q, d)
            val existing = byKey[key]?.firstOrNull()
            if (existing == null) {
                // Same unit as the wood type's other entries, if the user changed it there.
                val unit = byKey.entries.firstOrNull { it.key.wood == w.id }?.value?.firstOrNull()?.unit ?: "Ster"
                db.productDao().upsert(
                    Product(
                        name = name,
                        unit = unit,
                        defaultUnitPriceNet = 0.0,
                        // Brennholz falls under the 7% reduced rate (Anlage 2 Nr. 48 UStG);
                        // editable per entry, and irrelevant while Kleinunternehmer is on.
                        defaultTaxRate = TaxRateType.REDUCED,
                        attributeValuesJson = AttributeJson.encode(
                            mapOf(
                                axes.wood.id to AttributeValue.SelectOption(w.id),
                                axes.quality.id to AttributeValue.SelectOption(q.id),
                                axes.delivery.id to AttributeValue.SelectOption(d.id)
                            )
                        )
                    )
                )
                created++
            } else if (existing.name != name) {
                db.productDao().upsert(existing.copy(name = name))
                renamed++
            }
        }
        for ((key, list) in byKey) {
            if (key !in valid) list.forEach { db.productDao().delete(it); removed++ }
        }
        SyncResult(created, renamed, removed)
    }
}
