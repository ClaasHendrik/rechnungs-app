package de.chc.rechnung.safety

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.umstieg.TabellenImport
import de.chc.rechnung.umstieg.TabellenLeser
import java.util.concurrent.Executor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Old invoices from a list: what is stored, line by line, and that a line does not read all the others again. TEST data. */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34])
class OldInvoiceListTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    private val art = TabellenImport.Art.RECHNUNGEN
    private suspend fun preview(csv: String) = TabellenLeser.read(csv.toByteArray(), "TEST.csv").let { TabellenImport.preview(app, art, it, TabellenImport.guess(art, it.header)) }
    private fun rows(sql: String) = app.database.openHelper.readableDatabase.query(sql).use { c -> buildList { while (c.moveToNext()) add((0 until c.columnCount).joinToString("|") { c.getString(it) ?: "-" }) } }
    /** The tests share one database: only what came in after [from]. */
    private fun stored(from: Long) = rows("SELECT i.invoiceNumber, c.name, i.invoiceDate, CAST(ROUND(i.importedGrossTotal * 100) AS INTEGER), (SELECT CAST(ROUND(SUM(amount) * 100) AS INTEGER) FROM payments p WHERE p.invoiceId = i.id), i.paymentTermsDays, i.status FROM invoices i JOIN customers c ON c.id = i.customerId WHERE i.isImported = 1 AND i.id > $from ORDER BY i.id")

    @Test fun everyLineAsWritten(): Unit = runBlocking(Dispatchers.IO) {
        GuideSeed.base(app); val from = rows("SELECT COALESCE(MAX(id), 0) FROM invoices").single().toLong()
        val lines = listOf("TEST-1;02.12.2026;TEST Neu;100,00;40,00", "TEST-1;02.12.2026;TEST Neu;100,00;40,00", ";03.12.2026;TEST Neu;10,00;", ";03.12.2026;TEST Neu;10,00;", "test-1;04.12.2026;TEST Neu;5,00;5,00", "TEST-1 (2);05.12.2026;TEST Neu;7,00;", "TEST-1;02.12.2026;TEST Neu;100,00;40,00")
        val csv = "Rechnungsnummer;Datum;Kunde;Betrag (brutto);Bezahlt\n" + lines.joinToString("\n")
        val v = preview(csv)
        // All ticked: the same number gets an ending of its own, upper and lower case are two numbers.
        TabellenImport.apply(app, v, v.rows.map { it.line }.toSet())
        assertEquals(listOf("Alt TEST-1", "Alt TEST-1 (2)", "Alt 2026-12-03", "Alt 2026-12-03 (2)", "Alt test-1", "Alt TEST-1 (2) (2)", "Alt TEST-1 (3)"), stored(from).map { it.substringBefore("|") })
        assertEquals("10000|4000 10000|4000 1000|- 1000|- 500|500 700|- 10000|4000", stored(from).joinToString(" ") { it.split("|").let { p -> p[3] + "|" + p[4] } })
        val before = stored(from)
        assertEquals("a second time nothing", 0, TabellenImport.apply(app, preview(csv), emptySet()).created)
        assertEquals(before, stored(from))
    }

    /** Counts what the database is asked while [block] runs. */
    private suspend fun questions(block: suspend () -> Unit): List<String> {
        val asked = java.util.concurrent.CopyOnWriteArrayList<String>(); val db = app.database
        val field = RoomDatabase::class.java.getDeclaredField("internalOpenHelper").apply { isAccessible = true }
        val real = field.get(db) as SupportSQLiteOpenHelper
        field.set(db, Class.forName("androidx.room.QueryInterceptorOpenHelper").declaredConstructors.single().apply { isAccessible = true }
            .newInstance(real, Executor { it.run() }, RoomDatabase.QueryCallback { sql, _ -> asked += sql }))
        try { block() } finally { field.set(db, real) }
        return asked
    }

    @Test fun aLineDoesNotReadAllTheOthersAgain(): Unit = runBlocking(Dispatchers.IO) {
        GuideSeed.base(app)
        val head = "Rechnungsnummer;Datum;Kunde;Betrag (brutto);Bezahlt\n"
        val v = preview(head + (1..40).joinToString("\n") { "TEST-Q$it;02.12.2026;TEST Vierzig;1,00;1,00" })
        val asked = questions { assertEquals(40, TabellenImport.apply(app, v, emptySet()).created) }.map { it.trim().replace(Regex("\\s+"), " ") }
        fun all(table: String) = asked.count { it.startsWith("SELECT * FROM $table") && "WHERE" !in it }
        assertEquals("all invoices read", 0, all("invoices"))
        // For the first line only, which creates the customer; from then on it is known.
        assertEquals("all customers read", 1, all("customers"))
    }

    /** Same customer as before: by name in any spelling, the first of two, by number, and one that appears or is renamed meanwhile. */
    @Test fun theRightCustomer(): Unit = runBlocking(Dispatchers.IO) {
        GuideSeed.base(app); val dao = app.database.customerDao()
        dao.upsert(Customer(name = "TEST Zwei")); dao.upsert(Customer(name = "test  zwei")); val nine = dao.upsert(Customer(name = "TEST Neun", customerNumber = "TEST-900"))
        val expected = dao.getAll().first { it.name.lowercase().replace("  ", " ") == "test zwei" }.id
        val head = "Rechnungsnummer;Datum;Kunde;Betrag (brutto)\n"
        fun ids(like: String) = rows("SELECT customerId FROM invoices WHERE invoiceNumber LIKE 'Alt TEST-$like%' ORDER BY id")
        TabellenImport.apply(app, preview(head + "TEST-R1;02.12.2026;TEST ZWEI;1,00\nTEST-R2;02.12.2026;TEST-900;1,00\nTEST-R3;02.12.2026; test zwei ;1,00\nTEST-R4;02.12.2026;TEST neun;1,00"), emptySet())
        assertEquals(listOf(expected, nine, expected, nine).map { "$it" }, ids("R"))
        // Renamed after the first line: the second line no longer means this customer and gets a new one, as before.
        val v = preview(head + "TEST-S1;02.12.2026;TEST Neun;1,00\nTEST-S2;02.12.2026;TEST Neun;1,00\nTEST-S3;02.12.2026;TEST Neun;1,00")
        app.database.openHelper.writableDatabase.execSQL("CREATE TRIGGER t_rename AFTER INSERT ON invoices WHEN NEW.invoiceNumber = 'Alt TEST-S1' BEGIN UPDATE customers SET name = 'TEST Umbenannt' WHERE id = $nine; END")
        try { assertEquals(1, TabellenImport.apply(app, v, emptySet()).newCustomers) } finally { app.database.openHelper.writableDatabase.execSQL("DROP TRIGGER t_rename") }
        val s = ids("S"); assertEquals("$nine", s[0]); assertEquals(s[1], s[2]); assertEquals("TEST Neun", dao.getById(s[1].toLong())!!.name)
    }

    /** A name that is also the number of another customer: once this list has created a customer of that name, the name counts, as before. */
    @Test fun theNewNameBeforeTheNumberOfAnother(): Unit = runBlocking(Dispatchers.IO) {
        GuideSeed.base(app); val dao = app.database.customerDao()
        val other = dao.upsert(Customer(name = "TEST Andere", customerNumber = "TEST-77"))
        // Different spelling: the number does not fit, so the first line creates a customer. The second line is written like the number.
        val v = preview("Rechnungsnummer;Datum;Kunde;Betrag (brutto)\nTEST-N1;02.12.2026;test-77;1,00\nTEST-N2;02.12.2026;TEST-77;1,00")
        assertEquals(1, TabellenImport.apply(app, v, emptySet()).newCustomers)
        val n = rows("SELECT customerId FROM invoices WHERE invoiceNumber LIKE 'Alt TEST-N%' ORDER BY id")
        assertEquals(n[0], n[1]); assertEquals(false, n[1] == "$other")
    }
}
