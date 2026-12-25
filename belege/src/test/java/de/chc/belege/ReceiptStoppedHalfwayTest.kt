package de.chc.belege

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.FileLimits
import de.chc.rechnung.data.TaxRateType
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/**
 * A receipt with photo and split goes to Kontor whole or not at all, wherever the connection ends. The app is „closed“ by an
 * Error, which no code on the way catches. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReceiptStoppedHalfwayTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private lateinit var real: (String, String?, Bundle?) -> Bundle?
    private val photo = Belege.Attachment.Image(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888))
    private val receipt get() = Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 50.70)
    private fun split(a: Double, b: Double) = listOf(ExpenseLine(expenseId = 0, taxRate = TaxRateType.STANDARD, gross = a, category = "TOOLS"),
        ExpenseLine(expenseId = 0, taxRate = TaxRateType.REDUCED, gross = b, category = "MATERIAL"))

    @Before fun setUp() { kontor = FakeKontor(app).install(); real = app.database.call }

    private fun all() = runBlocking { kontor.db.expenseDao().getAll() }
    private fun linesOf(id: Long) = runBlocking { kontor.db.expenseLineDao().forExpense(id).map { it.gross } }
    private fun writes(m: String, a: String?) = m == C.ADD_FILE || (m == C.DAO && JSONObject(a!!).getString("op").substringAfter('.').let { !it.startsWith("get") && !it.startsWith("for") && it != "corrections" })
    /** Ends the app before or after the [n]th writing call. False when the save needed fewer. */
    private fun stopAt(n: Int, after: Boolean, save: suspend () -> Unit): Boolean {
        var seen = 0
        app.database.call = { m, a, e ->
            val here = writes(m, a) && ++seen == n
            if (here && !after) throw Error("TEST closed")
            real(m, a, e).also { if (here) throw Error("TEST closed") }
        }
        val e = runCatching { runBlocking { save() } }.exceptionOrNull()
        app.database.call = real
        if (e != null) assertEquals("TEST closed", e.message)
        return e != null
    }

    @Test fun aNewReceiptIsWholeOrNotThere() {
        var stops = 0
        for (after in listOf(false, true)) for (n in 1..9) {
            runBlocking { kontor.db.clearAllTables() }
            if (!stopAt(n, after) { Belege.saveExpense(app, receipt, photo, lines = split(40.0, 10.70)) }) break
            stops++
            all().forEach {
                assertTrue("photo, stopped at $n after=$after", it.fileName != null && File(kontor.files, it.fileName!!).isFile)
                assertEquals("split, stopped at $n after=$after", listOf(40.0, 10.70), linesOf(it.id))
            }
        }
        assertEquals("photo and receipt, before and after each", 4, stops)
    }

    @Test fun aChangedReceiptIsOldOrNew() = runBlocking {
        for (after in listOf(false, true)) for (n in 1..9) {
            kontor.db.clearAllTables()
            val id = Belege.saveExpense(app, receipt, null, lines = split(40.0, 10.70))
            if (!stopAt(n, after) { Belege.saveExpense(app, app.database.expenseDao().getById(id)!!.copy(note = "TEST neu"), photo, lines = split(30.0, 20.70)) }) break
            val now = all().single()
            val state = Triple(now.note, now.fileName != null, linesOf(id))
            assertTrue("stopped at $n after=$after: $state", state in listOf(Triple("", false, listOf(40.0, 10.70)), Triple("TEST neu", true, listOf(30.0, 20.70))))
        }
    }

    @Test fun anExportedReceiptAndItsLogBelongTogether() = runBlocking {
        for (after in listOf(false, true)) for (n in 1..9) {
            kontor.db.clearAllTables()
            val id = kontor.db.expenseDao().upsert(receipt.copy(exportedAt = 1L))
            val stored = app.database.expenseDao().getById(id)!!
            assertTrue(runCatching { Belege.saveExpense(app, stored.copy(supplier = "TEST Markt"), photo) }.exceptionOrNull() is Belege.ReasonRequired)
            if (!stopAt(n, after) { Belege.saveExpense(app, stored.copy(supplier = "TEST Markt"), photo, "TEST Grund") }) break
            val log = kontor.db.expenseDao().corrections(id).map { it.field }.toSet()
            val changed = all().single().supplier == "TEST Markt"
            assertEquals("stopped at $n after=$after", if (changed) setOf("supplier", "fileName") else emptySet<String>(), log)
        }
    }

    /** The answer is lost, saved again: the same key. Another photo by then is another save, or the new photo would be lost. */
    @Test fun aLostAnswerMakesNoSecondReceipt() = runBlocking {
        val keys = mutableListOf<String>()
        var lose = true
        app.database.call = { m, a, e ->
            e?.getString(PendingRequests.EXTRA)?.let { keys += it }
            real(m, a, e).let { if (lose && e?.containsKey(PendingRequests.EXTRA) == true) null else it }
        }
        suspend fun save(p: Belege.Attachment) = runCatching { Belege.saveExpense(app, receipt, p, lines = split(40.0, 10.70)) }
        assertTrue(save(photo).isFailure); Thread.sleep(5)
        assertTrue(save(photo).isFailure); Thread.sleep(5)
        assertTrue(save(Belege.Attachment.Image(Bitmap.createBitmap(40, 8, Bitmap.Config.ARGB_8888))).isFailure)
        lose = false
        assertTrue(save(photo).isSuccess)
        assertEquals("same key for the same save", keys[0], keys[1])
        assertEquals(keys[0], keys[3])
        assertNotEquals("another photo", keys[0], keys[2])
    }

    @Test fun aPhotoThatIsTooLargeLeavesNothing() = runBlocking {
        val big = File(app.cacheDir, "TEST_big.pdf")
        java.io.RandomAccessFile(big, "rw").use { it.setLength(FileLimits.ATTACHMENT + 1L) }
        val e = runCatching { Belege.saveExpense(app, receipt, Belege.Attachment.FileUri(Uri.fromFile(big), "pdf")) }.exceptionOrNull()
        big.delete()
        assertEquals(FileLimits.tooLarge(FileLimits.ATTACHMENT), e?.message)
        assertEquals(0, all().size)
        assertEquals(0, kontor.files.listFiles()!!.size)
        assertEquals(0, Belege.dir(app).listFiles()!!.size)
    }

    /** Kontor is not updated yet: today's steps, the photo first. Nobody has to update. */
    @Test fun anOlderKontorStillTakesEverything() = runBlocking {
        kontor.knowsSave = false
        val id = Belege.saveExpense(app, receipt, photo, lines = split(40.0, 10.70))
        assertEquals(1, all().size)
        assertTrue(File(kontor.files, all().single().fileName!!).isFile)
        assertEquals(listOf(40.0, 10.70), linesOf(id))
        Belege.saveExpense(app, app.database.expenseDao().getById(id)!!.copy(note = "TEST"), null)
        assertEquals("unchanged split stays", 2, linesOf(id).size)
        kontor.db.expenseDao().markExported(listOf(id), 1L)
        val stored = app.database.expenseDao().getById(id)!!
        Thread.sleep(5)
        Belege.saveExpense(app, stored.copy(supplier = "TEST Markt"), photo, "TEST Grund", split(30.0, 20.70))
        assertEquals("TEST Markt", all().single().supplier)
        assertNotEquals(stored.fileName, all().single().fileName)
        assertEquals(listOf(30.0, 20.70), linesOf(id))
        assertEquals(setOf("supplier", "fileName", "lines"), kontor.db.expenseDao().corrections(id).map { it.field }.toSet())
        Belege.saveExpense(app, app.database.expenseDao().getById(id)!!, null, "TEST Grund", emptyList())
        assertEquals(0, linesOf(id).size)
        // A photo Kontor refuses: no receipt without it, there too.
        app.database.call = { m, a, e -> if (m == C.ADD_FILE) null else real(m, a, e) }
        assertTrue(runCatching { Belege.saveExpense(app, receipt, photo) }.isFailure)
        assertEquals(1, all().size)
    }
}
