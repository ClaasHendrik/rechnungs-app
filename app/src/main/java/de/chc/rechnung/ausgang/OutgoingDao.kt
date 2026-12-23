package de.chc.rechnung.ausgang

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import de.chc.rechnung.data.BankLineLink
import kotlinx.coroutines.flow.Flow

/**
 * Links between outgoing payments and what they paid (schema 44), Kontor only. The payments themselves belong to Belege and
 * come through [de.chc.rechnung.belege.BelegePaymentSource]. A match never writes the payment's status: it is open while
 * its links add up to less than its amount and it is not „Ohne Beleg erledigt“.
 */
@Dao
interface OutgoingDao {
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
}
