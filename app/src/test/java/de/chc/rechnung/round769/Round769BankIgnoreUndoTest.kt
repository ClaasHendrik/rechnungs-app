package de.chc.rechnung.round769

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.bank.BankLinesReview
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** C-7 finding 4: an ignored bank payment can be taken back. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class Round769BankIgnoreUndoTest : GuideHarness() {

    @Test
    fun ignoreCanBeTakenBack() {
        seedBase()
        runBlocking {
            app.database.bankLineDao().insert(BankLine(bookingDate = LocalDate.now(), amount = 100.0, counterparty = "TEST Zahler",
                reference = "TEST", dedupeKey = "TEST-1", source = "CSV"))
        }
        fun status() = runBlocking { app.database.bankLineDao().getAll().single().status }
        compose.setContent { RechnungTheme { BankLinesReview(onClose = {}) } }

        waitForText("Ignorieren")
        tap(text("Ignorieren"))
        waitForText("Zahlung ignoriert")
        assertEquals("IGNORED", status())
        shot("C7_04_bank_ignoriert")

        tap(text("Rückgängig"))
        compose.waitUntil(UI_TIMEOUT_MS) { status() == "NEW" }
        waitForText("Ignorieren")
    }
}
