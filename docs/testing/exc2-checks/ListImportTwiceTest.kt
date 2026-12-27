package de.chc.rechnung.safety

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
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
class ListImportTwiceTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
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

    // ---- lines without a number
    private suspend fun preview(csv: String) = TabellenLeser.read(csv.toByteArray(), "TEST.csv").let { TabellenImport.preview(app, Art.RECHNUNGEN, it, TabellenImport.guess(Art.RECHNUNGEN, it.header)) }


    private val head = "Rechnungsnr;Datum;Kunde;Brutto;Bezahlt;Zahlungsziel\n"
    private suspend fun take(csv: String) = TabellenImport.apply(app, preview(csv), emptySet()).created
    private fun say(what: String) = println("LIST $what: ${invoices().size} invoices, ${billed()} €")
    /** A line that cannot be read, next to an equal one that can: the same file twice. */
    @Test fun blockedTwin() = runBlocking {
        val csv = head + ";01.10.2026;TEST Zwilling;50,00;;bald\n;01.10.2026;TEST Zwilling;50,00;;14\n"
        take(csv); say("blocked twin, first time"); take(csv); say("blocked twin, same file again")
        assertEquals(1, invoices().size)
    }
    @Test fun blockedTwinPaid() = runBlocking {
        val csv = head + ";01.10.2026;TEST Zwilling;50,00;ja;\n;01.10.2026;TEST Zwilling;50,00;;\n"
        take(csv); take(csv); say("blocked twin (Bezahlt), same file twice"); assertEquals(1, invoices().size)
    }
    /** The column with the number left out the first time, chosen the second time. */
    @Test fun numberColumnChosenLater() = runBlocking {
        val csv = head + "2026-1;01.10.2026;TEST A;50,00;;\n2026-2;02.10.2026;TEST A;60,00;;\n"
        val t = TabellenLeser.read(csv.toByteArray(), "TEST.csv"); val m = TabellenImport.guess(Art.RECHNUNGEN, t.header)
        TabellenImport.apply(app, TabellenImport.preview(app, Art.RECHNUNGEN, t, m + ("number" to null)), emptySet())
        TabellenImport.apply(app, TabellenImport.preview(app, Art.RECHNUNGEN, t, m), emptySet())
        say("without the number, then with it"); assertEquals(2, invoices().size)
    }
    @Test fun numberColumnLeftOutLater() = runBlocking {
        val csv = head + "2026-1;01.10.2026;TEST A;50,00;;\n2026-2;02.10.2026;TEST A;60,00;;\n"
        val t = TabellenLeser.read(csv.toByteArray(), "TEST.csv"); val m = TabellenImport.guess(Art.RECHNUNGEN, t.header)
        TabellenImport.apply(app, TabellenImport.preview(app, Art.RECHNUNGEN, t, m), emptySet())
        TabellenImport.apply(app, TabellenImport.preview(app, Art.RECHNUNGEN, t, m + ("number" to null)), emptySet())
        say("with the number, then without it"); assertEquals(2, invoices().size)
    }
    /** Stop at every line, then press again; also with ticked doubles, numbers written with blanks, other spelling of the customer. */
    @Test fun stopAtEveryLine() = runBlocking {
        val r = java.util.Random(7)
        repeat(40) { round ->
            kotlinx.coroutines.withContext(Dispatchers.IO) { db.clearAllTables(); GuideSeed.base(app) }
            val n = 3 + r.nextInt(8); var want = 0.0
            val csv = head + (0 until n).joinToString("\n") { val a = 10 + r.nextInt(3); want += a
                "${if (r.nextBoolean()) "R$round-$it" else ""};${1 + r.nextInt(2)}.10.2026;${listOf("TEST Kern", " test  kern ", "TEST Alt")[r.nextInt(3)]};$a,00;;" } + "\n"
            val stop = r.nextInt(n); val p = preview(csv)
            assertEquals("fresh file, round $round\n$csv", 0, p.rows.count { it.duplicateOf != null })
            refuse("invoices", stop + 1)
            val e = runCatching { TabellenImport.apply(app, p, emptySet()) }.exceptionOrNull() as TabellenImport.Abgebrochen
            allow()
            assertEquals(stop, e.stored.size); assertEquals(stop, invoices().size)
            if (r.nextBoolean()) TabellenImport.apply(app, TabellenImport.rest(p, e.stored), emptySet()) else take(csv)
            assertEquals("round $round, stop $stop\n$csv", n, invoices().size); assertEquals(want, billed(), 0.001)
            assertEquals("again, round $round", 0, take(csv)); assertEquals(want, billed(), 0.001)
        }
        say("40 rounds fine")
    }
    /** The very first line is refused: what does the page say? */
    @Test fun firstLineRefused() {
        openPage(Art.RECHNUNGEN, head + "2026-1;01.10.2026;TEST A;50,00;;\n"); refuse("invoices", 1); tap("1 übernehmen"); waitForText("hat nicht geklappt")
        println("LIST page says: " + compose.onAllNodes(hasText("hat nicht geklappt", substring = true)).fetchSemanticsNodes().map { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text] })
    }
    /** After a stop back to the columns and forward again, then the rest. */
    @Test fun stopThenBackToTheColumns() {
        openPage(Art.RECHNUNGEN, head + (1..6).joinToString("\n") { ";$it.10.2026;TEST A;1$it,00;;" }); refuse("invoices", 4); tap("6 übernehmen"); waitForText("3 von 6"); allow()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle()
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Zurück")).performClick()
        tap("Weiter zur Vorschau"); tap("3 übernehmen"); waitForText("6 alte Rechnungen übernommen."); assertFalse(there("übersprungen")); assertEquals(6, invoices().size)
    }

    private suspend fun look(csv: String, number: Boolean = true): TabellenImport.Vorschau { val t = TabellenLeser.read(csv.toByteArray(), "TEST.csv"); val m = TabellenImport.guess(Art.RECHNUNGEN, t.header)
        return TabellenImport.preview(app, Art.RECHNUNGEN, t, if (number) m else m + ("number" to null)) }
    private suspend fun go(csv: String, number: Boolean, ticked: Set<Int> = emptySet()) = TabellenImport.apply(app, look(csv, number), ticked).created
    private suspend fun fresh() = kotlinx.coroutines.withContext(Dispatchers.IO) { db.clearAllTables(); GuideSeed.base(app) }

    /** Growing files with equal lines, with and without numbers, any order, column on or off each time: every line once, to the cent. */
    @Test fun randomFilesColumnOnAndOff() = runBlocking {
        val bad = mutableListOf<String>()
        for (seed in 1..150) { val r = java.util.Random(seed.toLong()); fresh()
            val all = List(3 + r.nextInt(8)) { val a = 10 + r.nextInt(2); a to "${if (r.nextBoolean()) "R$it" else ""};${1 + r.nextInt(2)}.10.2026;${listOf("TEST Kern", "TEST Alt")[r.nextInt(2)]};$a,00;;" }
            val steps = StringBuilder(); var upTo = 0
            repeat(4) { i -> if (i == 3) upTo = all.size else upTo += r.nextInt(all.size - upTo + 1); if (upTo == 0) return@repeat
                val on = r.nextBoolean(); go(head + all.take(upTo).shuffled(r).joinToString("\n") { it.second } + "\n", on); steps.append("$upTo${if (on) "+" else "-"} ")
                if (invoices().size != upTo || Math.abs(billed() - all.take(upTo).sumOf { it.first }) > 0.001) { bad += "seed $seed $steps want $upTo have ${invoices().size}: ${all.map { it.second }}"; return@repeat } } }
        println("LIST random: ${bad.size} steps wrong"); bad.take(4).forEach { println("LIST $it") }
        assertEquals(0, bad.size)
    }
    /** A double taken over on purpose, then the same file once more, column on and off. */
    @Test fun tickedThenAgain() = runBlocking {
        for (line in listOf("7;01.10.2026;TEST A;50,00;;", ";01.10.2026;TEST A;50,00;;")) { fresh(); val csv = head + line + "\n;01.10.2026;TEST B;8,00;;\n"
            assertEquals(2, go(csv, true)); val p = look(csv); val z = p.rows.first(); assertEquals(true, z.duplicateOf != null); assertEquals(1, go(csv, true, setOf(z.line)))
            assertEquals(3, invoices().size); assertEquals(108.0, billed(), 0.001)
            for (on in listOf(true, false, true)) { assertEquals("$line column $on", 0, go(csv, on)); assertEquals(108.0, billed(), 0.001) } }
        say("ticked, then three times again")
    }
    @Test fun twoCustomersOfOneName() = runBlocking {
        repeat(2) { db.customerDao().upsert(Customer(name = "TEST Doppelname")) }
        val csv = head + "1;01.10.2026;TEST Doppelname;50,00;;\n;01.10.2026;TEST Doppelname;50,00;;\n;02.10.2026;TEST Doppelname;60,00;;\n"
        assertEquals(3, go(csv, true)); for (on in listOf(true, false, true)) assertEquals(0, go(csv, on)); say("two customers of one name"); assertEquals(160.0, billed(), 0.001)
    }
    /** A refused line with a number, its healthy twin with the same number below. */
    @Test fun refusedNumberedTwin() = runBlocking {
        val csv = head + "7;01.10.2026;TEST Zwilling;50,00;;bald\n7;01.10.2026;TEST Zwilling;50,00;;14\n"
        println("LIST twins: " + look(csv).rows.map { "${it.problems} / ${it.duplicateOf}" })
        go(csv, true); say("refused numbered twin, first time"); val z = look(csv).rows.last(); go(csv, true, setOf(z.line)); say("ticked"); val n = invoices().size
        go(csv, true); go(csv, false); say("again on, off"); assertEquals(n, invoices().size)
    }
}
