package de.chc.einkauf

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import de.chc.verbund.KontorEinkaufContract as C

/** Part E: supplier invoices – suggestion per line, assign to order, other senders never asked. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EinkaufInvoicesTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<EinkaufApp>()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }

    private fun startOnInvoices() {
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
        rule.onNodeWithText("Rechnungen").performScrollTo().performClick(); rule.waitForIdle()
    }

    /** The rule itself, without screens. */
    @Test fun suggestionPerLine() {
        val s = Splits.suggest(fake.invoices[0], fake.suppliers, fake.articles, fake.orders)
        assertEquals(Splits.WARE, s[0]!!.kind)              // Kettenöl: one of this supplier's articles
        assertEquals(Splits.BETRIEBSAUSGABE, s[1]!!.kind)   // Kaffee: not an article of his
        val unknown = Splits.suggest(fake.invoices[2], fake.suppliers, fake.articles, fake.orders)
        assertEquals(Splits.BETRIEBSAUSGABE, unknown[0]!!.kind)
        // Assigned to an order: the matching line carries the order.
        val withOrder = Splits.suggest(fake.invoices[1].copy(splits = emptyList()), fake.suppliers, fake.articles, fake.orders)
        assertEquals(C.Split(0, Splits.WARE, 41, true), withOrder[0])
        // Without single lines: decided as a whole (index 0).
        assertEquals(listOf(0), Splits.indexes(fake.invoices[0].copy(lines = emptyList())))
    }

    @Test fun listShowsOpenFirstAndHidesOtherSenders() {
        startOnInvoices()
        rule.onNodeWithText("Zu prüfen").assertExists()
        rule.onNodeWithText("TEST Ölhandel").assertExists()
        rule.onNodeWithText("Erledigt").assertExists()
        rule.onNodeWithText("1 von 1 Positionen Ware/Material").assertExists()
        rule.onNodeWithText("TEST Telefonanbieter").assertDoesNotExist()
        rule.onNodeWithText("Andere Absender (1) – bleiben bei den Belegen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Telefonanbieter").assertExists()
    }

    /** Storyboard proposal 5: the supplier invoice opens as Beleg in Kontor, in the same task (Back returns here). */
    @Test fun openInKontor() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = org.robolectric.Shadows.shadowOf(ctx.packageManager)
        val sig = arrayOf(android.content.pm.Signature("00ff00ff"))
        pm.getInternalMutablePackageInfo(ctx.packageName).signatures = sig
        pm.installPackage(android.content.pm.PackageInfo().apply {
            packageName = "de.chc.rechnung"; signatures = sig
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "de.chc.rechnung" }
        })
        startOnInvoices()
        rule.onNodeWithText("TEST Ölhandel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("In Kontor öffnen").performClick(); rule.waitForIdle()
        val i = org.robolectric.Shadows.shadowOf(rule.activity).nextStartedActivity
        assertEquals("de.chc.kontor.action.OPEN_RECORD", i.action)
        assertEquals("received_invoice", i.getStringExtra("kind"))
        assertEquals(61L, i.getLongExtra("id", 0L))
        assertEquals(0, i.flags and android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test fun confirmSuggestionsWithOneTap() {
        startOnInvoices()
        rule.onNodeWithText("TEST Ölhandel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Kettenöl 5 l Kanister").assertExists()
        rule.onAllNodesWithText("Vorschlag").onFirst().assertExists()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        val inv = fake.invoices.first { it.id == 61L }
        assertEquals(listOf(Splits.WARE, Splits.BETRIEBSAUSGABE), inv.splits.map { it.kind })
        assertTrue(inv.splits.all { it.suggested })
        rule.onNodeWithText("Alles geprüft.").assertExists() // back on the list
    }

    @Test fun changeALineAndAssignAnOrder() {
        startOnInvoices()
        rule.onNodeWithText("TEST Ölhandel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Zur Bestellung zuordnen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("B-2026-002 vom 12.12.2026 (geliefert)").performClick(); rule.waitForIdle()
        // Coffee: the user says it is material after all.
        rule.onAllNodesWithText("Ware/Material")[1].performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        val inv = fake.invoices.first { it.id == 61L }
        assertEquals(42L, inv.purchaseOrderId)
        assertEquals(listOf(Splits.WARE, Splits.WARE), inv.splits.map { it.kind })
        assertFalse(inv.splits[1].suggested)                 // changed by the user
        assertEquals(42L, inv.splits[0].purchaseOrderId)
    }

    /** C4.3: Kontor suggests the matching order with calm differences; nothing is assigned until the user saves. */
    @Test fun orderSuggestionIsOnlyTakenOverOnSave() {
        val i = fake.invoices.indexOfFirst { it.id == 61L }
        fake.invoices[i] = fake.invoices[i].copy(suggestion = C.OrderSuggestion(42, "B-2026-002",
            "Gleiche Positionen wie in der Bestellung (2 von 2).", listOf("TEST Heizöl: berechnet 12 l, bestellt 10 l.")))
        startOnInvoices()
        rule.onNodeWithText("TEST Ölhandel").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Vorschlag: passt zu Bestellung B-2026-002").performScrollTo().assertExists()
        rule.onNodeWithText("TEST Heizöl: berechnet 12 l, bestellt 10 l.", substring = true).assertExists()
        rule.onNodeWithText("Übernehmen").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(null, fake.invoices[i].purchaseOrderId)  // never booked by itself
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(42L, fake.invoices[i].purchaseOrderId)
    }

    @Test fun otherSenderIsNotAskedButCanBeTakenOver() {
        startOnInvoices()
        rule.onNodeWithText("Andere Absender (1) – bleiben bei den Belegen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Telefonanbieter").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Sie müssen nichts tun", substring = true).assertExists()
        rule.onNodeWithText("Als Wareneingang übernehmen").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(Splits.WARE, fake.invoices.first { it.id == 63L }.splits.single().kind)
    }
}
