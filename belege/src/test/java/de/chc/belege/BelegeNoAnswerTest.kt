package de.chc.belege

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 770: the lock on receipts already with the tax advisor holds even when Kontor misses one answer. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeNoAnswerTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @After fun reset() = KontorConnection.retry()

    @Test fun lockedReceiptStaysLockedWithoutAnAnswer() = runBlocking {
        val kontor = FakeKontor(app).install()
        KontorConnection.retry()
        val id = kontor.db.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 50.0, exportedAt = 1L))
        val stored = app.database.expenseDao().getById(id)!!
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == C.EXPENSE_BY_ID) null else real(m, a, e) }

        assertEquals(C.NO_KONTOR, runCatching { Belege.saveExpense(app, stored.copy(gross = 99.0, exportedAt = null), null) }.exceptionOrNull()?.message)
        assertEquals(C.NO_KONTOR, runCatching { Belege.deleteExpense(app, id) }.exceptionOrNull()?.message)
        val after = kontor.db.expenseDao().getById(id)
        assertNotNull(after); assertEquals(50.0, after!!.gross, 0.001); assertEquals(1L, after.exportedAt)

        assertEquals(null, app.database.expenseDao().getById(id)) // only showing: nothing for now …
        assertTrue(KontorConnection.readFailed.value)              // … and it is said
    }
}
