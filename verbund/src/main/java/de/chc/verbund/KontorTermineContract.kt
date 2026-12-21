package de.chc.verbund

import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Termine app ↔ Kontor (S, 19.12.2026; Claas's Go M #45/#46, scoping docs/planung/CHC-KON-Scoping-Termine-261219-v1.md).
 * The appointments live in Kontor's database (schema 41: appointments, appointment_workers, appointment_skips); the
 * Termine app reads and writes them only through these calls ([Verbund.call], signature permission).
 *
 * Wire format as in [KontorEinkaufContract]: a Bundle with one string [KEY_JSON]; unknown methods answer null (older
 * Kontor → „Bitte Kontor aktualisieren“). Dates ISO („2026-12-19“), times minutes after midnight. Writes answer an
 * [Answer] (the stored [Termin], or a calm German message shown as it is). Kontor announces changes as module "termine".
 */
object KontorTermineContract {
    const val KEY_JSON = "json"
    const val MODULE = "termine"

    // ---- reads ----------------------------------------------------------------------------------------------------
    /** arg = [Range] → [Week]: everything that touches the range (series unexpanded) plus the series' cancelled dates. */
    const val LIST = "termine.list"
    /** arg = id → one [Termin] or null. */
    const val GET = "termine.get"
    /** Kontor's customers for the picker (no drafts): [Kunde] list. */
    const val CUSTOMERS = "termine.customers"
    /** arg = customer id → [Links]: that customer's open orders, offers and projects. */
    const val LINKS = "termine.links"
    /** Worker names already used (appointments and Zeiten), alphabetical: JSON array of strings. */
    const val WORKERS = "termine.workers"

    // ---- writes (arg = request JSON, answer = [Answer]) ----------------------------------------------------------
    /** [Termin] (id 0 = new; workers replace the old ones) → stored [Termin]. */
    const val SAVE = "termine.save"
    /** arg = id → [Answer] with `{"id": n}`. */
    const val DELETE = "termine.delete"
    /** [Skip] (one date of a series does / does not take place) → stored [Termin]. */
    const val SKIP = "termine.skip"
    /**
     * [Done] – a single appointment erledigt (or back to geplant). With [Done.orderDelivered] the linked order is marked
     * geliefert on [Done.date]; with [Done.takeDateForInvoice] that day also becomes the delivery/service date of the
     * order's draft invoice (Claas Q8: the app asks both, Kontor never does it by itself) → stored [Termin].
     * For a series (schema 42) [Done.date] is the start date of the one occurrence: only that date is marked done
     * (or undone); the series stays „geplant“. The order questions apply there too.
     */
    const val DONE = "termine.done"

    // ---- types ----------------------------------------------------------------------------------------------------
    /** One appointment (or the first of a series). Only [title] and [date] are required (Claas Q2). */
    data class Termin(
        val id: Long = 0, val title: String, val kind: String = "SONSTIGES",
        val date: String, val endDate: String? = null, val startMinute: Int? = null, val endMinute: Int? = null,
        val customerId: Long? = null, val orderId: Long? = null, val offerId: Long? = null, val projectId: Long? = null,
        /** CUSTOMER (the customer's address) · OTHER (the fields below) · OWN (at the business). */
        val addressMode: String = "CUSTOMER",
        val street: String = "", val houseNumber: String = "", val postalCode: String = "", val city: String = "",
        val notes: String = "", val status: String = "GEPLANT", val doneAt: String? = null,
        /** null = once; WEEKLY · BIWEEKLY · MONTHLY. [repeatUntil] inclusive, null = open-ended. */
        val repeatRule: String? = null, val repeatUntil: String? = null,
        val phoneCalendar: Boolean = false, val phoneCalendarEventId: Long? = null, val reminderMinutes: Int? = null,
        val workers: List<String> = emptyList(),
        /** Filled by Kontor on reads, for display: customer name and the address the appointment takes place at. */
        val customerName: String = "", val place: String = "", val linkLabel: String = "",
        /** Series only (schema 42, M #48.1): start dates (ISO) marked done one by one; the series itself stays „geplant“. */
        val doneDates: List<String> = emptyList(),
    ) {
        val wholeDay: Boolean get() = startMinute == null
        val isSeries: Boolean get() = repeatRule != null
        val day: LocalDate get() = LocalDate.parse(date)
        val lastDay: LocalDate? get() = endDate?.let(LocalDate::parse)
        val until: LocalDate? get() = repeatUntil?.let(LocalDate::parse)
    }
    data class Range(val from: String, val to: String)
    data class Skip(val id: Long, val date: String, val skipped: Boolean = true)
    data class Week(val termine: List<Termin>, val skips: List<Skip>)
    data class Done(val id: Long, val done: Boolean = true, val date: String, val orderDelivered: Boolean = false, val takeDateForInvoice: Boolean = false)
    data class Kunde(val id: Long, val number: String = "", val name: String, val address: String = "",
                     /** Schema 43: the customer's further delivery addresses (an older Kontor sends none). */
                     val places: List<Place> = emptyList())
    /** A delivery address of a customer, offered as the appointment's place. */
    data class Place(val label: String = "", val street: String = "", val houseNumber: String = "", val postalCode: String = "", val city: String = "")
    /** An order, offer or project to link: [label] like „AU-2026-012 vom 03.12.2026“, [address] the place it gives. */
    data class Link(val id: Long, val label: String, val address: String = "")
    data class Links(val orders: List<Link> = emptyList(), val offers: List<Link> = emptyList(), val projects: List<Link> = emptyList())
    data class Answer<T>(val value: T?, val error: String? = null) { val ok get() = value != null && error == null }

    // ---- JSON -----------------------------------------------------------------------------------------------------
    fun bundle(json: String) = Bundle().apply { putString(KEY_JSON, json) }
    fun json(b: Bundle?): String? = b?.getString(KEY_JSON)
    private fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else ""
    private fun JSONObject.strOrNull(k: String) = if (has(k) && !isNull(k)) getString(k) else null
    private fun JSONObject.longOrNull(k: String) = if (has(k) && !isNull(k)) getLong(k) else null
    private fun JSONObject.intOrNull(k: String) = if (has(k) && !isNull(k)) getInt(k) else null
    private fun Any?.orNull(): Any = this ?: JSONObject.NULL
    private fun <T> listOf(a: JSONArray?, f: (JSONObject) -> T): List<T> = if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }
    private fun <T> list(json: String?, f: (JSONObject) -> T): List<T> = runCatching { listOf(JSONArray(json ?: return emptyList()), f) }.getOrDefault(emptyList())
    private fun <T> one(json: String?, f: (JSONObject) -> T): T? = runCatching { f(JSONObject(json ?: return null)) }.getOrNull()
    private fun <T> array(items: List<T>, f: (T) -> JSONObject) = JSONArray(items.map(f))

    private fun terminObj(t: Termin) = JSONObject().put("id", t.id).put("title", t.title).put("kind", t.kind).put("date", t.date)
        .put("endDate", t.endDate.orNull()).put("startMinute", t.startMinute.orNull()).put("endMinute", t.endMinute.orNull())
        .put("customerId", t.customerId.orNull()).put("orderId", t.orderId.orNull()).put("offerId", t.offerId.orNull()).put("projectId", t.projectId.orNull())
        .put("addressMode", t.addressMode).put("street", t.street).put("houseNumber", t.houseNumber).put("postalCode", t.postalCode).put("city", t.city)
        .put("notes", t.notes).put("status", t.status).put("doneAt", t.doneAt.orNull()).put("repeatRule", t.repeatRule.orNull()).put("repeatUntil", t.repeatUntil.orNull())
        .put("phoneCalendar", t.phoneCalendar).put("phoneCalendarEventId", t.phoneCalendarEventId.orNull()).put("reminderMinutes", t.reminderMinutes.orNull())
        .put("workers", JSONArray(t.workers)).put("customerName", t.customerName).put("place", t.place).put("linkLabel", t.linkLabel)
        .put("doneDates", JSONArray(t.doneDates))
    private fun terminOf(o: JSONObject) = Termin(o.optLong("id"), o.str("title"), o.str("kind").ifBlank { "SONSTIGES" }, o.getString("date"),
        o.strOrNull("endDate"), o.intOrNull("startMinute"), o.intOrNull("endMinute"),
        o.longOrNull("customerId"), o.longOrNull("orderId"), o.longOrNull("offerId"), o.longOrNull("projectId"),
        o.str("addressMode").ifBlank { "CUSTOMER" }, o.str("street"), o.str("houseNumber"), o.str("postalCode"), o.str("city"),
        o.str("notes"), o.str("status").ifBlank { "GEPLANT" }, o.strOrNull("doneAt"), o.strOrNull("repeatRule"), o.strOrNull("repeatUntil"),
        o.optBoolean("phoneCalendar"), o.longOrNull("phoneCalendarEventId"), o.intOrNull("reminderMinutes"),
        o.optJSONArray("workers")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
        o.str("customerName"), o.str("place"), o.str("linkLabel"),
        o.optJSONArray("doneDates")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList())
    fun terminJson(t: Termin) = terminObj(t).toString()
    fun termin(json: String?) = one(json, ::terminOf)

    private fun skipObj(s: Skip) = JSONObject().put("id", s.id).put("date", s.date).put("skipped", s.skipped)
    private fun skipOf(o: JSONObject) = Skip(o.getLong("id"), o.getString("date"), o.optBoolean("skipped", true))
    fun skipJson(s: Skip) = skipObj(s).toString()
    fun skip(json: String?) = one(json, ::skipOf)
    fun rangeJson(r: Range) = JSONObject().put("from", r.from).put("to", r.to).toString()
    fun range(json: String?) = one(json) { Range(it.getString("from"), it.getString("to")) }
    fun weekJson(w: Week) = JSONObject().put("termine", array(w.termine, ::terminObj)).put("skips", array(w.skips, ::skipObj)).toString()
    fun week(json: String?) = one(json) { Week(listOf(it.optJSONArray("termine"), ::terminOf), listOf(it.optJSONArray("skips"), ::skipOf)) }
    fun doneJson(d: Done) = JSONObject().put("id", d.id).put("done", d.done).put("date", d.date).put("orderDelivered", d.orderDelivered)
        .put("takeDateForInvoice", d.takeDateForInvoice).toString()
    fun done(json: String?) = one(json) { Done(it.getLong("id"), it.optBoolean("done", true), it.getString("date"), it.optBoolean("orderDelivered"), it.optBoolean("takeDateForInvoice")) }
    private fun kundeObj(k: Kunde) = JSONObject().put("id", k.id).put("number", k.number).put("name", k.name).put("address", k.address)
        .apply { if (k.places.isNotEmpty()) put("places", org.json.JSONArray(k.places.map { p -> JSONObject().put("label", p.label)
            .put("street", p.street).put("houseNumber", p.houseNumber).put("postalCode", p.postalCode).put("city", p.city) })) }
    fun kundenJson(k: List<Kunde>) = array(k, ::kundeObj).toString()
    fun kunden(json: String?) = list(json) { o -> Kunde(o.getLong("id"), o.str("number"), o.str("name"), o.str("address"),
        o.optJSONArray("places")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { p ->
            Place(p.str("label"), p.str("street"), p.str("houseNumber"), p.str("postalCode"), p.str("city")) } } }.orEmpty()) }
    private fun linkObj(l: Link) = JSONObject().put("id", l.id).put("label", l.label).put("address", l.address)
    private fun linkOf(o: JSONObject) = Link(o.getLong("id"), o.str("label"), o.str("address"))
    fun linksJson(l: Links) = JSONObject().put("orders", array(l.orders, ::linkObj)).put("offers", array(l.offers, ::linkObj))
        .put("projects", array(l.projects, ::linkObj)).toString()
    fun links(json: String?) = one(json) { Links(listOf(it.optJSONArray("orders"), ::linkOf), listOf(it.optJSONArray("offers"), ::linkOf), listOf(it.optJSONArray("projects"), ::linkOf)) }
    fun workersJson(w: List<String>) = JSONArray(w).toString()
    fun workers(json: String?): List<String> = runCatching { JSONArray(json ?: return emptyList()).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())

    fun okJson(valueJson: String) = JSONObject().put("ok", true).put("value", JSONObject(valueJson)).toString()
    fun errorJson(message: String) = JSONObject().put("ok", false).put("error", message).toString()
    fun deletedJson(id: Long) = JSONObject().put("id", id).toString()
    fun deleted(json: String?): Long? = one(json) { it.getLong("id") }
    fun <T> answer(json: String?, decode: (String) -> T?): Answer<T> {
        if (json == null) return Answer(null, NO_ANSWER)
        return try {
            val o = JSONObject(json)
            if (!o.optBoolean("ok")) Answer(null, o.str("error").ifBlank { UNCLEAR })
            else decode(o.getJSONObject("value").toString())?.let { Answer(it, null) } ?: Answer(null, UNCLEAR)
        } catch (e: org.json.JSONException) { Answer(null, UNCLEAR) }
    }
    const val NO_ANSWER = "Kontor hat nicht geantwortet. Bitte prüfen Sie, ob Kontor installiert und aktuell ist."
    const val UNCLEAR = "Kontor hat nicht verständlich geantwortet. Bitte aktualisieren Sie Kontor und die App „Termine“."

    // ---- rules (shared by Kontor and the app; no database) -------------------------------------------------------
    /** One day on which an appointment shows up. [start] = first day of this occurrence, [day] = the day shown. */
    data class Occurrence(val termin: Termin, val start: LocalDate, val day: LocalDate) {
        val isFirstDay: Boolean get() = day == start
        /** Done: a single appointment by its status, a series date by [Termin.doneDates]. */
        val isDone: Boolean get() = if (termin.isSeries) start.toString() in termin.doneDates else termin.status == "ERLEDIGT"
    }

    /** Start dates of [t] in [from]..[to] (a series' dates minus [skipped]); a single appointment has at most one. */
    fun starts(t: Termin, from: LocalDate, to: LocalDate, skipped: Set<LocalDate> = emptySet()): List<LocalDate> {
        val span = spanDays(t)
        val rule = t.repeatRule ?: return kotlin.collections.listOf(t.day).filter { !it.isAfter(to) && !it.plusDays(span).isBefore(from) }
        val until = t.until
        val out = ArrayList<LocalDate>()
        var n = 0L
        while (n <= 5000) { // guard against a broken rule
            val d = step(t.day, rule, n++)
            if (d.isAfter(to) || (until != null && d.isAfter(until))) break
            if (!d.plusDays(span).isBefore(from) && d !in skipped) out += d
        }
        return out
    }

    /** Every day in [from]..[to] on which an appointment of [list] shows up; per day whole-day ones first, then by time (Claas Q10). */
    fun occurrences(list: List<Termin>, from: LocalDate, to: LocalDate, skips: List<Skip> = emptyList()): List<Occurrence> {
        val skipped = skips.filter { it.skipped }.groupBy({ it.id }, { LocalDate.parse(it.date) }).mapValues { it.value.toSet() }
        return list.flatMap { t ->
            starts(t, from, to, skipped[t.id].orEmpty()).flatMap { s ->
                (0..spanDays(t)).map { s.plusDays(it) }.filter { !it.isBefore(from) && !it.isAfter(to) }.map { Occurrence(t, s, it) }
            }
        }.sortedWith(dayOrder)
    }

    val dayOrder: Comparator<Occurrence> = compareBy<Occurrence> { it.day }
        .thenBy { if (it.termin.wholeDay || !it.isFirstDay) -1 else it.termin.startMinute ?: -1 }
        .thenBy { it.termin.title.lowercase() }
        .thenBy { it.termin.id }

    private fun spanDays(t: Termin): Long = t.lastDay?.let { ChronoUnit.DAYS.between(t.day, it).coerceAtLeast(0) } ?: 0

    private fun step(first: LocalDate, rule: String, n: Long): LocalDate = when (rule) {
        "WEEKLY" -> first.plusWeeks(n)
        "BIWEEKLY" -> first.plusWeeks(2 * n)
        else -> first.plusMonths(n) // monthly from the first date: the 31st stays the 31st where the month has one
    }

    fun kindLabel(kind: String): String = when (kind) {
        "BESICHTIGUNG" -> "Besichtigung"; "EINSATZ" -> "Einsatz"; "LIEFERUNG" -> "Lieferung"
        "ABHOLUNG" -> "Abholung"; "ABNAHME" -> "Abnahme"; else -> "Sonstiges"
    }
    val KINDS = kotlin.collections.listOf("EINSATZ", "LIEFERUNG", "BESICHTIGUNG", "ABHOLUNG", "ABNAHME", "SONSTIGES")

    fun repeatLabel(rule: String?): String = when (rule) {
        "WEEKLY" -> "jede Woche"; "BIWEEKLY" -> "alle 2 Wochen"; "MONTHLY" -> "jeden Monat"; else -> "einmalig"
    }

    fun clock(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

    /** „ganztägig“, „08:00“, „08:00–12:30“; later days of a job over several days: „Fortsetzung“. */
    fun timeLabel(o: Occurrence): String {
        if (!o.isFirstDay) return "Fortsetzung"
        val s = o.termin.startMinute ?: return "ganztägig"
        return o.termin.endMinute?.let { "${clock(s)}–${clock(it)}" } ?: clock(s)
    }

    /** "8", "8:30", "8.30", "08:30" → minutes after midnight; null if not a time. */
    fun parseClock(text: String): Int? {
        val parts = text.trim().replace('.', ':').split(':')
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = if (parts.size > 1) parts[1].toIntOrNull() ?: return null else 0
        if (parts.size > 2 || h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
