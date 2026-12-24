package de.chc.rechnung.safety

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.verbund.KontorEinkaufHandlers
import de.chc.verbund.KontorEinkaufContract as C
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 770: a repeated save of a new supplier creates one. */
@RunWith(AndroidJUnit4::class)
class KeyedEinkaufTest {
    @Test fun oneKeyOneSupplier() {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        val arg = C.supplierJson(C.Supplier(id = 0, name = "TEST Holzhandel", role = "LIEFERANT"))
        fun save(key: String?) = C.json(KontorEinkaufHandlers.call(app, C.SAVE_SUPPLIER, arg,
            key?.let { Bundle().apply { putString(PendingRequests.EXTRA, it) } }))
        fun count() = runBlocking { app.database.customerDao().getAll().count { it.name == "TEST Holzhandel" } }
        val first = save("TEST-a")
        assertEquals(first, save("TEST-a"))
        assertEquals(1, count())
        save("TEST-b")
        assertEquals(2, count())
        save(null); save(null)
        assertEquals(4, count())
    }
}
