package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.first

/**
 * Price tables (0.8.0, "Neue Preistabelle"): a named table over 1–3 choice characteristics whose
 * every combination becomes a product (see [PriceMatrix]). Rule: a characteristic belongs to at
 * most one price table - otherwise a product could match two tables and the automatic sync of one
 * table would treat the other table's entries as its own.
 */
object PriceTables {

    class Problem(message: String) : de.chc.rechnung.ui.components.Refusal(message)

    /** Choice characteristics not yet used by another table (the one being edited excluded). */
    suspend fun availableCategories(db: AppDatabase, exceptGroupId: Long? = null): List<AttributeCategory> {
        val used = db.priceMatrixGroupDao().getAll().filter { it.id != exceptGroupId }
            .flatMap { listOfNotNull(it.axis0CategoryId, it.axis1CategoryId, it.axis2CategoryId) }.toSet()
        return db.attributeCategoryDao().getAll().filter { it.valueType == CategoryValueType.SINGLE_SELECT && it.id !in used }
    }

    /** The table with all its entries, or nothing. */
    suspend fun create(db: AppDatabase, name: String, unitId: Long, taxRate: TaxRateType, categoryIds: List<Long>): PriceMatrixGroup = db.withTransaction {
        val ids = categoryIds.distinct()
        if (name.isBlank()) throw Problem("Bitte einen Namen für die Preistabelle eingeben.")
        if (ids.isEmpty() || ids.size > 3) throw Problem("Bitte 1 bis 3 Merkmale wählen.")
        if (db.priceMatrixGroupDao().findByName(name.trim()) != null) throw Problem("Es gibt schon eine Preistabelle „${name.trim()}“.")
        val free = availableCategories(db).map { it.id }.toSet()
        if (!ids.all { it in free }) throw Problem("Ein Merkmal gehört schon zu einer anderen Preistabelle.")
        val group = PriceMatrixGroup(
            name = name.trim(), unitId = unitId, defaultTaxRate = taxRate,
            axis0CategoryId = ids[0], axis1CategoryId = ids.getOrNull(1), axis2CategoryId = ids.getOrNull(2),
            sortOrder = db.priceMatrixGroupDao().nextSortOrder()
        )
        val saved = group.copy(id = db.priceMatrixGroupDao().upsert(group))
        PriceMatrix.sync(db, saved)
        saved
    }

    /** Name, unit and tax rate of an existing table; its entries follow (prices are kept). All or nothing: an entry left behind would keep the old rate. */
    suspend fun update(db: AppDatabase, group: PriceMatrixGroup, name: String, unitId: Long, taxRate: TaxRateType) = db.withTransaction {
        if (name.isBlank()) throw Problem("Bitte einen Namen für die Preistabelle eingeben.")
        db.priceMatrixGroupDao().findByName(name.trim())?.let { if (it.id != group.id) throw Problem("Es gibt schon eine Preistabelle „${name.trim()}“.") }
        val unit = db.unitDao().getById(unitId)
        db.priceMatrixGroupDao().upsert(group.copy(name = name.trim(), unitId = unitId, defaultTaxRate = taxRate))
        val axes = PriceMatrix.axesFor(db, group) ?: return@withTransaction
        for (p in db.productDao().observeAll().first()) {
            if (PriceMatrix.keyOf(p, axes) == null) continue
            db.productDao().upsert(p.copy(unitId = unitId, unit = unit?.label ?: p.unit, defaultTaxRate = taxRate))
        }
    }

    /** Removes the table and its entries from the price list, all or nothing: missing entries would come back with price 0. Invoices keep their own line copies. */
    suspend fun delete(db: AppDatabase, group: PriceMatrixGroup) = db.withTransaction {
        val axes = PriceMatrix.axesFor(db, group)
        if (axes != null) for (p in db.productDao().observeAll().first()) {
            if (PriceMatrix.keyOf(p, axes) != null) db.productDao().delete(p)
        }
        db.priceMatrixGroupDao().delete(group.id)
    }

    /** Creates a new choice characteristic (e.g. "Größe") for use in a table; its options are added in the Merkmale list. */
    suspend fun newCategory(db: AppDatabase, name: String): AttributeCategory {
        val n = name.trim()
        if (n.isBlank()) throw Problem("Bitte einen Namen für das Merkmal eingeben.")
        db.attributeCategoryDao().getAll().firstOrNull { it.name.equals(n, ignoreCase = true) }?.let { return it }
        val c = AttributeCategory(name = n, valueType = CategoryValueType.SINGLE_SELECT, sortOrder = db.attributeCategoryDao().getAll().size)
        return c.copy(id = db.attributeCategoryDao().upsert(c))
    }
}

/**
 * 724 (tester): a price table whose characteristics have no entries yet produces no items, so it
 * never shows up under "Artikel wählen" - the picker names such tables instead of staying silent.
 */
object PriceTableHints {
    fun withoutItems(groups: List<PriceMatrixGroup>, optionsByCategory: Map<Long, List<*>>): List<String> =
        groups.filter { g ->
            listOfNotNull(g.axis0CategoryId, g.axis1CategoryId, g.axis2CategoryId).any { optionsByCategory[it].isNullOrEmpty() }
        }.map { it.name }

    fun text(name: String) =
        "Preistabelle „$name“: noch keine Artikel. Tragen Sie unter Artikel & Leistungen → Merkmale die Einträge ein (z. B. Holzarten), dann erscheinen hier die Artikel."
}
