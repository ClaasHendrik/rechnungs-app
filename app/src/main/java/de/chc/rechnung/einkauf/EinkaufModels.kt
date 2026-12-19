/*
 * Einkauf (schema 39, Z): the module's data lives in Kontor's database and is read/written by the Einkauf app only
 * through the Verbund provider (M #47, handover B1). Design: docs/einkauf/kontor-einkauf-tables-39.md.
 * Lager (Part D) is not built – no stock fields.
 */
package de.chc.rechnung.einkauf

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.data.TaxRateType
import java.time.LocalDate

/** Optional extra data of a contact with role Lieferant/Beides. The contact itself stays in `customers`. */
@Entity(
    tableName = "supplier_details",
    foreignKeys = [ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["contactId"], onDelete = ForeignKey.CASCADE)]
)
data class SupplierDetails(
    @PrimaryKey val contactId: Long,
    /** Our customer number at this supplier. */
    val ourCustomerNumber: String = "",
    val orderEmail: String = "",
    val orderPhone: String = "",
    /** Ansprechpartner (handover C1). */
    val contactPerson: String = "",
    /** Lieferbedingungen, free text, e.g. „frei Haus ab 500 €“ (C1). */
    val deliveryTerms: String = "",
    val minOrderNet: Double? = null,
    val deliveryDays: Int? = null,
    val paymentTermsDays: Int? = null,
    val notes: String = "",
    val updatedAt: Long = 0
)

