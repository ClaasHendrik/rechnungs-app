package de.chc.rechnung.round763

import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeDaoCalls
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.verbund.KontorBelegeContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** M #55.1/2: the Belege app's DAO calls run on Kontor's tables; files by descriptor; hand-back once per batch, new ids. */
@RunWith(AndroidJUnit4::class)
class KontorBelegeHandlersTest {
    private fun call(method: String, arg: String?, extras: Bundle? = null) = KontorBelegeHandlers.call(app, method, arg, extras)
    private fun json(b: Bundle?) = JSONObject(b!!.getString(C.KEY_JSON)!!)
    private fun dao(op: String, f: JSONObject.() -> Unit = {}) = json(call(C.DAO, JSONObject().put("op", op).apply(f).toString()))

    @Test fun daoCallsUseKontorTables() {
        val e = Expense(date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0, taxRate = TaxRateType.STANDARD)
        val id = dao(C.EXPENSE_UPSERT) { put("row", BelegeJson.expense(e)) }.getLong("ok")
        assertEquals("TEST Tankstelle", runBlocking { app.database.expenseDao().getById(id)!!.supplier })
        // update keeps the id
        val again = dao(C.EXPENSE_UPSERT) { put("row", BelegeJson.expense(e.copy(id = id, gross = 51.0))) }.getLong("ok")
        assertEquals(id, again)
        assertEquals(51.0, runBlocking { app.database.expenseDao().getById(id)!!.gross }, 0.0)
        val all = dao(C.EXPENSES_ALL).getJSONArray("ok")
        assertEquals(1, all.length())
        assertEquals("unknown op → calm German error", true, dao("expense.kaputt").has("error"))
        dao(C.EXPENSE_DELETE) { put("id", id) }
        assertEquals(0, dao(C.EXPENSES_ALL).getJSONArray("ok").length())
    }

    @Test fun filesTravelByDescriptorAndNeverOverwrite() {
        val src = File(app.cacheDir, "foto.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        fun add(name: String, f: File) = json(call(C.ADD_FILE, name, Bundle().apply { putParcelable(C.KEY_FILE, ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) })).getString("ok")
        assertEquals("beleg-1.jpg", add("beleg-1.jpg", src))
        assertEquals("same bytes again → same name", "beleg-1.jpg", add("beleg-1.jpg", src))
        val other = File(app.cacheDir, "anders.jpg").apply { writeBytes(byteArrayOf(9)) }
        val stored = add("beleg-1.jpg", other)
        assertNotEquals("beleg-1.jpg", stored)
        assertTrue(File(BelegeDaoCalls.filesDir(app), "beleg-1.jpg").readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        assertTrue(json(call(C.ADD_FILE, "../evil", Bundle())).has("error"))
        val pfd = call(C.FILE, "beleg-1.jpg")!!.getParcelable<ParcelFileDescriptor>(C.KEY_FILE)!!
        assertTrue(ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }.contentEquals(byteArrayOf(1, 2, 3)))
    }

    @Test fun handbackImportsOnceWithNewIds() {
        runBlocking { app.database.expenseDao().upsert(Expense(id = 7, date = LocalDate.of(2026, 11, 1), supplier = "Kontor eigener Beleg", gross = 1.0)) }
        val req = JSONObject().put("batchId", "hb-1").put("mode", "rows")
            .put("expenses", JSONArray().put(BelegeJson.expense(Expense(id = 7, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0, exportedAt = 5L))))
            .put("corrections", JSONArray().put(BelegeJson.correction(ExpenseCorrection(1, 7, "gross", "49", "50", 6L, "dev", "Tippfehler"))))
            .put("lines", JSONArray().put(BelegeJson.line(ExpenseLine(1, 7, TaxRateType.STANDARD, 50.0, "FUEL"))))
        val r1 = json(call(C.HANDBACK, req.toString())).getJSONObject("ok")
        val r2 = json(call(C.HANDBACK, req.toString())).getJSONObject("ok")
        assertEquals(r1.toString(), r2.toString())
        assertEquals(1, r1.getInt("expenses")); assertEquals("50.00", r1.getString("gross")); assertEquals(1, r1.getInt("lines"))
        val rows = runBlocking { app.database.expenseDao().getAll() }
        assertEquals("imported once, next to Kontor's own receipt 7", 2, rows.size)
        val imported = rows.single { it.supplier == "TEST Tankstelle" }
        assertNotEquals(7L, imported.id)
        assertEquals(5L, imported.exportedAt)
        assertEquals(imported.id, runBlocking { app.database.expenseDao().allCorrections().single().expenseId })
        assertEquals(imported.id, runBlocking { app.database.expenseLineDao().forExpense(imported.id).single().expenseId })
    }

    @Test fun handbackWithoutBatchIdIsRefused() {
        assertTrue(json(call(C.HANDBACK, "{}")).has("error"))
    }
}
