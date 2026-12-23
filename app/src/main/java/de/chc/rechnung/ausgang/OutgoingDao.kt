package de.chc.rechnung.ausgang

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.data.BankLineLink
import kotlinx.coroutines.flow.Flow

/**
 * Outgoing payments and their links (schema 44). Kontor only and separate from BankLineDao, because the Belege app
 * implements that one over the Verbund. A match never writes `bank_lines.status`: a payment is open while its links add
 * up to less than its amount and it is not IGNORED („Ohne Beleg erledigt“).
 */
@Dao
interface OutgoingDao {
    @Query("SELECT * FROM bank_lines WHERE amount < 0 ORDER BY bookingDate DESC, id DESC")
    fun observePayments(): Flow<List<BankLine>>

    @Query("SELECT * FROM bank_lines WHERE amount < 0 ORDER BY bookingDate DESC, id DESC")
    suspend fun payments(): List<BankLine>

    @Query("SELECT * FROM bank_lines WHERE id = :id AND amount < 0")
    suspend fun payment(id: Long): BankLine?

    @Query("SELECT * FROM bank_line_links ORDER BY id")
    fun observeLinks(): Flow<List<BankLineLink>>

    @Query("SELECT * FROM bank_line_links ORDER BY id")
    suspend fun links(): List<BankLineLink>

    @Query("SELECT * FROM bank_line_links WHERE id = :id")
    suspend fun link(id: Long): BankLineLink?

    @Query("SELECT * FROM bank_line_links WHERE bankLineId = :lineId ORDER BY id")
    suspend fun linksOfPayment(lineId: Long): List<BankLineLink>

    @Query("SELECT * FROM bank_line_links WHERE expenseId = :id ORDER BY id")
    suspend fun linksOfExpense(id: Long): List<BankLineLink>

    @Query("SELECT * FROM bank_line_links WHERE receivedInvoiceId = :id ORDER BY id")
    suspend fun linksOfInvoice(id: Long): List<BankLineLink>

    @Insert
    suspend fun insert(link: BankLineLink): Long

    @Query("DELETE FROM bank_line_links WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE bank_line_links SET setPaid = 0 WHERE receivedInvoiceId = :invoiceId")
    suspend fun clearSetPaid(invoiceId: Long)

    /** Changes the status only when it still is [from]; returns the number of changed rows. */
    @Query("UPDATE bank_lines SET status = :to WHERE id = :id AND amount < 0 AND status = :from")
    suspend fun changeStatus(id: Long, from: String, to: String): Int
}