/** Where an article can be bought and at what net price. At most one preferred source per article (code). */
@Entity(
    tableName = "product_sources",
    foreignKeys = [
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["supplierId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("productId"), Index("supplierId")]
)
data class ProductSource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val supplierId: Long,
    val supplierItemNumber: String = "",
    val purchasePriceNet: Double,
    val packUnit: String = "",
    @ColumnInfo(defaultValue = "1.0") val packQuantity: Double = 1.0,
    val preferred: Boolean = false,
    val priceDate: LocalDate? = null,
    val notes: String = "",
    /** Lieferzeit in Tagen for this source (C1). */
    val leadTimeDays: Int? = null,
    /** Last net unit price actually paid, from an assigned supplier invoice (C3), and its invoice date. */
    val lastPaidNet: Double? = null,
    val lastPaidDate: LocalDate? = null
)

enum class PurchaseOrderStatus(val label: String) {
    BESTELLT("bestellt"), TEILWEISE_GELIEFERT("teilweise geliefert"), GELIEFERT("geliefert"), STORNIERT("storniert")
}

/** Purchase order, number `B-YYYY-NNN` per device, restarting every year; a cancelled order keeps its number. */
@Entity(
    tableName = "purchase_orders",
    foreignKeys = [ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["supplierId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("supplierId"), Index(value = ["number"], unique = true), Index(value = ["year", "seq"])]
)
data class PurchaseOrder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val year: Int,
    val seq: Int,
    val supplierId: Long,
    val orderDate: LocalDate,
    val expectedDate: LocalDate? = null,
    val status: PurchaseOrderStatus = PurchaseOrderStatus.BESTELLT,
    val notes: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

@Entity(
    tableName = "purchase_order_lines",
    foreignKeys = [
        ForeignKey(entity = PurchaseOrder::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("orderId"), Index("productId")]
)
data class PurchaseOrderLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val position: Int,
    val productId: Long? = null,
    val description: String,
    val quantity: Double,
    val unit: String,
    val unitPriceNet: Double,
    val taxRate: TaxRateType = TaxRateType.STANDARD,
    @ColumnInfo(defaultValue = "0.0") val receivedQuantity: Double = 0.0,
    /** The supplier's article number, prefilled from the source; printed on the order (C1). */
    val supplierItemNumber: String = ""
)

enum class SplitKind(val label: String) { WARE("Ware/Material"), BETRIEBSAUSGABE("Betriebsausgabe") }

/** Per-line split of a received supplier invoice (Part E). No row = not decided yet. */
@Entity(
    tableName = "received_invoice_splits",
    foreignKeys = [
        ForeignKey(entity = ReceivedInvoice::class, parentColumns = ["id"], childColumns = ["receivedInvoiceId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = PurchaseOrder::class, parentColumns = ["id"], childColumns = ["purchaseOrderId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index(value = ["receivedInvoiceId", "lineIndex"], unique = true), Index("purchaseOrderId")]
)
data class ReceivedInvoiceSplit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receivedInvoiceId: Long,
    val lineIndex: Int,
    val kind: SplitKind,
    val purchaseOrderId: Long? = null,
    val suggested: Boolean = false
)

@Dao
interface EinkaufDao {
    @Upsert suspend fun upsertSupplierDetails(d: SupplierDetails)
    @Query("SELECT * FROM supplier_details WHERE contactId = :contactId") suspend fun supplierDetails(contactId: Long): SupplierDetails?
    @Query("SELECT * FROM supplier_details") suspend fun allSupplierDetails(): List<SupplierDetails>

    @Upsert suspend fun upsertSource(s: ProductSource): Long
    @Query("DELETE FROM product_sources WHERE id = :id") suspend fun deleteSource(id: Long)
    @Query("SELECT * FROM product_sources WHERE productId = :productId ORDER BY preferred DESC, purchasePriceNet") suspend fun sourcesFor(productId: Long): List<ProductSource>
    @Query("SELECT * FROM product_sources") suspend fun allSources(): List<ProductSource>
    @Query("UPDATE product_sources SET preferred = 0 WHERE productId = :productId AND id != :keepId") suspend fun clearPreferred(productId: Long, keepId: Long)

    @Upsert suspend fun upsertOrder(o: PurchaseOrder): Long
    @Query("SELECT * FROM purchase_orders WHERE id = :id") suspend fun order(id: Long): PurchaseOrder?
    @Query("SELECT * FROM purchase_orders ORDER BY year DESC, seq DESC") suspend fun allOrders(): List<PurchaseOrder>
    @Query("SELECT MAX(seq) FROM purchase_orders WHERE year = :year") suspend fun maxSeq(year: Int): Int?

    @Upsert suspend fun upsertLine(l: PurchaseOrderLine): Long
    @Query("SELECT * FROM purchase_order_lines WHERE orderId = :orderId ORDER BY position") suspend fun lines(orderId: Long): List<PurchaseOrderLine>
    @Query("DELETE FROM purchase_order_lines WHERE orderId = :orderId") suspend fun deleteLines(orderId: Long)

    @Upsert suspend fun upsertSplit(s: ReceivedInvoiceSplit): Long
    @Query("SELECT * FROM received_invoice_splits WHERE receivedInvoiceId = :id ORDER BY lineIndex") suspend fun splits(id: Long): List<ReceivedInvoiceSplit>
    @Query("DELETE FROM received_invoice_splits WHERE receivedInvoiceId = :id") suspend fun deleteSplits(id: Long)
}

// ---- Lager (Part D, Claas 19.12.: built now too) -----------------------------------------------------------------------

/** An article whose stock is kept. Movements count only from [trackedSince] on, so switching on starts from zero. */
@Entity(
    tableName = "stock_items",
    foreignKeys = [ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE)]
)
data class StockItem(
    @PrimaryKey val productId: Long,
    val tracked: Boolean = true,
    val minStock: Double? = null,
    val trackedSince: LocalDate,
    val updatedAt: Long = 0
)

enum class StockKind(val label: String) {
    WARENEINGANG("Wareneingang"), LIEFERUNG("Lieferung"), RECHNUNG("Rechnung"), KORREKTUR("Korrektur")
}

/**
 * Append-only: stock = sum of movements. Nothing is overwritten; a correction or a reversal is a new movement.
 * [documentKey] ("po:7", "order:12", "invoice:40") lets Kontor book only the difference to what a document already booked.
 */
@Entity(
    tableName = "stock_movements",
    foreignKeys = [ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("productId"), Index("documentKey")]
)
data class StockMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val date: LocalDate,
    val quantity: Double,
    val kind: StockKind,
    val documentKey: String? = null,
    val note: String = "",
    val createdAt: Long = 0
)

@Dao
interface LagerDao {
    @Upsert suspend fun upsertItem(i: StockItem)
    @Query("SELECT * FROM stock_items") suspend fun items(): List<StockItem>
    @Query("SELECT * FROM stock_items WHERE productId = :productId") suspend fun item(productId: Long): StockItem?
    @androidx.room.Insert suspend fun insert(m: StockMovement): Long
    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY date DESC, id DESC") suspend fun movements(productId: Long): List<StockMovement>
    @Query("SELECT * FROM stock_movements WHERE documentKey IS NOT NULL") suspend fun documentMovements(): List<StockMovement>
    @Query("SELECT COALESCE(SUM(quantity), 0) FROM stock_movements WHERE productId = :productId") suspend fun stock(productId: Long): Double
}
