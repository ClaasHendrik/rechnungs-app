package de.chc.belege

import android.graphics.Bitmap
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorBelegeContract as C

/** A receipt open in the Belege app is deleted in Kontor meanwhile: it stays deleted, whatever Kontor is installed. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReceiptDeletedMeanwhileTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private lateinit var real: (String, String?, Bundle?) -> Bundle?
    private val gone = "Dieser Beleg wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    private val photo get() = Belege.Attachment.Image(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888))
    private val calls = mutableListOf<String>()
    private fun op(m: String, a: String?) = if (m == C.DAO) JSONObject(a!!).getString("op") else m
    private fun all() = runBlocking { kontor.db.expenseDao().getAll() }
    private fun opened() = runBlocking { app.database.expenseDao().getById(kontor.db.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 50.0)))!! }
    private fun save(e: Expense) = runBlocking { runCatching { Belege.saveExpense(app, e.copy(note = "TEST neu"), photo) }.exceptionOrNull()?.message }

    @Before fun setUp() { kontor = FakeKontor(app).install(); real = app.database.call; app.database.call = { m, a, e -> calls += op(m, a); real(m, a, e) } }

    /** The app notices it itself and sends nothing, so an older Kontor, which would store it again, is not asked. */
    @Test fun anOlderKontorIsNotEvenAsked() {
        val e = opened(); runBlocking { kontor.db.expenseDao().delete(e.id) }; calls.clear()
        assertEquals(gone, save(e)); assertEquals(0, all().size)
        assertEquals(listOf(C.EXPENSE_BY_ID), calls); assertEquals("no photo is left", 0, kontor.files.listFiles()!!.size + Belege.dir(app).listFiles()!!.size)
    }
    /** Deleted in the moment between the app's look and its save: Kontor's answer says it. With the single steps for an older Kontor, too. */
    @Test fun deletedInTheLastMoment() {
        for (known in listOf(true, false)) {
            kontor.knowsSave = known; val e = opened()
            app.database.call = { m, a, x -> if (op(m, a) == C.EXPENSE_SAVE) runBlocking { kontor.db.expenseDao().delete(e.id) }; real(m, a, x) }
            assertEquals("knows the save: $known", gone, save(e)); assertEquals(0, all().size)
        }
    }
    /** Without an answer nobody knows, so nothing is said about deleting. */
    @Test fun noAnswerIsNoDeletion() {
        val e = opened(); app.database.call = { _, _, _ -> null }
        assertEquals(C.NO_KONTOR, save(e)); assertEquals(1, all().size)
    }
    /** The change is stored, the answer lost, saved again: still there, so it is saved again. */
    @Test fun aLostAnswer() {
        val e = opened(); app.database.call = { m, a, x -> real(m, a, x).takeIf { op(m, a) != C.EXPENSE_SAVE } }
        assertTrue(save(e) != gone); app.database.call = real
        assertEquals(null, save(e)); assertEquals(listOf("TEST neu"), all().map { it.note })
    }
}
