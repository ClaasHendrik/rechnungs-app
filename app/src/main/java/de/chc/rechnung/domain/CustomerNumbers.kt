package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase

/**
 * Customer numbers (D15): digits only, unique. The next free number is one
 * above the highest numeric number in use, starting at 10001 (10000 is
 * reserved for the shared cash-sale customer "Barverkauf").
 */
object CustomerNumbers {
    const val FIRST = 10001L
    const val CASH_SALE = "10000"
    const val MAX_LENGTH = 10

    fun nextFree(existing: Collection<String>): String {
        val max = existing.mapNotNull { it.trim().toLongOrNull() }.maxOrNull()
        return maxOf(FIRST, (max ?: 0L) + 1).toString()
    }

    suspend fun nextFree(db: AppDatabase): String = nextFree(db.customerDao().allNumbers())

    /** Error text for the field, or null if [number] is fine (blank = not set, allowed while entering a customer). */
    suspend fun problem(db: AppDatabase, number: String, ownCustomerId: Long): String? {
        val n = number.trim()
        if (n.isEmpty()) return null
        Validation.customerNumber(n)?.let { return it }
        val other = db.customerDao().getByNumber(n)
        return if (other != null && other.id != ownCustomerId) "Nummer $n hat schon: ${other.name}" else null
    }
}
