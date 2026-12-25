package de.chc.einkauf

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Kontor gives no answer: every screen says so and offers „Noch einmal versuchen“; nothing looks empty, typed input
 * stays, and what is truly empty still looks empty. TEST data only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EinkaufNoAnswerTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()
    private val app: EinkaufApp get() = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        KontorConnection.retry()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }

    @After fun clean() = KontorConnection.retry()

    private fun start() { rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; settle() }
    /** The check of Kontor runs off the main thread, which „idle“ does not wait for; without this a tap can miss. */
    private fun settle() = repeat(20) { Thread.sleep(10); rule.waitForIdle() }
    private fun tap(text: String) { rule.onNodeWithText(text, useUnmergedTree = true).performClick(); settle() }
    private fun scrollTap(text: String) { rule.onNodeWithText(text, useUnmergedTree = true).performScrollTo().performClick(); rule.waitForIdle() }
    private fun shows(text: String) = rule.onNodeWithText(text, substring = true).assertExists()
    private fun hides(text: String) = rule.onNodeWithText(text, substring = true).assertDoesNotExist()
    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true))
    private val card = "Deshalb fehlt hier vielleicht etwas"
    /** Kontor answers again and the user taps „Noch einmal versuchen“. */
    private fun answerAndRetry() {
        fake.answering = true
        fake.silent.clear()
        tap("Noch einmal versuchen")
        hides(card)
    }

    @Test fun theListsSayItAndComeBack() {
        fake.answering = false
        start()
        shows(card); hides("Noch keine Lieferanten")
        answerAndRetry(); shows("TEST Sägewerk")
    }

    @Test fun ordersArticlesAndStockListsSayItAndComeBack() {
        start()
        fake.answering = false
        tap("Bestellungen"); shows(card); hides("Noch keine Bestellungen")
        answerAndRetry(); shows("B-2026-001")
        fake.answering = false
        tap("Artikel"); shows(card); hides("Noch keine Einkaufsartikel")
        answerAndRetry(); shows("TEST Kettenöl")
        fake.answering = false
        tap("Lager"); shows(card); hides("Noch kein Bestand")
        answerAndRetry(); shows("TEST Rundholz Buche")
    }

    @Test fun theReorderCountNeverSaysZero() {
        fake.silent += "reorderSuggestion"
        start()
        tap("Lager")
        shows(card); shows("Ob etwas nachzubestellen ist"); hides("unter dem Mindestbestand.")
        answerAndRetry(); shows("1 Artikel ist unter dem Mindestbestand.")
    }

    @Test fun aReorderNeverOpensWithoutItsLines() {
        start()
        tap("Lager"); tap("Nachbestellen")
        fake.silent += "reorderSuggestion"
        scrollTap("Bestellung anlegen")
        shows(card); shows("Der Bestellvorschlag erscheint hier"); hides("Speichern"); hides("Positionen")
        answerAndRetry()
        field("Bezeichnung").performScrollTo().assert(hasText("TEST Rundholz Buche"))
    }

    @Test fun aReorderWaitsForTheTaxRatesToo() {
        start()
        tap("Lager"); tap("Nachbestellen")
        fake.silent += "articles"
        scrollTap("Bestellung anlegen")
        shows("Der Bestellvorschlag erscheint hier"); hides("Speichern")
        answerAndRetry()
        field("Bezeichnung").performScrollTo().assert(hasText("TEST Rundholz Buche"))
    }

    @Test fun aNewOrderKeepsTheTypedNoteAndOffersArticlesAfterRetry() {
        start()
        tap("Bestellungen")
        fake.silent += "articles"
        tap("Neue Bestellung")
        shows(card)
        field("Notiz").performScrollTo().performTextInput("TEST bitte vormittags")
        scrollTap("Freie Position")
        answerAndRetry()
        field("Notiz").performScrollTo().assert(hasText("TEST bitte vormittags"))
    }

    @Test fun theArticleDialogNeverSaysThereAreNone() {
        start()
        tap("Bestellungen")
        fake.silent += "articles"
        tap("Neue Bestellung")
        rule.onNodeWithText("Lieferant *", substring = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Sägewerk").performClick(); rule.waitForIdle()
        scrollTap("Artikel hinzufügen")
        shows("Ihre Artikel erscheinen hier"); hides("Noch keine Einkaufsartikel")
    }

    @Test fun anOrderToChangeIsNeverAnEmptyForm() {
        start()
        tap("Bestellungen"); tap("B-2026-001")
        fake.silent += "orders"
        scrollTap("Bestellung ändern")
        shows(card); shows("Die Bestellung erscheint hier"); hides("Speichern")
        answerAndRetry()
        field("Bezeichnung").performScrollTo().assert(hasText("TEST Rundholz Buche"))
    }

    @Test fun aSupplierToChangeIsNeverAnEmptyForm() {
        start()
        fake.silent += "suppliers"
        tap("TEST Sägewerk")
        shows(card); shows("Der Eintrag erscheint hier"); hides("Speichern")
        answerAndRetry()
        field("Name").performScrollTo().assert(hasText("TEST Sägewerk"))
    }

    @Test fun theCustomerPickerNeverSaysThereAreNone() {
        start()
        fake.silent += "customersOnly"
        tap("Kunden auch als Lieferant führen")
        shows(card); hides("keine Kunden")
        answerAndRetry()
        tap("Kunden auch als Lieferant führen"); shows("TEST Kunde Holzbau")
    }

    @Test fun invoicesAreNotCalledStrangersOrAllChecked() {
        start()
        fake.silent += "suppliers"
        tap("Rechnungen")
        shows(card); hides("Alles geprüft"); hides("Andere Absender"); hides("Noch keine Lieferantenrechnungen")
        answerAndRetry(); shows("Zu prüfen")
    }

    @Test fun oneInvoiceWaitsForAllItNeeds() {
        start()
        tap("Rechnungen")
        fake.silent += "suppliers"
        rule.onAllNodesWithText("TEST Ölhandel").onFirst().performClick(); rule.waitForIdle()
        shows(card); shows("Die Rechnung erscheint hier"); hides("kein Lieferant"); hides("Speichern")
        answerAndRetry()
        shows("Positionen"); hides("kein Lieferant")
    }

    @Test fun stockMovementsNeverLookEmptyAndTheTypedMinimumStays() {
        start()
        tap("Lager")
        fake.silent += "movements"
        tap("TEST Rundholz Buche")
        shows(card); shows("Die Bewegungen erscheinen hier"); hides("Noch keine Bewegungen")
        field("Mindestbestand").performScrollTo().performTextReplacement("25")
        answerAndRetry()
        field("Mindestbestand").performScrollTo().assert(hasText("25"))
        rule.onNodeWithText("Bewegungen").assertExists()
        hides("Die Bewegungen erscheinen hier")
    }

    @Test fun addingStockSaysIt() {
        start()
        tap("Lager")
        fake.silent += "stock"
        tap("Artikel hinzufügen")
        shows(card); shows("Ihre Artikel erscheinen hier"); hides("schon für alle Artikel")
        answerAndRetry(); shows("TEST Brennholz Sack")
    }

    @Test fun aCorrectionSaysIt() {
        start()
        tap("Lager"); tap("TEST Rundholz Buche")
        fake.silent += "stock"
        scrollTap("Bestand korrigieren")
        shows(card); shows("Der Bestand erscheint hier"); hides("Laut Kontor")
        answerAndRetry(); shows("Laut Kontor")
    }

    @Test fun theReorderListSaysIt() {
        start()
        tap("Lager")
        fake.silent += "reorderSuggestion"
        tap("Nachbestellen")
        shows(card); shows("Was nachzubestellen ist"); hides("Alles da")
        answerAndRetry(); shows("Bestellung anlegen")
    }

    @Test fun anArticleAndItsSourceSayIt() {
        start()
        tap("Artikel")
        fake.silent += "articles"
        tap("TEST Kettenöl")
        shows(card); shows("Der Artikel erscheint hier"); hides("nicht zu finden")
        answerAndRetry(); shows("Bezugsquellen")
        fake.silent += "articles"
        scrollTap("TEST Ölhandel")
        shows("Die Bezugsquelle erscheint hier"); hides("Speichern")
        answerAndRetry(); field("Einkaufspreis").performScrollTo().assert(hasText("18,90"))
    }

    @Test fun whatIsTrulyEmptyStillLooksEmpty() {
        fake.suppliers.clear(); fake.orders.clear(); fake.invoices.clear()
        start()
        shows("Noch keine Lieferanten"); hides(card)
        tap("Bestellungen"); shows("Noch keine Bestellungen"); hides(card)
        tap("Rechnungen"); shows("Noch keine Lieferantenrechnungen"); hides(card)
    }

    @Test fun withoutKontorOnlyTheCardAboveSaysWhy() {
        fake.answering = false
        app.kontor = { KontorState.MISSING }
        start()
        shows("Bitte installieren Sie Kontor"); hides(card)
    }

    /** The real source: without Kontor every read is „no answer“ and says so. */
    @Test fun everyReadOfTheRealSourceReportsNoAnswer() = runBlocking {
        val real = KontorEinkaufSource(app)
        val reads: List<suspend () -> Any?> = listOf(
            { real.suppliers() }, { real.customersOnly() }, { real.articles() }, { real.orders() }, { real.nextOrderNumber() },
            { real.receivedInvoices() }, { real.stock() }, { real.movements(1) }, { real.reorderSuggestion() },
        )
        for (read in reads) {
            KontorConnection.retry()
            assertNull(read())
            assertTrue(KontorConnection.readFailed.value)
        }
    }

    // ---- M3: the notice itself --------------------------------------------------------------------------------------

    private fun comeBack() {
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.waitForIdle()
    }

    @Test fun onAPhonePageTheNoticeStaysWhileKontorStaysSilent() {
        start()
        fake.answering = false
        tap("TEST Sägewerk"); shows(card)
        app.kontor = { KontorState.SILENT }
        tap("Noch einmal versuchen")
        shows(card)
        app.kontor = { KontorState.CONNECTED }
        answerAndRetry()
        field("Name").assert(hasText("TEST Sägewerk", substring = true))
    }

    @Test fun kontorInstalledLaterLeavesNoStaleNotice() {
        fake.answering = false
        app.kontor = { KontorState.MISSING }
        start()
        app.kontor = { KontorState.CONNECTED }
        fake.answering = true
        comeBack()
        // The check of Kontor runs off the main thread, which „idle“ does not wait for.
        rule.waitUntil(5_000) { rule.onAllNodesWithText("TEST Sägewerk", substring = true).fetchSemanticsNodes().isNotEmpty() }
        hides(card); hides("Bitte installieren Sie Kontor")
    }

    @Test fun theButtonAboveLeavesNoStaleNotice() {
        fake.answering = false
        app.kontor = { KontorState.SILENT }
        start()
        app.kontor = { KontorState.CONNECTED }
        fake.answering = true
        tap("Noch einmal versuchen")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("TEST Sägewerk", substring = true).fetchSemanticsNodes().isNotEmpty() }
        hides(card)
    }

    @Config(sdk = [34], qualifiers = "w1000dp-h700dp-xhdpi")
    @Test fun onATabletTheButtonAboveAlsoLoadsTheOpenForm() {
        start()
        fake.answering = false
        tap("TEST Sägewerk"); shows("Der Eintrag erscheint hier")
        app.kontor = { KontorState.SILENT }
        tap("Noch einmal versuchen")
        app.kontor = { KontorState.CONNECTED }
        fake.answering = true
        tap("Noch einmal versuchen")
        field("Name").assert(hasText("TEST Sägewerk", substring = true)); hides(card)
    }

    @Test fun aNewSourceWaitsForTheArticle() {
        start()
        tap("Artikel"); tap("TEST Rundholz Buche")
        fake.silent += "articles"
        scrollTap("Bezugsquelle hinzufügen")
        shows("Speichern können Sie, sobald Kontor antwortet.")
        scrollTap("Bitte wählen"); tap("TEST Sägewerk")
        field("Einkaufspreis").performScrollTo().performTextInput("12,50")
        rule.onNodeWithText("Speichern").performScrollTo().assertIsNotEnabled()
        answerAndRetry()
        rule.onNodeWithText("Speichern").performScrollTo().assertIsEnabled()
    }

    private fun keyboard(open: Boolean) {
        rule.runOnUiThread {
            val insets = androidx.core.view.WindowInsetsCompat.Builder()
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(), androidx.core.graphics.Insets.of(0, 0, 0, if (open) 560 else 0))
                .setVisible(androidx.core.view.WindowInsetsCompat.Type.ime(), open).build()
            rule.activity.findViewById<android.view.ViewGroup>(android.R.id.content).dispatchApplyWindowInsets(insets.toWindowInsets()!!)
        }
        rule.waitForIdle()
    }

    /** 360 × 640 with the largest text: the card would leave no room to type above the keyboard. */
    @Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
    @Test fun theNoticeMakesRoomForTheKeyboard() {
        start()
        fake.silent += "suppliers"
        tap("TEST Sägewerk")
        shows(card)
        keyboard(true)
        hides(card)
        keyboard(false)
        shows(card)
    }

    @Test fun aPhonePageSaysKontorIsMissing() {
        start()
        fake.answering = false
        tap("TEST Sägewerk")
        shows(card)
        app.kontor = { KontorState.MISSING }
        tap("Noch einmal versuchen")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Kontor installieren").fetchSemanticsNodes().isNotEmpty() }
        shows("Bitte installieren Sie Kontor"); rule.onNodeWithText("Kontor hat gerade nicht geantwortet").assertDoesNotExist()
    }
}
