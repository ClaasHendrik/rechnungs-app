package de.chc.belege

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeTransfer
import de.chc.rechnung.belege.Expense
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

/** Taking the Belege over from Kontor (design §8): card, import, check, confirmation; entries possible afterwards. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegeHandoverTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private var confirmed = 0
    private lateinit var part: ByteArray

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Before fun kontorWithOneReceipt() {
        // A part as Kontor would write it, from a scratch database with one receipt.
        val ctx = compose.activity
        val scratch = Room.inMemoryDatabaseBuilder(ctx, BelegeDatabase::class.java).allowMainThreadQueries().build()
        runBlocking { scratch.expenseDao().upsert(Expense(id = 41, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0)) }
        val files = File(ctx.cacheDir, "kontor-files").apply { mkdirs() }
        part = ByteArrayOutputStream().also { BelegeTransfer.write(scratch.openHelper.readableDatabase, files, it) }.toByteArray()
        val summary = BelegeTransfer.summary(scratch.openHelper.readableDatabase, files)
        scratch.close()
        KontorStatus.probe = { KontorStatus.State.CONNECTED }
        KontorHandover.info = { KontorHandover.Info("de.chc.rechnung.unterwegs", summary, if (confirmed > 0) 1L else 0L) }
        KontorHandover.openPart = { _, _ -> ByteArrayInputStream(part) }
        KontorHandover.confirm = { _, _ -> confirmed++; 1L }
        compose.activityRule.scenario.recreate()
    }

    @After fun reset() {
        KontorStatus.probe = KontorStatus::check
        KontorHandover.info = KontorHandover::askKontor
    }

    @Test fun takeOverThenEnterNew() {
        waitForText("Belege aus Kontor übernehmen")
        // New entries wait for the take-over (ids stay the same in both apps).
        assertEquals(0, compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Beleg erfassen")), useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Jetzt übernehmen")), useUnmergedTree = true).onLast().performClick()
        waitForText("TEST Tankstelle")
        waitForText("Belege (1)")
        assertEquals(1, confirmed)
        assertEquals(1L, KontorHandover.tookOverAt(compose.activity))
        val app = compose.activity.application as RechnungApp
        assertEquals(41L, runBlocking { app.database.expenseDao().getAll().single().id })
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Beleg erfassen")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** 761 (Z review): import done, confirmation lost – the next try only confirms, nothing is imported twice. */
    @Test fun lostConfirmationIsRetriedWithoutSecondImport() {
        val ctx = compose.activity
        val info = KontorHandover.info(ctx)!!
        KontorHandover.confirm = { _, _ -> error("Kontor hat die Übernahme nicht bestätigt.") }
        assert(runCatching { KontorHandover.take(ctx, info) }.isFailure)
        assertEquals(0L, KontorHandover.tookOverAt(ctx))
        // Same data here as in Kontor, not confirmed: the card offers the take-over again (not "both").
        assert(KontorHandover.offer(ctx) is KontorHandover.Offer.Take)
        var opened = 0
        KontorHandover.openPart = { _, _ -> opened++; ByteArrayInputStream(part) }
        KontorHandover.confirm = { _, _ -> confirmed++; 1L }
        KontorHandover.take(ctx, info)
        assertEquals(0, opened)
        assertEquals(1, confirmed)
        assertEquals(1L, KontorHandover.tookOverAt(ctx))
        val app = ctx.application as RechnungApp
        assertEquals(1, runBlocking { app.database.expenseDao().getAll().size })
    }
}
