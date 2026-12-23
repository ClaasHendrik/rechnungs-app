package de.chc.belege

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 770: Kontor's lock lets the app's real correction through – amount, new photo and split, with a reason. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeCorrectionThroughKontorTest {
    @Test fun correctedExportedReceiptIsSaved() = runBlocking {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        val kontor = FakeKontor(app).install()
        val id = kontor.db.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 50.0, exportedAt = 1L))
        val stored = app.database.expenseDao().getById(id)!!
        val split = listOf(
            ExpenseLine(expenseId = id, taxRate = TaxRateType.STANDARD, gross = 40.0, category = "TOOLS"),
            ExpenseLine(expenseId = id, taxRate = TaxRateType.REDUCED, gross = 20.0, category = "OTHER")
        )
        val photo = Belege.Attachment.Image(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))

        Belege.saveExpense(app, stored.copy(gross = 60.0), photo, "TEST Tippfehler", split)
        var after = kontor.db.expenseDao().getById(id)!!
        assertEquals(60.0, after.gross, 0.001)
        assertTrue(after.fileName!!.startsWith("beleg_${id}_"))
        assertEquals(2, kontor.db.expenseLineDao().forExpense(id).size)
        assertEquals(setOf("gross", "fileName", "lines"), kontor.db.expenseDao().corrections(id).map { it.field }.toSet())

        // A note afterwards is no booking change, and the split stays as it is.
        Belege.saveExpense(app, app.database.expenseDao().getById(id)!!.copy(note = "TEST"), null, null, split)
        after = kontor.db.expenseDao().getById(id)!!
        assertEquals("TEST", after.note)
        assertEquals(2, kontor.db.expenseLineDao().forExpense(id).size)

        // And back to a plain receipt.
        Belege.saveExpense(app, after, null, "TEST doch nicht geteilt", emptyList())
        assertEquals(0, kontor.db.expenseLineDao().forExpense(id).size)
    }
}
