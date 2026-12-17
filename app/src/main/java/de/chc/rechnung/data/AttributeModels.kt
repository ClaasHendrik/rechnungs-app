package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

/**
 * How a category's value is captured: a fixed list you pick one of (e.g.
 * "Holzart": Buche/Eiche/Birke), a plain number with an optional unit (e.g.
 * "Stücklänge" in cm), or free text.
 */
enum class CategoryValueType(val label: String) {
    SINGLE_SELECT("Auswahlliste"),
    NUMBER("Zahl"),
    TEXT("Text")
}

/**
 * A user-defined product characteristic, e.g. "Holzart", "Trocknungsgrad",
 * "Stücklänge". Categories and their [AttributeOption]s are fully editable
 * in the app (Claas explicitly asked for this over a fixed/code-defined
 * set) — this table plus AttributeOption is what makes the product model
 * adaptable to any kind of business, not just the firewood example it was
 * built for.
 */
@Entity(tableName = "attribute_categories")
data class AttributeCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val valueType: CategoryValueType = CategoryValueType.SINGLE_SELECT,
    /** Only meaningful for NUMBER, e.g. "cm", "€/SRM". Purely a display suffix. */
    val unit: String = "",
    val sortOrder: Int = 0
)

@Entity(
    tableName = "attribute_options",
    foreignKeys = [ForeignKey(entity = AttributeCategory::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("categoryId")]
)
data class AttributeOption(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val label: String,
    val sortOrder: Int = 0
)

@Dao
interface AttributeCategoryDao {
    @Query("SELECT * FROM attribute_categories ORDER BY sortOrder, name COLLATE NOCASE")
    fun observeAll(): Flow<List<AttributeCategory>>

    @Query("SELECT * FROM attribute_categories ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getAll(): List<AttributeCategory>

    @Query("SELECT * FROM attribute_categories WHERE id = :id")
    suspend fun getById(id: Long): AttributeCategory?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM attribute_categories")
    suspend fun nextSortOrder(): Int

    @Upsert
    suspend fun upsert(category: AttributeCategory): Long

    @Delete
    suspend fun delete(category: AttributeCategory)
}

@Dao
interface AttributeOptionDao {
    @Query("SELECT * FROM attribute_options ORDER BY categoryId, sortOrder, label COLLATE NOCASE")
    fun observeAll(): Flow<List<AttributeOption>>

    @Query("SELECT * FROM attribute_options WHERE categoryId = :categoryId ORDER BY sortOrder, label COLLATE NOCASE")
    fun observeForCategory(categoryId: Long): Flow<List<AttributeOption>>

    @Query("SELECT * FROM attribute_options WHERE categoryId = :categoryId ORDER BY sortOrder, label COLLATE NOCASE")
    suspend fun getForCategory(categoryId: Long): List<AttributeOption>

    @Query("SELECT * FROM attribute_options")
    suspend fun getAll(): List<AttributeOption>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM attribute_options WHERE categoryId = :categoryId")
    suspend fun nextSortOrder(categoryId: Long): Int

    @Upsert
    suspend fun upsert(option: AttributeOption): Long

    @Delete
    suspend fun delete(option: AttributeOption)
}

/**
 * The value picked for one category, on a Product (the price-list entry)
 * or on an InvoiceLineItem (a copy, taken at the time the line was created —
 * same "snapshot, don't reference back" rule used elsewhere in this app, so
 * an old invoice never changes if a category/option is edited later).
 */
sealed class AttributeValue : java.io.Serializable {
    data class SelectOption(val optionId: Long) : AttributeValue()
    data class Number(val value: Double) : AttributeValue()
    data class Text(val value: String) : AttributeValue()
}

/** Encodes/decodes the {categoryId -> value} map stored as JSON on Product/InvoiceLineItem. */
object AttributeJson {

    fun encode(values: Map<Long, AttributeValue>): String {
        val root = JSONObject()
        for ((categoryId, value) in values) {
            val entry = JSONObject()
            when (value) {
                is AttributeValue.SelectOption -> { entry.put("type", "option"); entry.put("optionId", value.optionId) }
                is AttributeValue.Number -> { entry.put("type", "number"); entry.put("value", value.value) }
                is AttributeValue.Text -> { entry.put("type", "text"); entry.put("value", value.value) }
            }
            root.put(categoryId.toString(), entry)
        }
        return root.toString()
    }

    fun decode(json: String): Map<Long, AttributeValue> {
        if (json.isBlank()) return emptyMap()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
        val result = mutableMapOf<Long, AttributeValue>()
        for (key in root.keys()) {
            val categoryId = key.toLongOrNull() ?: continue
            val entry = root.getJSONObject(key)
            val value = when (entry.optString("type")) {
                "option" -> AttributeValue.SelectOption(entry.optLong("optionId"))
                "number" -> AttributeValue.Number(entry.optDouble("value"))
                "text" -> AttributeValue.Text(entry.optString("value"))
                else -> null
            }
            if (value != null) result[categoryId] = value
        }
        return result
    }
}
