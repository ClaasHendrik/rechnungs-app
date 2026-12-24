package de.chc.rechnung.termine

import de.chc.rechnung.data.inBlocks
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.PrimaryKey
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.Order
import de.chc.rechnung.zeiten.Project
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/*
 * Module "Termine & Einsatzplanung" (Claas 19.12.2026: Go, M #45/#46; scoping docs/planung/CHC-KON-Scoping-Termine-261219-v1.md).
 *
 * The data lives in Kontor's one database (schema 41, cut by the release manager); the separate app „Termine“
 * (de.chc.termine) reads and writes it only through the Verbund, like Belege, Zeiten and Einkauf.
 * Planning side only (Claas Q3): no employee view; workers are free-text names like in Zeiten.
 * Nothing is copied that another module holds: customer, order, offer and project are references; the address is the
 * place of the appointment (like a project's site address), because it often differs from the customer's address.
 */

/** Kinds of appointment (stored as text, shown in German by KontorTermineContract.kindLabel). */
object TerminKind {
    const val BESICHTIGUNG = "BESICHTIGUNG"
    const val EINSATZ = "EINSATZ"
    const val LIEFERUNG = "LIEFERUNG"
    const val ABHOLUNG = "ABHOLUNG"
    const val ABNAHME = "ABNAHME"
    const val SONSTIGES = "SONSTIGES"
    val all = listOf(EINSATZ, LIEFERUNG, BESICHTIGUNG, ABHOLUNG, ABNAHME, SONSTIGES)
}

object TerminStatus {
    const val GEPLANT = "GEPLANT"
    const val ERLEDIGT = "ERLEDIGT"
    const val ABGESAGT = "ABGESAGT"
}

/** Simple repeat rules (Claas Q5); single dates of a series can be cancelled ([AppointmentSkip]). */
object TerminRepeat {
    const val WEEKLY = "WEEKLY"
    const val BIWEEKLY = "BIWEEKLY"
    const val MONTHLY = "MONTHLY"
}

/** Where the appointment takes place. */
object TerminAddress {
    /** At the customer's address (nothing stored here). */
    const val CUSTOMER = "CUSTOMER"
    /** At the address below (a site, a delivery address). */
    const val OTHER = "OTHER"
    /** At the own business (no address shown). */
    const val OWN = "OWN"
}

/**
 * One appointment, or the first one of a series. Only [title] and [date] are required (Claas Q2: no customer needed).
 * [startMinute]/[endMinute] are minutes after midnight; both null = whole day („ganztägig“). [endDate] = last day of a
 * job over several days (null = one day).
 */
