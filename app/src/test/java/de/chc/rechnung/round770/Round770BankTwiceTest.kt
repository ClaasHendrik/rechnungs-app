/* One test per class: the app keeps its database per process (forkEvery = 1 gives each class a fresh one). TEST data only. */
package de.chc.rechnung.round770

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.belege.bank.BankImport.Parsed
import de.chc.rechnung.belege.bank.BankLinesReview
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

private const val DAY = "2026-12-05"

private fun camt(vararg entries: String) = ("<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.08\"><BkToCstmrStmt><Stmt>" +
    entries.joinToString("") + "</Stmt></BkToCstmrStmt></Document>").toByteArray()

private fun ntry(amount: String, ref: String? = null, details: String = tx("TEST Jonas"), type: String = "DBIT", day: String = DAY) =
    "<Ntry><Amt Ccy=\"EUR\">$amount</Amt><CdtDbtInd>$type</CdtDbtInd><BookgDt><Dt>$day</Dt></BookgDt>" +
        (ref?.let { "<AcctSvcrRef>$it</AcctSvcrRef>" } ?: "") + "<NtryDtls>$details</NtryDtls></Ntry>"

private fun tx(name: String, amount: String? = null, ref: String? = null, text: String = "Lohn", ccy: String = "EUR") =
    "<TxDtls>" + (ref?.let { "<Refs><AcctSvcrRef>$it</AcctSvcrRef></Refs>" } ?: "") + (amount?.let { "<Amt Ccy=\"$ccy\">$it</Amt>" } ?: "") +
        "<RltdPties><Cdtr><Nm>$name</Nm></Cdtr></RltdPties><RmtInf><Ustrd>$text</Ustrd></RmtInf></TxDtls>"

/** Reading only: placeholders and collective bookings. */
class BankCamtReadTest {
    private fun read(vararg e: String) = BankImport.parseCamt(camt(*e))

    @Test fun placeholdersAreNoReference() {
        for (none in listOf("NONREF", "nonref", " NOTPROVIDED ", "Not Provided", "N/A", "n/a", "", "   ", "0000"))
            assertEquals("„$none“", "", read(ntry("10.00", none)).single().bankRef)
        for (real in listOf("TEST-R1", "NONREF-77", "100")) assertEquals(real, read(ntry("10.00", real)).single().bankRef)
    }

    @Test fun aCollectiveBookingIsReadPaymentByPayment() {
        val p = read(ntry("60.00", "TEST-R", tx("TEST Jonas", "10.00") + tx("TEST Jonas", "10.00") + tx("TEST Maria", "40.00", ref = "TEST-OWN")))
        assertEquals(listOf(-10.0, -10.0, -40.0), p.map { it.amount })
        assertEquals(listOf("TEST-R", "TEST-R", "TEST-OWN"), p.map { it.bankRef })
        assertEquals(listOf(0, 1, 0), p.map { it.copy })
        // Older CAMT versions keep the amount one level deeper.
        val old = tx("TEST Jonas", "10.00").replace("<Amt Ccy=\"EUR\">10.00</Amt>", "<AmtDtls><TxAmt><Amt Ccy=\"EUR\">10.00</Amt></TxAmt></AmtDtls>")
        assertEquals(listOf(-10.0, -10.0), read(ntry("20.00", null, old + old)).map { it.amount })
    }

    @Test fun partsThatDoNotAddUpStayOneLine() {
        val cases = listOf(tx("TEST Jonas", "10.00") + tx("TEST Maria", "11.00"), tx("TEST Jonas") + tx("TEST Maria"),
            tx("TEST Jonas", "10.00", ccy = "USD") + tx("TEST Maria", "10.00"))
        for (c in cases) assertEquals(listOf(-20.0), read(ntry("20.00", "TEST-R", c)).map { it.amount })
    }
}

/** Two equal payments on one day without a reference stay two; the same file again adds nothing. CAMT and CSV. */
@RunWith(AndroidJUnit4::class)
class BankEqualPaymentsTest : BankReviewBase() {
    @Test fun equalPaymentsInOneFileAreCounted(): Unit = runBlocking {
        val two = camt(ntry("10.00"), ntry("10.00", "NONREF"), ntry("10.00", day = "2026-12-06"))
        assertEquals(BankImport.Result(3, 0, "CAMT"), BankImport.importCamt(app, two))
        val again = BankImport.importCamt(app, two)
        assertEquals(BankImport.Result(0, 3, "CAMT"), again)
        assertEquals("nothing is dropped silently", 3, again.known.size)
        // A longer statement of the same days: a third equal payment is certainly new, the two known ones are not.
        assertEquals(BankImport.Result(1, 3, "CAMT"), BankImport.importCamt(app, camt(ntry("10.00"), ntry("10.00"), ntry("10.00"), ntry("10.00", day = "2026-12-06"))))

        val csv = List(2) { Parsed(day, 7.5, "TEST Maria", "", "Brennholz") }
        assertEquals(BankImport.Result(2, 0, "CSV"), BankImport.store(app, csv, "CSV"))
        assertEquals(BankImport.Result(0, 2, "CSV"), BankImport.store(app, csv, "CSV"))
        assertEquals(6, dao.getAll().size)
    }
}

