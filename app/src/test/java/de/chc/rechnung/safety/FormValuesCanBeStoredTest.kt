package de.chc.rechnung.safety

import de.chc.rechnung.ui.components.Unfinished
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType

/**
 * Every value the eight forms keep can be written to the disk, whatever it will hold one day. Red as soon as somebody adds a
 * retain(id = …) of a type that can't be stored: make the type java.io.Serializable, or, if it is no input of the user, use a name
 * from Unfinished.isTransient.
 */
class FormValuesCanBeStoredTest {
    private val forms = mapOf(
        "ui/screens/InvoiceEditorScreen.kt" to "InvoiceEditorScreen", "ui/screens/OfferEditorScreen.kt" to "OfferEditorScreen",
        "ui/screens/OrderEditorScreen.kt" to "OrderEditorScreen", "ui/screens/CustomersScreen.kt" to "CustomerEditorScreen",
        "ui/screens/ProductsScreen.kt" to "ProductEditorScreen", "belege/ui/BelegeScreens.kt" to "ExpenseEditorScreen",
        "zeiten/ui/ZeitenScreens.kt" to "ProjectEditorScreen", "zeiten/ui/ZeitenScreens.kt#" to "TimeEntryEditorScreen",
    )
    private val root = listOf("src/main/java/de/chc/rechnung", "app/src/main/java/de/chc/rechnung").map(::File).first { it.isDirectory }
    /** Types the declaration does not spell out are those of the start value. */
    private val start = listOf(
        Regex("""^(true|false|-?\d+L?|".*"|""|.*\.toString\(\)|booleanArrayOf\(.*|invoiceId|offerId|orderId)$""") to null,
        Regex("""^LocalDate\..*""") to "java.time.LocalDate",
        Regex("""^([\w.]+)\(\)$""") to "1", // a constructor
        Regex("""^([\w.]+)\.[A-Z_]+$""") to "1", // an enum value
    )

    @Test fun everyValueCanBeStored() {
        val wrong = mutableListOf<String>(); var seen = 0
        for ((path, form) in forms) {
            val file = File(root, path.removeSuffix("#")); val source = file.readText()
            val imports = Regex("""(?m)^import ([\w.]+(?:\.\*)?)$""").findAll(source).map { it.groupValues[1] }.toList()
            val home = Regex("""(?m)^package ([\w.]+)""").find(source)!!.groupValues[1]
            val declared = Regex("""retain\([^{\n]*id = "([^"]*\.$form\.\w+)"\) \{ (.*) \}""").findAll(source).toList()
            assertTrue("$form: no values found", declared.size > 2)
            for (d in declared) {
                val (id, init) = d.destructured
                if (Unfinished.isTransient(id)) continue
                seen++
                val types = typesOf(init)
                if (types == null) { wrong += "$id: type not recognised, please spell it out: $init"; continue }
                for (t in types) {
                    if (t in simple) continue
                    val c = resolve(t, home, imports)
                    if (c == null) wrong += "$id: class $t not found" else check(c, id, wrong, mutableSetOf())
                }
            }
        }
        assertTrue("only $seen values looked at", seen > 100)
        assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty())
    }

    /** The types named in „mutableStateOf<…>(…)“, or that of the start value; null = not recognised. */
    private fun typesOf(init: String): List<String>? {
        Regex("""^\w+<(.+)>\(.*\)$""").find(init)?.let { m -> return Regex("""[\w.]+""").findAll(m.groupValues[1]).map { it.value }.toList() }
        val value = Regex("""^mutable\w*StateOf\((.*)\)$""").find(init)?.groupValues?.get(1) ?: init
        val (rule, type) = start.firstOrNull { it.first.matches(value) } ?: return null
        return listOfNotNull(if (type == "1") rule.find(value)!!.groupValues[1] else type)
    }

    private val simple = setOf("String", "Long", "Int", "Double", "Boolean", "List", "Map", "Set")

    private fun resolve(name: String, home: String, imports: List<String>): Class<*>? {
        val first = name.substringBefore('.')
        val candidates = listOf(name, "$home.$name") + imports.filter { it.endsWith(".$first") }.map { it + name.removePrefix(first) } +
            imports.filter { it.endsWith(".*") }.map { it.removeSuffix("*") + name }
        for (c in candidates) {
            var n = c
            while (true) {
                runCatching { return Class.forName(n, false, javaClass.classLoader) }
                val dot = n.lastIndexOf('.'); if (dot < 0) break
                n = n.substring(0, dot) + "$" + n.substring(dot + 1)
            }
        }
        return null
    }

    private fun check(t: Type, where: String, wrong: MutableList<String>, done: MutableSet<Type>) {
        if (!done.add(t)) return
        when (t) {
            is ParameterizedType -> { t.actualTypeArguments.forEach { check(it, where, wrong, done) }; check(t.rawType, where, wrong, done) }
            is WildcardType -> t.upperBounds.forEach { check(it, where, wrong, done) }
            is Class<*> -> when {
                t.isPrimitive || t.isEnum -> Unit
                java.util.Collection::class.java.isAssignableFrom(t) || java.util.Map::class.java.isAssignableFrom(t) -> Unit
                !java.io.Serializable::class.java.isAssignableFrom(t) -> wrong += "$where: ${t.name} is not Serializable"
                t.name.startsWith("java.") -> if (listOf("java.lang.", "java.util.", "java.time.", "java.math.").none { t.name.startsWith(it) }) wrong += "$where: ${t.name} is refused when it is read"
                !t.name.startsWith("de.chc.rechnung.") -> wrong += "$where: ${t.name} is refused when it is read"
                else -> {
                    t.declaredFields.filter { !Modifier.isStatic(it.modifiers) && !Modifier.isTransient(it.modifiers) }.forEach { check(it.genericType, "$where (${t.simpleName}.${it.name})", wrong, done) }
                    t.superclass?.takeIf { it != Any::class.java }?.let { check(it, where, wrong, done) }
                    if (Modifier.isAbstract(t.modifiers)) t.declaredClasses.filter { t.isAssignableFrom(it) }.forEach { check(it, where, wrong, done) }
                }
            }
        }
    }
}
