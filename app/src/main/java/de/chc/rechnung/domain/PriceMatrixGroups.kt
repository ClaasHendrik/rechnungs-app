package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.TaxRateType

/**
 * Bootstraps the "Brennholz" [PriceMatrixGroup] the same way
 * [CatalogCategories.ensureCategory] bootstraps its three catalogs: an
 * upgraded install already gets this group from `MIGRATION_13_14`, which
 * detects the same three well-known categories by name. This covers the
 * cases that migration can't: a fresh install (Room creates `price_matrix_groups`
 * empty, no migration runs), and a device where the three categories are
 * created or renamed into existence *after* the upgrade (e.g. via
 * "Beispielkategorien für Brennholz laden"). Idempotent — does nothing once
 * a group already references the wood-type category.
 */
object PriceMatrixGroups {
    suspend fun ensureBrennholz(db: AppDatabase): PriceMatrixGroup? {
        val categories = db.attributeCategoryDao().getAll()
        val wood = CatalogCategories.find(categories, CatalogCategories.WOOD_TYPE) ?: return null
        val quality = CatalogCategories.find(categories, CatalogCategories.QUALITY) ?: return null
        // Optional since 0.7.1: new setups price delivery as its own line (see Lieferzonen).
        val delivery = CatalogCategories.find(categories, CatalogCategories.DELIVERY_OPTION)

        db.priceMatrixGroupDao().getAll().firstOrNull { it.axis0CategoryId == wood.id }?.let { return it }
        // 0.8.0: price tables can be deleted on purpose - only create the Brennholz table for a
        // setup that has no price table at all (first start with the firewood template).
        if (db.priceMatrixGroupDao().getAll().isNotEmpty()) return null

        val unit = db.unitDao().findByLabel("Ster") ?: db.unitDao().getAll().firstOrNull() ?: return null
        val group = PriceMatrixGroup(
            name = "Brennholz", unitId = unit.id, defaultTaxRate = TaxRateType.REDUCED,
            axis0CategoryId = wood.id, axis1CategoryId = quality.id, axis2CategoryId = delivery?.id,
            sortOrder = db.priceMatrixGroupDao().nextSortOrder()
        )
        val id = db.priceMatrixGroupDao().upsert(group)
        return group.copy(id = id)
    }
}
