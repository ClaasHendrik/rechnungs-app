package de.chc.rechnung.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * 730 (M12): how often a recurring invoice is due. 757 (C15, Claas 12.12.2026): „alle 2 Wochen“ – a period of 14 days
 * from any start day (not tied to the month grid). Stored by name, so no schema change.
 */
enum class RecurringInterval(val months: Int, val label: String, val weeks: Int = 0) {
    BIWEEKLY(0, "alle 2 Wochen", weeks = 2),
    MONTHLY(1, "monatlich"),
    QUARTERLY(3, "vierteljährlich"),
    HALF_YEARLY(6, "halbjährlich"),
    YEARLY(12, "jährlich");

    /** True for the week-based rhythm (start on any day, due on a weekday). */
    val weekly: Boolean get() = weeks > 0

    /** Start of the period after the one starting on [start]. */
    fun advance(start: LocalDate): LocalDate = if (weekly) start.plusWeeks(weeks.toLong()) else start.plusMonths(months.toLong())
}

/**
 * 734 (C13, Claas 12.12.2026): when the payment of a recurring draft is due. The day is looked up in the month after
 * the billed period; a weekend or public holiday moves it to the next working day ([de.chc.rechnung.domain.DueDates]).
 */
enum class DueRule {
    /** Invoice date + [RecurringInvoice.paymentTermsDays] (the 730 behaviour; plans from before 734 keep it). */
    PAYMENT_TERM,
    /** Fixed day [RecurringInvoice.dueDay] (1–31; past the month's end = its last day). Day 1 is the default. */
    DAY_OF_MONTH,
    /** The [RecurringInvoice.dueDay]-th (1–4, 5 = last) [RecurringInvoice.dueWeekday] (1 = Monday … 7 = Sunday) of the month. */
    NTH_WEEKDAY,
    /** 757 (C15): the first [RecurringInvoice.dueWeekday] after the period (e.g. „alle 2 Wochen am Donnerstag“). */
    WEEKDAY_AFTER
}

/**
 * 730 (M12, Claas 10.12.2026): a contract that is billed again and again (cleaning, garden care, rent of a
 * machine …). The app creates a *draft* for every period once that period has ended ("drafts at month end"); the
 * user checks and finalizes it. Periods whose start month is not in [monthsMask] are skipped (season months, e.g.
 * April–October). Nothing here is ever issued on its own.
 */
@Entity(
    tableName = "recurring_invoices",
    foreignKeys = [ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("customerId")]
)
data class RecurringInvoice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val customerId: Long,
    val templateId: Long,
    val interval: RecurringInterval = RecurringInterval.MONTHLY,
    /** Bit 0 = January … bit 11 = December. 4095 = all year. */
    @ColumnInfo(defaultValue = "4095")
    val monthsMask: Int = ALL_MONTHS,
    /** First day of the next period that has no draft yet. */
    val nextPeriodStart: LocalDate,
    /** Last day that is still billed (inclusive); null = open-ended. */
    val endDate: LocalDate? = null,
    @ColumnInfo(defaultValue = "1")
    val active: Boolean = true,
    @ColumnInfo(defaultValue = "14")
    val paymentTermsDays: Int = 14,
    @ColumnInfo(defaultValue = "'TRANSFER'")
    val paymentType: PaymentType = PaymentType.TRANSFER,
    @ColumnInfo(defaultValue = "0")
    val discountPercent: Int = 0,
    @ColumnInfo(defaultValue = "1")
    val taxRelevant: Boolean = true,
    @ColumnInfo(defaultValue = "0")
    val deliveryAddressEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "''")
    val deliveryName: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryStreet: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryHouseNumber: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryPostalCode: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryCity: String = "",
    @ColumnInfo(defaultValue = "''")
    val notes: String = "",
    /** 731: intro text for the drafts (placeholders such as {Monat} are filled per period); null = default. */
    val introText: String? = null,
    val createdFromInvoiceId: Long? = null,
    @ColumnInfo(defaultValue = "'PAYMENT_TERM'")
    val dueRule: DueRule = DueRule.DAY_OF_MONTH,
    @ColumnInfo(defaultValue = "1")
    val dueDay: Int = 1,
    @ColumnInfo(defaultValue = "4")
    val dueWeekday: Int = 4
) {
    companion object { const val ALL_MONTHS = 4095 }
}

@Entity(
    tableName = "recurring_invoice_lines",
    foreignKeys = [
        ForeignKey(entity = RecurringInvoice::class, parentColumns = ["id"], childColumns = ["recurringId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["sourceProductId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("recurringId"), Index("sourceProductId")]
)
data class RecurringInvoiceLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recurringId: Long,
    val position: Int,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "Stück",
    val unitPriceNet: Double,
    val taxRateType: TaxRateType,
    @ColumnInfo(defaultValue = "'{}'")
    val attributeValuesJson: String = "{}",
    val sourceProductId: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val grossPricing: Boolean = false
)

@Dao
interface RecurringInvoiceDao {
    @Query("SELECT * FROM recurring_invoices ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<RecurringInvoice>>

    @Query("SELECT * FROM recurring_invoices")
    suspend fun getAll(): List<RecurringInvoice>

    @Query("SELECT * FROM recurring_invoices WHERE active = 1")
    suspend fun getActive(): List<RecurringInvoice>

    @Query("SELECT * FROM recurring_invoices WHERE id = :id")
    suspend fun getById(id: Long): RecurringInvoice?

    @Upsert
    suspend fun upsert(plan: RecurringInvoice): Long

    @Delete
    suspend fun delete(plan: RecurringInvoice)

    @Query("SELECT * FROM recurring_invoice_lines WHERE recurringId = :recurringId ORDER BY position")
    suspend fun linesFor(recurringId: Long): List<RecurringInvoiceLine>

    @Query("SELECT * FROM recurring_invoice_lines")
    fun observeAllLines(): Flow<List<RecurringInvoiceLine>>

    @Query("SELECT * FROM recurring_invoice_lines")
    suspend fun getAllLines(): List<RecurringInvoiceLine>

    @Query("DELETE FROM recurring_invoice_lines WHERE recurringId = :recurringId")
    suspend fun deleteLines(recurringId: Long)

    @Upsert
    suspend fun upsertLines(lines: List<RecurringInvoiceLine>)

    @Query("UPDATE recurring_invoice_lines SET unitPriceNet = :net WHERE id = :lineId")
    suspend fun setLinePrice(lineId: Long, net: Double)
}
