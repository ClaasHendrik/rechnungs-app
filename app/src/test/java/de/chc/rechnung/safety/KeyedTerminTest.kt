package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.verbund.KontorTermineHandlers
import de.chc.verbund.KontorTermineContract as C
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 770: a repeated save of an appointment creates one; the app that got no answer just sends the same key again. */
@RunWith(AndroidJUnit4::class)
class KeyedTerminTest {
    @Test fun oneKeyOneAppointment() {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        val termin = C.terminJson(C.Termin(title = "TEST Aufmaß", date = "2026-12-28"))
        fun save(key: String?) = C.json(KontorTermineHandlers.call(app, C.SAVE, termin, key?.let { k -> android.os.Bundle().apply { putString(de.chc.verbund.PendingRequests.EXTRA, k) } }))
        fun count() = kotlinx.coroutines.runBlocking { app.database.query("SELECT COUNT(*) FROM appointments", null).use { it.moveToFirst(); it.getInt(0) } }
        val first = save("TEST-a") // imagine this answer got lost
        assertEquals("same answer", first, save("TEST-a"))
        assertEquals(1, count())
        save("TEST-b")
        assertEquals("another key is another appointment", 2, count())
        save(null); save(null)
        assertEquals("older apps: as before", 4, count())
    }
}
