package de.chc.rechnung.safety

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.umstieg.TabellenImport
import de.chc.rechnung.umstieg.TabellenImport.Art
import de.chc.rechnung.umstieg.TabellenLeser
import de.chc.rechnung.umstieg.ui.TabellenImportScreen
import de.chc.rechnung.umstieg.ui.TabellenImportTestHook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A list taken over in two goes brings every line once: always checked with the amounts and what is open. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ListImportRepeatTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val sql get() = db.openHelper.writableDatabase

    @Before fun empty() = runBlocking(Dispatchers.IO) {
        db.clearAllTables()
        GuideSeed.base(app)
        File(app.filesDir, "imported_invoices").deleteRecursively()
        Unit
    }

    @After fun noTrigger() = sql.execSQL("DROP TRIGGER IF EXISTS test_stop")

    private fun invoices() = runBlocking { db.invoiceDao().observeAll().first().filter { it.isImported } }
    private fun billed() = invoices().sumOf { it.importedGrossTotal!! }
    private fun open() = billed() - runBlocking { invoices().sumOf { i -> db.paymentDao().getForInvoice(i.id).sumOf { it.amount } } }

    // ---- the page
    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun waitForText(t: String) = compose.waitUntil(60_000) { compose.waitForIdle(); there(t) }
    private fun tap(t: String) { waitForText(t); compose.onNodeWithText(t).performScrollTo().performClick() }
    private var art by mutableStateOf(Art.RECHNUNGEN)
    private var visit by mutableIntStateOf(0)
    private var shown = false
    private fun openPage(kind: Art, csv: String) {
        TabellenImportTestHook.nextFile = "TEST.csv" to csv.toByteArray()
        art = kind; visit++
        if (!shown) { shown = true; compose.setContent { RechnungTheme { key(visit) { TabellenImportScreen(art, {}, {}) } } } }
        tap("Datei wählen"); tap("Weiter zur Vorschau"); waitForText("werden übernommen")
    }
    /** From now on the [n]th further row of [table] is refused. */
    private fun refuse(table: String, n: Int) {
        val now = sql.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getInt(0) }
        sql.execSQL("CREATE TRIGGER test_stop BEFORE INSERT ON $table WHEN (SELECT COUNT(*) FROM $table) = ${now + n - 1} BEGIN SELECT RAISE(ABORT, 'TEST stop'); END")
    }
    private fun allow() = sql.execSQL("DROP TRIGGER test_stop")

    /** 20 invoices of 10 € to 29 €, every second without a number, the first with 5 € paid. */
    private fun list() = "Rechnungsnr;Datum;Kunde;Brutto;Bezahlt\n" + (0 until 20).joinToString("\n") {
        "${if (it % 2 == 0) "2026-$it" else ""};${1 + it}.10.2026;TEST Kunde ${it % 3};${10 + it},00;${if (it == 0) "5,00" else ""}"
    }
    private val sum = (10..29).sum().toDouble()

    @Test fun pressedAgainAfterAFailureTakesOnlyTheRest() {
        openPage(Art.RECHNUNGEN, list())
        refuse("invoices", 13)
        tap("20 übernehmen")
        waitForText("12 von 20")
        allow()
        assertEquals(12, invoices().size)
        tap("8 übernehmen")
        waitForText("20 alte Rechnungen übernommen.")
        assertEquals(20, invoices().size)
        assertEquals(sum, billed(), 0.001)
        assertEquals(sum - 5, open(), 0.001)
        assertFalse("nothing was left out", there("übersprungen"))
        assertTrue("all new customers count", there("3 Kunden neu angelegt"))
    }

    /** Refused at the very first line: one calm sentence, no technical reason; the same button then takes everything. */
    @Test fun refusedAtTheFirstLineSaysSoInPlainWords() {
        openPage(Art.RECHNUNGEN, list())
        refuse("invoices", 1)
        tap("20 übernehmen")
        waitForText("Das Übernehmen hat nicht geklappt. Bitte versuchen Sie es noch einmal.")
        assertFalse(there("TEST stop")); assertFalse(there("SQLITE"))
        allow()
        assertEquals(0, invoices().size)
        tap("20 übernehmen")
        waitForText("20 alte Rechnungen übernommen.")
        assertEquals(sum, billed(), 0.001)
    }

    @Test fun customersToo() {
        val before = runBlocking { db.customerDao().upsert(Customer(name = "TEST Kunde 1", street = "Weg", houseNumber = "1", postalCode = "1", city = "Ort")); db.customerDao().getAll().size }
        openPage(Art.KUNDEN, "Name;PLZ;Ort\n" + (0 until 6).joinToString("\n") { "TEST Kunde $it;12345;TEST Ort" })
        compose.onNode(isToggleable()).performScrollTo().performClick() // „TEST Kunde 1“ a second time, on purpose
        refuse("customers", 4)
        tap("6 übernehmen")
        waitForText("3 von 6")
        allow()
        tap("3 übernehmen")
        waitForText("6 Kunden übernommen.")
        val names = runBlocking { db.customerDao().getAll() }.map { it.name }
        assertEquals(before + 6, names.size)
        assertEquals("the wanted second one, once", 2, names.count { it == "TEST Kunde 1" })
    }

    @Test fun articlesToo() {
        val before = runBlocking { db.productDao().getAll().size }
        openPage(Art.ARTIKEL, "Bezeichnung;Preis netto\n" + (0 until 6).joinToString("\n") { "TEST Artikel $it;1$it,00" })
        refuse("products", 4)
        tap("6 übernehmen")
        waitForText("3 von 6")
        allow()
        tap("3 übernehmen")
        waitForText("6 Artikel")
        val all = runBlocking { db.productDao().getAll() }
        assertEquals(before + 6, all.size)
        assertEquals((10..15).sum().toDouble(), all.filter { it.name.startsWith("TEST Artikel") }.sumOf { it.defaultUnitPriceNet }, 0.001)
    }

    // ---- lines without a number
    private suspend fun preview(csv: String) = TabellenLeser.read(csv.toByteArray(), "TEST.csv").let { TabellenImport.preview(app, Art.RECHNUNGEN, it, TabellenImport.guess(Art.RECHNUNGEN, it.header)) }

    @Test fun theSameFileAgainKnowsLinesWithoutANumber() = runBlocking {
        val csv = list()
        TabellenImport.apply(app, preview(csv), emptySet())
        val again = preview(csv)
        assertEquals("every line is shown as taken over", 20, again.rows.count { it.duplicateOf != null })
        assertEquals(0, TabellenImport.apply(app, again, emptySet()).created)
        assertEquals(sum, billed(), 0.001)
        assertEquals("ticked, it still comes in", 1, TabellenImport.apply(app, again, setOf(3)).created)
        assertEquals(sum + 11, billed(), 0.001)
    }

    /** Two real invoices of one customer, one day, one amount: both come in, and after a stop the missing one. */
    @Test fun twoEqualInvoicesAreBothTaken() = runBlocking {
        val csv = "Rechnungsnr;Datum;Kunde;Brutto\n;01.10.2026;TEST Zwilling;50,00\n;01.10.2026;TEST Zwilling;50,00\n;01.10.2026;TEST Anders;50,00\n;02.10.2026;TEST Zwilling;50,00\n"
        val first = preview(csv)
        assertEquals(0, first.rows.count { it.duplicateOf != null })
        TabellenImport.apply(app, first.copy(rows = first.rows.take(1)), emptySet())
        val again = preview(csv)
        assertEquals("only one of them is there", listOf(2), again.rows.filter { it.duplicateOf != null }.map { it.line })
        TabellenImport.apply(app, again, emptySet())
        assertEquals(4, invoices().size)
        assertEquals(200.0, billed(), 0.001)
        assertEquals(4, preview(csv).rows.count { it.duplicateOf != null })
    }

    /** A line with a number has its own invoice; a line without one, same day and amount, is another. */
    @Test fun aNumberedInvoiceIsNotTakenForAnotherLine() = runBlocking {
        val csv = "Rechnungsnr;Datum;Kunde;Brutto\n2026-7;01.10.2026;TEST Zwilling;50,00\n;01.10.2026;TEST Zwilling;50,00\n"
        val first = preview(csv)
        TabellenImport.apply(app, first.copy(rows = first.rows.take(1)), emptySet())
        assertEquals(listOf(2), preview(csv).rows.filter { it.duplicateOf != null }.map { it.line })
        TabellenImport.apply(app, preview(csv), emptySet())
        assertEquals(100.0, billed(), 0.001)
    }

    /** Equal lines, one of them unreadable, at every place and for every reason: the same file again brings nothing, the corrected one the missing line. */
    @Test fun aBlockedLineTakesNothingFromItsTwins() = runBlocking {
        val good = ";01.10.2026;TEST Zwilling;50,00;;"
        for (blocked in listOf(";01.10.2026;TEST Zwilling;50,00;teils;", ";01.10.2026;TEST Zwilling;50,00;;bald", ";01.10.2026;TEST Zwilling;fünfzig;;", ";neulich;TEST Zwilling;50,00;;", ";01.10.2026;;50,00;;"))
            for (count in 2..3) for (place in 0 until count) {
                empty()
                val case = "$blocked at $place of $count"
                fun csv(line: String) = "Rechnungsnr;Datum;Kunde;Brutto;Bezahlt;Zahlungsziel\n" + (0 until count).joinToString("\n") { if (it == place) line else good }
                suspend fun take(line: String, ticked: Set<Int> = emptySet()) = TabellenImport.apply(app, preview(csv(line)), ticked).created
                assertEquals(case, count - 1, take(blocked))
                assertEquals("$case, the same file again", 0, take(blocked))
                assertEquals(case, (count - 1) * 50.0, billed(), 0.001)
                assertEquals("$case, corrected", 1, take(good))
                assertEquals("$case, corrected, again", 0, take(good))
                assertEquals(case, count * 50.0, billed(), 0.001)
                assertEquals("$case, ticked by hand", 1, take(good, setOf(2)))
                assertEquals("$case, afterwards", 0, take(good))
                assertEquals(case, (count + 1) * 50.0, billed(), 0.001)
                assertEquals(case, billed(), open(), 0.001)
            }
    }

    /** Number 7 taken over again on purpose, once or twice („Alt 7 (2)“, „Alt 7 (3)“): a line without a number is still another invoice. */
    @Test fun aWantedSecondCopyHidesNoOtherLine() = runBlocking {
        for (copies in 0..2) for (first in listOf(true, false)) {
            empty()
            val head = "Rechnungsnr;Datum;Kunde;Brutto\n"; val seven = "7;01.10.2026;TEST Zwilling;50,00\n"; val none = ";01.10.2026;TEST Zwilling;50,00\n"
            repeat(copies + 1) { TabellenImport.apply(app, preview(head + seven), setOf(2)) }
            assertEquals(copies + 1, invoices().size)
            val both = head + if (first) none + seven else seven + none
            assertEquals("$copies copies, first $first", 1, TabellenImport.apply(app, preview(both), emptySet()).created)
            assertEquals("again", 0, TabellenImport.apply(app, preview(both), emptySet()).created)
            assertEquals((copies + 2) * 50.0, billed(), 0.001)
        }
    }

    /** The number column left out the first time and chosen the second, or the other way round, and lists with both kinds of lines in any order. */
    @Test fun theNumberColumnLeftOutOnceDoublesNothing() = runBlocking {
        fun csv(vararg numbers: String) = "Rechnungsnr;Datum;Kunde;Brutto\n" + numbers.joinToString("\n") { "$it;01.10.2026;TEST Zwilling;55,00" }
        // stored first, then the list, then how many of its lines are new
        val cases = listOf(
            Triple(csv("", ""), csv("7", "8"), 0), Triple(csv("7", "8"), csv("", ""), 0),
            Triple(csv(""), csv("7", "8"), 1), Triple(csv("7"), csv("", ""), 1),
            Triple(csv(""), csv("7", ""), 1), Triple(csv(""), csv("", "7"), 1),
            Triple(csv("7", ""), csv("", "7"), 0), Triple(csv("7", ""), csv("8", "", "7"), 1), Triple(csv("7", ""), csv("", "", "7"), 1),
            Triple(csv("", ""), csv("7", "", "8"), 1), Triple(csv("7"), csv("8"), 1), Triple(csv("7", "8"), csv("8", "7", "9", ""), 2))
        for ((before, list, new) in cases) {
            empty()
            val stored = TabellenImport.apply(app, preview(before), emptySet()).created
            assertEquals("$before then $list", new, TabellenImport.apply(app, preview(list), emptySet()).created)
            assertEquals("$before then $list, a third time", 0, TabellenImport.apply(app, preview(list), emptySet()).created)
            assertEquals(stored + new, invoices().size)
            assertEquals((stored + new) * 55.0, billed(), 0.001)
        }
    }

    /** An equal invoice with another number can still be taken by its tick; another day, amount or customer is no match. */
    @Test fun anotherNumberCanStillBeTakenAndNothingElseMatches() = runBlocking {
        val head = "Rechnungsnr;Datum;Kunde;Brutto\n"
        TabellenImport.apply(app, preview(head + ";01.10.2026;TEST Zwilling;55,00\n"), emptySet())
        val seven = preview(head + "7;01.10.2026;TEST Zwilling;55,00\n")
        assertEquals("für diesen Kunden gibt es schon eine alte Rechnung mit diesem Datum und Betrag", seven.rows.single().duplicateOf)
        assertEquals(1, TabellenImport.apply(app, seven, setOf(2)).created)
        assertEquals(3, TabellenImport.apply(app, preview(head + "8;02.10.2026;TEST Zwilling;55,00\n9;01.10.2026;TEST Zwilling;55,01\n10;01.10.2026;TEST Anders;55,00\n"), emptySet()).created)
        assertEquals(5 * 55.0 + 0.01, billed(), 0.001)
    }

    // ---- the file of an old invoice
    @Test fun leftWhileTheFileIsCopiedNoFileIsLeftOver() = runBlocking {
        val customer = db.customerDao().upsert(Customer(name = "TEST Kern"))
        val reading = CountDownLatch(1); val go = CountDownLatch(1)
        val uri = Uri.parse("content://test/alt.pdf")
        shadowOf(app.contentResolver).registerInputStream(uri, object : InputStream() {
            private var left = 4
            override fun read(): Int { reading.countDown(); go.await(30, TimeUnit.SECONDS); return if (left-- > 0) 'T'.code else -1 }
        })
        val page = launch(Dispatchers.Default) { ImportedInvoices.create(app, customer, "TEST-7", LocalDate.of(2026, 10, 1), 50.0, 14, ImportedInvoices.PaidState.OPEN, 0.0, LocalDate.of(2026, 10, 1), ImportedInvoices.Attachment.Pdf(uri)) }
        assertTrue(reading.await(30, TimeUnit.SECONDS))
        page.cancel(); go.countDown(); page.join()
        val files = app.filesDir.walk().filter { it.isFile && it.name.startsWith("invoice_") && it.extension == "pdf" }.map { it.absolutePath }.toList()
        assertEquals("every file belongs to an invoice", invoices().mapNotNull { it.attachmentPath }.toSet(), files.toSet())
        assertEquals(50.0, billed(), 0.001)
    }
}
