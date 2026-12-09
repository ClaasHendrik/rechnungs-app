package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.UnitEntity
import de.chc.rechnung.data.UnitType

/**
 * The common German units (spec §3.1). A fresh install creates the `units`
 * table empty (Room builds it straight from the entity, no migration runs),
 * so [ensureSeeded] seeds it once at app start — same role as
 * [DefaultTemplates.ensure]. An upgraded install already has these from
 * `MIGRATION_12_13`, so [ensureSeeded] is a no-op there (checks `count()`
 * first). Keep this list identical to the migration's hard-coded SQL seed
 * list — the migration can't call this Kotlin code, so the two are kept in
 * sync by hand.
 */
object UnitSeeds {
    private val defaults = listOf(
        "Stück" to UnitType.COUNT, "Sack" to UnitType.COUNT, "Palette" to UnitType.COUNT,
        "Stunde" to UnitType.TIME, "Tag" to UnitType.TIME,
        "m" to UnitType.LENGTH, "km" to UnitType.LENGTH,
        "m²" to UnitType.AREA,
        "m³" to UnitType.VOLUME, "Ster" to UnitType.VOLUME, "Raummeter" to UnitType.VOLUME, "Schüttraummeter" to UnitType.VOLUME, "l" to UnitType.VOLUME,
        "kg" to UnitType.WEIGHT, "t" to UnitType.WEIGHT,
        "pauschal" to UnitType.FLAT
    )

    suspend fun ensureSeeded(db: AppDatabase) {
        if (db.unitDao().count() > 0) return
        val nextSort = mutableMapOf<UnitType, Int>()
        for ((label, type) in defaults) {
            val sort = nextSort.getOrDefault(type, 0)
            db.unitDao().upsert(UnitEntity(label = label, type = type, isCustom = false, sortOrder = sort))
            nextSort[type] = sort + 1
        }
    }
}
