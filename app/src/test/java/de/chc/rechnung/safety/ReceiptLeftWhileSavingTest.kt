package de.chc.rechnung.safety

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** The page is left at many different moments of a save: every stored receipt still has its photo and its split. TEST data only. */
@RunWith(AndroidJUnit4::class)
class ReceiptLeftWhileSavingTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val photo get() = Belege.Attachment.Image(Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888))
    private val split = listOf(ExpenseLine(expenseId = 0, taxRate = TaxRateType.STANDARD, gross = 40.0, category = "TOOLS"),
        ExpenseLine(expenseId = 0, taxRate = TaxRateType.REDUCED, gross = 10.7, category = "MATERIAL"))
    private fun receipt(n: Int) = Expense(date = LocalDate.of(2026, 12, 2), supplier = "TEST $n", gross = 50.70)

    @Before fun empty() = runBlocking(Dispatchers.IO) { db.clearAllTables(); Belege.dir(app).listFiles()?.forEach { it.delete() }; Unit }

    /** Saves like a page does and leaves it after [micros]. */
    private suspend fun leftAfter(micros: Long, save: suspend () -> Unit) {
        val page = CoroutineScope(Dispatchers.Default + Job())
        val job = page.launch { save() }
        val end = System.nanoTime() + micros * 1000
        while (System.nanoTime() < end) Thread.onSpinWait()
        job.cancel(); job.join()
    }
    private suspend fun check(what: String) {
        val all = db.expenseDao().getAll()
        val lost = all.filter { it.fileName == null || !Belege.file(app, it.fileName!!).exists() }
        assertEquals("$what: receipts without their photo, of ${all.size}", emptyList<String>(), lost.map { it.supplier })
        assertEquals("$what: receipts without their split", emptyList<String>(), all.filter { db.expenseLineDao().forExpense(it.id).size != 2 }.map { it.supplier })
        val named = all.mapNotNull { it.fileName }.toSet()
        assertEquals("$what: photos no receipt names", emptyList<String>(), Belege.dir(app).list().orEmpty().filter { it !in named })
    }
    /** How long one save takes here, so that the moments below cover all of it. */
    private suspend fun oneSave(save: suspend (Int) -> Unit): Long { repeat(5) { save(-1 - it) }; val t = System.nanoTime(); repeat(5) { save(-10 - it) }; return (System.nanoTime() - t) / 5000 }

    @Test fun aNewReceiptKeepsItsPhoto(): Unit = runBlocking {
        val whole = oneSave { Belege.saveExpense(app, receipt(it), photo, null, split) }
        repeat(ROUNDS) { n -> leftAfter(whole * 3 / 2 * n / ROUNDS) { Belege.saveExpense(app, receipt(n), photo, null, split) }; Thread.sleep(2) }
        assertTrue(db.expenseDao().getAll().size > 10)
        check("new")
    }

    @Test fun aReplacedPhotoLeavesTheReceiptWithOneOfTheTwo(): Unit = runBlocking {
        val whole = oneSave { Belege.saveExpense(app, receipt(it), photo, null, split) }
        repeat(ROUNDS) { n ->
            val id = Belege.saveExpense(app, receipt(n), photo, null, split)
            leftAfter(whole * 3 / 2 * n / ROUNDS) { Belege.saveExpense(app, db.expenseDao().getById(id)!!.copy(note = "TEST neu"), photo, null, split) }
            Thread.sleep(2)
        }
        check("replaced")
    }

    private companion object { const val ROUNDS = 200 }
}