@Entity(
    tableName = "appointments",
    foreignKeys = [
        // Only references: deleting a customer, order, offer or project (practice data) keeps the appointment.
        ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = Order::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = Offer::class, parentColumns = ["id"], childColumns = ["offerId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("customerId"), Index("orderId"), Index("offerId"), Index("projectId"), Index("date")]
)
data class Appointment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val kind: String = TerminKind.SONSTIGES,
    val date: LocalDate,
    val endDate: LocalDate? = null,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    val customerId: Long? = null,
    val orderId: Long? = null,
    val offerId: Long? = null,
    val projectId: Long? = null,
    val addressMode: String = TerminAddress.CUSTOMER,
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val notes: String = "",
    val status: String = TerminStatus.GEPLANT,
    val doneAt: LocalDate? = null,
    /** null = once; else [TerminRepeat]. */
    val repeatRule: String? = null,
    /** Last date of the series (inclusive); null = open-ended. */
    val repeatUntil: LocalDate? = null,
    /** Claas Q6: put into the phone's calendar – only when the user chose it (default off). */
    val phoneCalendar: Boolean = false,
    /** The phone calendar's event id once written (to update or remove it); null = not written. */
    val phoneCalendarEventId: Long? = null,
    /** Claas Q7: reminder this many minutes before; null = none (default). Whole-day ones: before 08:00. */
    val reminderMinutes: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val wholeDay: Boolean get() = startMinute == null
    val isSeries: Boolean get() = repeatRule != null
    val addressLine: String get() = listOf(
        de.chc.rechnung.domain.Address.streetLine(street, houseNumber), "$postalCode $city".trim()
    ).filter { it.isNotBlank() }.joinToString(", ")
}

/** Who is out on the appointment (free-text names, the same list Zeiten offers). */
@Entity(
    tableName = "appointment_workers",
    primaryKeys = ["appointmentId", "worker"],
    foreignKeys = [ForeignKey(entity = Appointment::class, parentColumns = ["id"], childColumns = ["appointmentId"], onDelete = ForeignKey.CASCADE)],
)
data class AppointmentWorker(val appointmentId: Long, val worker: String)

/** One date of a series that does not take place (Claas Q5: „einzelne Termine absagen“). */
@Entity(
    tableName = "appointment_skips",
    primaryKeys = ["appointmentId", "date"],
    foreignKeys = [ForeignKey(entity = Appointment::class, parentColumns = ["id"], childColumns = ["appointmentId"], onDelete = ForeignKey.CASCADE)],
)
data class AppointmentSkip(val appointmentId: Long, val date: LocalDate)

/** One date of a series that is done (Claas 20.12.: single dates of a series can be marked done; schema 42). */
@Entity(
    tableName = "appointment_dones",
    primaryKeys = ["appointmentId", "date"],
    foreignKeys = [ForeignKey(entity = Appointment::class, parentColumns = ["id"], childColumns = ["appointmentId"], onDelete = ForeignKey.CASCADE)],
)
data class AppointmentDone(val appointmentId: Long, val date: LocalDate)

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments WHERE id = :id")
    suspend fun getById(id: Long): Appointment?

    @Query("SELECT * FROM appointments ORDER BY date, startMinute IS NOT NULL, startMinute, id")
    suspend fun getAll(): List<Appointment>

    /**
     * Everything that can touch [from]..[to] (epoch days, inclusive): single appointments overlapping the range and
     * series that started before its end and are not over. KontorTermineContract.occurrences expands the series.
     */
    @Query(
        "SELECT * FROM appointments WHERE date <= :to AND (" +
            "(repeatRule IS NULL AND COALESCE(endDate, date) >= :from) OR " +
            "(repeatRule IS NOT NULL AND (repeatUntil IS NULL OR repeatUntil >= :from))) " +
            "ORDER BY date, startMinute IS NOT NULL, startMinute, id"
    )
    suspend fun touching(from: LocalDate, to: LocalDate): List<Appointment>

    @Query("SELECT * FROM appointments WHERE customerId = :customerId ORDER BY date DESC, id DESC")
    suspend fun forCustomer(customerId: Long): List<Appointment>

    @Query("SELECT * FROM appointments WHERE orderId = :orderId ORDER BY date, id")
    suspend fun forOrder(orderId: Long): List<Appointment>

    @Query("SELECT * FROM appointments WHERE projectId = :projectId ORDER BY date, id")
    suspend fun forProject(projectId: Long): List<Appointment>

    @Query("SELECT COUNT(*) FROM appointments")
    fun observeCount(): Flow<Int>

    @Upsert
    suspend fun upsert(a: Appointment): Long

    @Query("DELETE FROM appointments WHERE id = :id")
    suspend fun delete(id: Long)

    @Transaction
    suspend fun workers(ids: List<Long>): List<AppointmentWorker> = inBlocks(ids) { workersBlock(it) }.flatten().sortedBy { it.worker }

    /** One block of [workers]; call that one. */
    @Query("SELECT * FROM appointment_workers WHERE appointmentId IN (:ids) ORDER BY worker")
    suspend fun workersBlock(ids: List<Long>): List<AppointmentWorker>

    @Query("DELETE FROM appointment_workers WHERE appointmentId = :id")
    suspend fun clearWorkers(id: Long)

    @Upsert
    suspend fun addWorkers(w: List<AppointmentWorker>)

    @Transaction
    suspend fun setWorkers(id: Long, names: List<String>) {
        clearWorkers(id)
        addWorkers(names.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { AppointmentWorker(id, it) })
    }

    @Transaction
    suspend fun skips(ids: List<Long>): List<AppointmentSkip> = inBlocks(ids) { skipsBlock(it) }.flatten()

    /** One block of [skips]; call that one. */
    @Query("SELECT * FROM appointment_skips WHERE appointmentId IN (:ids)")
    suspend fun skipsBlock(ids: List<Long>): List<AppointmentSkip>

    @Upsert
    suspend fun addSkip(s: AppointmentSkip)

    @Query("DELETE FROM appointment_skips WHERE appointmentId = :id AND date = :date")
    suspend fun removeSkip(id: Long, date: LocalDate)

    @Transaction
    suspend fun dones(ids: List<Long>): List<AppointmentDone> = inBlocks(ids) { donesBlock(it) }.flatten()

    /** One block of [dones]; call that one. */
    @Query("SELECT * FROM appointment_dones WHERE appointmentId IN (:ids)")
    suspend fun donesBlock(ids: List<Long>): List<AppointmentDone>

    @Upsert
    suspend fun addDone(d: AppointmentDone)

    @Query("DELETE FROM appointment_dones WHERE appointmentId = :id AND date = :date")
    suspend fun removeDone(id: Long, date: LocalDate)

    /** Names for the worker field: the ones used in appointments and in Zeiten, alphabetical. */
    @Query(
        "SELECT worker FROM appointment_workers UNION SELECT worker FROM time_entries WHERE worker <> '' " +
            "ORDER BY worker COLLATE NOCASE LIMIT 30"
    )
    suspend fun knownWorkers(): List<String>
}
