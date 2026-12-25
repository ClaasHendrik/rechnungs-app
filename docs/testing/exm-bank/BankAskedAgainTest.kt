package de.chc.rechnung.belege.bank

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** EXM probe (M #35): stored with an earlier choice of columns, then the app asks again and the user taps „Einlesen“. Through the page. TEST data. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class BankAskedAgainTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val header = listOf("Buchungstag", "Name", "Notiz", "Betrag in Fremdwährung", "Betrag", "Verwendungszweck", "Kommentar")
    private fun row(n: Int, foreign: String = "$n,00", equal: Boolean = false): List<String> { val k = if (equal) 7 else n
        return listOf("0${1 + k % 8}.12.2026", "TEST Name $k", "TEST Notiz $k", if (equal) "7,00" else foreign, "${if (equal) 7 else n},00", "TEST-RE $k", "TEST Kommentar $k") }
    private fun file(rows: List<List<String>>) = File(app.cacheDir, "exm-${System.nanoTime()}.csv").apply { writeText((listOf(header) + rows).joinToString("\n") { it.joinToString(";") } + "\n") }
    private fun lines(): List<BankLine> = runBlocking(Dispatchers.IO) { app.database.bankLineDao().getAll().sortedBy { it.id } }

    /** What the version before stored with the choice [payer] and [purpose]; the amount from the foreign currency column. */
    private fun stored(f: File, payer: String, purpose: String) = runBlocking(Dispatchers.IO) {
        app.database.clearAllTables()
        val csv = BankImport.parseCsv(f.readBytes()); fun c(n: String) = csv.header.indexOf(n)
        BankImport.rememberMapping(app, csv, BankImport.CsvMapping(c("Buchungstag"), c("Betrag in Fremdwährung"), c(payer), -1, c(purpose)))
        BankImport.store(app, csv.rows.map { r -> val d = r[0].split(".").map(String::toInt)
            BankImport.Parsed(LocalDate.of(d[2], d[1], d[0]), r[c("Betrag in Fremdwährung")].replace(',', '.').toDouble(), r[c(payer)], "", r[c(purpose)]) }, "CSV")
    }
    private fun shown(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun readAgain(what: String, f: File, pick: Pair<String, String>? = null): String {
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(f), onClose = {}) } } }
        compose.waitUntil(30_000) { shown("Spalten der CSV-Datei") || shown("eingelesen") }
        val asked = shown("Spalten der CSV-Datei")
        if (asked) {
            pick?.let { (field, to) ->
                compose.onNode(hasText(field) and hasClickAction()).performScrollTo().performClick(); compose.waitForIdle()
                compose.onAllNodes(hasText(to) and hasClickAction()).onLast().performClick(); compose.waitForIdle()
            }
            compose.onNodeWithText("Einlesen").performClick()
        }
        compose.waitUntil(30_000) { shown("eingelesen") }
        val now = lines()
        println("EXM $what | asked=$asked lines=${now.size} | " + now.joinToString(" / ") { "${it.amount} ${it.counterparty} ${it.reference} ${it.status}${it.invoiceId?.let { i -> ">$i" } ?: ""}${if (it.addedByHand) " HAND" else ""}" })
        val again = runBlocking(Dispatchers.IO) { BankImport.openFrom(app, Uri.fromFile(f)) }
        println("EXM $what | once more: " + ((again as? BankImport.Opened.Imported)?.result?.let { "${it.added}+${it.skipped}" } ?: "asked again") + " lines=${lines().size}")
        return "${now.size} then ${lines().size}"
    }
    private val euro = listOf(1, 2, 3).map { row(it) }

    @Test fun samePayerAsProposed() { val f = file(euro); stored(f, "Name", "Verwendungszweck"); assertEquals("3 then 3", readAgain("payer as proposed", f)) }
    @Test fun payerChosenByHand() { val f = file(euro); stored(f, "Notiz", "Verwendungszweck"); assertEquals("3 then 3", readAgain("payer by hand", f)) }
    @Test fun purposeChosenByHand() { val f = file(euro); stored(f, "Name", "Kommentar"); assertEquals("3 then 3", readAgain("purpose by hand", f)) }
    @Test fun bothByHandAndPayerChangedInTheQuestion() { val f = file(euro); stored(f, "Notiz", "Kommentar"); assertEquals("3 then 3", readAgain("both by hand, payer changed now", f, "Name (Zahler)" to "Name")) }
    @Test fun oneForeign() { val f = file(euro + listOf(row(4, foreign = "999,00"))); stored(f, "Notiz", "Verwendungszweck"); assertEquals("5 then 5", readAgain("one in foreign currency", f)) }

    @Test fun equalOnesKeepTheirState() {
        val f = file(listOf(row(0, equal = true), row(0, equal = true), row(2), row(3))); stored(f, "Notiz", "Verwendungszweck")
        val before = lines(); runBlocking(Dispatchers.IO) {
            val dao = app.database.bankLineDao()
            dao.setStatus(before[0].id, "BOOKED", 7); dao.setStatus(before[2].id, "IGNORED", null)
            BankImport.addAnyway(app, BankImport.Parsed(before[1].bookingDate, before[1].amount, before[1].counterparty, "", before[1].reference), "CSV")
        }
        val states = lines().map { listOf(it.id, it.status, it.invoiceId, it.source) }
        assertEquals("5 then 5", readAgain("equal, booked, by hand, ignored", f))
        assertEquals(states, lines().map { listOf(it.id, it.status, it.invoiceId, it.source) })
    }
}
