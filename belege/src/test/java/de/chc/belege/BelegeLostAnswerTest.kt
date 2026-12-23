package de.chc.belege

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 770: saving again after a lost answer sends the same key; the next receipt gets a new one. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeLostAnswerTest {
    @Test fun retryCarriesTheSameKey() = runBlocking {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        FakeKontor(app).install()
        val real = app.database.call
        val keys = mutableListOf<String>()
        var lose = true
        app.database.call = { m, a, e ->
            e?.getString(PendingRequests.EXTRA)?.let { keys += it }
            val answer = real(m, a, e)
            if (lose && e?.containsKey(PendingRequests.EXTRA) == true) null else answer
        }
        fun receipt() = Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Baumarkt", gross = 5.0)

        runCatching { Belege.saveExpense(app, receipt(), null) }
        lose = false
        Belege.saveExpense(app, receipt(), null)
        Belege.saveExpense(app, receipt(), null)
        assertEquals(3, keys.size)
        assertEquals(keys[0], keys[1])
        assertEquals(true, keys[1] != keys[2])
    }
}
