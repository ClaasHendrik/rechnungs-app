package de.chc.rechnung.domain

/*
 * DESKTOP PORT (D-W2) of the constants in app/src/main/java/de/chc/rechnung/domain/CustomerNumbers.kt,
 * which the shared Validation.kt needs. The original's lookups need Room's AppDatabase. W2 (new customers
 * from a reserved PC range) will need more of it – revisit then.
 */
object CustomerNumbers {
    const val FIRST = 10001L
    const val CASH_SALE = "10000"
    const val MAX_LENGTH = 10
}
