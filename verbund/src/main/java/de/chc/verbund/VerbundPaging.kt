package de.chc.verbund

import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

/**
 * Long lists in pages (C7, 23.12.2026): an answer between two apps must stay far below Android's 1 MB.
 *
 * The caller adds [KEY_AFTER] (the last row id it has, 0 at the start) and [KEY_LIMIT] to the call's extras; the request
 * itself stays as it is. Kontor answers the rows with a larger id, ordered by id, and adds [KEY_NEXT] when more follow.
 * Without these extras Kontor answers the whole list as before (older app); an answer without [KEY_NEXT] is complete
 * (also from an older Kontor, which ignores the extras).
 *
 * Where Kontor's order is neither the id order nor visible in the row itself, each paged row carries [KEY_SORT] and the
 * caller sorts by it, highest first.
 *
 * Pages go by row id and ids are never reused, so a row added or deleted between two pages neither doubles nor hides
 * another one: a new row has a higher id and comes with a later page. The caller sorts the whole list itself.
 * A row *changed* between two pages can still be old, or stay out of a filtered list; Kontor's change notice reloads.
 */
object VerbundPaging {
    const val KEY_AFTER = "page.after"
    const val KEY_LIMIT = "page.limit"
    const val KEY_NEXT = "page.next"
    /** A field of a row, not of the answer Bundle. */
    const val KEY_SORT = "page.sort"
    const val ROWS = 200
    /** For lists whose rows carry their lines. */
    const val ROWS_WITH_LINES = 100
    /** A page also ends after this many characters (notes have no length limit): about 200 KB on the way. */
    const val MAX_CHARS = 100_000
    private const val MAX_ROWS = 1000

    data class Request(val after: Long, val limit: Int)

    fun extras(after: Long, limit: Int) = Bundle().apply { putLong(KEY_AFTER, after); putInt(KEY_LIMIT, limit) }

    /** What the caller asked for, or null: the whole list. */
    fun request(extras: Bundle?): Request? {
        val limit = extras?.getInt(KEY_LIMIT, 0) ?: 0
        return if (limit <= 0) null else Request(extras!!.getLong(KEY_AFTER, 0L), limit.coerceAtMost(MAX_ROWS))
    }

    /**
     * One page of the answer. [rows] are the rows after [Request.after], ordered by id, at most limit + 1 of them (the
     * extra one only says that more follow). [wrap] makes the contract's JSON text from the row array.
     */
    inline fun <T> page(request: Request, rows: List<T>, id: (T) -> Long, json: (T) -> JSONObject, wrap: (JSONArray) -> String = { it.toString() }): Bundle {
        val out = JSONArray()
        var chars = 0
        var n = 0
        while (n < rows.size && n < request.limit && chars < MAX_CHARS) {
            val o = json(rows[n])
            chars += o.toString().length
            out.put(o)
            n++
        }
        return Bundle().apply {
            putString("json", wrap(out))
            if (n < rows.size) putLong(KEY_NEXT, id(rows[n - 1]))
        }
    }

    /**
     * A page of a list Kontor builds anyway (hundreds of rows): [all] in the order Kontor shows it. The page is cut by id
     * and each row carries its place as [KEY_SORT]; [json] is only asked for the rows of this page.
     */
    inline fun <T> pageOf(request: Request, all: List<T>, crossinline id: (T) -> Long, json: (T) -> JSONObject): Bundle =
        page(request, all.indices.filter { id(all[it]) > request.after }.sortedBy { id(all[it]) }.take(request.limit + 1),
            { id(all[it]) }, { json(all[it]).put(KEY_SORT, -it) })

    /** The caller's side: one page's rows with their [KEY_SORT]. Throws unless [json] is exactly these rows. */
    fun <T> sortable(json: String, rows: List<T>): List<Pair<T, Long>> {
        val raw = JSONArray(json) // an error answer is not an array
        check(rows.size == raw.length())
        return rows.mapIndexed { i, row -> row to raw.getJSONObject(i).optLong(KEY_SORT) }
    }

    /** The whole list in Kontor's order: highest sort value first; rows without one stay in the order they came. */
    fun <T> inOrder(rows: List<Pair<T, Long>>): List<T> = rows.sortedByDescending { it.second }.map { it.first }

    /** The `after` of the next page, or null when the list is complete. */
    fun next(answer: Bundle): Long? = if (answer.containsKey(KEY_NEXT)) answer.getLong(KEY_NEXT) else null

    /**
     * Reads a list page by page. [read] gets the extras for one call and answers that page's rows and [next]; it throws
     * when a page gets no usable answer, so a part of a list is never taken for the whole.
     */
    inline fun <T> all(limit: Int, read: (Bundle) -> Pair<List<T>, Long?>): List<T> {
        val out = ArrayList<T>()
        var after = 0L
        while (true) {
            val (rows, next) = read(extras(after, limit))
            out.addAll(rows)
            if (next == null) return out
            check(next > after) { "Paging does not advance: $next after $after" }
            after = next
        }
    }
}
