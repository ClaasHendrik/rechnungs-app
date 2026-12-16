package de.chc.rechnung.print

import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.InvoiceLineItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Encodes the recipient/issuer data snapshotted onto an [de.chc.rechnung.data.Invoice] at
 * finalization (pre-launch audit, H1) — see the field doc on `Invoice.customerSnapshotJson`.
 * Plain manual JSON (same style as [de.chc.rechnung.data.AttributeJson]), not the full
 * [de.chc.rechnung.data.BusinessSettingsRepository.exportRaw] dump: that covers every
 * preference including internal counters and one-time flags, which have no place on a
 * single invoice's snapshot.
 */
object InvoiceSnapshots {

    fun encodeCustomer(c: Customer): String = JSONObject().apply {
        put("name", c.name); put("street", c.street); put("houseNumber", c.houseNumber)
        put("postalCode", c.postalCode); put("city", c.city); put("country", c.country)
        put("email", c.email); put("phone", c.phone); put("vatId", c.vatId)
        put("taxStatus", c.taxStatus.name); put("buyerReference", c.buyerReference)
    }.toString()

    fun decodeCustomer(json: String, fallbackId: Long, fallbackCustomerNumber: String?): Customer? {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return Customer(
            id = fallbackId,
            name = o.optString("name"), street = o.optString("street"), houseNumber = o.optString("houseNumber"),
            postalCode = o.optString("postalCode"), city = o.optString("city"), country = o.optString("country", "Deutschland"),
            email = o.optString("email"), phone = o.optString("phone"), vatId = o.optString("vatId"),
            taxStatus = runCatching { CustomerTaxStatus.valueOf(o.optString("taxStatus")) }.getOrDefault(CustomerTaxStatus.DOMESTIC_PRIVATE),
            buyerReference = o.optString("buyerReference"),
            customerNumber = fallbackCustomerNumber
        )
    }

    /** Only the fields actually printed on an invoice - not the counters/flags that live in [BusinessSettings] too. */
    fun encodeIssuer(b: BusinessSettings): String = JSONObject().apply {
        put("businessName", b.businessName); put("ownerName", b.ownerName)
        put("street", b.street); put("houseNumber", b.houseNumber); put("postalCode", b.postalCode); put("city", b.city); put("country", b.country)
        put("email", b.email); put("phone", b.phone); put("phoneLabel", b.phoneLabel); put("headerExtraLine", b.headerExtraLine)
        put("taxNumber", b.taxNumber); put("vatId", b.vatId)
        put("iban", b.iban); put("bic", b.bic); put("bankName", b.bankName); put("accountHolder", b.accountHolder)
        put("introText", b.introText); put("closingText", b.closingText); put("confirmationText", b.confirmationText)
    }.toString()

    fun decodeIssuer(json: String): BusinessSettings? {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return BusinessSettings(
            businessName = o.optString("businessName"), ownerName = o.optString("ownerName"),
            street = o.optString("street"), houseNumber = o.optString("houseNumber"), postalCode = o.optString("postalCode"),
            city = o.optString("city"), country = o.optString("country", "Deutschland"),
            email = o.optString("email"), phone = o.optString("phone"), phoneLabel = o.optString("phoneLabel", "Tel."),
            headerExtraLine = o.optString("headerExtraLine"),
            taxNumber = o.optString("taxNumber"), vatId = o.optString("vatId"),
            iban = o.optString("iban"), bic = o.optString("bic"), bankName = o.optString("bankName"), accountHolder = o.optString("accountHolder"),
            introText = o.optString("introText"), closingText = o.optString("closingText"), confirmationText = o.optString("confirmationText")
        )
    }

    /** Categories and options as frozen on one invoice (see `Invoice.attributeSnapshotJson`). */
    data class Attributes(val categories: List<AttributeCategory>, val optionsByCategory: Map<Long, List<AttributeOption>>)

    /** Only the categories (and their options) the given lines actually use. */
    fun encodeAttributes(lines: List<InvoiceLineItem>, categories: List<AttributeCategory>, options: List<AttributeOption>): String {
        val used = lines.flatMap { AttributeJson.decode(it.attributeValuesJson).keys }.toSet()
        return JSONObject().apply {
            put("categories", JSONArray().apply {
                categories.filter { it.id in used }.forEach { c ->
                    put(JSONObject().apply { put("id", c.id); put("name", c.name); put("valueType", c.valueType.name); put("unit", c.unit); put("sortOrder", c.sortOrder) })
                }
            })
            put("options", JSONArray().apply {
                options.filter { it.categoryId in used }.forEach { o ->
                    put(JSONObject().apply { put("id", o.id); put("categoryId", o.categoryId); put("label", o.label); put("sortOrder", o.sortOrder) })
                }
            })
        }.toString()
    }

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
}
