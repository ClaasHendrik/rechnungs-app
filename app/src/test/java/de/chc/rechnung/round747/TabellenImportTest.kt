/* 747 (module session, block 1): Umstieg level B – CSV/xlsx reader and import rules. TEST data only. */
package de.chc.rechnung.round747

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.umstieg.TabellenImport
import de.chc.rechnung.umstieg.TabellenImport.Art
import de.chc.rechnung.umstieg.TabellenLeser
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Builds a minimal .xlsx in memory: shared strings, a number, an Excel date and an inline string. */
object TestXlsx {
    fun build(rows: List<List<Any>>): ByteArray {
        val strings = rows.flatten().filterIsInstance<String>().distinct()
        val sheet = StringBuilder("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { r, row ->
            sheet.append("<row r=\"${r + 1}\">")
            row.forEachIndexed { c, v ->
                val ref = ('A' + c) + (r + 1).toString()
                when (v) {
                    is String -> sheet.append("<c r=\"$ref\" t=\"s\"><v>${strings.indexOf(v)}</v></c>")
                    is Number -> sheet.append("<c r=\"$ref\"><v>$v</v></c>")
                }
            }
            sheet.append("</row>")
        }
        sheet.append("</sheetData></worksheet>")
        val shared = """<?xml version="1.0" encoding="UTF-8"?><sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            strings.joinToString("") { "<si><t>${it.replace("&", "&amp;")}</t></si>" } + "</sst>"
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            fun put(name: String, text: String) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
            put("[Content_Types].xml", "<Types/>")
            put("xl/workbook.xml", """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Kunden" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Target="worksheets/sheet1.xml"/></Relationships>""")
            put("xl/sharedStrings.xml", shared)
            put("xl/worksheets/sheet1.xml", sheet.toString())
        }
        return out.toByteArray()
    }
}

class TabellenLeserTest {
    @Test fun csvSemicolonWindows1252WithQuotes() {
        val text = "Name;Straße;PLZ;Ort\r\n\"TEST Müller; Söhne\";Hauptstraße 5a;12345;Köln\r\nTEST Bäcker;\"Am \"\"Markt\"\"\";54321;Görlitz\r\n"
        val t = TabellenLeser.read(text.toByteArray(charset("windows-1252")), "kunden.csv")
        assertEquals(listOf("Name", "Straße", "PLZ", "Ort"), t.header)
        assertEquals(2, t.rows.size)
        assertEquals("TEST Müller; Söhne", t.rows[0][0])
        assertEquals("Am \"Markt\"", t.rows[1][1])
        assertEquals("Görlitz", t.rows[1][3])
    }

