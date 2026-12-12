package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Customer>>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): Customer?

    // A real UPSERT (INSERT ... ON CONFLICT DO UPDATE), not @Insert(REPLACE):
    // REPLACE deletes-then-reinserts on a primary-key conflict, and since
    // invoices reference customerId with ON DELETE RESTRICT, that delete step
    // would fail with a foreign-key-constraint crash the moment you try to
    // save an edit to a customer who already has any invoice. @Upsert avoids
    // the delete entirely, so editing an existing customer's address always
    // works, invoices or not.
    @Upsert
    suspend fun upsert(customer: Customer): Long

    @Delete
    suspend fun delete(customer: Customer)

    @Query("SELECT * FROM customers")
    suspend fun getAll(): List<Customer>

    @Query("SELECT * FROM customers WHERE customerNumber = :number LIMIT 1")
    suspend fun getByNumber(number: String): Customer?

    @Query("SELECT customerNumber FROM customers WHERE customerNumber IS NOT NULL")
    suspend fun allNumbers(): List<String>
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Product>>

    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<Product>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): Product?

    @Upsert
    suspend fun upsert(product: Product): Long

    @Delete
    suspend fun delete(product: Product)
}

@Dao
interface InvoiceTemplateDao {
    @Query("SELECT * FROM invoice_templates ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<InvoiceTemplate>>

    @Query("SELECT * FROM invoice_templates WHERE id = :id")
    suspend fun getById(id: Long): InvoiceTemplate?

    @Query("SELECT * FROM invoice_templates WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): InvoiceTemplate?

    // Same reasoning as CustomerDao.upsert: invoices reference templateId
    // with ON DELETE RESTRICT, so a used template must be updated in place,
    // never deleted-and-reinserted.
    @Upsert
    suspend fun upsert(template: InvoiceTemplate): Long

    @Delete
    suspend fun delete(template: InvoiceTemplate)

    @Query("UPDATE invoice_templates SET isDefault = 0")
    suspend fun clearDefaults()

    @Transaction
    suspend fun setDefault(templateId: Long) {
        clearDefaults()
        markDefault(templateId)
    }

    @Query("UPDATE invoice_templates SET isDefault = 1 WHERE id = :templateId")
    suspend fun markDefault(templateId: Long)
}

data class InvoiceWithLineItems(
    @Embedded val invoice: Invoice,
    @Relation(parentColumn = "id", entityColumn = "invoiceId")
    val lineItems: List<InvoiceLineItem>
)

@Dao
interface InvoiceDao {
    /** 734 (D5): invoices already made for one period of a recurring plan (storno invoices not counted). */
    @Query("SELECT COUNT(*) FROM invoices WHERE recurringId = :planId AND performanceDate = :periodStart AND cancelsInvoiceId IS NULL")
    suspend fun countForRecurringPeriod(planId: Long, periodStart: java.time.LocalDate): Int

    /** Level B: internal note – the only way it changes (also on finalised documents). Stamps follow by trigger. */
    @Query("UPDATE invoices SET internalNote = :note WHERE id = :id")
    suspend fun setInternalNote(id: Long, note: String)

    /** 727 (H1): records the archived copy once; a second call changes nothing (write-once, see GobdGuards). */
    @Query("UPDATE invoices SET issuedPdfSha256 = :pdf, issuedXmlSha256 = :xml, issuedEInvoice = :eInvoice WHERE id = :id AND issuedPdfSha256 IS NULL")
    suspend fun setIssued(id: Long, pdf: String, xml: String?, eInvoice: Boolean): Int

    /** 727 (H1): issued invoices of this app without an archived copy yet (issued before 727). */
    @Query("SELECT id FROM invoices WHERE status <> 'DRAFT' AND isImported = 0 AND invoiceNumber IS NOT NULL AND issuedPdfSha256 IS NULL ORDER BY id")
    suspend fun idsWithoutArchive(): List<Long>

    @Query("UPDATE invoices SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: InvoiceStatus)


    @Query("SELECT * FROM invoices ORDER BY invoiceDate DESC, COALESCE(invoiceYear, 0) DESC, COALESCE(invoiceSeq, 0) DESC, id DESC")
    fun observeAll(): Flow<List<Invoice>>

    @Query("SELECT * FROM invoices WHERE id = :id")
    suspend fun getById(id: Long): Invoice?

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :id")
    suspend fun getWithLineItems(id: Long): InvoiceWithLineItems?

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :id")
    fun observeWithLineItems(id: Long): Flow<InvoiceWithLineItems?>

    @Upsert
    suspend fun upsert(invoice: Invoice): Long

    @Delete
    suspend fun delete(invoice: Invoice)

    @Query("SELECT COUNT(*) FROM invoices WHERE invoiceNumber IS NOT NULL")
    suspend fun countFinalized(): Int

    /** Highest running number already issued in [year] in number series [series] (finalized or cancelled — numbers are never reused). */
    @Query("SELECT MAX(invoiceSeq) FROM invoices WHERE invoiceYear = :year AND numberSeries = :series")
    suspend fun maxSeqForYear(year: Int, series: String = ""): Int?

    /** Highest running number of [series] over all years (formats that count on across years). */
    @Query("SELECT MAX(invoiceSeq) FROM invoices WHERE numberSeries = :series")
    suspend fun maxSeqAll(series: String = ""): Int?

    /** Invoices that have a number of this app (imported old invoices excluded) – locks the number format. */
    @Query("SELECT COUNT(*) FROM invoices WHERE invoiceNumber IS NOT NULL AND isImported = 0")
    suspend fun countNumbered(): Int

    @Query("SELECT COUNT(*) FROM invoices WHERE invoiceNumber = :number")
    suspend fun countWithNumber(number: String): Int

    @Query("SELECT * FROM invoices")
    suspend fun getAll(): List<Invoice>

    /** The Stornorechnung that cancels [invoiceId], if any. */
    @Query("SELECT * FROM invoices WHERE cancelsInvoiceId = :invoiceId LIMIT 1")
    suspend fun getStornoFor(invoiceId: Long): Invoice?

    /** 732: every invoice of one customer (for Abschlags-/Schlussrechnungen). */
    @Query("SELECT * FROM invoices WHERE customerId = :customerId ORDER BY id")
    suspend fun getAllForCustomer(customerId: Long): List<Invoice>

    @Query("SELECT COUNT(*) FROM invoices WHERE customerId = :customerId")
    suspend fun countForCustomer(customerId: Long): Int

    @Query("SELECT MAX(id) FROM invoices")
    suspend fun maxId(): Long?
}

@Dao
interface InvoiceLineItemDao {
    @Query("SELECT * FROM invoice_line_items WHERE invoiceId = :invoiceId ORDER BY position")
    suspend fun getForInvoice(invoiceId: Long): List<InvoiceLineItem>

    /** Every line item across every invoice - used only to check attribute usage before a
     * category/option delete (see [de.chc.rechnung.domain.AttributeUsage]), not for display. */
    @Query("SELECT * FROM invoice_line_items")
    suspend fun getAll(): List<InvoiceLineItem>

    /** 0.8.0: all line items, observed - the invoice list's views and sorting need every total. */
    @Query("SELECT * FROM invoice_line_items")
    fun observeAll(): Flow<List<InvoiceLineItem>>

    @Upsert
    suspend fun upsert(item: InvoiceLineItem): Long

    @Upsert
    suspend fun upsertAll(items: List<InvoiceLineItem>)

    @Delete
    suspend fun delete(item: InvoiceLineItem)

    @Query("DELETE FROM invoice_line_items WHERE invoiceId = :invoiceId")
    suspend fun deleteForInvoice(invoiceId: Long)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId ORDER BY date, id")
    fun observeForInvoice(invoiceId: Long): Flow<List<Payment>>

    @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId ORDER BY date, id")
    suspend fun getForInvoice(invoiceId: Long): List<Payment>

    /** 0.8.0: all payments, observed (invoice list views). */
    @Query("SELECT * FROM payments")
    fun observeAll(): Flow<List<Payment>>

    @Upsert
    suspend fun upsert(payment: Payment): Long

    @Delete
    suspend fun delete(payment: Payment)
}

data class OrderWithLineItems(
    @Embedded val order: Order,
    @Relation(parentColumn = "id", entityColumn = "orderId")
    val lineItems: List<OrderLineItem>
)

@Dao
interface OrderDao {
    /** Level B: internal note – the only way it changes (also on finalised documents). Stamps follow by trigger. */
    @Query("UPDATE orders SET internalNote = :note WHERE id = :id")
    suspend fun setInternalNote(id: Long, note: String)

    @Query("SELECT * FROM orders ORDER BY orderDate DESC, id DESC")
    fun observeAll(): Flow<List<Order>>

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getById(id: Long): Order?

    @Query("SELECT MAX(deliveryNoteSeq) FROM orders WHERE deliveryNoteYear = :year AND deliveryNoteSeries = :series")
    suspend fun maxDeliveryNoteSeqForYear(year: Int, series: String): Int?

    @Query("SELECT MAX(deliveryNoteSeq) FROM orders WHERE deliveryNoteSeries = :series")
    suspend fun maxDeliveryNoteSeqAll(series: String): Int?

    @Query("SELECT COUNT(*) FROM orders WHERE deliveryNoteNumber IS NOT NULL")
    suspend fun countDeliveryNotes(): Int

    @Query("SELECT COUNT(*) FROM orders WHERE deliveryNoteNumber = :number")
    suspend fun countWithDeliveryNoteNumber(number: String): Int

    @Query("SELECT COUNT(*) FROM orders WHERE customerId = :customerId")
    suspend fun countForCustomer(customerId: Long): Int

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getWithLineItems(id: Long): OrderWithLineItems?

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :id")
    fun observeWithLineItems(id: Long): Flow<OrderWithLineItems?>

    @Upsert
    suspend fun upsert(order: Order): Long

    @Delete
    suspend fun delete(order: Order)
}

@Dao
interface OrderLineItemDao {
    @Query("SELECT * FROM order_line_items WHERE orderId = :orderId ORDER BY position")
    suspend fun getForOrder(orderId: Long): List<OrderLineItem>

    @Upsert
    suspend fun upsertAll(items: List<OrderLineItem>)

    @Delete
    suspend fun delete(item: OrderLineItem)

    @Query("DELETE FROM order_line_items WHERE orderId = :orderId")
    suspend fun deleteForOrder(orderId: Long)
}

data class OfferWithLineItems(
    @Embedded val offer: Offer,
    @Relation(parentColumn = "id", entityColumn = "offerId")
    val lineItems: List<OfferLineItem>
)

@Dao
interface OfferDao {
    /** Level B: internal note – the only way it changes (also on finalised documents). Stamps follow by trigger. */
    @Query("UPDATE offers SET internalNote = :note WHERE id = :id")
    suspend fun setInternalNote(id: Long, note: String)

    @Query("SELECT * FROM offers ORDER BY offerDate DESC, id DESC")
    fun observeAll(): Flow<List<Offer>>

    @Query("SELECT * FROM offers")
    suspend fun getAll(): List<Offer>

    @Query("SELECT * FROM offers WHERE id = :id")
    suspend fun getById(id: Long): Offer?

    @Transaction
    @Query("SELECT * FROM offers WHERE id = :id")
    suspend fun getWithLineItems(id: Long): OfferWithLineItems?

    @Transaction
    @Query("SELECT * FROM offers WHERE id = :id")
    fun observeWithLineItems(id: Long): Flow<OfferWithLineItems?>

    @Upsert
    suspend fun upsert(offer: Offer): Long

    @Delete
    suspend fun delete(offer: Offer)

    /** Highest running number already issued in [year] in number series [series]. */
    @Query("SELECT MAX(offerSeq) FROM offers WHERE offerYear = :year AND numberSeries = :series")
    suspend fun maxSeqForYear(year: Int, series: String = ""): Int?

    @Query("SELECT MAX(offerSeq) FROM offers WHERE numberSeries = :series")
    suspend fun maxSeqAll(series: String = ""): Int?

    @Query("SELECT COUNT(*) FROM offers WHERE offerNumber IS NOT NULL")
    suspend fun countNumbered(): Int

    @Query("SELECT COUNT(*) FROM offers WHERE offerNumber = :number")
    suspend fun countWithNumber(number: String): Int
}

@Dao
interface OfferLineItemDao {
    @Query("SELECT * FROM offer_line_items WHERE offerId = :offerId ORDER BY position")
    suspend fun getForOffer(offerId: Long): List<OfferLineItem>

    @Upsert
    suspend fun upsertAll(items: List<OfferLineItem>)

    @Query("DELETE FROM offer_line_items WHERE offerId = :offerId")
    suspend fun deleteForOffer(offerId: Long)
}
