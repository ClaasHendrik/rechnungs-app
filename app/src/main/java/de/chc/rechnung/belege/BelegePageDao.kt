package de.chc.rechnung.belege

import androidx.room.Dao
import androidx.room.Query
import java.time.LocalDate

/** The Belege app's long lists in pages (VerbundPaging): rows with an id after [after], by id. No tables of its own. */
@Dao
interface BelegePageDao {
    @Query("SELECT * FROM bank_lines WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun bankLines(after: Long, limit: Int): List<BankLine>

    @Query("SELECT * FROM bank_lines WHERE status = 'NEW' AND id > :after ORDER BY id LIMIT :limit")
    suspend fun openBankLines(after: Long, limit: Int): List<BankLine>

    @Query("SELECT * FROM bank_lines WHERE status = 'NEW' AND amount > 0 AND id > :after ORDER BY id LIMIT :limit")
    suspend fun openIncomingBankLines(after: Long, limit: Int): List<BankLine>

    @Query("SELECT * FROM expense_corrections WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun corrections(after: Long, limit: Int): List<ExpenseCorrection>

    @Query("SELECT * FROM bank_statements WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun statements(after: Long, limit: Int): List<BankStatement>

    @Query("SELECT * FROM expenses WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun expenses(after: Long, limit: Int): List<Expense>

    @Query("SELECT * FROM expenses WHERE date BETWEEN :from AND :to AND id > :after ORDER BY id LIMIT :limit")
    suspend fun expensesBetween(from: LocalDate, to: LocalDate, after: Long, limit: Int): List<Expense>
}
