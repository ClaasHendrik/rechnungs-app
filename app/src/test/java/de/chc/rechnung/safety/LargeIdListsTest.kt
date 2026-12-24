package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.belege.ExpenseLineDao
import de.chc.rechnung.data.SQL_BLOCK
import de.chc.rechnung.data.inBlocks
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 770: before Android 12, SQLite takes 999 bound values. The test SQLite takes more, so this proves the block sizes
 * directly and that the blocked statements give the same result. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class LargeIdListsTest {
    private val n = 2_000

    @Test fun moreThanOneBlock(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        val db = app.database
        val ids = (1L..n).toList()

        assertEquals(listOf(SQL_BLOCK, SQL_BLOCK, n - 2 * SQL_BLOCK), inBlocks(ids.reversed() + ids) { it.size })
        assertEquals(ids, inBlocks(ids.shuffled()) { it }.flatten())
        val asked = mutableListOf<Int>()
        object : ExpenseLineDao {
            override suspend fun forExpense(expenseId: Long) = emptyList<ExpenseLine>()
            override suspend fun forExpensesBlock(ids: List<Long>) = emptyList<ExpenseLine>().also { asked += ids.size }
            override suspend fun insertAll(lines: List<ExpenseLine>) = Unit
            override suspend fun deleteFor(expenseId: Long) = Unit
        }.forExpenses(ids)
        assertEquals(listOf(SQL_BLOCK, SQL_BLOCK, 200), asked)

        val w = db.openHelper.writableDatabase
        fun rows(sql: String) = w.execSQL("WITH RECURSIVE s(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM s WHERE i < $n) $sql")
        fun count(sql: String) = w.query("SELECT COUNT(*) FROM $sql").use { it.moveToFirst(); it.getInt(0) }
        w.execSQL("PRAGMA foreign_keys=OFF")
        rows("INSERT INTO expenses (id, date, supplier, receiptNumber, gross, taxRate, category, paidWith, note, inputTaxDeductible, createdAt) SELECT i, 20000, 'TEST Markt', '', 1.0, 'STANDARD', 'OTHER', 'CASH', '', 0, 1 FROM s")
        rows("INSERT INTO expense_lines (expenseId, taxRate, gross, category) SELECT $n + 1 - i, 'STANDARD', 1.0, 'OTHER' FROM s")
        rows("INSERT INTO appointment_workers (appointmentId, worker) SELECT i, 'TEST ' || (i % 7) FROM s")
        rows("INSERT INTO appointment_skips (appointmentId, date) SELECT i, 20000 FROM s")
        rows("INSERT INTO appointment_dones (appointmentId, date) SELECT i, 20000 FROM s")
        rows("INSERT INTO time_entries (id, projectId, date, breakMinutes, minutes, worker, activity, hourlyRateNet, taxRateType, billable, description, createdAt) SELECT i, 1, 20000, 0, 60, '', '', 0, 'STANDARD', 1, '', 1 FROM s")

        assertEquals(ids, db.expenseLineDao().forExpenses(ids.shuffled()).map { it.expenseId })
        val workers = db.appointmentDao().workers(ids).map { it.worker }
        assertEquals(n, workers.size)
        assertEquals(workers.sorted(), workers)
        assertEquals(n, db.appointmentDao().skips(ids).size)
        assertEquals(n, db.appointmentDao().dones(ids).size)

        // All or nothing: a row of the second block refuses, so the first block is taken back too.
        w.execSQL("CREATE TRIGGER test_stop_export BEFORE UPDATE ON expenses WHEN NEW.id = 1500 BEGIN SELECT RAISE(ABORT, 'TEST'); END")
        w.execSQL("CREATE TRIGGER test_stop_bill BEFORE UPDATE ON time_entries WHEN NEW.id = 1500 BEGIN SELECT RAISE(ABORT, 'TEST'); END")
        assertTrue(runCatching { db.expenseDao().markExported(ids, 5) }.isFailure)
        assertTrue(runCatching { db.timeEntryDao().markBilled(ids, 9) }.isFailure)
        assertEquals(0, count("expenses WHERE exportedAt IS NOT NULL"))
        assertEquals(0, count("time_entries WHERE invoiceId IS NOT NULL"))
        w.execSQL("DROP TRIGGER test_stop_export"); w.execSQL("DROP TRIGGER test_stop_bill")
        db.expenseDao().markExported(ids, 5)
        assertEquals(n, db.timeEntryDao().markBilled(ids, 9))
        assertEquals(n, count("expenses WHERE exportedAt = 5"))
    }
}
