package de.chc.belege

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.belege.bank.BankImport.Parsed
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 771: a payment added by hand is removed through Kontor; without an answer or with an older Kontor it stays. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeRemoveAddedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @After fun reset() = KontorConnection.retry()

    @Test fun removedThroughKontor(): Unit = runBlocking {
        val kontor = FakeKontor(app).install(); val dao = kontor.db.bankLineDao()
        KontorConnection.retry()
        val p = Parsed(LocalDate.of(2026, 12, 5), -10.0, "TEST Jonas", "", "Lohn")
        BankImport.store(app, listOf(p), "CAMT")
        val added = BankImport.addAnyway(app, p, "CAMT")!!
        assertEquals(listOf(added), app.database.bankLineDao().added())
        val real = app.database.call
        fun op(m: String, a: String?) = if (m == C.DAO) JSONObject(a!!).getString("op") else ""

        app.database.call = { m, a, e -> if (op(m, a) == C.BANK_DELETE_ADDED) null else real(m, a, e) }
        assertEquals(C.NO_KONTOR, BankImport.remove(app, added))

        // A Kontor before 771: nothing to show, no „keine Antwort“ notice, and a clear sentence when asked to remove.
        app.database.call = { m, a, e -> if (op(m, a) in listOf(C.BANK_DELETE_ADDED, C.BANK_ADDED))
            android.os.Bundle().apply { putString(C.KEY_JSON, JSONObject().put("error", "Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor.").toString()) } else real(m, a, e) }
        assertTrue(app.database.bankLineDao().added().isEmpty()); assertFalse(KontorConnection.readFailed.value)
        assertEquals("Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor.", BankImport.remove(app, added))
        assertEquals(2, dao.getAll().size)

        app.database.call = real
        assertNull(BankImport.remove(app, added)); assertEquals(1, dao.getAll().size)
        assertEquals(BankImport.Result(0, 1, "CAMT"), BankImport.store(app, listOf(p), "CAMT"))
        BankImport.putBack(app, added); assertEquals(added, dao.getById(added.id))
    }
}
