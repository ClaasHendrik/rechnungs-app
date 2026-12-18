package de.chc.rechnung.scanner

/**
 * Scanner spike (S, 18.12.2026; M #11–#14): the pages of one scan, in order. Immutable: every action returns a new
 * list, so the capture screen can keep it in state and undo is trivial. [P] is whatever holds a page (a file, a bitmap);
 * the scanner module stays free of imports from the rest of the app (it becomes its own app, M #12).
 */
data class ScanPages<P>(val pages: List<P> = emptyList()) {
    val size: Int get() = pages.size

    fun add(page: P) = copy(pages = pages + page)

    /** Replaces page [index] (0-based) with a new shot. */
    fun retake(index: Int, page: P) = copy(pages = pages.toMutableList().also { it[index] = page })

    fun remove(index: Int) = copy(pages = pages.filterIndexed { i, _ -> i != index })

    /** Moves page [from] to position [to]; the pages in between shift by one. */
    fun move(from: Int, to: Int): ScanPages<P> {
        if (from == to) return this
        val l = pages.toMutableList(); val p = l.removeAt(from); l.add(to.coerceIn(0, l.size), p)
        return copy(pages = l)
    }
}
