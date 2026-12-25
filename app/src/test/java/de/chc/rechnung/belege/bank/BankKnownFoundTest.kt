package de.chc.rechnung.belege.bank

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.domain.backup.BackupService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** „Schon vorhanden“ stands below the sentence that says so and is seen without scrolling, also with 25 payments waiting. TEST data only. */
abstract class BankKnownFound(device: String) : BankLookAlike(device) {
    @Test fun seenWithoutScrolling() {
        val waiting = (1..25).map { P("TEST Kunde $it", a, "RE TEST-$it", "R$it", amount = "$it.00") }.toTypedArray()
        read(camt(*waiting))
        show(camt(waiting[3], waiting[7]))
        waitFor("0 neue Buchungen eingelesen, 2 waren schon da."); waitFor("TEST Kunde 1")
        val known = compose.onNodeWithText("Schon vorhanden (2)", substring = true).assertIsDisplayed()
        fun top(t: String) = compose.onNodeWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        assertTrue("below the notice", top("Schon vorhanden") > top("waren schon da")); assertTrue("before the first waiting one", top("Schon vorhanden") < top("RE TEST-1"))
        assertEquals("folded", 0, count("Trotzdem hinzufügen")); picture("known-folded")
        known.performClick(); waitFor("Trotzdem hinzufügen"); assertEquals(2, count("Trotzdem hinzufügen")); picture("known-open")
        known.performClick(); compose.waitUntil(30_000) { compose.waitForIdle(); count("Trotzdem hinzufügen") == 0 }
    }
}
@Config(qualifiers = "w411dp-h891dp-mdpi") class BankKnownFoundPhoneTest : BankKnownFound("phone")
@Config(qualifiers = "w411dp-h891dp-mdpi", fontScale = 1.3f) class BankKnownFoundPhone130Test : BankKnownFound("phone-1.3x")
@Config(qualifiers = "w1280dp-h800dp-mdpi") class BankKnownFoundTabletTest : BankKnownFound("tablet")
@Config(qualifiers = "w411dp-h1600dp-mdpi", fontScale = 2f) class BankKnownFoundPhone200Test : BankKnownFound("phone-2x")

/** „Ignorieren“ keeps the payment: read again in either format, and after a backup was restored. */
@Config(qualifiers = "w411dp-h891dp-mdpi") class BankIgnoredStaysTest : BankLookAlike("phone") {
    private fun lines() = runBlocking(Dispatchers.IO) { app.database.bankLineDao().getAll() }
    @Test fun ignoredStaysStored() {
        val x = P("TEST Bernd", a, "RE TEST-2"); val y = P("TEST Maria", b, "RE TEST-3", "R2", amount = "80.00")
        read(camt(x, y)); runBlocking(Dispatchers.IO) { BankImport.ignore(app, lines().single { it.amount == 22.5 }) }
        val before = lines(); assertEquals(listOf(BankLineStatus.IGNORED.name, BankLineStatus.NEW.name), before.sortedBy { it.amount }.map { it.status })
        fun again(at: String) { for (f in listOf(camt(x, y), csv(x, y))) { val r = read(f); assertEquals(at, 0, r.added); assertEquals(at, 2, r.known.size) }; assertEquals(at, before, lines()) }
        again("read again")
        val backup = runBlocking { BackupService.collect(app) }
        runBlocking(Dispatchers.IO) { app.database.bankLineDao().setStatus(before.single { it.amount == 22.5 }.id, BankLineStatus.NEW.name, null) }
        runBlocking { BackupService.restore(app, backup) }
        assertEquals("after the backup", before, lines()); again("after the backup, read again")
    }
}
