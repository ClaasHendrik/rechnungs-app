package de.chc.kontor.desktop.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import java.sql.Connection
import java.sql.ResultSet
import java.time.LocalDate
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.javaType

/**
 * Maps rows of the tablet's SQLite database onto the very entity classes the tablet uses
 * (shared from app/, D-W2) – so totals, statuses and exports run on identical objects.
 *
 * Rules (mirror Room 2.6 + app/data/Converters.kt):
 * - table name from @Entity(tableName), column name = property name unless @ColumnInfo(name) says otherwise;
 * - LocalDate = epoch day (INTEGER), enums = name (TEXT), Boolean = 0/1;
 * - a column missing in an older schema uses the property's default value; a missing column without
 *   default is an error (caught by the schema contract test long before a user sees it).
 */
object RowMapper {

    fun tableOf(type: KClass<*>): String =
        type.findAnnotation<Entity>()?.tableName?.takeIf { it.isNotEmpty() } ?: type.simpleName!!

    fun columnOf(p: KParameter): String {
        val name = p.findAnnotation<ColumnInfo>()?.name
        return if (name == null || name == ColumnInfo.INHERIT_FIELD_NAME) p.name!! else name
    }

    /** Column names [type] reads, in constructor order. */
    fun columnsOf(type: KClass<*>): List<String> = type.primaryConstructor!!.parameters.map(::columnOf)

    fun <T : Any> readAll(conn: Connection, type: KClass<T>, orderBy: String = "id"): List<T> {
        val table = tableOf(type)
        val existing = columnsIn(conn, table)
        if (existing.isEmpty()) return emptyList()
        val ctor = type.primaryConstructor!!
        val out = mutableListOf<T>()
        conn.createStatement().use { st ->
            st.executeQuery("SELECT * FROM `$table` ORDER BY $orderBy").use { rs ->
                while (rs.next()) out += mapRow(rs, ctor.parameters, existing) { args -> ctor.callBy(args) }
            }
        }
        return out
    }

    fun columnsIn(conn: Connection, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        conn.createStatement().use { st ->
            st.executeQuery("PRAGMA table_info(`$table`)").use { rs -> while (rs.next()) cols += rs.getString("name") }
        }
        return cols
    }

    private fun <T> mapRow(rs: ResultSet, params: List<KParameter>, existing: Set<String>, build: (Map<KParameter, Any?>) -> T): T {
        val args = linkedMapOf<KParameter, Any?>()
        for (p in params) {
            val col = columnOf(p)
            if (col !in existing) {
                if (p.isOptional) continue
                error("Spalte $col fehlt in der Tabelle (Stand zu alt?)")
            }
            args[p] = convert(rs, col, p)
        }
        return build(args)
    }

    private fun convert(rs: ResultSet, col: String, p: KParameter): Any? {
        val raw = rs.getObject(col)
        if (raw == null) {
            if (p.type.isMarkedNullable) return null
            error("Spalte $col ist leer")
        }
        val cls = (p.type.javaType as? Class<*>) ?: error("Unbekannter Typ für $col")
        return when {
            cls == java.lang.Long::class.java || cls == Long::class.javaPrimitiveType -> rs.getLong(col)
            cls == java.lang.Integer::class.java || cls == Int::class.javaPrimitiveType -> rs.getInt(col)
            cls == java.lang.Double::class.java || cls == Double::class.javaPrimitiveType -> rs.getDouble(col)
            cls == java.lang.Float::class.java || cls == Float::class.javaPrimitiveType -> rs.getFloat(col)
            cls == java.lang.Boolean::class.java || cls == Boolean::class.javaPrimitiveType -> rs.getLong(col) != 0L
            cls == String::class.java -> rs.getString(col)
            cls == LocalDate::class.java -> LocalDate.ofEpochDay(rs.getLong(col))
            cls.isEnum -> enumValue(cls, rs.getString(col))
            else -> error("Nicht unterstützter Typ ${cls.name} für $col")
        }
    }

    private fun enumValue(cls: Class<*>, name: String): Any {
        val constants = cls.enumConstants
        constants.firstOrNull { (it as Enum<*>).name == name }?.let { return it }
        // Same tolerance as Converters.toPaymentTerms (unknown -> DAYS); every other enum fails like valueOf.
        if (cls == de.chc.rechnung.data.PaymentTerms::class.java) return de.chc.rechnung.data.PaymentTerms.parse(name)
        error("Unbekannter Wert '$name' für ${cls.simpleName}")
    }
}
