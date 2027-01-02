package de.chc.rechnung.ausgang

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.PaidWith
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The way a user goes: Kontoauszüge → review → match, undo, Skonto, several receipts, the receipt itself. TEST data only. */
abstract class OutgoingUiWalk(private val prefix: String) : GuideHarness() {
    private val day = LocalDate.now().minusDays(1)
    private var invoice = 0L
    private val dao get() = app.database.outgoingDao()
    private fun links() = runBlocking { dao.links() }
    private fun paid() = runBlocking { app.database.receivedInvoiceDao().getById(invoice)!!.paid }
    private fun until(what: () -> Boolean) = compose.waitUntil(UI_TIMEOUT_MS) { what() }
    private fun button(t: String) = compose.onAllNodes(hasText(t) and hasClickAction())[0]

    /** [shot] draws the lower window when two dialogs are open; this draws the top one. */
    private fun top(name: String) {
        compose.waitForIdle()
        val roots = compose.onAllNodes(androidx.compose.ui.test.isRoot())
        val view = (roots.fetchSemanticsNodes().last().root as androidx.compose.ui.platform.ViewRootForTest).view.rootView
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        java.io.File("build/guide-shots").mkdirs()
        java.io.File("build/guide-shots/$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Scrolls like a user when large font pushes something below the fold; lists don't compose it before. */
    private fun see(t: String, substring: Boolean = false) = compose.waitUntil(20_000) {
        fun there() = compose.onAllNodesWithText(t, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        if (!there()) {
            val lists = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())
            val n = lists.fetchSemanticsNodes().size
            if (n > 0) runCatching { lists[n - 1].performScrollToNode(hasText(t, substring = substring)) }
        }
        there()
    }

    private fun seed() = runBlocking {
        suspend fun line(amount: Double, payee: String, ref: String) = app.database.bankLineDao()
            .insert(BankLine(bookingDate = day, amount = amount, counterparty = payee, reference = ref, dedupeKey = "TEST-$ref", source = "CAMT"))
        suspend fun receipt(gross: Double, supplier: String) = app.database.expenseDao()
            .upsert(Expense(date = day.minusDays(1), supplier = supplier, gross = gross, paidWith = PaidWith.CARD.name))
        line(-97.0, "TEST Holzhof Eiche", "RE 2026-0815 abzgl. Skonto")
        line(-90.0, "TEST Kartenabrechnung", "Dezember")
        receipt(60.5, "TEST Birkenweg"); receipt(29.5, "TEST Lindenhof")
        invoice = app.database.receivedInvoiceDao().upsert(ReceivedInvoice(storedName = "TEST.xml", originalName = "TEST.xml", receivedAt = 0, sellerName = "TEST Holzhof Eiche",
            number = "2026-0815", issueDate = day.minusDays(9), dueDate = null, grandTotal = 100.0, currency = "EUR", syntax = "CII", sourceKind = "XML"))
    }

    @Test fun walk() {
        seedBase(); seed()
        startApp()
        goTo("Belege & Ausgaben")
        tap(compose.onAllNodes(hasText("Kontoauszüge", substring = true))[0])
        see("1 Ausgabe zuordnen")
        // Large font: out from under „Kontoauszug hinzufügen“.
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())[0].performTouchInput { swipeUp() }
        shot("${prefix}M2_01_karte")
        tap(text("1 Ausgabe zuordnen"))
        see("Vorschlag: Rechnung 2026-0815", substring = true)
        shot("${prefix}M2_02_vorschlag")

        // Skonto: less paid, so the app asks; „Rückgängig“ takes link and mark back.
        button("Zuordnen").let { scrollTo(it); tap(it) }; see("weniger bezahlt", substring = true)
        top("${prefix}M2_03_rest")
        tap(text("Rechnung ist bezahlt")); until { paid() && links().size == 1 }
        see("Zahlung zugeordnet"); shot("${prefix}M2_08_rueckgaengig"); tap(text("Rückgängig")); until { !paid() && links().isEmpty() }

        // One card payment for two receipts.
        see("Ohne Vorschlag (1)", substring = true); tap(text("Ohne Vorschlag (1)", substring = true))
        see("Beleg wählen")
        val choose = button("Beleg wählen"); scrollTo(choose); tap(choose)
        see("Ausgewählt: 0,00", substring = true)
        see("Noch offen: mindestens ein Beleg (antippen)") // rule 22: „Zuordnen“ is grey and says why
        tap(text("TEST Birkenweg", substring = true)); tap(text("TEST Lindenhof", substring = true))
        see("Ausgewählt: 90,00", substring = true)
        top("${prefix}M2_04_mehrere")
        tap(compose.onAllNodes(hasText("Zuordnen") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1] })
        until { links().size == 2 }
        see("Erledigt (1)", substring = true); tap(text("Erledigt (1)", substring = true))
        see("Zuordnung lösen")
        shot("${prefix}M2_05_erledigt")

        // On the receipt: shown, taken back, and back again.
        tap(compose.onAllNodes(hasContentDescription("Zurück")).let { it[it.fetchSemanticsNodes().size - 1] })
        tap(compose.onAllNodes(hasText("Belege (", substring = true))[0])
        see("TEST Birkenweg"); tap(text("TEST Birkenweg"))
        waitFor(hasText("Bezahlt laut Kontoauszug"))
        val release = button("Zuordnung lösen"); scrollTo(release)
        shot("${prefix}M2_06_beleg")
        tap(release); until { links().size == 1 }
        waitFor(hasText("Rückgängig")); val undo = button("Rückgängig"); scrollTo(undo); tap(undo)
        until { links().size == 2 }
        assertEquals(9000L, links().sumOf { OutgoingMatch.cents(it.amount) })
        assertFalse(paid())
        assertTrue(runBlocking { app.database.bankLineDao().getAll() }.all { it.status == "NEW" })
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class OutgoingUiPhoneTest : OutgoingUiWalk("phone__")

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class OutgoingUiTabletTest : OutgoingUiWalk("")

/** Large system font: every button still reachable. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE, fontScale = 1.5f)
class OutgoingUiLargeFontTest : OutgoingUiWalk("gross__")
