package de.chc.belege

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.*
import de.chc.rechnung.ui.components.*
import de.chc.verbund.KontorBelegeContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 773: the Belege app compares, then saves with a second call. What Kontor stored in between is not written over. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReceiptChangedMeanwhileTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private lateinit var opened: Expense
    private var saves = 0

    @Before fun setUp() = runBlocking {
        kontor = FakeKontor(app).install()
        opened = kontor.db.expenseDao().getById(kontor.db.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 50.0)))!!
    }
    private fun now() = runBlocking { kontor.db.expenseDao().getById(opened.id)!! }
    /** [meanwhile] runs in Kontor right before each of the first [times] saves arrives. */
    private fun before(times: Int, meanwhile: suspend (Int) -> Unit) {
        val real = app.database.call
        app.database.call = { m, a, e ->
            if (m == C.DAO && JSONObject(a!!).getString("op") == C.EXPENSE_SAVE && ++saves <= times) runBlocking { meanwhile(saves) }
            real(m, a, e)
        }
    }
    private fun save(e: Expense, photo: Belege.Attachment? = null) = runBlocking {
        val v = ExpenseParts.all.valuesOf(ReceiptRecord(opened, emptyList()))
        Belege.saveExpense(app, e, photo, null, emptyList(), FormEntry(FormStart(v, v)))
    }

    @Test fun bothChangesAreThere() {
        before(1) { kontor.db.expenseDao().upsert(now().copy(gross = 60.0)) }
        save(opened.copy(note = "TEST Notiz"), Belege.Attachment.Image(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)))
        assertEquals("TEST Notiz" to 60.0, now().let { it.note to it.gross }); assertEquals(2, saves)
        assertEquals("the photo went once", 1, kontor.files.list()!!.size); assertTrue(kontor.files.list()!!.contains(now().fileName))
    }
    @Test fun theSameFieldIsAsked() {
        before(1) { kontor.db.expenseDao().upsert(now().copy(note = "TEST dort")) }
        try { save(opened.copy(note = "TEST hier")); fail("asked") } catch (e: NeedsAnswer) { assertEquals("TEST dort", e.clashes.single().stored) }
        assertEquals("TEST dort", now().note)
    }
    /** Exported in between: no booking field is changed without a reason. */
    @Test fun exportedInBetween() {
        before(1) { kontor.db.expenseDao().markExported(listOf(opened.id), 7L) }
        try { save(opened.copy(gross = 51.0)); fail("needs a reason") } catch (e: Belege.ReasonRequired) { }
        assertEquals(50.0 to 7L, now().let { it.gross to it.exportedAt })
    }
    /** Changed again and again: it ends, says so, and nothing is half stored. */
    @Test fun itEnds() {
        before(99) { kontor.db.expenseDao().upsert(now().copy(receiptNumber = "TEST $it")) }
        try { save(opened.copy(note = "TEST hier")); fail("refused") } catch (e: Belege.Locked) { assertEquals(C.NOT_SAVED, e.message) }
        assertEquals(3, saves); assertEquals("", now().note)
    }
    /** Kontor restored a backup while the form stayed open: the same number, another receipt. Nothing lands on it, and it is not deleted. */
    @Test fun theNumberBelongsToAnotherOneNow() {
        val other = opened.copy(supplier = "TEST Tankstelle", createdAt = opened.createdAt - 500)
        runBlocking { kontor.db.expenseDao().upsert(other) }
        listOf({ save(opened.copy(note = "TEST hier")); Unit }, { runBlocking { Belege.deleteExpense(app, opened.id, made = opened.createdAt) } }).forEach {
            try { it(); fail("refused") } catch (e: Belege.Locked) { assertTrue(e.message!!.startsWith("Hier steht inzwischen ein anderer Beleg")) }
        }
        assertEquals(other, now()); assertEquals("nothing was sent", 0, kontor.files.list().orEmpty().size)
    }
}
