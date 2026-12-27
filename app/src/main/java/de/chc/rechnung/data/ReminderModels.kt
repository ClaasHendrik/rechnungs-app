package de.chc.rechnung.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * One payment reminder sent for an invoice (0.8.0, Mahnwesen): level 1 = Zahlungserinnerung,
 * 2 = 1. Mahnung, 3 = 2. Mahnung. Recorded when the letter is created; the letter itself is
 * re-rendered from this row and the invoice, so it can be shared or printed again later.
 * Deleted together with its invoice (practice data); finalized invoices are never deleted.
 */
@Entity(
    tableName = "reminders",
    foreignKeys = [ForeignKey(entity = Invoice::class, parentColumns = ["id"], childColumns = ["invoiceId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("invoiceId")]
)
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val level: Int,
    val date: LocalDate,
    /** New payment deadline stated in the letter. */
    val deadline: LocalDate,
    /** Reminder fee requested in the letter (0 = none). Not added to the invoice itself. */
    val fee: Double = 0.0,
    /** What the letter asks for without the fee (as printed): the open amount of the invoice, with instalments only what was due. */
    val openAmount: Double = 0.0,
    /** Schema 45: the oldest open instalment when the letter was written. Empty: one payment, or a letter from before. */
    @ColumnInfo(defaultValue = "NULL") val firstInstallment: Int? = null,
    /** Schema 45: what was open beside [openAmount] and by plan only due later (as printed). */
    @ColumnInfo(defaultValue = "0") val laterAmount: Double = 0.0
) {
    val title: String get() = levelTitle(level)

    companion object {
        const val MAX_LEVEL = 3
        fun levelTitle(level: Int) = when (level) { 1 -> "Zahlungserinnerung"; 2 -> "1. Mahnung"; else -> "2. Mahnung" }
    }
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE invoiceId = :invoiceId ORDER BY level, date")
    fun observeForInvoice(invoiceId: Long): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE invoiceId = :invoiceId ORDER BY level, date")
    suspend fun getForInvoice(invoiceId: Long): List<Reminder>

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<Reminder>

    @Query("SELECT * FROM reminders")
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: Long): Reminder?

    @Upsert
    suspend fun upsert(reminder: Reminder): Long
}
