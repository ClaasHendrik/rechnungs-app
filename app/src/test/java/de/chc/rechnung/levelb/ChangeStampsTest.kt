/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.levelb

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.ChangeStamps
import de.chc.rechnung.data.Customer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Level B item 1: stamps are kept by triggers on every write path; stale Kotlin copies cannot roll them back. TEST data only. */
@RunWith(AndroidJUnit4::class)
class ChangeStampsTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun stampsFollowRealChangesOnly(): Unit = runBlocking {
        val db = app.database
        val me = ChangeStamps.deviceId(app)
        assertTrue(me, me.matches(Regex("android-[0-9a-f]{8}")))

        val id = db.customerDao().upsert(Customer(customerNumber = "10901", name = "TEST Stempel"))
        val c1 = db.customerDao().getById(id)!!
        assertEquals(1, c1.rev); assertEquals(me, c1.changedBy); assertTrue(c1.changedAt > 0)

        // Saving the same content again (as screens do) changes nothing.
        db.customerDao().upsert(c1)
        assertEquals(1, db.customerDao().getById(id)!!.rev)
        // A real change counts up.
        db.customerDao().upsert(c1.copy(phone = "+49 123"))
        val c2 = db.customerDao().getById(id)!!
        assertEquals(2, c2.rev)
        // A stale copy (old rev, same content) cannot roll the stamps back.
        db.customerDao().upsert(c2.copy(rev = 0, changedAt = 0, changedBy = "x"))
        assertEquals(c2, db.customerDao().getById(id)!!)
        // Applying another device's changes: writingAs names it.
        db.openHelper.writableDatabase.execSQL("UPDATE device_info SET writingAs = 'pc-test' WHERE id = 1")
        db.customerDao().upsert(c2.copy(email = "test@example.org"))
        db.openHelper.writableDatabase.execSQL("UPDATE device_info SET writingAs = NULL WHERE id = 1")
        db.customerDao().getById(id)!!.let { assertEquals(3, it.rev); assertEquals("pc-test", it.changedBy) }

        // Receipts: same rules; marking as exported is not a content change.
        val e = Belege.saveExpense(app, Expense(date = LocalDate.of(2026, 11, 2), supplier = "TEST Laden", gross = 10.0), null)
        assertEquals(1, db.expenseDao().getById(e)!!.rev)
        db.expenseDao().markExported(listOf(e), 1_000L)
        db.expenseDao().getById(e)!!.let { assertEquals(1, it.rev); assertEquals(1_000L, it.exportedAt) }
    }
}
