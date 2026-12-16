package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * A named, generic price matrix (0.7, F1): 1–3 [AttributeCategory]s (each
 * normally [CategoryValueType.SINGLE_SELECT]) form the rows/columns/tabs of
 * one keyboard-entry price table (spec mockup 4, [de.chc.rechnung.domain.PriceMatrix]).
 * Every filled cell becomes an ordinary [Product] row, matched by the
 * option ids it carries in [Product.attributeValuesJson] — same mechanism
 * the old hard-wired wood×quality×delivery matrix used, just with "which
 * 1–3 categories, in what order" as user data instead of fixed code.
 *
 * [axis0CategoryId] (rows) is required; [axis1CategoryId] (columns) and
 * [axis2CategoryId] (tabs) are optional, so a group can have just 1 or 2
 * axes. Deleting a category that's in use as an axis is blocked
 * (`ON DELETE RESTRICT`) — edit the group first.
 */
@Entity(
    tableName = "price_matrix_groups",
    foreignKeys = [
        ForeignKey(entity = UnitEntity::class, parentColumns = ["id"], childColumns = ["unitId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AttributeCategory::class, parentColumns = ["id"], childColumns = ["axis0CategoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AttributeCategory::class, parentColumns = ["id"], childColumns = ["axis1CategoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AttributeCategory::class, parentColumns = ["id"], childColumns = ["axis2CategoryId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("unitId"), Index("axis0CategoryId"), Index("axis1CategoryId"), Index("axis2CategoryId")]
)
data class PriceMatrixGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unitId: Long,
    val defaultTaxRate: TaxRateType = TaxRateType.STANDARD,
    val axis0CategoryId: Long,
    val axis1CategoryId: Long? = null,
    val axis2CategoryId: Long? = null,
    val sortOrder: Int = 0
)

@Dao
interface PriceMatrixGroupDao {
    @Query("SELECT * FROM price_matrix_groups ORDER BY sortOrder, name COLLATE NOCASE")
    fun observeAll(): Flow<List<PriceMatrixGroup>>

    @Query("SELECT * FROM price_matrix_groups ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getAll(): List<PriceMatrixGroup>

    @Query("SELECT * FROM price_matrix_groups WHERE id = :id")
    suspend fun getById(id: Long): PriceMatrixGroup?

    @Query("SELECT * FROM price_matrix_groups WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): PriceMatrixGroup?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM price_matrix_groups")
    suspend fun nextSortOrder(): Int

    @Upsert
    suspend fun upsert(group: PriceMatrixGroup): Long

    @Query("DELETE FROM price_matrix_groups WHERE id = :id")
    suspend fun delete(id: Long)
}
