package de.chc.rechnung.data

/** SQLite before Android 12 takes at most 999 bound values in one statement: every unlimited "IN (:ids)" goes in blocks. */
const val SQL_BLOCK = 900

/**
 * Calls [block] with the ids in ascending blocks of at most [SQL_BLOCK], each id once. A query sorted by the id first
 * therefore keeps its order over all blocks. Writes need a surrounding transaction (@Transaction on the DAO method).
 */
inline fun <R> inBlocks(ids: List<Long>, block: (List<Long>) -> R): List<R> = ids.distinct().sorted().chunked(SQL_BLOCK).map(block)
