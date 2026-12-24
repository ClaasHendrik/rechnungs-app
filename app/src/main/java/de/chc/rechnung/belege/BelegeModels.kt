package de.chc.rechnung.belege

import de.chc.rechnung.data.inBlocks
import androidx.room.Transaction
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/*
 * Module "Belege & Ausgaben" (0.9.6, Claas 05.12.2026: Go). Paper receipts / expenses and bank statements, so the
 * tax-advisor export carries everything the advisor needs without DATEV Unternehmen online.
 * Lives in its own package; other modules use it only through [BelegeExportSource].
 * Files are stored under filesDir/belege/ (so every backup includes them); rows store only the file name.
 */

/** Expense category with the usual DATEV expense accounts (SKR 03 / SKR 04) – to be confirmed by the tax advisor. */
// 37 (S, 18.12.2026): list checked against SKR 03 / SKR 04 and extended (Kfz-Kosten, Reisekosten, Werbung, Bankgebühren,
// Porto separate from Büro). Stored by name, so existing receipts keep their category. Uncertain accounts are open
// question A8 for the tax advisor (docs/open-questions.md); the user can change each account in the DATEV settings.
enum class ExpenseCategory(val label: String, val skr03: String, val skr04: String) {
    FUEL("Kraftstoff", "4530", "6530"),
    VEHICLE("Kfz-Kosten (Reparatur, Versicherung, Steuer)", "4500", "6500"),
    TOOLS("Werkzeug & Kleingeräte", "4985", "6845"),
    MATERIAL("Material & Wareneinkauf", "3200", "5200"),
    REPAIR("Reparatur & Wartung (ohne Kfz)", "4805", "6470"),
    OFFICE("Bürobedarf", "4930", "6815"),
    POSTAGE("Porto & Versand", "4910", "6800"),
    PHONE("Telefon & Internet", "4920", "6805"),
    TRAVEL("Reisekosten (Übernachtung, Fahrkarten)", "4670", "6670"),
    ADVERTISING("Werbung", "4600", "6600"),
    INSURANCE("Versicherungen (Betrieb)", "4360", "6400"),
    RENT("Miete & Pacht", "4210", "6310"),
    BANK_FEES("Bankgebühren", "4970", "6855"),
    OTHER("Sonstiges", "4900", "6300");

    companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: OTHER }
}

/** How an expense was paid – decides the contra account (Kasse, Bank or private contribution). */
enum class PaidWith(val label: String) {
    CASH("Bar"),
    BANK("Überweisung / Lastschrift"),
    CARD("Karte (EC / Kreditkarte)"),
    PRIVATE("Privat bezahlt");

    companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: CASH }
}

/** One receipt (Beleg) for a business expense. Amount is gross, as printed on the receipt. */
@Entity(tableName = "expenses", indices = [Index("date")])
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val supplier: String,
    /** Number printed on the receipt (optional). */
    val receiptNumber: String = "",
    val gross: Double,
    val taxRate: TaxRateType = TaxRateType.STANDARD,
    /** [ExpenseCategory] name. */
    val category: String = ExpenseCategory.OTHER.name,
    /** [PaidWith] name. */
    val paidWith: String = PaidWith.CASH.name,
    val note: String = "",
    /** File name inside filesDir/belege/ (photo or PDF), null if none attached. */
    val fileName: String? = null,
    /** Frozen at entry: false for a Kleinunternehmer (no input-tax deduction). */
    val inputTaxDeductible: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    // Level B change stamps (schema 25) – maintained by SQLite triggers (data/ChangeStamps.kt), never set by hand.
    @ColumnInfo(defaultValue = "0") val rev: Int = 0,
    @ColumnInfo(defaultValue = "0") val changedAt: Long = 0,
    @ColumnInfo(defaultValue = "") val changedBy: String = "",
    /** Level B (schema 25): first time this receipt went out in a tax-advisor export; from then on booking fields only change as an [ExpenseCorrection]. */
    val exportedAt: Long? = null
) : java.io.Serializable {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.parse(category)
    val paidWithEnum: PaidWith get() = PaidWith.parse(paidWith)
}

/** A bank statement (Kontoauszug) for one month and account, kept as PDF or image. */
@Entity(tableName = "bank_statements", indices = [Index(value = ["year", "month"])])
data class BankStatement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val year: Int,
    val month: Int,
    val accountLabel: String = "Geschäftskonto",
    /** File name inside filesDir/belege/. */
    val fileName: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY date, id")
    suspend fun getAll(): List<Expense>

    @Query("SELECT * FROM expenses WHERE date BETWEEN :from AND :to ORDER BY date, id")
    suspend fun getBetween(from: LocalDate, to: LocalDate): List<Expense>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): Expense?

    @Upsert
    suspend fun upsert(e: Expense): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: Long)

    /** Level B: marks receipts as exported (first export only – an earlier date is kept). */
    @Transaction
    suspend fun markExported(ids: List<Long>, at: Long) { inBlocks(ids) { markExportedBlock(it, at) } }

    /** One block of [markExported]; call that one. */
    @Query("UPDATE expenses SET exportedAt = :at WHERE id IN (:ids) AND exportedAt IS NULL")
    suspend fun markExportedBlock(ids: List<Long>, at: Long)

    @Query("SELECT * FROM expense_corrections WHERE expenseId = :expenseId ORDER BY at, id")
    suspend fun corrections(expenseId: Long): List<ExpenseCorrection>

    @Query("SELECT * FROM expense_corrections ORDER BY at, id")
    suspend fun allCorrections(): List<ExpenseCorrection>

    @androidx.room.Insert
    suspend fun insertCorrection(c: ExpenseCorrection): Long

    /** Only for practice data being removed (Belege.deleteExpense with force). */
    @Query("DELETE FROM expense_corrections WHERE expenseId = :expenseId")
    suspend fun deleteCorrections(expenseId: Long)
}

@Dao
interface BankStatementDao {
    @Query("SELECT * FROM bank_statements ORDER BY year DESC, month DESC, id DESC")
    fun observeAll(): Flow<List<BankStatement>>

    @Query("SELECT * FROM bank_statements ORDER BY year, month, id")
    suspend fun getAll(): List<BankStatement>

    @Query("SELECT * FROM bank_statements WHERE id = :id")
    suspend fun getById(id: Long): BankStatement?

    @Upsert
    suspend fun upsert(s: BankStatement): Long

    @Query("DELETE FROM bank_statements WHERE id = :id")
    suspend fun delete(id: Long)
}

/**
 * Level B (schema 25): a documented change to a booking field of an already exported receipt
 * (old value, new value, when, which device, short reason). Never edited or deleted.
 */
@Entity(tableName = "expense_corrections", indices = [Index("expenseId")])
data class ExpenseCorrection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseId: Long,
    val field: String,
    val oldValue: String,
    val newValue: String,
    val at: Long,
    val device: String,
    val reason: String
) : java.io.Serializable
