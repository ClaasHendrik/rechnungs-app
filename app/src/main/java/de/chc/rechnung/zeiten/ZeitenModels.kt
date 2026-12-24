package de.chc.rechnung.zeiten

import de.chc.rechnung.data.inBlocks
import androidx.room.Transaction
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/*
 * Module "Zeiten & Projekte" (build 736, Claas 15.12.2026: Go for the first version).
 *
 * Lives in its own package and in the one shared AppDatabase (schema 34). Nothing is copied that another module
 * already holds: a project points at the customer (customers), the offer it came from (offers), a time entry at the
 * catalogue item that gives the hourly rate (products) and at the invoice it was billed on (invoices).
 * Only values that must not change afterwards are stored as a snapshot on the entry (activity name, rate, VAT rate) –
 * the same reasoning as invoice lines, which also keep their own copy of name and price.
 *
 * Other modules use it only through [ZeitenSource] (reading) and invoicing through [DraftInvoiceFromProject].
 */

/** A project / Baustelle / Objekt. The customer is optional (internal work); invoicing needs one. */
@Entity(
    tableName = "projects",
    foreignKeys = [
        // Like invoices, offers and orders: a customer with projects cannot be deleted.
        ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.RESTRICT),
        // The offer is only a reference; removing it (practice data) keeps the project.
        ForeignKey(entity = Offer::class, parentColumns = ["id"], childColumns = ["offerId"], onDelete = ForeignKey.SET_NULL),
        // 738: the order, likewise only a reference.
        ForeignKey(entity = Order::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("customerId"), Index("offerId"), Index("orderId")]
)
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val customerId: Long? = null,
    /** The offer this project carries out; its hour lines are shown as "angeboten" next to the recorded hours. */
    val offerId: Long? = null,
    /** 738: the order this project carries out; its hour lines are shown as "beauftragt" next to the recorded hours. */
    val orderId: Long? = null,
    /** If false, the work happens at the customer's address. If true, the site address below is used (and becomes the invoice's delivery address). */
    val siteAddressEnabled: Boolean = false,
    val siteStreet: String = "",
    val siteHouseNumber: String = "",
    val sitePostalCode: String = "",
    val siteCity: String = "",
    val notes: String = "",
    /** Set when the project is closed („abgeschlossen“); closed projects move to the bottom of the list. */
    val closedAt: LocalDate? = null,
    val createdAt: Long = System.currentTimeMillis(),
) : java.io.Serializable {
    val isClosed: Boolean get() = closedAt != null
    val siteLine: String get() = listOf(
        de.chc.rechnung.domain.Address.streetLine(siteStreet, siteHouseNumber),
        "$sitePostalCode $siteCity".trim()
    ).filter { it.isNotBlank() }.joinToString(", ")
}

/**
 * One block of working time of one person on one project.
 * [minutes] is the worked time (from–to minus break, or a typed duration). [startMinute]/[endMinute] are minutes after
 * midnight, null when only a duration was typed.
 */
