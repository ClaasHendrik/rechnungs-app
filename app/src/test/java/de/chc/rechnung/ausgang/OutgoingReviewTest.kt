package de.chc.rechnung.ausgang

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ausgang.OutgoingMatch.Doc
import de.chc.rechnung.ausgang.OutgoingMatch.Kind
import de.chc.rechnung.ausgang.OutgoingMatch.Payment
import de.chc.rechnung.ausgang.OutgoingMatch.Result
import de.chc.rechnung.ausgang.OutgoingPayments.Share
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** A date in the text is not an invoice number, unless amount or name fit too. */
class OutgoingDateIsNoNumberTest {
    private val day = LocalDate.of(2026, 12, 5)
    private fun suggest(text: String, number: String, cents: Long = 250000, payee: String = "TEST Jonas") = OutgoingMatch.suggestAll(
        listOf(Payment(1, day, cents, payee, "", text)), listOf(Doc(Kind.RECEIVED_INVOICE, 7, "TEST Holzhof Eiche GmbH", number, day.minusDays(9), 480000))).getValue(1)

    @Test fun datesProveNothing() {
        val cases = listOf("Lohn 2026-12" to "202612", "Kartenzahlung 2026-12-05T14:22" to "20261205", "Miete vom 05.12.2026" to "05122026",
            "Miete 12/2026" to "122026", "Miete vom 05.12.26" to "051226", "Abo 26-12-05" to "261205")
        for ((text, number) in cases) {
            assertEquals("$text / $number", Result.None, suggest(text, number))
            assertTrue("the amount fits", suggest(text, number, cents = 480000) is Result.Suggestion)
            assertTrue("the name fits", suggest(text, number, payee = "TEST Holzhof Eiche") is Result.Suggestion)
        }
        for ((text, number) in listOf("RE 2026-0815" to "2026-0815", "RE 100512" to "100512", "RE 2026-1300" to "20261300", "2026-08-15 RE 2026-0815" to "2026-0815"))
            assertTrue("an ordinary number still counts: $text", suggest(text, number) is Result.Suggestion)
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingUndoAfterDoubleTapTest : OutgoingDbTest() {
    @Test fun undoOfTheSecondTapTakesTheMatchBack(): Unit = runBlocking {
        val l = line(-100.0); val r = invoice(100.0)
        OutgoingPayments.link(app, l, listOf(inv(r, 10000)))
        OutgoingPayments.unlink(app, OutgoingPayments.link(app, l, listOf(inv(r, 10000))))
        assertEquals(0, dao.links().size)
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingReleaseTwiceTest : OutgoingDbTest() {
    @Test fun releasedTwiceAndTakenBackIsStillPaid(): Unit = runBlocking {
        val l = line(-98.0); val r = invoice(100.0)
        OutgoingPayments.link(app, l, listOf(Share(Kind.RECEIVED_INVOICE, r, 9800, settled = true)))
        val seen = dao.links()
        OutgoingPayments.unlinkWithUndo(app, seen); val undo = OutgoingPayments.unlinkWithUndo(app, seen); undo()
        assertEquals(1, dao.links().size); assertTrue(paid(r))
    }
}

@RunWith(AndroidJUnit4::class)
class OutgoingLoweredReceiptTest : OutgoingDbTest() {
    @Test fun theReasonIsNamed(): Unit = runBlocking {
        val l = line(-100.0); val r = receipt(100.0)
        OutgoingPayments.link(app, l, listOf(rec(r, 10000)))
        val undo = OutgoingPayments.unlinkWithUndo(app, dao.links())
        app.database.expenseDao().upsert(app.database.expenseDao().getById(r)!!.copy(gross = 50.0))
        refused("Der Beleg ist jetzt niedriger als diese Zahlung. Bitte ordnen Sie sie neu zu.") { undo() }
    }
}
