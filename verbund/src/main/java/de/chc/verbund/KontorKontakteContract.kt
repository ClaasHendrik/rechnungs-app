package de.chc.verbund

import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

/**
 * Record matching (S, 20.12.2026; M #48.2, Claas's answers in the S chat): a name/address that was scanned (later also a
 * received e-invoice) is compared with Kontor's customers and suppliers. Kontor owns the data and the matching; the
 * Scanner only asks ([MATCH]) and, after the user confirmed, sends what to take over ([SUPPLEMENT]). Nothing is merged
 * or changed without that confirmation.
 *
 * Wire format as in the other contracts: a Bundle with one string [KEY_JSON]; an older Kontor answers null (the Scanner
 * then just shows no suggestion).
 */
object KontorKontakteContract {
    const val KEY_JSON = "json"

    /** arg = [Query] → JSON array of [Candidate], best first, at most 3; empty when nothing fits well enough. */
    const val MATCH = "kontakte.match"
    /** arg = [Supplement] → [Answer] with the updated [Candidate]. */
    const val SUPPLEMENT = "kontakte.supplement"

    /** Who is looked for: CUSTOMER (own old invoice, customer list), SUPPLIER (receipt / received invoice) or "" (any). */
    data class Query(
        val name: String = "", val street: String = "", val houseNumber: String = "", val postalCode: String = "", val city: String = "",
        val phone: String = "", val email: String = "", val vatId: String = "", val iban: String = "", val role: String = "",
    )
    /** One field that differs (or is missing in Kontor): [field] = ADDRESS · PHONE · EMAIL · VAT_ID · IBAN. */
    data class Difference(val field: String, val label: String, val saved: String, val scanned: String)
    data class Candidate(
        val id: Long, val number: String = "", val name: String, val address: String = "", val roleLabel: String = "",
        /** 0–100, only for ordering; the user sees [reasons]. */
        val score: Int = 0, val reasons: List<String> = emptyList(), val differences: List<Difference> = emptyList(),
    )
    /**
     * What the user chose to take over into contact [id]. [addressMode]: NONE · CHANGED (the scanned address replaces the
     * Rechnungsadresse; the old one goes to the background log) · ADDITIONAL (added as a further address). Null fields stay.
     */
    data class Supplement(
        val id: Long, val addressMode: String = "NONE",
        val street: String = "", val houseNumber: String = "", val postalCode: String = "", val city: String = "",
        val phone: String? = null, val email: String? = null, val vatId: String? = null, val iban: String? = null,
    )
    data class Answer<T>(val value: T?, val error: String? = null) { val ok get() = value != null && error == null }

    const val UNCLEAR = "Kontor hat nicht verständlich geantwortet. Bitte aktualisieren Sie Kontor und den Scanner."

    // ---- JSON -----------------------------------------------------------------------------------------------------
    fun bundle(json: String) = Bundle().apply { putString(KEY_JSON, json) }
    fun json(b: Bundle?): String? = b?.getString(KEY_JSON)
    private fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else ""
    private fun JSONObject.strOrNull(k: String) = if (has(k) && !isNull(k)) getString(k) else null
    private fun Any?.orNull(): Any = this ?: JSONObject.NULL

    fun queryJson(q: Query) = JSONObject().put("name", q.name).put("street", q.street).put("houseNumber", q.houseNumber)
        .put("postalCode", q.postalCode).put("city", q.city).put("phone", q.phone).put("email", q.email)
        .put("vatId", q.vatId).put("iban", q.iban).put("role", q.role).toString()
    fun query(json: String?): Query? = runCatching {
        val o = JSONObject(json ?: return null)
        Query(o.str("name"), o.str("street"), o.str("houseNumber"), o.str("postalCode"), o.str("city"),
            o.str("phone"), o.str("email"), o.str("vatId"), o.str("iban"), o.str("role"))
    }.getOrNull()

    private fun candidateObj(c: Candidate) = JSONObject().put("id", c.id).put("number", c.number).put("name", c.name)
        .put("address", c.address).put("roleLabel", c.roleLabel).put("score", c.score).put("reasons", JSONArray(c.reasons))
        .put("differences", JSONArray(c.differences.map { d ->
            JSONObject().put("field", d.field).put("label", d.label).put("saved", d.saved).put("scanned", d.scanned)
        }))
    private fun candidateOf(o: JSONObject) = Candidate(o.getLong("id"), o.str("number"), o.str("name"), o.str("address"), o.str("roleLabel"),
        o.optInt("score"),
        o.optJSONArray("reasons")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
        o.optJSONArray("differences")?.let { a -> (0 until a.length()).map { i ->
            val d = a.getJSONObject(i); Difference(d.str("field"), d.str("label"), d.str("saved"), d.str("scanned"))
        } } ?: emptyList())
    fun candidatesJson(list: List<Candidate>) = JSONArray(list.map(::candidateObj)).toString()
    fun candidates(json: String?): List<Candidate> = runCatching {
        val a = JSONArray(json ?: return emptyList()); (0 until a.length()).map { candidateOf(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())
    fun candidateJson(c: Candidate) = candidateObj(c).toString()

    fun supplementJson(s: Supplement) = JSONObject().put("id", s.id).put("addressMode", s.addressMode).put("street", s.street)
        .put("houseNumber", s.houseNumber).put("postalCode", s.postalCode).put("city", s.city)
        .put("phone", s.phone.orNull()).put("email", s.email.orNull()).put("vatId", s.vatId.orNull()).put("iban", s.iban.orNull()).toString()
    fun supplement(json: String?): Supplement? = runCatching {
        val o = JSONObject(json ?: return null)
        Supplement(o.getLong("id"), o.str("addressMode").ifBlank { "NONE" }, o.str("street"), o.str("houseNumber"), o.str("postalCode"),
            o.str("city"), o.strOrNull("phone"), o.strOrNull("email"), o.strOrNull("vatId"), o.strOrNull("iban"))
    }.getOrNull()

    fun okJson(valueJson: String) = JSONObject().put("ok", true).put("value", JSONObject(valueJson)).toString()
    fun errorJson(message: String) = JSONObject().put("ok", false).put("error", message).toString()
    fun answer(json: String?): Answer<Candidate> = try {
        val o = JSONObject(json ?: return Answer(null, UNCLEAR))
        if (!o.optBoolean("ok")) Answer(null, o.str("error").ifBlank { UNCLEAR })
        else Answer(candidateOf(o.getJSONObject("value")), null)
    } catch (e: org.json.JSONException) { Answer(null, UNCLEAR) }
}
