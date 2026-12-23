package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.verbund.KontorBelegeContract as B
import de.chc.verbund.KontorZeitenContract as Z
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/*
 * 770: an app's row numbers may meet the numbers Kontor has just given to rows of the same import. Each row arrives
 * once, links point to the right record, and sending again adds nothing. All rows share one creation time (crew entry).
 * One class per case: each gets its own database.
 */
private val app: RechnungApp get() = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
private val day = LocalDate.of(2026, 12, 2)
private const val AT = 1_766_000_000_000L

@RunWith(AndroidJUnit4::class)
class HandBackSameIdsZeitenTest {
    @Test fun everyProjectAndHourArrives(): Unit = runBlocking {
        // App ids 7 and 1: Kontor numbers the first row 1, which is the app's id of the second.
        val projects = listOf(Project(id = 7, name = "TEST A", createdAt = AT), Project(id = 1, name = "TEST B", createdAt = AT))
        val entries = listOf(
            TimeEntry(id = 7, projectId = 7, date = day, minutes = 60, createdAt = AT),
            TimeEntry(id = 1, projectId = 1, date = day, minutes = 90, createdAt = AT)
        )
        val req = JSONObject().put("batchId", "TEST-ids").put("mode", "rows")
            .put("projects", ZeitenJson.array(projects, ZeitenJson::project)).put("entries", ZeitenJson.array(entries, ZeitenJson::entry))
        fun send() = JSONObject(Z.json(KontorZeitenHandlers.call(app, Z.HANDBACK, req.toString()))!!).getJSONObject("ok")
        val answer = send()
        send()
        val stored = app.database.projectDao().getAll().associate { it.id to it.name }
        assertEquals(listOf("TEST A", "TEST B"), stored.values.sorted())
        assertEquals(listOf("TEST A" to 60, "TEST B" to 90),
            app.database.timeEntryDao().getAll().map { stored[it.projectId]!! to it.minutes }.sortedBy { it.first })
        assertEquals(listOf(2, 2, 150), listOf(answer.getInt("projects"), answer.getInt("entries"), answer.getInt("minutes")))
    }
}

@RunWith(AndroidJUnit4::class)
class HandBackSameIdsBelegeTest {
    @Test fun everyReceiptAndStatementArrives(): Unit = runBlocking {
        val expenses = listOf(7L, 1L).map { Expense(id = it, date = day, supplier = "TEST $it", gross = it.toDouble(), createdAt = AT) }
        val corrections = expenses.map { ExpenseCorrection(expenseId = it.id, field = "gross", oldValue = "0", newValue = "${it.id}", at = 1, device = "TEST", reason = "TEST") }
        val lines = expenses.map { ExpenseLine(expenseId = it.id, taxRate = TaxRateType.STANDARD, gross = it.gross, category = "OTHER") }
        val statements = listOf(7L, 1L).map { BankStatement(id = it, year = 2026, month = it.toInt(), fileName = "TEST-$it.pdf", addedAt = AT) }
        val req = JSONObject().put("batchId", "TEST-ids-b").put("mode", "rows")
            .put("expenses", BelegeJson.array(expenses, BelegeJson::expense))
            .put("corrections", BelegeJson.array(corrections, BelegeJson::correction))
            .put("lines", BelegeJson.array(lines, BelegeJson::line))
            .put("statements", BelegeJson.array(statements, BelegeJson::statement))
        fun send() = JSONObject(KontorBelegeHandlers.call(app, B.HANDBACK, req.toString(), null)!!.getString(B.KEY_JSON)!!).getJSONObject("ok")
        val answer = send()
        send()
        val stored = app.database.expenseDao().getAll()
        assertEquals(listOf("TEST 1", "TEST 7"), stored.map { it.supplier }.sorted())
        stored.forEach { e ->
            assertEquals(listOf(e.gross), app.database.expenseLineDao().forExpense(e.id).map { it.gross })
            assertEquals(listOf(e.supplier.removePrefix("TEST ")), app.database.expenseDao().corrections(e.id).map { it.newValue })
        }
        assertEquals(listOf(1, 7), app.database.bankStatementDao().getAll().map { it.month }.sorted())
        assertEquals(listOf(2, 2, 2, 2), listOf("expenses", "corrections", "lines", "statements").map { answer.getInt(it) })
    }
}