/** „Trotzdem hinzufügen“ adds one more, and from then on it is known like the others. */
@RunWith(AndroidJUnit4::class)
class BankAddAnywayTest : BankReviewBase() {
    @Test fun aKnownPaymentCanBeAddedAnyway(): Unit = runBlocking {
        for (file in listOf(camt(ntry("10.00")), camt(ntry("20.00", "TEST-R")))) {
            BankImport.importCamt(app, file)
            val known = BankImport.importCamt(app, file).known.single()
            val before = dao.getAll().size
            repeat(2) { assertTrue(BankImport.addAnyway(app, known, "CAMT") != null) }
            assertEquals(before + 2, dao.getAll().size)
            assertEquals(BankImport.Result(0, 1, "CAMT"), BankImport.importCamt(app, file))
        }
    }
}

/** Collective bookings in the database, also with a shared, a missing and a placeholder reference. */
@RunWith(AndroidJUnit4::class)
class BankCollectiveBookingTest : BankReviewBase() {
    @Test fun everyPartIsStoredOnce(): Unit = runBlocking {
        val parts = tx("TEST Jonas", "10.00") + tx("TEST Jonas", "10.00") + tx("TEST Maria", "10.00")
        val file = camt(ntry("30.00", "TEST-R", parts), ntry("30.00", "NONREF", parts))
        assertEquals(BankImport.Result(6, 0, "CAMT"), BankImport.importCamt(app, file))
        assertEquals(BankImport.Result(0, 6, "CAMT"), BankImport.importCamt(app, file))
        assertEquals(6, dao.getAll().size)
        // The same booking twice in one file, known by its reference.
        val e = ntry("30.00", "TEST-S", parts, day = "2026-12-07")
        assertEquals(BankImport.Result(3, 3, "CAMT"), BankImport.importCamt(app, camt(e, e)))
        // Equal to payments stored without a reference: could be the same ones, so they are shown and not added.
        assertEquals(BankImport.Result(0, 3, "CAMT"), BankImport.importCamt(app, camt(ntry("30.00", "TEST-T", parts))))
    }
}

/** Lines stored before the update are recognised: collective bookings as one line, placeholders as key, plain content keys. */
@RunWith(AndroidJUnit4::class)
class BankOldLinesTest : BankReviewBase() {
    @Test fun nothingStoredBeforeComesBackAsADuplicate(): Unit = runBlocking {
        suspend fun old(amount: Double, name: String, key: String) =
            dao.insert(BankLine(bookingDate = day, amount = amount, counterparty = name, reference = "Lohn", dedupeKey = key, source = "CAMT"))
        fun hash(amount: String, name: String) = java.security.MessageDigest.getInstance("SHA-256").digest("$DAY|$amount|${name.lowercase()}|lohn".toByteArray())
            .joinToString("") { "%02x".format(it) }.take(32)
        old(-30.0, "TEST Jonas", "BANK:TEST-R"); old(-50.0, "TEST Jonas", "BANK:" + hash("-50.00", "TEST Jonas"))
        old(-11.0, "TEST Jonas", "BANK:NONREF"); old(-12.0, "TEST Jonas", "BANK:TEST-Q"); old(-13.0, "TEST Jonas", "BANK:" + hash("-13.00", "TEST Jonas"))
        val file = camt(
            ntry("30.00", "TEST-R", tx("TEST Jonas", "10.00") + tx("TEST Maria", "20.00")),
            ntry("50.00", null, tx("TEST Jonas", "10.00") + tx("TEST Maria", "40.00")),
            ntry("11.00", "NONREF"), ntry("12.00", "TEST-Q"), ntry("13.00"),
            ntry("14.00", "NONREF")) // lost before, because „NONREF“ was taken
        val r = BankImport.importCamt(app, file)
        assertEquals(BankImport.Result(1, 5, "CAMT"), r)
        assertEquals(listOf(-50.0, -30.0, -14.0, -13.0, -12.0, -11.0), dao.getAll().map { it.amount }.sorted())
        assertEquals(BankImport.Result(0, 6, "CAMT"), BankImport.importCamt(app, file))
    }
}