    @Test fun csvCommaUtf8WithBom() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "Bezeichnung,Preis\nTEST Anfahrt,\"35,00\"\n\n".toByteArray()
        val t = TabellenLeser.read(bytes, "artikel.csv")
        assertEquals(listOf("Bezeichnung", "Preis"), t.header)
        assertEquals(listOf(listOf("TEST Anfahrt", "35,00")), t.rows)
    }

    @Test fun xlsxFirstSheetSharedStringsNumbersDates() {
        val bytes = TestXlsx.build(listOf(listOf("Nr", "Datum", "Kunde", "Brutto"), listOf("2026-17", 46350, "TEST Kunde", 119.5)))
        val t = TabellenLeser.read(bytes, "rechnungen.xlsx")
        assertEquals(listOf("Nr", "Datum", "Kunde", "Brutto"), t.header)
        assertEquals(listOf("2026-17", "46350", "TEST Kunde", "119.5"), t.rows[0])
        assertEquals(LocalDate.of(2026, 11, 24), TabellenImport.parseDate("46350"))
    }

    @Test fun oldXlsAndEmptyFilesAreExplained() {
        val xls = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte(), 0, 0)
        try { TabellenLeser.read(xls, "alt.xls"); fail() } catch (e: TabellenLeser.NichtLesbar) { assertTrue(e.message!!.contains(".xlsx")) }
        try { TabellenLeser.read(ByteArray(0), "leer.csv"); fail() } catch (e: TabellenLeser.NichtLesbar) { assertTrue(e.message!!.contains("leer")) }
    }

    @Test fun germanFormats() {
        assertEquals(1234.56, TabellenImport.parseAmount("1.234,56 €")!!, 0.001)
        assertEquals(1234.56, TabellenImport.parseAmount("1234.56")!!, 0.001)
        assertEquals(35.0, TabellenImport.parseAmount("35,00 EUR")!!, 0.001)
        assertNull(TabellenImport.parseAmount("abc"))
        assertEquals(LocalDate.of(2026, 3, 1), TabellenImport.parseDate("1.3.2026"))
        assertEquals(LocalDate.of(2026, 3, 1), TabellenImport.parseDate("01.03.26"))
        assertEquals(LocalDate.of(2026, 3, 1), TabellenImport.parseDate("2026-03-01"))
        assertNull(TabellenImport.parseDate("März"))
        assertEquals(TaxRateType.REDUCED, TabellenImport.parseTax("7 %"))
        assertEquals(TaxRateType.STANDARD, TabellenImport.parseTax("0,19"))
        assertNull(TabellenImport.parseTax("16"))
        assertEquals("Hauptstraße" to "5a", TabellenImport.splitStreet("Hauptstraße 5a"))
        assertEquals("Am Sportplatz" to "", TabellenImport.splitStreet("Am Sportplatz"))
        assertEquals("Str. des 17. Juni" to "12-14", TabellenImport.splitStreet("Str. des 17. Juni 12-14"))
    }

    @Test fun guessesColumnsFromHeaderWords() {
        val m = TabellenImport.guess(Art.RECHNUNGEN, listOf("Re-Nr.", "Datum", "Kunde", "Betrag (brutto)", "Bezahlt"))
        assertEquals(0, m["number"]); assertEquals(1, m["date"]); assertEquals(2, m["customer"]); assertEquals(3, m["gross"]); assertEquals(4, m["paid"])
        assertNull(m["terms"])
        val k = TabellenImport.guess(Art.KUNDEN, listOf("Firma", "Strasse", "PLZ", "Ort", "E-Mail"))
        assertEquals(0, k["name"]); assertEquals(1, k["street"]); assertEquals(4, k["email"]); assertNull(k["house"])
    }
}

