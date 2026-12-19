package de.chc.rechnung.zeiten

import de.chc.rechnung.data.TaxRateType
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Zeiten rows as JSON for the Verbund (M #41, Claas 19.12.: Zeiten's data lives in Kontor's DB). Shared by Kontor's
 * handler and the Zeiten app's remote DAOs (same pattern as Z's BelegeJson), so both sides read and write exactly the
 * same fields. Dates ISO, amounts as JSON numbers (the columns are REAL), enums by name.
 */
object ZeitenJson {
    private fun JSONObject.longOrNull(k: String): Long? = if (!has(k) || isNull(k)) null else getLong(k)
    private fun JSONObject.intOrNull(k: String): Int? = if (!has(k) || isNull(k)) null else getInt(k)
    private fun JSONObject.dateOrNull(k: String): LocalDate? = if (!has(k) || isNull(k)) null else LocalDate.parse(getString(k))
    private fun n(v: Any?): Any = v ?: JSONObject.NULL

    fun project(p: Project) = JSONObject().apply {
        put("id", p.id); put("name", p.name); put("customerId", n(p.customerId)); put("offerId", n(p.offerId)); put("orderId", n(p.orderId))
        put("siteAddressEnabled", p.siteAddressEnabled); put("siteStreet", p.siteStreet); put("siteHouseNumber", p.siteHouseNumber)
        put("sitePostalCode", p.sitePostalCode); put("siteCity", p.siteCity); put("notes", p.notes)
        put("closedAt", n(p.closedAt?.toString())); put("createdAt", p.createdAt)
    }
    fun project(o: JSONObject) = Project(
        id = o.optLong("id"), name = o.getString("name"), customerId = o.longOrNull("customerId"), offerId = o.longOrNull("offerId"),
        orderId = o.longOrNull("orderId"), siteAddressEnabled = o.optBoolean("siteAddressEnabled"), siteStreet = o.optString("siteStreet"),
        siteHouseNumber = o.optString("siteHouseNumber"), sitePostalCode = o.optString("sitePostalCode"), siteCity = o.optString("siteCity"),
        notes = o.optString("notes"), closedAt = o.dateOrNull("closedAt"), createdAt = o.optLong("createdAt", System.currentTimeMillis()),
    )

    fun entry(e: TimeEntry) = JSONObject().apply {
        put("id", e.id); put("projectId", e.projectId); put("date", e.date.toString()); put("startMinute", n(e.startMinute))
        put("endMinute", n(e.endMinute)); put("breakMinutes", e.breakMinutes); put("minutes", e.minutes); put("worker", e.worker)
        put("productId", n(e.productId)); put("activity", e.activity); put("hourlyRateNet", e.hourlyRateNet)
        put("taxRateType", e.taxRateType.name); put("billable", e.billable); put("description", e.description)
        put("invoiceId", n(e.invoiceId)); put("createdAt", e.createdAt)
    }
    fun entry(o: JSONObject) = TimeEntry(
        id = o.optLong("id"), projectId = o.getLong("projectId"), date = LocalDate.parse(o.getString("date")),
        startMinute = o.intOrNull("startMinute"), endMinute = o.intOrNull("endMinute"), breakMinutes = o.optInt("breakMinutes"),
        minutes = o.getInt("minutes"), worker = o.optString("worker"), productId = o.longOrNull("productId"), activity = o.optString("activity"),
        hourlyRateNet = o.optDouble("hourlyRateNet", 0.0),
        taxRateType = TaxRateType.entries.firstOrNull { it.name == o.optString("taxRateType") } ?: TaxRateType.STANDARD,
        billable = o.optBoolean("billable", true), description = o.optString("description"), invoiceId = o.longOrNull("invoiceId"),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
    )

    fun <T> array(items: List<T>, f: (T) -> JSONObject) = JSONArray(items.map(f))
    fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> = if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }
    fun ids(a: JSONArray): List<Long> = (0 until a.length()).map { a.getLong(it) }
}
