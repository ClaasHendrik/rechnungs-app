package de.chc.belege

import android.graphics.Bitmap
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.verbund.KontorBelegeContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 771: a new receipt whose photo does not reach Kontor does not stay without it. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeFileRefusedTest {
    @Test fun noReceiptWithoutItsPhoto() = runBlocking {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        FakeKontor(app).install()
        val real = app.database.call
        var refuse = true
        app.database.call = { m, a, e ->
            if (refuse && m == C.ADD_FILE) Bundle().apply { putString(C.KEY_JSON, JSONObject().put("error", "TEST nein").toString()) } else real(m, a, e)
        }
        val photo = Belege.Attachment.Image(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888))
        fun receipt() = Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 5.0)

        assertTrue(runCatching { Belege.saveExpense(app, receipt(), photo) }.isFailure)
        assertEquals(0, app.database.expenseDao().getAll().size)
        refuse = false
        Belege.saveExpense(app, receipt(), photo)
        assertEquals("the second try makes one receipt", 1, app.database.expenseDao().getAll().size)
    }
}
