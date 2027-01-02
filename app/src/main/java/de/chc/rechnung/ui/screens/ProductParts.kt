package de.chc.rechnung.ui.screens

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.Product
import de.chc.rechnung.ui.components.Clash
import de.chc.rechnung.ui.components.ClashAnswer
import de.chc.rechnung.ui.components.FormPart
import de.chc.rechnung.ui.components.FormStart
import de.chc.rechnung.ui.components.merge
import java.text.NumberFormat
import java.util.Locale

/** 773: an article in parts, so that its form saves only what the user has changed. */
object ProductParts {
    private fun euro(v: Double) = NumberFormat.getCurrencyInstance(Locale.GERMANY).format(v)

    /** @param attributes how the user reads „Merkmale“. Every column of [Product] is in exactly one part (test). */
    fun all(kleinunternehmer: Boolean, attributes: (Product) -> String): List<FormPart<Product>> = listOf(
        FormPart("name", "Bezeichnung", { it.name }, { it.name }) { a, b -> a.copy(name = b.name) },
        FormPart("description", "Beschreibung", { it.description }, { it.description }) { a, b -> a.copy(description = b.description) },
        FormPart("catalogGroup", "Warengruppe", { it.catalogGroup }, { it.catalogGroup }) { a, b -> a.copy(catalogGroup = b.catalogGroup) },
        FormPart("unit", "Einheit", { "${it.unitId} ${it.unit}" }, { it.unit }) { a, b -> a.copy(unitId = b.unitId, unit = b.unit) },
        // A net price means something else with another tax rate, so the two are one.
        FormPart("price", "Preis", { "${it.defaultUnitPriceNet} ${it.defaultTaxRate.name}" },
            { if (kleinunternehmer) euro(it.defaultUnitPriceNet) else "${euro(it.defaultUnitPriceNet)} netto, ${it.defaultTaxRate.label}" }
        ) { a, b -> a.copy(defaultUnitPriceNet = b.defaultUnitPriceNet, defaultTaxRate = b.defaultTaxRate) },
        FormPart("purchase", "Dieser Artikel ist für / Einkaufspreis netto", { "${it.productUse.name} ${it.purchasePriceNet}" },
            { p -> listOfNotNull(p.productUse.label, p.purchasePriceNet?.let(::euro)).joinToString(", ") }
        ) { a, b -> a.copy(productUse = b.productUse, purchasePriceNet = b.purchasePriceNet) },
        FormPart("attributes", "Merkmale", { AttributeJson.decode(it.attributeValuesJson).toSortedMap().toString() }, attributes) { a, b ->
            a.copy(attributeValuesJson = b.attributeValuesJson)
        }
    )

    /** Saves [entered]; returns what the user has to decide first, and then nothing is written. A deleted article is saved again. */
    suspend fun save(db: AppDatabase, entered: Product, parts: List<FormPart<Product>>, start: FormStart, answers: Map<String, ClashAnswer>): List<Clash> =
        db.withTransaction {
            val now = if (entered.id > 0L) db.productDao().getById(entered.id) else null
            if (now == null) { db.productDao().upsert(entered); return@withTransaction emptyList() }
            val merged = parts.merge(start, entered, now, answers)
            if (merged.clashes.isEmpty()) db.productDao().upsert(merged.record)
            merged.clashes
        }

    /** The price table: only the price, on the article as it is now. */
    suspend fun savePrice(db: AppDatabase, id: Long, net: Double) = db.withTransaction {
        db.productDao().getById(id)?.let { db.productDao().upsert(it.copy(defaultUnitPriceNet = net)) }
    }
}
