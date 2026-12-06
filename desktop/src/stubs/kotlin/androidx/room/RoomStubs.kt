// Compile-only stand-ins for the Room annotations used by the entity/model files shared from app/ (D-W2).
// The desktop never runs Room: it reads the SQLite file through JDBC. These annotations carry no behaviour;
// they exist only so the shared files compile unchanged on the JVM. Signatures mirror Room 2.6.
@file:Suppress("unused")

package androidx.room

import kotlin.reflect.KClass

@Target(AnnotationTarget.CLASS)
annotation class Entity(
    val tableName: String = "",
    val indices: Array<Index> = [],
    val inheritSuperIndices: Boolean = false,
    val primaryKeys: Array<String> = [],
    val foreignKeys: Array<ForeignKey> = [],
    val ignoredColumns: Array<String> = [],
)

annotation class Index(vararg val value: String, val orders: Array<String> = [], val name: String = "", val unique: Boolean = false)

annotation class ForeignKey(
    val entity: KClass<*>,
    val parentColumns: Array<String> = [],
    val childColumns: Array<String> = [],
    val onDelete: Int = NO_ACTION,
    val onUpdate: Int = NO_ACTION,
    val deferred: Boolean = false,
) {
    companion object {
        const val NO_ACTION = 1
        const val RESTRICT = 2
        const val SET_NULL = 3
        const val SET_DEFAULT = 4
        const val CASCADE = 5
    }
}

@Target(AnnotationTarget.FIELD, AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.PROPERTY)
annotation class PrimaryKey(val autoGenerate: Boolean = false)

@Target(AnnotationTarget.FIELD, AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.PROPERTY)
annotation class ColumnInfo(
    val name: String = INHERIT_FIELD_NAME,
    val typeAffinity: Int = UNDEFINED,
    val index: Boolean = false,
    val collate: Int = UNSPECIFIED,
    val defaultValue: String = VALUE_UNSPECIFIED,
) {
    companion object {
        const val INHERIT_FIELD_NAME = "[field-name]"
        const val UNDEFINED = 1
        const val UNSPECIFIED = 1
        const val VALUE_UNSPECIFIED = "[value-unspecified]"
    }
}

@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY)
annotation class Ignore

@Target(AnnotationTarget.FIELD, AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.PROPERTY)
annotation class Embedded(val prefix: String = "")

@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY)
annotation class Relation(val parentColumn: String = "", val entityColumn: String = "", val entity: KClass<*> = Any::class)

@Target(AnnotationTarget.CLASS)
annotation class Dao

@Target(AnnotationTarget.FUNCTION)
annotation class Query(val value: String)

@Target(AnnotationTarget.FUNCTION)
annotation class Upsert(val entity: KClass<*> = Any::class)

@Target(AnnotationTarget.FUNCTION)
annotation class Insert(val entity: KClass<*> = Any::class, val onConflict: Int = OnConflictStrategy.ABORT)

@Target(AnnotationTarget.FUNCTION)
annotation class Update(val entity: KClass<*> = Any::class, val onConflict: Int = OnConflictStrategy.ABORT)

@Target(AnnotationTarget.FUNCTION)
annotation class Delete(val entity: KClass<*> = Any::class)

@Target(AnnotationTarget.FUNCTION)
annotation class Transaction

@Target(AnnotationTarget.FUNCTION)
annotation class TypeConverter

annotation class TypeConverters(vararg val value: KClass<*>)

object OnConflictStrategy {
    const val REPLACE = 1
    const val ABORT = 3
    const val IGNORE = 5
}
