package de.chc.kontor.desktop.changes

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.jvmErasure

/**
 * Entity property ↔ change-file value (format §3.2): text as String, Boolean, LocalDate as ISO "2026-11-08",
 * money (Double on the tablet) as decimal string "12.34", enums by name, null as null.
 */
object Values {

    fun toJson(v: Any?): Any? = when (v) {
        null -> null
        is LocalDate -> v.toString()
        is Double -> BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).toPlainString()
        is Enum<*> -> v.name
        is Boolean, is String -> v
        is Number -> v
        else -> v.toString()
    }

    fun fromJson(v: Any?, type: KType): Any? {
        if (v == null) return null
        val k = type.jvmErasure
        return when {
            k == String::class -> v.toString()
            k == Boolean::class -> v as? Boolean ?: v.toString().toBoolean()
            k == LocalDate::class -> LocalDate.parse(v.toString())
            k == Double::class -> BigDecimal(v.toString()).toDouble()
            k == Int::class -> (v as? Number)?.toInt() ?: v.toString().toInt()
            k == Long::class -> (v as? Number)?.toLong() ?: v.toString().toLong()
            k.java.isEnum -> k.java.enumConstants.first { (it as Enum<*>).name == v.toString() }
            else -> v
        }
    }

    /** The JSON value of [field] of [obj] (a shared tablet entity). */
    fun get(obj: Any, field: String): Any? =
        if (obj is Map<*, *>) obj[field]   // settings (format v2): already JSON values
        else toJson(obj::class.memberProperties.firstOrNull { it.name == field }?.getter?.call(obj))

    /** A copy of the data class [obj] with [fields] (JSON values) set. Unknown names are ignored. */
    fun <T : Any> copyWith(obj: T, fields: Map<String, Any?>): T {
        @Suppress("UNCHECKED_CAST") val k = obj::class as KClass<T>
        val ctor = k.primaryConstructor!!
        val props = k.memberProperties.associateBy { it.name }
        val args = ctor.parameters.associateWith { p ->
            if (p.name in fields) fromJson(fields[p.name], p.type) else props[p.name]!!.getter.call(obj)
        }
        return ctor.callBy(args)
    }

    /** A new instance of [k] from [fields]; constructor defaults for everything else. */
    fun <T : Any> create(k: KClass<T>, fields: Map<String, Any?>): T {
        val ctor = k.primaryConstructor!!
        val args = ctor.parameters.filter { it.name in fields || !it.isOptional }.associateWith { p ->
            fromJson(fields[p.name], p.type) ?: if (p.type.isMarkedNullable) null else default(p.type)
        }
        return ctor.callBy(args)
    }

    private fun default(type: KType): Any = when (type.jvmErasure) {
        String::class -> ""; Boolean::class -> false; Double::class -> 0.0; Int::class -> 0; Long::class -> 0L
        LocalDate::class -> LocalDate.now()
        else -> error("no default for $type")
    }

    /** German money input "1.234,50" / "12,5" / "12.50" → "12.50"; null if not a number. */
    fun parseMoney(text: String): String? {
        val t = text.trim().replace("€", "").replace(" ", "")
        if (t.isEmpty()) return null
        val norm = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
        return runCatching { BigDecimal(norm).setScale(2, RoundingMode.HALF_UP).toPlainString() }.getOrNull()
    }

    /** "12.50" → "12,50" for display in a text field. */
    fun moneyText(json: Any?): String = json?.toString()?.let { runCatching { BigDecimal(it).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') }.getOrNull() } ?: ""

    /** "08.11.2026" (also "8.11.26") → ISO; null if not a date. */
    fun parseDate(text: String): String? {
        val m = Regex("""^\s*(\d{1,2})\.(\d{1,2})\.(\d{2}|\d{4})\s*$""").matchEntire(text) ?: return null
        val (d, mo, y) = m.destructured
        val year = if (y.length == 2) 2000 + y.toInt() else y.toInt()
        return runCatching { LocalDate.of(year, mo.toInt(), d.toInt()).toString() }.getOrNull()
    }

    fun dateText(json: Any?): String = json?.toString()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.let { "%02d.%02d.%04d".format(it.dayOfMonth, it.monthValue, it.year) } ?: ""
}