@Entity(
    tableName = "time_entries",
    foreignKeys = [
        ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE),
        // The entry keeps its own snapshot of activity and rate, so a deleted catalogue item changes nothing.
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.SET_NULL),
        // Deleting the draft invoice releases the entries again ("noch nicht abgerechnet").
        ForeignKey(entity = Invoice::class, parentColumns = ["id"], childColumns = ["invoiceId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("projectId"), Index("productId"), Index("invoiceId"), Index("date")]
)
data class TimeEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val date: LocalDate,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    val breakMinutes: Int = 0,
    val minutes: Int,
    /** Who worked („Klaus“, „Geselle 1“). Free text; earlier names are offered again so nothing is typed twice. */
    val worker: String = "",
    /** Catalogue item („Artikel & Leistungen“) the rate came from; null for a rate typed by hand. */
    val productId: Long? = null,
    /** Snapshot of the activity name (the catalogue item's name, or typed). */
    val activity: String = "",
    /** Snapshot of the net hourly rate at entry time. */
    val hourlyRateNet: Double = 0.0,
    val taxRateType: TaxRateType = TaxRateType.STANDARD,
    /** False for internal time (workshop, travel not charged, admin): recorded, never invoiced. */
    val billable: Boolean = true,
    val description: String = "",
    /** The invoice (draft or issued) this entry was billed on; null = not billed yet. */
    val invoiceId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) : java.io.Serializable {
    val isBilled: Boolean get() = invoiceId != null
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY (closedAt IS NOT NULL), name COLLATE NOCASE")
    fun observeAll(): Flow<List<Project>>

    @Query("SELECT * FROM projects ORDER BY (closedAt IS NOT NULL), name COLLATE NOCASE")
    suspend fun getAll(): List<Project>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): Project?

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observe(id: Long): Flow<Project?>

    @Query("SELECT * FROM projects WHERE offerId = :offerId ORDER BY id LIMIT 1")
    suspend fun forOffer(offerId: Long): Project?

    @Query("SELECT * FROM projects WHERE orderId = :orderId ORDER BY id LIMIT 1")
    suspend fun forOrder(orderId: Long): Project?

    @Query("SELECT * FROM projects WHERE customerId = :customerId ORDER BY (closedAt IS NOT NULL), name COLLATE NOCASE")
    suspend fun forCustomer(customerId: Long): List<Project>

    @Query("SELECT COUNT(*) FROM projects WHERE customerId = :customerId")
    suspend fun countForCustomer(customerId: Long): Int

    @Upsert
    suspend fun upsert(p: Project): Long

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface TimeEntryDao {
    @Query("SELECT * FROM time_entries ORDER BY date DESC, startMinute DESC, id DESC")
    fun observeAll(): Flow<List<TimeEntry>>

    /** Newest day first, within a day in the order of the day. */
    @Query("SELECT * FROM time_entries WHERE projectId = :projectId ORDER BY date DESC, startMinute, id")
    fun observeForProject(projectId: Long): Flow<List<TimeEntry>>

    @Query("SELECT * FROM time_entries WHERE projectId = :projectId ORDER BY date, startMinute, id")
    suspend fun forProject(projectId: Long): List<TimeEntry>

    @Query("SELECT * FROM time_entries ORDER BY date, id")
    suspend fun getAll(): List<TimeEntry>

    @Query("SELECT * FROM time_entries WHERE id = :id")
    suspend fun getById(id: Long): TimeEntry?

    @Query("SELECT * FROM time_entries WHERE invoiceId = :invoiceId ORDER BY date, id")
    suspend fun forInvoice(invoiceId: Long): List<TimeEntry>

    /** Storno: the hours on a cancelled invoice are no longer billed. Returns the number of entries released. */
    @Query("UPDATE time_entries SET invoiceId = NULL WHERE invoiceId = :invoiceId")
    suspend fun releaseInvoice(invoiceId: Long): Int

    /** Names used before, most recent first – offered in the entry form. */
    @Query("SELECT worker FROM time_entries WHERE worker <> '' GROUP BY worker ORDER BY MAX(id) DESC LIMIT 12")
    suspend fun recentWorkers(): List<String>

    @Upsert
    suspend fun upsert(e: TimeEntry): Long

    /** Several rows, all or none (Room runs a list upsert in one transaction). */
    @Upsert
    suspend fun upsertAll(list: List<TimeEntry>): List<Long>

    @Transaction
    suspend fun markBilled(ids: List<Long>, invoiceId: Long): Int = inBlocks(ids) { markBilledBlock(it, invoiceId) }.sum()

    /** One block of [markBilled]; call that one. */
    @Query("UPDATE time_entries SET invoiceId = :invoiceId WHERE id IN (:ids) AND invoiceId IS NULL")
    suspend fun markBilledBlock(ids: List<Long>, invoiceId: Long): Int

    @Query("DELETE FROM time_entries WHERE id = :id")
    suspend fun delete(id: Long)
}
