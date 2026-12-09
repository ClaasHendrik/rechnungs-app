package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.first

/**
 * 0.7.1 (Steven's test round): delivery is no longer a price-table axis ("Lieferart":
 * Abholung/Lieferung) but its own cost line by distance zone. Runs once per device.
 *
 * - A price group whose third axis is the Lieferart category loses that axis. Per remaining
 *   cell (wood × quality) the "Abholung" entry is kept with its price, minus the Lieferart
 *   value and name suffix; the other Lieferart variants are deleted. Invoices are not affected:
 *   every line keeps its own copy of description and price.
 * - The four zone products below are added at 0,00 € (prices to be filled in). Up to 10 km is free.
 */
object Lieferzonen {
    const val FLAG = "lieferzonen_v1"

    /** F2: catalogue group ("Warengruppe") of the zone products. */
    const val GROUP = "Lieferung"

    val ZONES = listOf(
        "Lieferung bis 10 km (frei)",
        "Lieferung bis 25 km",
        "Lieferung bis 50 km",
        "Lieferung über 50 km"
    )

    suspend fun migrateOnce(app: RechnungApp) {
        if (app.settingsRepository.isMarked(FLAG)) return
        migrate(app.database)
        app.settingsRepository.markOnce(FLAG)
    }

    suspend fun migrate(db: AppDatabase) {
        val categories = db.attributeCategoryDao().getAll()
        val delivery = CatalogCategories.find(categories, CatalogCategories.DELIVERY_OPTION)
        var taxRate = TaxRateType.REDUCED
        if (delivery != null) {
            val pickupOption = db.attributeOptionDao().getForCategory(delivery.id)
                .let { opts -> opts.firstOrNull { it.label.contains("Abhol", ignoreCase = true) } ?: opts.firstOrNull() }
            for (group in db.priceMatrixGroupDao().getAll()) {
                val axisIds = listOf(group.axis0CategoryId, group.axis1CategoryId, group.axis2CategoryId)
                if (delivery.id !in axisIds) continue
                taxRate = group.defaultTaxRate
                val axes = PriceMatrix.axesFor(db, group) ?: continue
                for (p in db.productDao().observeAll().first()) {
                    PriceMatrix.keyOf(p, axes) ?: continue
                    val values = AttributeJson.decode(p.attributeValuesJson)
                    val chosen = (values[delivery.id] as? de.chc.rechnung.data.AttributeValue.SelectOption)?.optionId
                    if (chosen == pickupOption?.id) {
                        val stripped = values - delivery.id
                        val name = axes.axes.filter { it.category.id != delivery.id }.mapNotNull { axis ->
                            val id = (stripped[axis.category.id] as? de.chc.rechnung.data.AttributeValue.SelectOption)?.optionId
                            axis.options.firstOrNull { it.id == id }
                        }.let { PriceMatrix.nameFor(it) }
                        db.productDao().upsert(p.copy(name = name, attributeValuesJson = AttributeJson.encode(stripped)))
                    } else {
                        db.productDao().delete(p)
                    }
                }
                val remaining = axisIds.filterNotNull().filter { it != delivery.id }
                db.priceMatrixGroupDao().upsert(
                    group.copy(axis0CategoryId = remaining.getOrNull(0) ?: group.axis0CategoryId, axis1CategoryId = remaining.getOrNull(1), axis2CategoryId = null)
                )
            }
        }
        addZoneProducts(db, taxRate)
    }

    suspend fun addZoneProducts(db: AppDatabase, taxRate: TaxRateType = TaxRateType.REDUCED) {
        val existing = db.productDao().observeAll().first().map { it.name }.toSet()
        val unit = db.unitDao().findByLabel("pauschal")
        for (zone in ZONES) {
            if (zone in existing) continue
            db.productDao().upsert(
                Product(name = zone, unit = unit?.label ?: "pauschal", unitId = unit?.id ?: 0L, defaultUnitPriceNet = 0.0, defaultTaxRate = taxRate, catalogGroup = GROUP)
            )
        }
    }
}
