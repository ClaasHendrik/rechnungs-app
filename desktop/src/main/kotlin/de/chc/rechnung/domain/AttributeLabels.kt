package de.chc.rechnung.domain

import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import org.json.JSONArray
import org.json.JSONObject

/*
 * DESKTOP PORT (D-W2) of the decoders in app/src/main/java/de/chc/rechnung/print/InvoiceSnapshots.kt
 * (`decodeAttributes`, `decodeCustomer`) and of `InvoiceRenderDataLoader.attributesFor`. The originals sit
 * next to Android/DataStore code. Behaviour: an issued invoice uses the data frozen at finalisation,
 * a draft (or an old invoice without snapshot) reads the live catalogue / customer.
 */
object AttributeLabels {
    data class Attributes(val categories: List<AttributeCategory>, val optionsByCategory: Map<Long, List<AttributeOption>>)

    fun decodeAttributes(json: String): Attributes? {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val cats = o.optJSONArray("categories") ?: JSONArray()
        val opts = o.optJSONArray("options") ?: JSONArray()
        val categories = (0 until cats.length()).map { i ->
            val c = cats.getJSONObject(i)
            AttributeCategory(
                id = c.getLong("id"), name = c.optString("name"),
                valueType = runCatching { CategoryValueType.valueOf(c.optString("valueType")) }.getOrDefault(CategoryValueType.SINGLE_SELECT),
                unit = c.optString("unit"), sortOrder = c.optInt("sortOrder")
            )
        }
        val options = (0 until opts.length()).map { i ->
            val x = opts.getJSONObject(i)
            AttributeOption(id = x.getLong("id"), categoryId = x.getLong("categoryId"), label = x.optString("label"), sortOrder = x.optInt("sortOrder"))
        }
        return Attributes(categories, options.groupBy { it.categoryId })
    }

    fun forInvoice(invoice: Invoice, liveCategories: List<AttributeCategory>, liveOptions: List<AttributeOption>): Attributes {
        if (invoice.status != InvoiceStatus.DRAFT) {
            invoice.attributeSnapshotJson?.let { decodeAttributes(it) }?.let { return it }
        }
        return Attributes(liveCategories, liveOptions.groupBy { it.categoryId })
    }

    /** Line text as printed: description plus attribute summary (AttributeFormatter, shared). */
    fun describe(description: String, attributeValuesJson: String, attrs: Attributes): String {
        val summary = AttributeFormatter.compactSummary(AttributeJson.decode(attributeValuesJson), attrs.categories, attrs.optionsByCategory)
        return AttributeFormatter.describe(description, summary)
    }

    /** The customer as printed on an issued invoice (frozen snapshot, H1), else null. */
    fun frozenCustomer(invoice: Invoice): Customer? {
        val json = invoice.customerSnapshotJson ?: return null
        if (invoice.status == InvoiceStatus.DRAFT) return null
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return Customer(
            id = invoice.customerId,
            name = o.optString("name"), street = o.optString("street"), houseNumber = o.optString("houseNumber"),
            postalCode = o.optString("postalCode"), city = o.optString("city"), country = o.optString("country", "Deutschland"),
            email = o.optString("email"), phone = o.optString("phone"), vatId = o.optString("vatId"),
            taxStatus = runCatching { CustomerTaxStatus.valueOf(o.optString("taxStatus")) }.getOrDefault(CustomerTaxStatus.DOMESTIC_PRIVATE),
            buyerReference = o.optString("buyerReference"),
            customerNumber = invoice.customerNumber
        )
    }
}
