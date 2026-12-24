package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.BelegeDaoCalls
import de.chc.rechnung.belege.BelegeJson as J
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.verbund.KontorBelegeContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** 770: which files a change from the Belege app removes from Kontor. TEST data only. */
@RunWith(AndroidJUnit4::class)
class FileCleanUpTest {
    private val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
    private fun file(name: String) = File(BelegeDaoCalls.filesDir(app).apply { mkdirs() }, name).apply { writeText(name) }
    private fun call(op: String, build: JSONObject.() -> Unit = {}) =
        JSONObject(KontorBelegeHandlers.call(app, C.DAO, JSONObject().put("op", op).apply(build).toString(), null)!!.getString(C.KEY_JSON)!!)
    private fun receipt(file: String, exportedAt: Long? = null) = runBlocking {
        val e = Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Markt", gross = 5.0, fileName = file, exportedAt = exportedAt)
        e.copy(id = app.database.expenseDao().upsert(e))
    }

    @Test fun onlyFilesNothingNamesGo(): Unit = runBlocking {
        val own = file("TEST-own.jpg"); val old = file("TEST-old.jpg"); val new = file("TEST-new.jpg")
        val shared = file("TEST-shared.jpg"); val original = file("TEST-original.jpg"); val locked = file("TEST-locked.jpg")

        call(C.EXPENSE_DELETE) { put("id", receipt(own.name).id) }
        assertFalse("deleted receipt takes its photo", own.exists())

        val replaced = receipt(old.name)
        call(C.EXPENSE_UPSERT) { put("row", J.expense(replaced.copy(fileName = new.name))) }
        assertFalse("replaced photo goes", old.exists())
        assertTrue(new.exists())

        val first = receipt(shared.name); receipt(shared.name)
        call(C.EXPENSE_DELETE) { put("id", first.id) }
        assertTrue("another row names it", shared.exists())

        val corrected = receipt(new.name)
        app.database.expenseDao().insertCorrection(ExpenseCorrection(expenseId = corrected.id, field = "fileName", oldValue = original.name, newValue = new.name, reason = "TEST", at = 1, device = "TEST"))
        call(C.EXPENSE_UPSERT) { put("row", J.expense(corrected.copy(fileName = original.name))) }
        call(C.EXPENSE_UPSERT) { put("row", J.expense(corrected)) }
        assertTrue("a correction names it", original.exists())

        val exported = receipt(locked.name, exportedAt = 1)
        // A TEST supplier is a practice receipt and may go; with a corrected supplier it is kept like any other.
        app.database.expenseDao().insertCorrection(ExpenseCorrection(expenseId = exported.id, field = "supplier", oldValue = "TEST Alt", newValue = exported.supplier, reason = "TEST", at = 1, device = "TEST"))
        assertTrue(call(C.EXPENSE_DELETE) { put("id", exported.id) }.has("error"))
        assertTrue(call(C.EXPENSE_UPSERT) { put("row", J.expense(exported.copy(fileName = new.name))) }.has("error"))
        assertTrue("a refused change removes nothing", locked.exists())

        val failing = file("TEST-failing.jpg")
        val kept = receipt(failing.name)
        app.database.openHelper.writableDatabase.execSQL("CREATE TRIGGER test_stop BEFORE DELETE ON expenses BEGIN SELECT RAISE(ABORT, 'TEST'); END")
        runCatching { call(C.EXPENSE_DELETE) { put("id", kept.id) } }
        assertTrue("a failed change removes nothing", failing.exists())
    }

    @Test fun statementTakesOnlyItsOwnFile(): Unit = runBlocking {
        val mine = file("TEST-statement-a.pdf"); val other = file("TEST-statement-b.pdf")
        val dao = app.database.bankStatementDao()
        val id = dao.upsert(BankStatement(year = 2026, month = 11, fileName = mine.name))
        dao.upsert(BankStatement(year = 2026, month = 12, fileName = other.name))
        call(C.STATEMENT_DELETE) { put("id", id) }
        assertFalse(mine.exists())
        assertTrue(other.exists())
    }
}
