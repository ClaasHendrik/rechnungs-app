package de.chc.belege

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.ExpenseCorrection
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.TaxRateType
import de.chc.verbund.KontorConnection
import de.chc.verbund.StrictReads
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorBelegeContract as C

/** Long lists come from Kontor in pages ([VerbundPaging]): whole, in the same order, or not at all. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BelegePagingTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private lateinit var inner: (String, String?, Bundle?) -> Bundle?
    private var calls = 0

    @Before fun install() {
        kontor = FakeKontor(app).install()
        inner = app.database.call
        intercept { m, a, e -> inner(m, a, e) }
        KontorConnection.retry()
    }
    @After fun close() { KontorConnection.retry(); kontor.db.close() }

    private fun intercept(call: (String, String?, Bundle?) -> Bundle?) {
        app.database.call = { m, a, e -> calls++; call(m, a, e) }
    }

    private fun line(i: Int, note: String = "") = BankLine(
        bookingDate = LocalDate.of(2026, 1, 1).plusDays((i * 7 % 90).toLong()), amount = if (i % 3 == 0) -10.0 else 10.0,
        counterparty = "TEST Kunde $i", reference = note, dedupeKey = "TEST-$i", source = "CSV", status = if (i % 5 == 0) "BOOKED" else "NEW",
    )
    private fun add(count: Int, note: String = "") = runBlocking { repeat(count) { kontor.db.bankLineDao().insert(line(it, note)) } }
    private fun all() = runBlocking { app.database.bankLineDao().getAll() }
    private fun inKontor() = runBlocking { kontor.db.bankLineDao().getAll() }

    @Test fun moreThanOnePageComesWholeAndInTheSameOrder() = runBlocking {
        add(901)
        assertEquals(inKontor(), all())
        assertEquals(5, calls)
        assertEquals(kontor.db.bankLineDao().open(), app.database.bankLineDao().open())
        assertEquals(kontor.db.bankLineDao().openIncoming(), app.database.bankLineDao().openIncoming())
    }

    @Test fun exactlyOnePageNeedsOneCall() {
        add(VerbundPaging.ROWS)
        assertEquals(inKontor(), all())
        assertEquals(1, calls)
    }

    @Test fun noRows() {
        assertEquals(emptyList<BankLine>(), all())
        assertEquals(1, calls)
        assertFalse(KontorConnection.readFailed.value)
    }

    @Test fun rowsAddedAndDeletedBetweenPagesNeitherDoubleNorHideOthers() = runBlocking {
        add(450)
        val before = inKontor().map { it.id }.sorted()
        val delivered = before[10]
        val notYet = before[320]
        var changed = false
        intercept { m, a, e ->
            inner(m, a, e).also {
                if (!changed) { changed = true; runBlocking {
                    // Room has no delete for bank lines; the app cannot delete them either, a restore could.
                    kontor.db.openHelper.writableDatabase.execSQL("DELETE FROM bank_lines WHERE id IN ($delivered, $notYet)")
                    kontor.db.bankLineDao().insert(line(9_000))
                } }
            }
        }
        val got = all().map { it.id }
        assertEquals("no row twice", got.size, got.toSet().size)
        assertTrue("all that stayed are there", got.containsAll(before - delivered - notYet))
        assertFalse(notYet in got)
        assertEquals("the new row came once, with the last page", 1, got.count { it > before.last() })
    }

    @Test fun aFailedPageShowsNoPartOfTheList() = runBlocking {
        add(450)
        intercept { m, a, e -> if (VerbundPaging.request(e)!!.after > 0) null else inner(m, a, e) }
        assertEquals(emptyList<BankLine>(), all())
        assertTrue(KontorConnection.readFailed.value)
        // Inside a save or delete the failed page stops the action.
        val strict = runCatching { withContext(StrictReads) { app.database.bankLineDao().getAll() } }
        assertTrue(strict.exceptionOrNull() is KontorRefused)
    }

    @Test fun anOlderKontorAnswersTheWholeListAtOnce() {
        add(450)
        intercept { m, a, _ -> inner(m, a, null) }
        assertEquals(inKontor(), all())
        assertEquals(1, calls)
    }

    @Test fun anOlderAppStillGetsTheWholeList() {
        add(450)
        val answer = inner(C.DAO, JSONObject().put("op", C.BANK_ALL).toString(), null)!!
        assertEquals(450, JSONObject(answer.getString(C.KEY_JSON)!!).getJSONArray("ok").length())
        assertNull(VerbundPaging.next(answer))
    }

    @Test fun receiptsAndTheirPartsComeWhole() = runBlocking {
        val db = kontor.db
        repeat(450) { i ->
            val id = db.expenseDao().upsert(Expense(date = LocalDate.of(2026, 1, 1).plusDays((i * 7 % 90).toLong()), supplier = "TEST Lieferant $i", gross = 10.0))
            db.expenseLineDao().insertAll(listOf(ExpenseLine(expenseId = id, taxRate = TaxRateType.STANDARD, gross = 10.0, category = "OTHER")))
        }
        val dao = app.database.expenseDao()
        assertEquals(db.expenseDao().getAll(), dao.getAll())
        assertEquals(3, calls)
        val from = LocalDate.of(2026, 1, 1); val to = LocalDate.of(2026, 3, 1)
        assertEquals(db.expenseDao().getBetween(from, to), dao.getBetween(from, to))
        val ids = db.expenseDao().getAll().map { it.id }
        calls = 0
        assertEquals(db.expenseLineDao().forExpenses(ids), app.database.expenseLineDao().forExpenses(ids))
        assertEquals(3, calls)
        calls = 0
        assertEquals(emptyList<ExpenseLine>(), app.database.expenseLineDao().forExpenses(emptyList()))
        assertEquals(0, calls)
        // The second batch gets no answer: no part of the receipt parts either.
        var batches = 0
        intercept { m, a, e -> if (++batches == 2) null else inner(m, a, e) }
        assertEquals(emptyList<ExpenseLine>(), app.database.expenseLineDao().forExpenses(ids))
        assertTrue(KontorConnection.readFailed.value)
    }

    @Test fun correctionsAndStatementsComeWholeOrNotAtAll() = runBlocking {
        val db = kontor.db
        val receipt = db.expenseDao().upsert(Expense(date = LocalDate.of(2026, 1, 1), supplier = "TEST Lieferant", gross = 10.0))
        repeat(450) { i ->
            db.expenseDao().insertCorrection(ExpenseCorrection(expenseId = receipt, field = "note", oldValue = "TEST alt $i", newValue = "TEST neu $i",
                at = (i * 7 % 90).toLong(), device = "TEST", reason = "TEST"))
            db.bankStatementDao().upsert(BankStatement(year = 2000 + i * 7 % 30, month = 1 + i % 12, fileName = "test-$i.pdf"))
        }
        val corrections = app.database.expenseDao()
        val statements = app.database.bankStatementDao()
        assertEquals(db.expenseDao().allCorrections(), corrections.allCorrections())
        assertEquals(3, calls)
        calls = 0
        assertEquals(db.bankStatementDao().getAll(), statements.getAll())
        assertEquals(3, calls)
        // Older Kontor: everything at once, same order.
        intercept { m, a, _ -> inner(m, a, null) }
        assertEquals(db.expenseDao().allCorrections(), corrections.allCorrections())
        assertEquals(db.bankStatementDao().getAll(), statements.getAll())
        // The second page gets no answer: no part of either list.
        intercept { m, a, e -> if (VerbundPaging.request(e)!!.after > 0) null else inner(m, a, e) }
        assertEquals(emptyList<ExpenseCorrection>(), corrections.allCorrections())
        assertEquals(emptyList<BankStatement>(), statements.getAll())
        assertTrue(KontorConnection.readFailed.value)
        assertTrue(runCatching { withContext(StrictReads) { statements.getAll() } }.isFailure)
    }

    @Test fun longTextsEndAPageEarly() {
        add(300, "TEST ".repeat(400))
        var longest = 0
        intercept { m, a, e -> inner(m, a, e).also { longest = maxOf(longest, it!!.getString(C.KEY_JSON)!!.length) } }
        assertEquals(inKontor(), all())
        assertTrue("pages end by size: $calls", calls > 2)
        assertTrue("longest page $longest", longest < VerbundPaging.MAX_CHARS + 3_000)
    }
}
