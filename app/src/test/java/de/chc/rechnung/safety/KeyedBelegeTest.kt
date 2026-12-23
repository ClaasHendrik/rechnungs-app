package de.chc.rechnung.safety

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeJson
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 770: a repeated save of a new receipt creates one. */
@RunWith(AndroidJUnit4::class)
class KeyedBelegeTest {
    @Test fun oneKeyOneReceipt() {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        val arg = JSONObject().put("op", C.EXPENSE_UPSERT)
            .put("row", BelegeJson.expense(Expense(date = LocalDate.of(2026, 12, 2), supplier = "TEST Baumarkt", gross = 5.0))).toString()
        fun save(key: String?) = KontorBelegeHandlers.call(app, C.DAO, arg,
            key?.let { Bundle().apply { putString(PendingRequests.EXTRA, it) } })!!.getString(C.KEY_JSON)
        fun count() = runBlocking { app.database.expenseDao().getAll().size }
        val first = save("TEST-a")
        assertEquals(first, save("TEST-a"))
        assertEquals(1, count())
        save("TEST-b")
        assertEquals(2, count())
        save(null); save(null)
        assertEquals(4, count())
    }
}
