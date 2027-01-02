package de.chc.rechnung.domain

import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.ui.components.ClashAnswer
import de.chc.rechnung.ui.components.FormPart
import de.chc.rechnung.ui.components.FormStart
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 773: what a form knows when it changes a stored record: what it started from and what the user has decided since. */
class FormEdit(val start: FormStart, val answers: Map<String, ClashAnswer>, val kleinunternehmer: Boolean)

/** Positions as one part: a position alone has no meaning without the others and the total. */
internal object LineTexts {
    private fun euro(v: Number) = NumberFormat.getCurrencyInstance(Locale.GERMANY).format(v)
    private fun number(v: Double) = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 3 }.format(v)

    fun value(lines: List<InvoiceLineItem>) = lines.sortedBy { it.position }.map {
        it.copy(id = 0, invoiceId = 0, position = 0, attributeValuesJson = AttributeJson.decode(it.attributeValuesJson).toSortedMap().toString())
    }.toString()

    /** Every position and the total: „2 RM Buche (ofenfertig) zu 90,00 €“. [details] are the Merkmale of a position, see [lineDetails]. */
    fun show(lines: List<InvoiceLineItem>, kleinunternehmer: Boolean, discountPercent: Int = 0, details: (InvoiceLineItem) -> String = { "" }): String {
        if (lines.isEmpty()) return "keine Positionen"
        fun net(l: InvoiceLineItem) = if (kleinunternehmer) "" else " netto, ${number(l.taxRateType.rate * 100)} % USt"
        return lines.sortedBy { it.position }.joinToString("\n") {
            "${number(it.quantity)} ${it.unit} ${AttributeFormatter.describe(it.description, details(it))} zu ${euro(it.unitPriceNet)}${net(it)}"
        } + (if (discountPercent == 0) "" else "\nRabatt: $discountPercent %") + "\nGesamt: " + euro(TaxCalculator.calculateInvoiceTotals(lines, kleinunternehmer, discountPercent).grossTotal)
    }
}

/** The Merkmale of a position as the user reads them; two versions of it may differ in nothing else. */
internal suspend fun lineDetails(db: de.chc.rechnung.data.AppDatabase): (InvoiceLineItem) -> String {
    val categories = db.attributeCategoryDao().getAll()
    val options = db.attributeOptionDao().getAll().groupBy { it.categoryId }
    return { AttributeFormatter.compactSummary(AttributeJson.decode(it.attributeValuesJson), categories, options) }
}

internal fun deliveryText(on: Boolean, name: String, street: String, no: String, plz: String, city: String) =
    if (!on) "keine eigene" else listOf(name, "$street $no".trim(), "$plz $city".trim()).filter(String::isNotBlank).joinToString(", ")

internal data class OrderRecord(val order: Order, val lines: List<OrderLineItem>)

/** 773: an order in parts, so that its form saves only what the user has changed. Steps, numbers and the internal note have their own ways. */
internal object OrderParts {
    private fun lines(r: OrderRecord) = r.lines.map {
        InvoiceLineItem(invoiceId = 0, position = it.position, description = it.description, quantity = it.quantity, unit = it.unit, unitPriceNet = it.unitPriceNet,
            taxRateType = it.taxRateType, attributeValuesJson = it.attributeValuesJson, sourceProductId = it.sourceProductId)
    }

    fun all(kleinunternehmer: Boolean, customerNames: Map<Long, String> = emptyMap(), details: (InvoiceLineItem) -> String = { "" }): List<FormPart<OrderRecord>> = listOf(
        FormPart("customer", "Kunde", { "${it.order.customerId}" }, { customerNames[it.order.customerId].orEmpty() }, "where") { a, b -> a.copy(order = a.order.copy(customerId = b.order.customerId)) },
        FormPart("orderDate", "Auftragsdatum", { "${it.order.orderDate}" }, { it.order.orderDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) }) { a, b ->
            a.copy(order = a.order.copy(orderDate = b.order.orderDate))
        },
        FormPart("notes", "Notizen", { it.order.notes }, { it.order.notes }) { a, b -> a.copy(order = a.order.copy(notes = b.order.notes)) },
        FormPart("delivery", "Lieferadresse", { it.order.run { listOf(deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity, deliveryPostalConfirmed).toString() } },
            { it.order.run { deliveryText(deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity) } }, "where") { a, b ->
            a.copy(order = a.order.copy(deliveryAddressEnabled = b.order.deliveryAddressEnabled, deliveryName = b.order.deliveryName, deliveryStreet = b.order.deliveryStreet,
                deliveryHouseNumber = b.order.deliveryHouseNumber, deliveryPostalCode = b.order.deliveryPostalCode, deliveryCity = b.order.deliveryCity,
                deliveryPostalConfirmed = b.order.deliveryPostalConfirmed))
        },
        FormPart("lines", "Positionen", { LineTexts.value(lines(it)) }, { LineTexts.show(lines(it), kleinunternehmer, details = details) }) { a, b -> a.copy(lines = b.lines) },
    )
}