/** The bank words the same booking differently: known by reference, day and amount. References that look like our own keys. */
@RunWith(AndroidJUnit4::class)
class BankSameBookingOtherTextTest : BankReviewBase() {
    @Test fun theReferenceKeepsItOne(): Unit = runBlocking {
        val p = Parsed(day, 500.0, "TEST Maria Beispiel", "", "TEST Anzahlung 2026-001", "TEST-REF-1")
        BankImport.store(app, listOf(p), "CAMT")
        val other = p.copy(reference = "SVWZ+TEST Anzahlung 2026-001")
        assertEquals(listOf(other), BankImport.store(app, listOf(other), "CAMT").known)
        assertEquals(1, dao.getAll().size)
        // Both in one file: the stored one fits one of them, the other is new.
        assertEquals(BankImport.Result(1, 1, "CAMT"), BankImport.store(app, listOf(p.copy(reference = "TEST Miete"), p), "CAMT"))

        // Another payee is another payment, even with the same reference, day and amount.
        assertEquals(1, BankImport.store(app, listOf(p.copy(counterparty = "TEST Jonas")), "CAMT").added)

        val q = Parsed(day, -60.0, "TEST Jonas", "", "TEST Bar", "0123456789abcdef0123456789abcdef")
        BankImport.store(app, listOf(q), "CAMT")
        assertEquals(1, BankImport.store(app, listOf(q.copy(bankRef = "fedcba9876543210fedcba9876543210")), "CAMT").added)
    }
}

/** A year of payments in one file; a reference used again months later is still told apart. */
@RunWith(AndroidJUnit4::class)
class BankLongFileTest : BankReviewBase() {
    @Test fun aYearInOneFile(): Unit = runBlocking {
        val year = List(800) { Parsed(day.minusDays(it % 365L), -1.0 - it, "TEST Jonas", "", "Lohn", "TEST-R${it % 700}") }
        assertEquals(BankImport.Result(800, 0, "CAMT"), BankImport.store(app, year, "CAMT"))
        assertEquals(BankImport.Result(0, 800, "CAMT"), BankImport.store(app, year.reversed(), "CAMT"))
        val later = year[0].copy(date = day.plusDays(200))
        assertEquals(1, BankImport.store(app, listOf(later), "CAMT").added)
        assertEquals(1, BankImport.store(app, listOf(later), "CAMT").skipped)
    }
}

/** The same file opened twice at the same moment is stored once. */
@RunWith(AndroidJUnit4::class)
class BankParallelImportTest : BankReviewBase() {
    @Test fun twoImportsAtOnce(): Unit = runBlocking {
        val file = camt(ntry("10.00"), ntry("10.00"), ntry("20.00", "TEST-R"), ntry("21.00", "TEST-R"))
        val r = List(4) { async(kotlinx.coroutines.Dispatchers.IO) { BankImport.importCamt(app, file) } }.awaitAll()
        assertEquals(4, dao.getAll().size)
        assertEquals(4, r.sumOf { it.added })
    }
}

/** The review page right after an import: „Schon vorhanden“ is folded, a tap adds the payment. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class BankKnownPaymentsUiTest : GuideHarness() {
    @Test fun addAnyway() {
        seedBase()
        val p = Parsed(LocalDate.now(), 100.0, "TEST Maria", "", "Brennholz")
        val r = runBlocking { BankImport.store(app, listOf(p), "CSV"); BankImport.store(app, listOf(p), "CSV") }
        fun count() = runBlocking { app.database.bankLineDao().getAll().size }
        compose.setContent { RechnungTheme { BankLinesReview(onClose = {}, notice = "0 neue Buchungen eingelesen, 1 war schon da.", imported = r) } }
        waitForText("Schon vorhanden (1)", substring = true)
        assertTrue("folded", compose.onAllNodes(hasText("Trotzdem hinzufügen")).fetchSemanticsNodes().isEmpty())
        tap(text("Schon vorhanden (1)", substring = true)); waitForText("Trotzdem hinzufügen")
        shot("M2_07_schon_vorhanden")
        tap(text("Trotzdem hinzufügen")); compose.waitUntil(UI_TIMEOUT_MS) { count() == 2 }
        waitForText("Zahlung hinzugefügt")
        assertTrue(compose.onAllNodes(hasText("Schon vorhanden", substring = true)).fetchSemanticsNodes().isEmpty())
    }
}
