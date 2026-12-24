package de.chc.rechnung.look

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * C6: „less paid than open“ – a finger on each answer books what that answer says, also at its edge and at large text,
 * where Material's dialog laid „Rest ist noch offen“ over the lower part of „Rechnung ist bezahlt“. TEST data only.
 */
abstract class RestQuestionWalk : GuideHarness() {
    private val day = LocalDate.now().minusDays(1)
    private var invoice = 0L
    private fun links() = runBlocking { app.database.outgoingDao().links() }
    private fun paid() = runBlocking { app.database.receivedInvoiceDao().getById(invoice)!!.paid }
    private fun until(what: () -> Boolean) = compose.waitUntil(UI_TIMEOUT_MS) { what() }
    private fun button(t: String) = compose.onAllNodes(hasText(t) and hasClickAction())[0]

    /** Waits for the text first: scrolling a list that is still loading searches all of it, which is slow. */
    private fun see(t: String, substring: Boolean = false) {
        fun there() = compose.onAllNodesWithText(t, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        runCatching { compose.waitUntil(5_000) { there() } }
        compose.waitUntil(UI_TIMEOUT_MS) {
            // Still not there: a list composes nothing below the fold, so scroll like a user.
            if (!there()) {
                val lists = compose.onAllNodes(hasScrollToNodeAction())
                val n = lists.fetchSemanticsNodes().size
                if (n > 0) runCatching { lists[n - 1].performScrollToNode(hasText(t, substring = substring)) }
            }
            there()
        }
    }

    private fun ask() {
        see("Zuordnen")
        button("Zuordnen").let { scrollTo(it); tap(it) }
        see("weniger bezahlt", substring = true)
    }

    /** A real touch: whatever lies on top at that point gets it. */
    private fun finger(label: String, edge: Float) {
        compose.onNode(hasText(label) and hasClickAction()).performTouchInput { click(Offset(center.x, if (edge > 0) edge else height + edge)) }
        compose.waitForIdle()
        until { links().size == 1 }
    }

    @Test fun eachAnswerBooksWhatItSays() {
        seedBase()
        runBlocking {
            app.database.bankLineDao().insert(BankLine(bookingDate = day, amount = -97.0, counterparty = "TEST Holzhof Eiche",
                reference = "RE 2026-0815 abzgl. Skonto", dedupeKey = "TEST-0815", source = "CAMT"))
            invoice = app.database.receivedInvoiceDao().upsert(ReceivedInvoice(storedName = "TEST.xml", originalName = "TEST.xml", receivedAt = 0,
                sellerName = "TEST Holzhof Eiche", number = "2026-0815", issueDate = day.minusDays(9), dueDate = null, grandTotal = 100.0,
                currency = "EUR", syntax = "CII", sourceKind = "XML"))
        }
        startApp()
        goTo("Belege & Ausgaben")
        tap(compose.onAllNodes(hasText("Kontoauszüge", substring = true))[0])
        see("1 Ausgabe zuordnen")
        compose.onAllNodes(hasScrollToNodeAction())[0].performTouchInput { swipeUp() }
        tap(text("1 Ausgabe zuordnen"))
        see("Vorschlag: Rechnung 2026-0815", substring = true)

        for (edge in listOf(3f, -3f)) {
            ask(); finger("Rechnung ist bezahlt", edge)
            assertTrue("„Rechnung ist bezahlt“ at $edge must mark the invoice as paid", paid())
            see("Rückgängig"); tap(text("Rückgängig")); until { links().isEmpty() && !paid() }

            ask(); finger("Rest ist noch offen", edge)
            assertFalse("„Rest ist noch offen“ at $edge must leave the invoice open", paid())
            see("Rückgängig"); tap(text("Rückgängig")); until { links().isEmpty() }
        }
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class RestQuestionPhoneTest : RestQuestionWalk()

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE, fontScale = 2f)
class RestQuestionLargeTextTest : RestQuestionWalk()

/** A narrow phone: here Material's own layout booked „Rest ist noch offen“ for a tap on „Rechnung ist bezahlt“. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h640dp-port-xhdpi", fontScale = 2f)
class RestQuestionNarrowPhoneTest : RestQuestionWalk()
