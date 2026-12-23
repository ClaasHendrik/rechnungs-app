package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.restore.seedEveryTable
import de.chc.rechnung.restore.unguarded
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.ZeitenJson
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import de.chc.verbund.KontorBelegeContract as B
import de.chc.verbund.KontorZeitenContract as Z

/** 770: what is fixed stays fixed, whatever the asking app sends. */
@RunWith(AndroidJUnit4::class)
class KontorLocksTest {
    private lateinit var app: RechnungApp
    private val dir get() = File(app.filesDir, "belege").apply { mkdirs() }

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        app.database.openHelper.writableDatabase
    }

    private fun belege(op: String, build: JSONObject.() -> Unit): JSONObject = JSONObject(
        KontorBelegeHandlers.call(app, B.DAO, JSONObject().put("op", op).apply(build).toString(), null)!!.getString(B.KEY_JSON)!!
    )
    private fun zeiten(op: String, build: JSONObject.() -> Unit): JSONObject = JSONObject(
        Z.json(KontorZeitenHandlers.call(app, Z.DAO, JSONObject().put("op", op).apply(build).toString()))!!
    )
    private fun JSONObject.refused() = has("error")
    private fun upsert(e: Expense) = belege(B.EXPENSE_UPSERT) { put("row", BelegeJson.expense(e)) }

    private suspend fun receipt(exported: Boolean, file: String? = "TEST-foto.jpg", supplier: String = "Muster GmbH"): Expense {
        file?.let { File(dir, it).writeBytes(byteArrayOf(1)) }
        val id = app.database.expenseDao().upsert(
            Expense(date = LocalDate.of(2026, 12, 1), supplier = supplier, gross = 10.0, fileName = file, exportedAt = if (exported) 5L else null)
        )
        return app.database.expenseDao().getById(id)!!
    }

    @Test fun exportedReceiptChangesOnlyWithACorrection(): Unit = runBlocking {
        val e = receipt(true)
        assertTrue(upsert(e.copy(gross = 99.0)).refused())
        assertTrue(upsert(e.copy(fileName = null)).refused())
        assertFalse(upsert(e.copy(note = "Notiz", exportedAt = null)).refused())
        assertEquals(5L, app.database.expenseDao().getById(e.id)!!.exportedAt)
        assertTrue(belege(B.EXPENSE_DELETE) { put("id", e.id) }.refused())
        assertTrue(belege(B.CORRECTIONS_DELETE) { put("expenseId", e.id) }.refused())

        val new = e.copy(gross = 99.0)
        val change = Belege.bookingChanges(e, new).single()
        val c = ExpenseCorrection(expenseId = e.id, field = change.field, oldValue = change.old, newValue = change.new, at = 1, device = "TEST", reason = "Tippfehler")
        assertFalse(belege(B.CORRECTION_INSERT) { put("row", BelegeJson.correction(c)) }.refused())
        assertFalse(upsert(app.database.expenseDao().getById(e.id)!!.copy(gross = 99.0)).refused())
        assertTrue("an old copy from a screen does not undo it", upsert(e).refused())
        assertEquals(99.0, app.database.expenseDao().getById(e.id)!!.gross, 0.0)
    }

    @Test fun photoGoesWithItsReceiptUnlessStillNeeded(): Unit = runBlocking {
        val own = receipt(false, "TEST-eins.jpg")
        val shared = receipt(false, "TEST-zwei.jpg")
        receipt(false, "TEST-zwei.jpg")
        assertFalse(belege(B.EXPENSE_DELETE) { put("id", own.id) }.refused())
        assertFalse(File(dir, "TEST-eins.jpg").exists())
        belege(B.EXPENSE_DELETE) { put("id", shared.id) }
        assertTrue("another receipt uses it", File(dir, "TEST-zwei.jpg").exists())
        val replaced = receipt(false, "TEST-alt.jpg")
        File(dir, "TEST-neu.jpg").writeBytes(byteArrayOf(2))
        upsert(replaced.copy(fileName = "TEST-neu.jpg"))
        assertFalse(File(dir, "TEST-alt.jpg").exists())
        assertTrue(File(dir, "TEST-neu.jpg").exists())
    }

    @Test fun hoursOnAnIssuedInvoiceStay(): Unit = runBlocking {
        val sql = app.database.openHelper.writableDatabase
        seedEveryTable(sql)
        fun status(s: InvoiceStatus) = unguarded(sql) { sql.execSQL("UPDATE invoices SET status = '${s.name}' WHERE id = 1") }
        status(InvoiceStatus.FINALIZED)
        val e = app.database.timeEntryDao().getById(1)!!
        assertEquals(1L, e.invoiceId)
        fun save(x: de.chc.rechnung.zeiten.TimeEntry) = zeiten(Z.ENTRY_UPSERT) { put("row", ZeitenJson.entry(x)) }
        assertTrue(save(e.copy(minutes = e.minutes + 1)).refused())
        assertTrue(save(e.copy(invoiceId = null)).refused())
        assertTrue(zeiten(Z.ENTRIES_UPSERT_ALL) { put("rows", JSONArray().put(ZeitenJson.entry(e.copy(minutes = 1)))) }.refused())
        assertTrue(zeiten(Z.ENTRY_DELETE) { put("id", 1) }.refused())
        assertTrue(zeiten(Z.PROJECT_DELETE) { put("id", e.projectId) }.refused())
        assertTrue(zeiten(Z.ENTRIES_RELEASE_INVOICE) { put("invoiceId", 1) }.refused())
        assertFalse("the same row again is no change", save(e).refused())
        assertEquals(e, app.database.timeEntryDao().getById(1))
        status(InvoiceStatus.CANCELLED)
        assertFalse(zeiten(Z.ENTRIES_RELEASE_INVOICE) { put("invoiceId", 1) }.refused())
        assertEquals(null, app.database.timeEntryDao().getById(1)!!.invoiceId)
    }
}
