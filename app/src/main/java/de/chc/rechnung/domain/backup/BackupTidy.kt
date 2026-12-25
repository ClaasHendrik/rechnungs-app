package de.chc.rechnung.domain.backup

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** 772: which older copies may go once a new one is written. Only decides, touches no file. */
internal object BackupTidy {
    private class Copy<T>(val item: T, val at: LocalDateTime, val number: Int, val again: Int, val size: Long?)

    private val minutes = DateTimeFormatter.ofPattern("uuuu-MM-dd_HHmm").withResolverStyle(ResolverStyle.STRICT)
    private val seconds = DateTimeFormatter.ofPattern("uuuu-MM-dd_HHmmss").withResolverStyle(ResolverStyle.STRICT)
    /** „_2“: a second one in the same minute; „ (1)“: the storage found the name taken. */
    private val rest = Regex("""(\d{4}-\d\d-\d\d_\d{4}(?:\d\d)?)(?:_manuell|_auto)?(?:_(\d{1,6}))?(?: ?\((\d{1,6})\))?\.(?:zip|rabk)""")

    private fun <T> read(item: T, name: String, prefix: String, size: Long?): Copy<T>? {
        if (!name.startsWith(prefix)) return null
        val m = rest.matchEntire(name.removePrefix(prefix)) ?: return null
        val at = m.groupValues[1].let { t -> runCatching { LocalDateTime.parse(t, if (t.length == 15) minutes else seconds) }.getOrNull() } ?: return null
        return Copy(item, at, m.groupValues[2].toIntOrNull() ?: 1, m.groupValues[3].toIntOrNull() ?: 0, size)
    }

    /**
     * Of [copies] stay: the one just [written], with it the [newest] newest, and the newest of each of the last [days] days
     * that have one. Everything whose name is not exactly ours stays, too.
     *
     * - A copy dated more than a day after the one just written was made with a wrong clock and counts as the oldest. The day
     *   is for a second phone with the same folder, for travelling and for the hour that comes twice.
     * - [size] 0: nothing in it, takes no place. Null: the storage does not say, counts like any other.
     * - Over [budget] further copies of a day go first, then the oldest days. The one just written and the newest of another
     *   day (or the next newest, if there is no other day) always stay.
     */
    fun <T> toDelete(copies: List<T>, written: T, prefix: String, newest: Int, days: Int, budget: Long? = null, name: (T) -> String, size: (T) -> Long?): List<T> {
        val ours = copies.mapNotNull { read(it, name(it), prefix, size(it)) }
        val new = ours.firstOrNull { it.item == written } ?: return emptyList()
        val clockWasAhead = new.at.plusDays(1)
        val order = ours.sortedWith(
            compareByDescending<Copy<T>> { it === new }.thenByDescending { it.at <= clockWasAhead }.thenByDescending { it.at }
                .thenByDescending { it.number }.thenByDescending { it.again }
        )
        val full = order.filter { it === new || it.size != 0L }
        val firstOfDay = full.distinctBy { it.at.toLocalDate() }
        val stay = (full.take(newest) + firstOfDay.take(days)).toMutableSet()
        if (budget != null) {
            val always = setOf(new, firstOfDay.getOrNull(1).takeIf { days > 0 } ?: full.getOrNull(1))
            val mayGo = stay.filter { it !in always }.sortedWith(compareBy<Copy<T>> { days > 0 && it in firstOfDay }.thenByDescending { order.indexOf(it) })
            var total = stay.sumOf { it.size ?: 0L }
            for (c in mayGo) if (total > budget) { stay -= c; total -= c.size ?: 0L }
        }
        val last = order.indexOfLast { it in stay }
        return order.filterIndexed { i, c -> c !in stay && (c.size != 0L || i > last) }.map { it.item }
    }
}
