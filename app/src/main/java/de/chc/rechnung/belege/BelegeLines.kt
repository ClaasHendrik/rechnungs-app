package de.chc.rechnung.belege

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/*
 * Schema 37 (S, sprint 17.–20.12.2026), both tables owned by "Belege & Ausgaben":
 *  - expense_lines: one receipt split over several VAT rates / accounts (e.g. a DIY store receipt with 19 % tools and
 *    7 % plants). A receipt without lines is booked as before from Expense.gross / taxRate / category, so every
 *    receipt from schema ≤ 36 stays exactly what it was – the migration only adds the table (lossless by design).
 *  - bank_lines: lines read from an imported bank statement (CAMT.053 or CSV), with the invoice they were matched to.
 * Both live in the shared database file, so the backup carries them without any change.
 */

/** One part of a split receipt. The parts of a receipt add up to [Expense.gross]. */
@Entity(tableName = "expense_lines", indices = [Index("expenseId")])
data class ExpenseLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseId: Long,
    val taxRate: TaxRateType,
    /** Gross amount of this part, as printed on the receipt. */
    val gross: Double,
    /** [ExpenseCategory] name. */
    val category: String,
) : java.io.Serializable {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.parse(category)
}

@Dao
interface ExpenseLineDao {
    @Query("SELECT * FROM expense_lines WHERE expenseId = :expenseId ORDER BY id")
    suspend fun forExpense(expenseId: Long): List<ExpenseLine>

    @Query("SELECT * FROM expense_lines WHERE expenseId IN (:ids) ORDER BY expenseId, id")
    suspend fun forExpenses(ids: List<Long>): List<ExpenseLine>

    @Insert
    suspend fun insertAll(lines: List<ExpenseLine>)

    @Query("DELETE FROM expense_lines WHERE expenseId = :expenseId")
    suspend fun deleteFor(expenseId: Long)
}

/** What happened to an imported bank line. */
enum class BankLineStatus { NEW, BOOKED, IGNORED;
    companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: NEW }
}

/** One booking line of an imported bank statement. Incoming money is positive. */
@Entity(
    tableName = "bank_lines",
    foreignKeys = [
        ForeignKey(entity = Expense::class, parentColumns = ["id"], childColumns = ["expenseId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = de.chc.rechnung.data.ReceivedInvoice::class, parentColumns = ["id"], childColumns = ["receivedInvoiceId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index(value = ["dedupeKey"], unique = true), Index("bookingDate"), Index("expenseId"), Index("receivedInvoiceId")]
)
data class BankLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookingDate: LocalDate,
    val amount: Double,
    val counterparty: String = "",
    val iban: String = "",
    /** Verwendungszweck / remittance information. */
    val reference: String = "",
    /** Same line imported twice (overlapping statements) is skipped by this key. */
    val dedupeKey: String,
    /** "CAMT" or "CSV". */
    val source: String,
    /** [BankLineStatus] name. */
    val status: String = BankLineStatus.NEW.name,
    /** Invoice the payment was booked to (only when [status] is BOOKED). */
    val invoiceId: Long? = null,
    val importedAt: Long = System.currentTimeMillis(),
    /** Schema 44: the receipt or supplier invoice an outgoing payment belongs to. */
    @ColumnInfo(defaultValue = "NULL") val expenseId: Long? = null,
    @ColumnInfo(defaultValue = "NULL") val receivedInvoiceId: Long? = null,
) : java.io.Serializable {
    val statusEnum: BankLineStatus get() = BankLineStatus.parse(status)
}

@Dao
interface BankLineDao {
    @Query("SELECT * FROM bank_lines ORDER BY bookingDate DESC, id DESC")
    fun observeAll(): Flow<List<BankLine>>

    @Query("SELECT * FROM bank_lines WHERE status = 'NEW' ORDER BY bookingDate, id")
    suspend fun open(): List<BankLine>

    /** Same as [observeAll] once (Verbund: the Belege app reads through Kontor). */
    @Query("SELECT * FROM bank_lines ORDER BY bookingDate DESC, id DESC")
    suspend fun getAll(): List<BankLine>

    /** Same as [observeOpenIncoming] once. */
    @Query("SELECT * FROM bank_lines WHERE status = 'NEW' AND amount > 0 ORDER BY bookingDate, id")
    suspend fun openIncoming(): List<BankLine>

    @Query("SELECT * FROM bank_lines WHERE status = 'NEW' AND amount > 0 ORDER BY bookingDate, id")
    fun observeOpenIncoming(): Flow<List<BankLine>>

    @Query("SELECT * FROM bank_lines WHERE id = :id")
    suspend fun getById(id: Long): BankLine?

    /** Returns -1 for a line that is already there (same [BankLine.dedupeKey]). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(line: BankLine): Long

    @Query("UPDATE bank_lines SET status = :status, invoiceId = :invoiceId WHERE id = :id")
    suspend fun setStatus(id: Long, status: String, invoiceId: Long?)
}

/**
 * Column layout of one bank's CSV export, confirmed once by the user (Claas: nobody should confirm twice).
 * Kept in the database so it travels with the backup to a new device. [signature] = the CSV header layout.
 */
@Entity(tableName = "bank_csv_mappings")
data class BankCsvMapping(
    @PrimaryKey val signature: String,
    /** [de.chc.rechnung.belege.bank.BankImport.CsvMapping.encode]. */
    val mapping: String,
    val savedAt: Long = System.currentTimeMillis(),
)

@Dao
interface BankCsvMappingDao {
    @Query("SELECT mapping FROM bank_csv_mappings WHERE signature = :signature")
    suspend fun get(signature: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(m: BankCsvMapping)
}

val MIGRATION_36_37 = object : Migration(36, 37) {
    override fun migrate(db: SupportSQLiteDatabase) {
        BELEGE_37_SQL.forEach { db.execSQL(it) }
    }
}

internal val BELEGE_37_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `expense_lines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `expenseId` INTEGER NOT NULL, `taxRate` TEXT NOT NULL, `gross` REAL NOT NULL, `category` TEXT NOT NULL)",
    "CREATE INDEX IF NOT EXISTS `index_expense_lines_expenseId` ON `expense_lines` (`expenseId`)",
    "CREATE TABLE IF NOT EXISTS `bank_lines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `bookingDate` INTEGER NOT NULL, `amount` REAL NOT NULL, `counterparty` TEXT NOT NULL, `iban` TEXT NOT NULL, `reference` TEXT NOT NULL, `dedupeKey` TEXT NOT NULL, `source` TEXT NOT NULL, `status` TEXT NOT NULL, `invoiceId` INTEGER, `importedAt` INTEGER NOT NULL)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bank_lines_dedupeKey` ON `bank_lines` (`dedupeKey`)",
    "CREATE INDEX IF NOT EXISTS `index_bank_lines_bookingDate` ON `bank_lines` (`bookingDate`)",
    "CREATE TABLE IF NOT EXISTS `bank_csv_mappings` (`signature` TEXT NOT NULL, `mapping` TEXT NOT NULL, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`signature`))",
)
