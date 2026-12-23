package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * An e-invoice received from a supplier (0.9.1). The original file is kept unchanged under
 * `filesDir/received/<storedName>` (so it is part of the backup); this row only holds what the
 * list needs. The full content is parsed again from the file when the invoice is opened.
 */
@Entity(
    tableName = "received_invoices",
    foreignKeys = [ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["supplierId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("supplierId")],
)
data class ReceivedInvoice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** File name inside `filesDir/received/`. */
    val storedName: String,
    /** Name of the file as it was received. */
    val originalName: String,
    /** Epoch millis when it was added to the app. */
    val receivedAt: Long,
    val sellerName: String,
    val number: String,
    val issueDate: LocalDate?,
    val dueDate: LocalDate?,
    val grandTotal: Double?,
    val currency: String,
    /** "CII" or "UBL". */
    val syntax: String,
    /** "PDF" or "XML". */
    val sourceKind: String,
    val isCreditNote: Boolean = false,
    /** Marked as paid by the user (only a reminder for them, no booking). */
    val paid: Boolean = false,
    /** 761 (schema 38, A5): seller's VAT-ID, else tax number, normalised (see ReceivedInvoices.taxKey); "" = none. */
    @ColumnInfo(defaultValue = "''")
    val sellerTaxId: String = "",
    /** Einkauf (schema 39): „Zur Bestellung zuordnen“ for the whole invoice. No FK, so deleting an order is free. */
    val purchaseOrderId: Long? = null,
    /** Schema 43 (S, 20.12.): the contact the user confirmed for this sender („Das ist es“); null = not confirmed. */
    val supplierId: Long? = null
)

@Dao
interface ReceivedInvoiceDao {
    @Query("SELECT * FROM received_invoices ORDER BY receivedAt DESC")
    fun observeAll(): Flow<List<ReceivedInvoice>>

    @Query("SELECT * FROM received_invoices ORDER BY receivedAt DESC")
    suspend fun getAll(): List<ReceivedInvoice>

    @Query("SELECT * FROM received_invoices WHERE id = :id")
    suspend fun getById(id: Long): ReceivedInvoice?

    @Query("SELECT * FROM received_invoices WHERE id = :id")
    fun observeById(id: Long): Flow<ReceivedInvoice?>

    @Upsert
    suspend fun upsert(r: ReceivedInvoice): Long

    // Changes to a stored invoice write their own column only, so a screen's older copy cannot undo another change.
    @Query("UPDATE received_invoices SET paid = :paid WHERE id = :id")
    suspend fun setPaid(id: Long, paid: Boolean)

    @Query("UPDATE received_invoices SET purchaseOrderId = :orderId WHERE id = :id")
    suspend fun setPurchaseOrder(id: Long, orderId: Long?)

    @Query("UPDATE received_invoices SET supplierId = :supplierId WHERE id = :id")
    suspend fun setSupplier(id: Long, supplierId: Long?)

    @Query("DELETE FROM received_invoices WHERE id = :id")
    suspend fun delete(id: Long)
}
