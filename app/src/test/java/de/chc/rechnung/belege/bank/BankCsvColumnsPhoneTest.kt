package de.chc.rechnung.belege.bank

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.bank.BankStatementImport
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import java.io.File
import java.util.Timer
import kotlin.concurrent.schedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The question for the columns of an unknown bank's CSV file, on a phone in Kontor. TEST data only.
 *
 * The dialog has to set its own width (the shared [de.chc.rechnung.ui.components.AlertDialog]). With Android's own
 * dialog width, below 600 dp, a dialog with input fields never finishes measuring: the app freezes and the file cannot
 * be read in (the same as „Zahlung erfassen“ on 29.11.2026). So neither Material's dialog nor a way to keep the
 * platform's width belongs here; without the own width every case below fails.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class BankCsvColumnsPhoneTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    /**
     * The limit for one case. A dialog that lays itself out for ever keeps a single wait busy (seen at 2×), so the limits
     * of the waits never apply; this one fails on the main thread, between two layouts.
     */
    private fun within(seconds: Long, case: () -> Unit) {
        val main = Handler.createAsync(Looper.getMainLooper())
        val watch = Timer(true)
        watch.schedule(seconds * 1000) { main.post { throw AssertionError("not finished after $seconds s: the dialog never settles") } }
        try { case() } finally { watch.cancel(); main.removeCallbacksAndMessages(null) }
    }

    private fun waitFor(text: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun readsTheFile(textSize: Float, screen: Float) = within(seconds = 100) {
        RuntimeEnvironment.setFontScale(textSize)
        // The app knows a bank again by its header line and then does not ask, so every case is another bank.
        val bank = System.nanoTime()
        val csv = File(app.cacheDir, "TEST-$bank.csv").apply {
            writeText("Buchungstag;Verwendungszweck;Auftraggeber;Betrag;Zahler $bank\n05.12.26;TEST Zweck $bank;TEST Falsche Spalte;11,50;TEST Maria\n")
        }
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(csv), onClose = {}) } } }

        waitFor("Spalten der CSV-Datei")
        val width = compose.onNode(isDialog()).getUnclippedBoundsInRoot().width.value
        assertTrue("the dialog sets its own width, 92 % of $screen dp, not $width dp", width in screen * 0.92f - 1..screen * 0.92f + 1)

        // Large text needs more room than the screen has: the fields scroll, none is squashed.
        for (label in listOf("Datum", "Betrag", "Name (Zahler)", "Verwendungszweck")) {
            val field = compose.onNode(hasText(label) and hasClickAction()).performScrollTo()
            val height = field.getUnclippedBoundsInRoot().height.value
            assertTrue("„$label“ has its full height, not $height dp", height >= 56f)
            field.assertIsDisplayed()
        }

        compose.onNode(hasText("Name (Zahler)") and hasClickAction()).performScrollTo().performClick()
        waitFor("Zahler $bank")
        compose.onAllNodes(hasText("Zahler $bank") and hasClickAction()).onLast().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Einlesen").performClick()
        waitFor("1 neue Buchung eingelesen")

        val line = runBlocking { app.database.bankLineDao().getAll() }.single { it.reference == "TEST Zweck $bank" }
        assertEquals("the name comes from the chosen column", "TEST Maria", line.counterparty)
        assertEquals(11.5, line.amount, 0.001)
    }

    /** Nothing could be read with the choice: said calmly, asked again with that choice filled in, and not remembered. */
    @Test fun aChoiceThatReadsNothingIsAskedAgain() = within(seconds = 100) {
        val bank = System.nanoTime()
        val file = File(app.cacheDir, "TEST-$bank.csv").apply { writeText("Buchungstag;Verwendungszweck;Auftraggeber;Betrag;Leer $bank\n05.12.26;TEST Zweck $bank;TEST Maria;11,50;\n") }
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(file), onClose = {}) } } }
        fun choose(from: String, to: String) {
            compose.onNode(hasText("Betrag") and hasText(from) and hasClickAction()).performScrollTo().performClick()
            compose.waitForIdle()
            compose.onAllNodes(hasText(to) and hasClickAction()).onLast().performClick()
            compose.waitForIdle()
        }
        fun remembered() = runBlocking { BankImport.rememberedMapping(app, BankImport.parseCsv(file.readBytes())) }

        waitFor("Spalten der CSV-Datei")
        choose(from = "Betrag", to = "Leer $bank")
        compose.onNodeWithText("Einlesen").performClick()
        waitFor("konnte die App keine Buchung lesen")
        assertEquals("not remembered", null, remembered())
        compose.onNode(hasText("Betrag") and hasText("Leer $bank") and hasClickAction()).assertExists("the last choice is filled in")

        choose(from = "Leer $bank", to = "Betrag")
        compose.onNodeWithText("Einlesen").performClick()
        waitFor("1 neue Buchung eingelesen")
        assertEquals(3, remembered()?.amount)
    }

    /** A bank with a wrong choice from before: asked again with today's proposal, one tap and the file is in. */
    @Test fun aWrongChoiceFromBeforeIsAskedAgain() = within(seconds = 100) {
        val bank = System.nanoTime()
        val file = File(app.cacheDir, "TEST-$bank.csv").apply { writeText("Buchungstag;Verwendungszweck;Zahlungspflichtiger;Lastschrift Ursprungsbetrag;Betrag;$bank\n05.12.26;TEST Zweck $bank;TEST Maria;;11,50;\n") }
        val csv = BankImport.parseCsv(file.readBytes())
        runBlocking { BankImport.rememberMapping(app, csv, BankImport.CsvMapping(0, 3, 2, -1, 1)) }
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(file), onClose = {}) } } }
        waitFor("die wohl nicht stimmt")
        compose.onNodeWithText("Einlesen").performClick()
        waitFor("1 neue Buchung eingelesen")
        assertEquals(4, runBlocking { BankImport.rememberedMapping(app, csv) }?.amount)
    }

    /** [stored] was read in with [choice], whose amount column is wrong; then [rows] come and the user only taps „Einlesen“. */
    private fun afterTheQuestion(header: String, choice: BankImport.CsvMapping, stored: BankImport.Parsed, vararg rows: String): BankImport.Csv {
        val file = File(app.cacheDir, "TEST-${System.nanoTime()}.csv").apply { writeText((listOf(header) + rows).joinToString("\n")) }
        val csv = BankImport.parseCsv(file.readBytes())
        runBlocking { BankImport.rememberMapping(app, csv, choice); BankImport.store(app, listOf(stored), "CSV") }
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(file), onClose = {}) } } }
        waitFor("die wohl nicht stimmt")
        compose.onNodeWithText("Einlesen").performClick()
        waitFor("eingelesen")
        return csv
    }
    private fun lines(purpose: String) = runBlocking { app.database.bankLineDao().getAll() }.filter { purpose in it.reference }

    /** A payment in euros had the right amount before, too: it stays known, and the columns for name and purpose chosen by hand stay chosen. */
    @Test fun aKnownPaymentIsNotReadInAgainAfterTheQuestion() = within(seconds = 100) {
        val bank = "TEST ${System.nanoTime()}"
        val csv = afterTheQuestion("Buchungsdatum;Originalbetrag;Buchungsbetrag;Laden $bank;Notiz;Verwendungszweck", BankImport.CsvMapping(0, 1, 3, -1, 4),
            BankImport.Parsed(java.time.LocalDate.of(2026, 12, 5), -20.0, "TEST Laden", "", bank),
            "05.12.2026;-20,00;-20,00;TEST Laden;$bank;TEST andere", "06.12.2026;-50,00;-46,10;TEST Hotel;$bank;TEST andere")
        assertEquals(listOf(-20.0 to "TEST Laden", -46.1 to "TEST Hotel"), lines(bank).sortedBy { it.bookingDate }.map { it.amount to it.counterparty })
        assertEquals(BankImport.CsvMapping(0, 2, 3, -1, 4), runBlocking { BankImport.rememberedMapping(app, csv) })
    }

    /** The own bank as payer on top of the wrong amount: the name is corrected, the payment stays known. */
    @Test fun aKnownPaymentWithTheOwnBankAsPayerIsNotReadInAgain() = within(seconds = 100) {
        val bank = "TEST ${System.nanoTime()}"
        afterTheQuestion("Buchungsdatum;Originalbetrag;Betrag;Bankname Auftragskonto;Name Zahlungsbeteiligter;$bank;Verwendungszweck", BankImport.CsvMapping(0, 1, 3, -1, 6),
            BankImport.Parsed(java.time.LocalDate.of(2026, 12, 5), 20.0, "TEST Volksbank", "", bank),
            "05.12.2026;20,00;20,00;TEST Volksbank;TEST Maria;;$bank", "06.12.2026;30,00;30,00;TEST Volksbank;TEST Bernd;;$bank")
        assertEquals(listOf("TEST Volksbank", "TEST Bernd"), lines(bank).sortedBy { it.bookingDate }.map { it.counterparty })
    }

    /** Today's proposal reads nothing either (no money came in this month): the user's own choice stays filled in. */
    @Test fun theUsersOwnChoiceStaysFilledIn() = within(seconds = 100) {
        val bank = System.nanoTime()
        val file = File(app.cacheDir, "TEST-$bank.csv").apply { writeText("Buchungstag;Verwendungszweck;Zahlungspflichtiger;Betrag;Eingang $bank\n05.12.26;TEST Zweck;TEST Strom;;\n") }
        runBlocking { BankImport.rememberMapping(app, BankImport.parseCsv(file.readBytes()), BankImport.CsvMapping(0, 4, 2, -1, 1)) }
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(file), onClose = {}) } } }
        waitFor("konnte die App keine Buchung lesen")
        compose.onNode(hasText("Betrag") and hasText("Eingang $bank") and hasClickAction()).assertExists("the last choice is filled in")
    }

    @Test fun phone360() = readsTheFile(1f, 360f)
    @Test fun phone360LargeText() = readsTheFile(2f, 360f)
    @Config(qualifiers = "w411dp-h891dp-xhdpi") @Test fun phone411() = readsTheFile(1f, 411f)
    @Config(qualifiers = "w411dp-h891dp-xhdpi") @Test fun phone411LargeText() = readsTheFile(2f, 411f)
}
