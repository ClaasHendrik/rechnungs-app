package de.chc.belege

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.bank.BankImport
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.KontorConnection
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 770: a bank file is compared with what Kontor has; without an answer nothing is stored. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BelegeBankNoAnswerTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 5)
    @After fun reset() = KontorConnection.retry()

    private fun tx(name: String, amount: String) = "<TxDtls><Amt Ccy=\"EUR\">$amount</Amt><RltdPties><Cdtr><Nm>$name</Nm></Cdtr></RltdPties><RmtInf><Ustrd>Lohn</Ustrd></RmtInf></TxDtls>"
    private fun ntry(amount: String, ref: String, details: String) = "<Ntry><Amt Ccy=\"EUR\">$amount</Amt><CdtDbtInd>DBIT</CdtDbtInd><BookgDt><Dt>$day</Dt></BookgDt>" +
        "<AcctSvcrRef>$ref</AcctSvcrRef><NtryDtls>$details</NtryDtls></Ntry>"
    private val file = ("<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.08\"><BkToCstmrStmt><Stmt>" +
        ntry("30.00", "TEST-R", tx("TEST Jonas", "10.00") + tx("TEST Maria", "20.00")) + ntry("7.00", "TEST-S", tx("TEST Jonas", "7.00")) +
        "</Stmt></BkToCstmrStmt></Document>").toByteArray()

    @Test fun nothingIsStoredTwiceWhenKontorMissesAnAnswer(): Unit = runBlocking {
        val kontor = FakeKontor(app).install(); val dao = kontor.db.bankLineDao()
        KontorConnection.retry()
        dao.insert(BankLine(bookingDate = day, amount = -30.0, counterparty = "TEST Jonas", reference = "Lohn", dedupeKey = "BANK:TEST-R", source = "CAMT"))
        dao.insert(BankLine(bookingDate = day, amount = -7.0, counterparty = "TEST Jonas", reference = "Lohn", dedupeKey = "CSV:" + "a".repeat(32), source = "CSV"))
        val real = app.database.call
        fun op(m: String, a: String?) = if (m == C.DAO) JSONObject(a!!).getString("op") else ""

        app.database.call = { m, a, e -> if (op(m, a) == C.BANK_ALL) null else real(m, a, e) }
        assertEquals(C.NO_KONTOR, runCatching { BankImport.importCamt(app, file) }.exceptionOrNull()?.message)
        assertEquals(C.NO_KONTOR, runCatching { BankImport.addAnyway(app, BankImport.parseCamt(file).last(), "CAMT") }.exceptionOrNull()?.message)
        assertEquals(2, dao.getAll().size)

        // An older Kontor ignores the paging extras and answers the whole list.
        app.database.call = { m, a, e -> real(m, a, if (op(m, a) == C.BANK_ALL) null else e) }
        assertEquals(BankImport.Result(0, 2, "CAMT"), BankImport.importCamt(app, file))

        // More payments than one page: a later page without an answer stops the import too.
        for (i in 1..VerbundPaging.ROWS) dao.insert(BankLine(bookingDate = day.minusDays(i.toLong()), amount = -1.0 * i, dedupeKey = "BANK:TEST-$i", source = "CAMT"))
        val stored = dao.getAll().size
        app.database.call = { m, a, e -> if (op(m, a) == C.BANK_ALL && e!!.getLong(VerbundPaging.KEY_AFTER) > 0) null else real(m, a, e) }
        assertEquals(C.NO_KONTOR, runCatching { BankImport.importCamt(app, file) }.exceptionOrNull()?.message)
        app.database.call = real
        assertEquals(BankImport.Result(0, 2, "CAMT"), BankImport.importCamt(app, file))
        assertEquals(stored, dao.getAll().size)
    }
}
