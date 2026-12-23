package de.chc.belege

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.belege.KontorBankContract
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.domain.KontorLink
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 770, suite map gap 1, the Belege side: names the bank line, so Kontor can book it once. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeBankOnceTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Before fun kontor() { FakeKontor(app).install() }
    @After fun reset() { KontorLink.call = { _, _, _ -> null } }

    private fun line(key: String): BankLine = runBlocking {
        val dao = app.database.bankLineDao()
        dao.getById(dao.insert(BankLine(bookingDate = LocalDate.of(2026, 12, 5), amount = 50.0, counterparty = "TEST Maria Beispiel", dedupeKey = key, source = "CAMT")))!!
    }
    private fun status(id: Long) = runBlocking { app.database.bankLineDao().getById(id)!!.statusEnum }

    @Test fun sendsTheLineAndMarksItOnlyForAnOlderKontor() = runBlocking {
        val sent = mutableListOf<Long>()
        fun answer(marked: Boolean) { KontorLink.call = { _, _, extras ->
            sent += extras!!.getLong(KontorBankContract.KEY_LINE_ID)
            Bundle().apply { putBoolean(KontorBankContract.KEY_OK, true); if (marked) putBoolean(KontorBankContract.KEY_LINE_MARKED, true) }
        } }
        val new = line("TEST-1"); val old = line("TEST-2"); val lost = line("TEST-3")
        answer(marked = true); BankImport.book(app, new, 7)
        assertEquals(BankLineStatus.NEW, status(new.id)) // Kontor marks it itself (this fake does not)
        answer(marked = false); BankImport.book(app, old, 7)
        assertEquals(BankLineStatus.BOOKED, status(old.id))
        // No answer: the line stays open and can be sent again.
        KontorLink.call = { _, _, _ -> null }
        assertTrue(runCatching { BankImport.book(app, lost, 7) }.exceptionOrNull()!!.message!!.startsWith("Kontor antwortet nicht"))
        assertEquals(BankLineStatus.NEW, status(lost.id))
        assertEquals(listOf(new.id, old.id), sent)
    }
}
