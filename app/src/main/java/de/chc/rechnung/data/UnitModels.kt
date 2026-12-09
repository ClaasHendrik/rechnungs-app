package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Groups units for the type-then-unit picker (spec §4.3: "Anzahl, Zeit, Länge, Fläche, Volumen, Gewicht, Pauschal"). */
enum class UnitType(val label: String) {
    COUNT("Anzahl"), TIME("Zeit"), LENGTH("Länge"), AREA("Fläche"),
    VOLUME("Volumen"), WEIGHT("Gewicht"), FLAT("Pauschal")
}

/**
 * A unit a [Product] or a [de.chc.rechnung.domain.PriceMatrix] group can be
 * priced in (e.g. "Ster", "Stück", "pauschal"). Seeded with the common
 * German units ([de.chc.rechnung.domain.UnitSeeds]); the user can add
 * further ones ("+ eigene") under [isCustom]. Deliberately no e-invoice unit
 * code column yet — the EN 16931/UN-ECE-Rec.-20 mapping for units like
 * "Ster" or "Raummeter" is unverified, and this project's rule is no
 * external rule without a primary-source check.
 */
@Entity(tableName = "units")
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val type: UnitType,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0
)

@Dao
interface UnitDao {
    @Query("SELECT * FROM units ORDER BY type, sortOrder, label COLLATE NOCASE")
    fun observeAll(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units ORDER BY type, sortOrder, label COLLATE NOCASE")
    suspend fun getAll(): List<UnitEntity>

    @Query("SELECT * FROM units WHERE id = :id")
    suspend fun getById(id: Long): UnitEntity?

    @Query("SELECT * FROM units WHERE label = :label COLLATE NOCASE LIMIT 1")
    suspend fun findByLabel(label: String): UnitEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM units WHERE type = :type")
    suspend fun nextSortOrder(type: UnitType): Int

    @Upsert
    suspend fun upsert(unit: UnitEntity): Long

    @Query("SELECT COUNT(*) FROM units")
    suspend fun count(): Int

    /** The unit matching [label], or a new custom COUNT-type one if none exists yet (0.7, F4: "Als Artikel speichern" from a free-text line). */
    suspend fun resolveOrCreate(label: String): UnitEntity {
        findByLabel(label)?.let { return it }
        val sort = nextSortOrder(UnitType.COUNT)
        val id = upsert(UnitEntity(label = label, type = UnitType.COUNT, isCustom = true, sortOrder = sort))
        return UnitEntity(id = id, label = label, type = UnitType.COUNT, isCustom = true, sortOrder = sort)
    }
}
