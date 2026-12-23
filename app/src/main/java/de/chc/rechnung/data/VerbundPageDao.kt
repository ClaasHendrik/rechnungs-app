package de.chc.rechnung.data

import androidx.room.Dao
import androidx.room.Query

/** Kontor's long lists for the module apps in pages (VerbundPaging): rows with an id after [after], by id. No tables. */
@Dao
interface VerbundPageDao {
    @Query("SELECT * FROM customers WHERE contactRole IN (:roles) AND id > :after ORDER BY id LIMIT :limit")
    suspend fun customers(roles: List<ContactRole>, after: Long, limit: Int): List<Customer>

    @Query("SELECT * FROM orders WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun orders(after: Long, limit: Int): List<Order>

    @Query("SELECT * FROM offers WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun offers(after: Long, limit: Int): List<Offer>

    @Query("SELECT * FROM invoices WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun invoices(after: Long, limit: Int): List<Invoice>
}