@RunWith(AndroidJUnit4::class)
class TabellenImportDbTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()

    @Before fun freshDb() = runBlocking {
        AppDatabase.closeAndReset()
        de.chc.rechnung.round742.ensureTestTemplate(app.database)
    }

    private fun table(csv: String) = TabellenLeser.read(csv.toByteArray(), "test.csv")

    @Test fun customersSkipDuplicatesUnlessChosen() = runBlocking {
        app.database.customerDao().upsert(Customer(name = "TEST Schmidt GmbH", street = "Weg", houseNumber = "1", postalCode = "11111", city = "Ort"))
        val t = table("Name;Straße;PLZ;Ort\nTEST Schmidt GmbH;Neue Str. 2;22222;Neustadt\nTEST Neu;Hauptstraße 5a;12345;Köln\nTEST Ohne Adresse;;;\nTEST Neu;Andere 1;1;X\n")
        val v = TabellenImport.preview(app, Art.KUNDEN, t, TabellenImport.guess(Art.KUNDEN, t.header))
        assertEquals(listOf(2, 5), v.rows.filter { it.duplicateOf != null }.map { it.line })
        assertTrue(v.rows.single { it.line == 4 }.notes.any { "Unvollständig" in it })

        val r = TabellenImport.apply(app, v, takeDuplicates = emptySet())
        assertEquals(2, r.created); assertEquals(2, r.skipped)
        val all = app.database.customerDao().getAll()
        val old = all.single { it.name == "TEST Schmidt GmbH" }
        assertEquals("never overwritten", "11111", old.postalCode)
        val neu = all.single { it.name == "TEST Neu" }
        assertEquals("Hauptstraße", neu.street); assertEquals("5a", neu.houseNumber); assertFalse(neu.isDraft)
        assertTrue(all.single { it.name == "TEST Ohne Adresse" }.isDraft)

        // Chosen explicitly: taken as a second, separate record.
        val again = TabellenImport.preview(app, Art.KUNDEN, t, TabellenImport.guess(Art.KUNDEN, t.header))
        TabellenImport.apply(app, again, takeDuplicates = setOf(2))
        assertEquals(2, app.database.customerDao().getAll().count { it.name == "TEST Schmidt GmbH" })
    }

    @Test fun articlesWithUnitTaxAndUnreadablePrice() = runBlocking {
        val t = table("Bezeichnung;Einheit;Preis netto;MwSt;Warengruppe\nTEST Geselle;Stunde;55,00;19;Arbeitszeit\nTEST Brennholz;Ster;95;7 %;Holz\nTEST Kaputt;Stück;zwölf;19;\n")
        val v = TabellenImport.preview(app, Art.ARTIKEL, t, TabellenImport.guess(Art.ARTIKEL, t.header))
        assertFalse(v.rows.single { it.line == 4 }.importable)
        val r = TabellenImport.apply(app, v, emptySet())
        assertEquals(2, r.created)
        val p = app.database.productDao().getAll().associateBy { it.name }
        assertEquals(55.0, p.getValue("TEST Geselle").defaultUnitPriceNet, 0.001)
        assertEquals("Stunde", p.getValue("TEST Geselle").unit)
        assertTrue(p.getValue("TEST Geselle").unitId > 0)
        assertEquals(TaxRateType.REDUCED, p.getValue("TEST Brennholz").defaultTaxRate)
        assertEquals("Holz", p.getValue("TEST Brennholz").catalogGroup)
    }

    @Test fun oldInvoicesAreImportedAndCountAsOpen() = runBlocking {
        app.database.customerDao().upsert(Customer(name = "TEST Bekannt", street = "Weg", houseNumber = "1", postalCode = "11111", city = "Ort"))
        val t = table("Rechnungsnr;Datum;Kunde;Brutto;Bezahlt\n2026-040;01.10.2026;TEST Bekannt;119,00;\n2026-041;15.10.2026;TEST Unbekannt;238,00;100,00\n2026-042;31.13.2026;TEST Bekannt;10;\n2026-043;01.11.2026;TEST Unbekannt;50,00;50,00\n")
        val v = TabellenImport.preview(app, Art.RECHNUNGEN, t, TabellenImport.guess(Art.RECHNUNGEN, t.header))
        assertFalse("unreadable date", v.rows.single { it.line == 4 }.importable)
        assertEquals(1, v.rows.count { r -> r.notes.any { "ist neu" in it } })
        val r = TabellenImport.apply(app, v, emptySet())
        assertEquals(3, r.created); assertEquals(1, r.newCustomers)

        val invoices = app.database.invoiceDao().observeAll().first().filter { it.isImported }.associateBy { it.invoiceNumber }
        assertEquals(setOf("Alt 2026-040", "Alt 2026-041", "Alt 2026-043"), invoices.keys)
        assertEquals(119.0, invoices.getValue("Alt 2026-040").importedGrossTotal!!, 0.001)
        val partial = invoices.getValue("Alt 2026-041")
        assertEquals(100.0, app.database.paymentDao().getForInvoice(partial.id).sumOf { it.amount }, 0.001)
        assertTrue(app.database.customerDao().getAll().single { it.name == "TEST Unbekannt" }.isDraft)

        // A second import of the same file finds them all as already taken over.
        val again = TabellenImport.preview(app, Art.RECHNUNGEN, t, TabellenImport.guess(Art.RECHNUNGEN, t.header))
        assertEquals(3, again.rows.count { it.duplicateOf != null })
        assertEquals(0, TabellenImport.apply(app, again, emptySet()).created)
    }
}
