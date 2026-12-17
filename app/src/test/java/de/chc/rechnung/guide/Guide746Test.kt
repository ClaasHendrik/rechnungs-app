package de.chc.rechnung.guide

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.OpenItems
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Build 746: „Offene Posten“ as its own page under Geld (payments and reminder letters right there). TEST data only. */
abstract class Guide746Base : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    /** One overdue invoice (dated 40 days ago, 14 days to pay) and one not due yet. */
    private fun seedOpen(): Pair<Long, Long> = runBlocking {
        GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val maria = app.database.customerDao().getAll().first { it.name == GuideSeed.TEST_MARIA.name }.id
        val old = GuideSeed.draft(app, maria, qty = 3.0)
        app.invoiceRepository.finalize(old, LocalDate.now().minusDays(40))
        val fresh = GuideSeed.draft(app, maria, qty = 1.0)
        app.invoiceRepository.finalize(fresh)
        old to fresh
    }

    @Test fun openItemsPage() {
        seedBase()
        val (old, fresh) = seedOpen()
        startApp()
        goTo("Geld")
        waitForText("Offene Posten")
        assertTrue(compose.onAllNodes(hasText("Mahnungen")).fetchSemanticsNodes().isEmpty())
        goTo("Offene Posten")
        waitForText("Überfällig – älteste zuerst")
        waitForText("Noch nicht fällig")
        waitForText("Davon überfällig", substring = true)
        waitForText("Noch nicht gemahnt")
        shot(n("N746_01_offene_posten"), 1, text("Davon überfällig", substring = true))

        // Dunning opens under the overdue invoice.
        tap(compose.onAllNodes(hasText("Mahnen"))[0])
        waitForText("Zahlungserinnerung & Mahnung")
        shot(n("N746_02_mahnen"), 2, text("Zahlungserinnerung & Mahnung"))
        tap(text("Mahnen schließen"))

        // Paying the not-yet-due one in full removes it from the page.
        val s0 = runBlocking { summary() }
        assertEquals(listOf(old), s0.overdue.map { it.invoice.id })
        assertEquals(listOf(fresh), s0.notDue.map { it.invoice.id })
        scrollTo(compose.onAllNodes(hasText("Zahlung erfassen"))[1])
        tap(compose.onAllNodes(hasText("Zahlung erfassen"))[1])
        waitForText("Speichern"); tap(text("Speichern"))
        waitForText("gespeichert", substring = true)
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(hasText("Noch nicht fällig")).fetchSemanticsNodes().isEmpty() }
        assertTrue(runBlocking { summary() }.notDue.isEmpty())
    }

    private suspend fun summary(): OpenItems.Summary {
        val db = app.database
        return OpenItems.compute(
            db.invoiceDao().getAll(), db.invoiceLineItemDao().observeAll().first(), db.paymentDao().observeAll().first(),
            db.reminderDao().getAll(), db.customerDao().getAll().associate { it.id to it.name }
        )
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide746TabletTest : Guide746Base() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide746PhoneTest : Guide746Base() { override val phone = true }
