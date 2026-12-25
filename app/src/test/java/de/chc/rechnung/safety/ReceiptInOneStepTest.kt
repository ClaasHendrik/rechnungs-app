package de.chc.rechnung.safety

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.BelegeJson as J
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** The Belege app's whole save in one call: Kontor checks first, then stores everything or nothing. TEST data only. */
@RunWith(AndroidJUnit4::class)
class ReceiptInOneStepTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val receipt = Expense(date = LocalDate.of(2026, 12, 2), supplier = "TEST Baumarkt", gross = 50.70)
    private fun split(a: Double, b: Double) = listOf(ExpenseLine(expenseId = 0, taxRate = TaxRateType.STANDARD, gross = a, category = "TOOLS"),
        ExpenseLine(expenseId = 0, taxRate = TaxRateType.REDUCED, gross = b, category = "MATERIAL"))
    private fun correction(field: String, old: String, new: String, reason: String = "TEST") = ExpenseCorrection(expenseId = 0, field = field, oldValue = old, newValue = new, at = 5, device = "TEST", reason = reason)

    private fun save(row: Expense, lines: List<ExpenseLine>? = null, corrections: List<ExpenseCorrection> = emptyList(), key: String? = null): JSONObject {
        val arg = JSONObject().put("op", C.EXPENSE_SAVE).put("row", J.expense(row)).put("lines", lines?.let { J.array(it, J::line) } ?: JSONObject.NULL)
            .put("corrections", J.array(corrections, J::correction))
        return JSONObject(KontorBelegeHandlers.call(app, C.DAO, arg.toString(), key?.let { Bundle().apply { putString(PendingRequests.EXTRA, it) } })!!.getString(C.KEY_JSON)!!)
    }
    private fun stored(id: Long) = runBlocking { db.expenseDao().getById(id)!! }
    private fun all() = runBlocking { db.expenseDao().getAll() }
    private fun linesOf(id: Long) = runBlocking { db.expenseLineDao().forExpense(id).map { it.gross } }
    private fun logOf(id: Long) = runBlocking { db.expenseDao().corrections(id) }
    private fun file(name: String) = Belege.file(app, name).apply { writeText("TEST") }

    @Before fun empty() = runBlocking(kotlinx.coroutines.Dispatchers.IO) { db.clearAllTables() }

    @Test fun oneKeyOneReceiptWithItsSplit() {
        val first = save(receipt, split(40.0, 10.70), key = "TEST-a")
        assertEquals(first.toString(), save(receipt, split(40.0, 10.70), key = "TEST-a").toString())
        assertEquals(1, all().size)
        assertEquals(listOf(40.0, 10.70), linesOf(first.getLong("ok")))
        // „unchanged“ is not „none“.
        save(stored(first.getLong("ok")).copy(note = "TEST"))
        assertEquals(2, linesOf(first.getLong("ok")).size)
        save(stored(first.getLong("ok")), emptyList())
        assertEquals(0, linesOf(first.getLong("ok")).size)
    }

    @Test fun stoppedInKontorNothingIsStored() {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TRIGGER test_stop BEFORE INSERT ON expense_lines BEGIN SELECT RAISE(ABORT, 'TEST stop'); END")
        val answer = save(receipt, split(40.0, 10.70), key = "TEST-b") // Kontor's calm text, no crash
        sql.execSQL("DROP TRIGGER test_stop")
        assertTrue(answer.has("error"))
        assertEquals(0, all().size)
        assertTrue("the same key may try again", save(receipt, split(40.0, 10.70), key = "TEST-b").has("ok"))
        assertEquals(1, all().size)
    }

    @Test fun aCorrectionWithoutAReasonIsRefusedForEveryReceipt() {
        val id = save(receipt).getLong("ok") // not exported
        assertTrue(save(stored(id).copy(note = "TEST"), corrections = listOf(correction("note", "", "TEST", reason = " "))).has("error"))
        assertEquals(0, logOf(id).size); assertEquals("", stored(id).note)
    }

    @Test fun aSplitThatDoesNotAddUpIsRefused() {
        assertTrue(save(receipt, split(40.0, 20.0)).has("error"))
        assertEquals(0, all().size)
    }

    @Test fun anExportedReceiptChangesOnlyWithItsCorrections() {
        val id = save(receipt, split(40.0, 10.70)).getLong("ok")
        runBlocking { db.expenseDao().markExported(listOf(id), 7L) }
        val before = stored(id)
        fun refused(row: Expense, lines: List<ExpenseLine>? = null, vararg c: ExpenseCorrection) {
            assertTrue(save(row, lines, c.toList()).has("error"))
            assertEquals(before, stored(id)); assertEquals(listOf(40.0, 10.70), linesOf(id)); assertEquals("nothing logged either", 0, logOf(id).size)
        }
        val renamed = before.copy(supplier = "TEST Markt", exportedAt = null)
        val name = correction("supplier", "TEST Baumarkt", "TEST Markt")
        refused(renamed)
        refused(renamed, null, name.copy(reason = " "))
        refused(renamed, null, name.copy(newValue = "TEST Anders"))
        refused(before.copy(fileName = "TEST_neu.jpg"))
        refused(before, split(30.0, 20.70))
        refused(before, emptyList())
        refused(renamed, split(30.0, 20.70), name)

        val lines = correction("lines", Belege.splitText(split(40.0, 10.70)), Belege.splitText(split(30.0, 20.70)))
        assertTrue(save(renamed, split(30.0, 20.70), listOf(name, lines)).has("ok"))
        assertEquals("TEST Markt", stored(id).supplier)
        assertEquals("the export mark stays", 7L, stored(id).exportedAt)
        assertEquals(listOf(30.0, 20.70), linesOf(id))
        assertEquals(setOf("supplier", "lines"), logOf(id).map { it.field }.toSet())
        assertTrue("a note needs no reason", save(stored(id).copy(note = "TEST")).has("ok"))
    }

    @Test fun theReplacedPhotoGoesTheOriginalOfAnExportedOneStays() {
        val a = file("TEST_a.jpg"); val b = file("TEST_b.jpg"); val c = file("TEST_c.jpg")
        val id = save(receipt.copy(fileName = a.name)).getLong("ok")
        save(stored(id).copy(fileName = b.name))
        assertFalse(a.exists()); assertTrue(b.exists())
        runBlocking { db.expenseDao().markExported(listOf(id), 7L) }
        save(stored(id).copy(fileName = c.name), null, listOf(correction("fileName", b.name, c.name)))
        assertEquals(c.name, stored(id).fileName)
        assertTrue("the tax advisor's original", b.exists())
    }
}
