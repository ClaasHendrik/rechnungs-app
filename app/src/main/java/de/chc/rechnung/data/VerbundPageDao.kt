package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.Query
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.termine.Appointment
import java.time.LocalDate

/** Kontor's long lists for the module apps in pages (VerbundPaging): rows with an id after [after], by id. No tables. */
@Dao
interface VerbundPageDao {
    @Query("SELECT * FROM customers WHERE contactRole IN (:roles) AND id > :after ORDER BY id LIMIT :limit")
    suspend fun customers(roles: List<ContactRole>, after: Long, limit: Int): List<Customer>

    @Query("SELECT * FROM customers WHERE contactRole = :role AND isDraft = 0 AND id > :after ORDER BY id LIMIT :limit")
    suspend fun savedCustomers(role: ContactRole, after: Long, limit: Int): List<Customer>

    @Query("SELECT * FROM purchase_orders WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun purchaseOrders(after: Long, limit: Int): List<PurchaseOrder>

    @Query("SELECT * FROM received_invoices WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun receivedInvoices(after: Long, limit: Int): List<ReceivedInvoice>

    /** The rows of AppointmentDao.touching, by id. */
    @Query(
        "SELECT * FROM appointments WHERE date <= :to AND (" +
            "(repeatRule IS NULL AND COALESCE(endDate, date) >= :from) OR " +
            "(repeatRule IS NOT NULL AND (repeatUntil IS NULL OR repeatUntil >= :from))) " +
            "AND id > :after ORDER BY id LIMIT :limit"
    )
    suspend fun appointments(from: LocalDate, to: LocalDate, after: Long, limit: Int): List<Appointment>

    @Query("SELECT * FROM orders WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun orders(after: Long, limit: Int): List<Order>

    @Query("SELECT * FROM offers WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun offers(after: Long, limit: Int): List<Offer>

    @Query("SELECT * FROM invoices WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun invoices(after: Long, limit: Int): List<Invoice>
}
