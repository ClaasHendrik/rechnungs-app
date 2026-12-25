package de.chc.scanner

import de.chc.scanner.core.Fields
import de.chc.scanner.core.Fields.Role
import de.chc.verbund.ScannerHandover
import de.chc.verbund.ScannerHandover.Art
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FieldsTest {
    private val today = LocalDate.of(2026, 12, 18)

    @Test fun oldOwnInvoiceKleinunternehmer() {
        val text = """
            TEST Brennholz · Waldweg 1 · 12345 TEST-Dorf
            TEST Kunde Meier
            Lindenstraße 12
            54321 TEST-Stadt
            Rechnung
            Rechnungsnummer: R-TEST-0469
            Rechnungsdatum: 03.11.2026
            Leistungsdatum: 28.10.2026
            2 rm Buche gespalten 33cm 95,00 190,00
            1 Pausch. Lieferung 25,00 25,00
            Gesamtbetrag 215,00 €
            Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.
            Zahlbar bis 17.11.2026
        """.trimIndent()
        val h = Fields.document(text, Art.RECHNUNG_ALT, today = today)
        assertEquals("TEST Kunde Meier", h.party?.name)
        assertEquals("Lindenstraße 12", h.party?.street)
        assertEquals("54321", h.party?.postalCode)
        assertEquals("TEST-Stadt", h.party?.city)
        assertEquals("R-TEST-0469", h.number)
        assertEquals("2026-11-03", h.date)
        assertEquals("2026-10-28", h.serviceDate)
        assertEquals("2026-11-17", h.dueDate)
        assertEquals("215.00", h.gross)
        assertEquals("215.00", h.net)
        assertTrue(h.vat.isEmpty())
        assertNull(h.paid)
        assertEquals(2, h.lines.size)
        assertEquals("Buche gespalten 33cm", h.lines[0].description)
        assertEquals("rm", h.lines[0].unit)
        assertEquals("95.00", h.lines[0].unitPrice)
        assertEquals("Lieferung", h.lines[1].description)
    }

    @Test fun invoiceWithVat() {
        val text = """
            TEST Kunde GmbH
            Hauptstr. 5a
            10115 TEST-Berlin
            Rechnung Nr. 2026-TEST-17 vom 01.12.2026
            Nettobetrag 100,00
            zzgl. 19 % USt 19,00
            Rechnungsbetrag 119,00 EUR
            Betrag dankend erhalten
        """.trimIndent()
        val h = Fields.document(text, Art.RECHNUNG_ALT, today = today)
        assertEquals("TEST Kunde GmbH", h.party?.name)
        assertEquals("2026-TEST-17", h.number)
        assertEquals("2026-12-01", h.date)
        assertEquals("119.00", h.gross)
        assertEquals("100.00", h.net)
        assertEquals(listOf("19"), h.vat.map { it.rate })
        assertEquals("19.00", h.vat[0].vat)
        assertEquals(true, h.paid)
    }

    @Test fun receiptWithTwoRates() {
        val text = """
            TEST Gartenmarkt
            Filiale TEST-Ort
            Blumenerde 2 x 4,99 9,98 A
            Kaffee 5,50 B
            SUMME EUR 15,48
            19% MwSt 9,98 1,59
            7% MwSt 5,50 0,36
            EC-Karte 15,48
            Beleg-Nr. 4711
            12.12.2026 10:14
        """.trimIndent()
        val h = Fields.document(text, Art.BELEG, today = today)
        assertEquals("TEST Gartenmarkt", h.party?.name)
        assertEquals("2026-12-12", h.date)
        assertEquals("15.48", h.gross)
        assertEquals("4711", h.number)
        assertEquals(setOf("19", "7"), h.vat.map { it.rate }.toSet())
        assertEquals(true, h.paid)
    }

    @Test fun customerListWithHeader() {
        val text = """
            Name            Straße            PLZ Ort              Telefon
            TEST Anna       Birkenweg 3       12345 TEST-Dorf      0123 456789
            TEST Bernd      Eichenallee 10b   23456 TEST-Stadt     0170 1234567
        """.trimIndent()
        val t = Fields.table(text, Art.KUNDEN)
        assertTrue(t.header)
        assertEquals(listOf(Role.NAME, Role.STREET, Role.PLZ_CITY, Role.PHONE), t.roles)
        val h = Fields.fromTable(t, Art.KUNDEN)
        assertEquals(2, h.customers.size)
        assertEquals("23456", h.customers[1].postalCode)
        assertEquals("TEST-Stadt", h.customers[1].city)
        assertEquals("0170 1234567", h.customers[1].phone)
    }

    @Test fun customerListWithoutHeaderIsGuessed() {
        val text = """
            TEST Anna       Birkenweg 3       12345    TEST-Dorf     anna@test.example
            TEST Bernd      Eichenallee 10    23456    TEST-Stadt    bernd@test.example
        """.trimIndent()
        val t = Fields.table(text, Art.KUNDEN)
        assertEquals(false, t.header)
        assertEquals(Role.NAME, t.roles[0]); assertEquals(Role.STREET, t.roles[1]); assertEquals(Role.PLZ, t.roles[2]); assertEquals(Role.EMAIL, t.roles[4])
        // The city column could not be guessed; the user maps it – then it is used.
        val fixed = t.copy(roles = t.roles.toMutableList().also { it[3] = Role.CITY })
        assertEquals("TEST-Dorf", Fields.fromTable(fixed, Art.KUNDEN).customers[0].city)
    }

    @Test fun priceList() {
        val text = """
            Artikel                    Einheit    Preis
            TEST Buche 33 cm           rm         95,00 €
            TEST Eiche 25 cm           rm         105,00 €
            TEST Anzündholz            Sack       6,50 €
        """.trimIndent()
        val t = Fields.table(text, Art.ARTIKEL)
        assertEquals(listOf(Role.PRODUCT, Role.UNIT, Role.PRICE), t.roles)
        val p = Fields.fromTable(t, Art.ARTIKEL).products
        assertEquals(3, p.size)
        assertEquals("105.00", p[1].price)
        assertEquals("Sack", p[2].unit)
    }

    // ---- rows with fewer or more columns than the rest (TEST data) ----

    private val customers = """
        Name            Straße            PLZ      Ort             Telefon
        TEST Anna       Birkenweg 3       12345    TEST-Dorf       0123 456789
        TEST Kurz       Lindenweg 4
        TEST Bernd      Eichenallee 10    23456    TEST-Stadt      0170 1234567
    """.trimIndent()

    @Test fun shortRowIsKeptWithEmptyCells() {
        val t = Fields.table(customers, Art.KUNDEN)
        val taken = Fields.fromTable(t, Art.KUNDEN).customers
        assertEquals(listOf("TEST Anna", "TEST Kurz", "TEST Bernd"), taken.map { it.name })
        assertEquals("Lindenweg 4", taken[1].street)
        assertEquals(listOf("", "", ""), taken[1].let { listOf(it.postalCode, it.city, it.phone) })
        assertEquals(emptyList<String>(), Fields.unread(t, Art.KUNDEN))
    }

    @Test fun rowWithFarTooManyCellsIsNamed() {
        val t = Fields.table("$customers\nTEST Lang  Weg 1  a  34567  TEST-Ort  0170 7654321  b", Art.KUNDEN)
        assertEquals(3, Fields.fromTable(t, Art.KUNDEN).customers.size)
        assertEquals(listOf("TEST Lang  Weg 1  a  34567  TEST-Ort  0170 7654321  b"), Fields.unread(t, Art.KUNDEN))
    }

    @Test fun oneCellTooManyStaysInTheLastColumn() {
        val t = Fields.table("$customers\nTEST Dora  Weg 1  34567  TEST-Ort  0170  7654321", Art.KUNDEN)
        assertEquals("0170 7654321", Fields.fromTable(t, Art.KUNDEN).customers.last().phone)
    }

    @Test fun emptyRowsAreNoRows() {
        val t = Fields.table(customers.replace("TEST Kurz", "\n   \n;;\nTEST Kurz"), Art.KUNDEN)
        assertEquals(3, Fields.fromTable(t, Art.KUNDEN).customers.size)
        assertEquals(emptyList<String>(), Fields.unread(t, Art.KUNDEN))
    }

    @Test fun headingsAboveTheTableAreNoCustomers() {
        val t = Fields.table("TEST Kundenliste\nStand  24.12.2026\n$customers", Art.KUNDEN)
        assertTrue("the column titles are still found", t.header)
        assertEquals(listOf("TEST Anna", "TEST Kurz", "TEST Bernd"), Fields.fromTable(t, Art.KUNDEN).customers.map { it.name })
        assertEquals(listOf("TEST Kundenliste", "Stand  24.12.2026"), Fields.unread(t, Art.KUNDEN))
    }

    private val untitled = """
        TEST Anna       Birkenweg 3       12345    TEST-Dorf       0123 456789
        TEST Mitte      Lindenweg 4
        TEST Bernd      Eichenallee 10    23456    TEST-Stadt      0170 1234567
        TEST Carla      Buchenweg 7       12345    TEST-Dorf       0123 456781
        TEST Dora       Erlenweg 9        34567    TEST-Ort        0123 456782
        TEST Ende       Ahornweg 5
    """.trimIndent()

    @Test fun headingAboveAListWithoutColumnTitlesIsNoCustomer() {
        val t = Fields.table("Stand  24.12.2026\n$untitled", Art.KUNDEN)
        assertEquals(false, t.header)
        // Short rows further down stay customers.
        assertEquals(listOf("TEST Anna", "TEST Mitte", "TEST Bernd", "TEST Carla", "TEST Dora", "TEST Ende"), Fields.fromTable(t, Art.KUNDEN).customers.map { it.name })
        assertEquals(listOf("Stand  24.12.2026"), Fields.unread(t, Art.KUNDEN))
    }

    /** The price of it: a short first customer cannot be told from a heading. It is named, so it can be typed in. */
    @Test fun shortFirstRowWithoutColumnTitlesIsNamed() {
        val t = Fields.table("TEST Erste  Ulmenweg 1\n$untitled", Art.KUNDEN)
        assertEquals("TEST Anna", Fields.fromTable(t, Art.KUNDEN).customers.first().name)
        assertEquals(listOf("TEST Erste  Ulmenweg 1"), Fields.unread(t, Art.KUNDEN))
    }

    @Test fun rowWithoutTheNameColumnIsNamed() {
        val t = Fields.table("""
            PLZ      Ort           Straße            Name
            12345    TEST-Dorf     Birkenweg 3       TEST Anna
            23456    TEST-Stadt
            34567    TEST-Ort      Eichenallee 10    TEST Bernd
        """.trimIndent(), Art.KUNDEN)
        assertEquals(2, Fields.fromTable(t, Art.KUNDEN).customers.size)
        assertEquals(listOf("23456  TEST-Stadt"), Fields.unread(t, Art.KUNDEN))
        // No column is the name yet: the user still has to choose one, no row is to blame.
        assertEquals(emptyList<String>(), Fields.unread(t.copy(roles = t.roles.map { Role.IGNORE }), Art.KUNDEN))
    }

    @Test fun shortRowInAPriceList() {
        val t = Fields.table("Artikel  Einheit  Preis  Lager\nTEST Buche  rm  95,00 €  4\nTEST Eiche  rm\nTEST Fichte  rm  65,00 €  2", Art.ARTIKEL)
        assertEquals(listOf("TEST Buche", "TEST Eiche", "TEST Fichte"), Fields.fromTable(t, Art.ARTIKEL).products.map { it.name })
    }

    // ---- a short or long row is taken only if every filled cell suits its column: better named than wrong (TEST data) ----

    private val five = """
        TEST Anna       Birkenweg 3       12345    TEST-Dorf       0123 456789
        TEST Bernd      Eichenallee 10    23456    TEST-Stadt      0170 1234567
        TEST Carla      Buchenweg 7       12345    TEST-Dorf       0123 456781
    """.trimIndent()

    /** [row] in the list of five columns, with and without column titles: named, and the complete rows as ever. */
    private fun assertNamed(row: String) {
        for (list in listOf("Name  Straße  PLZ  Ort  Telefon\n$five", five)) {
            val all = Fields.fromTable(Fields.table(list, Art.KUNDEN), Art.KUNDEN).customers
            assertEquals(3, all.size)
            val t = Fields.table("$list\n$row", Art.KUNDEN)
            assertEquals("complete rows are as without „$row“", all, Fields.fromTable(t, Art.KUNDEN).customers)
            assertEquals(listOf(row), Fields.unread(t, Art.KUNDEN))
        }
    }
    @Test fun phoneInTheStreetColumn() = assertNamed("TEST Mia  0151 7654321")
    @Test fun townInTheStreetColumn() = assertNamed("TEST Mia  TEST-Ort  0151 7654321")
    @Test fun secondAddressLine() = assertNamed("34567  TEST-Ort")
    @Test fun pageNumberBelowTheList() = assertNamed("Seite 1  von 3")
    @Test fun sumBelowTheList() = assertNamed("Summe  3 Kunden")
    /** One missing cell moves the rest to the left; that was wrong before the short rows came in, too. */
    @Test fun missingStreet() = assertNamed("TEST Mia  34567  TEST-Ort  0151 7654321")
    @Test fun missingTown() = assertNamed("TEST Mia  Lindenweg 4  34567  0151 7654321")
    @Test fun nameInTwoCells() = assertNamed("TEST  Mia Muster  Lindenweg 4  34567  TEST-Ort  0151 7654321")

    @Test fun rowsThatOnlyEndEarlyAreTaken() {
        val rows = listOf("TEST Mia  Lindenweg 4", "TEST Mia  Lindenweg 4  34567", "TEST Mia  Lindenweg 4  34567  TEST-Ort", "TEST Mia  Lindenweg 4  34567  TEST-Ort  0151  7654321")
        for (row in rows) {
            val t = Fields.table("Name  Straße  PLZ  Ort  Telefon\n$five\n$row", Art.KUNDEN)
            assertEquals(row, row.replace("0151  ", "0151 ").split("  ") + List(maxOf(0, 5 - row.split("  ").size)) { "" },
                Fields.fromTable(t, Art.KUNDEN).customers.last().let { listOf(it.name, it.street, it.postalCode, it.city, it.phone) })
            assertEquals(emptyList<String>(), Fields.unread(t, Art.KUNDEN))
        }
    }

    /** The columns as chosen now count: with „Ort“ chosen for the fourth one, a row that ends there is right; as „Telefon“ it is not. */
    @Test fun theChosenColumnsCount() {
        val t = Fields.table("$five\nTEST Mia  Lindenweg 4  34567  TEST-Ort", Art.KUNDEN)
        fun with(role: Role) = t.copy(roles = listOf(Role.NAME, Role.STREET, Role.PLZ, role, Role.IGNORE))
        assertEquals("TEST-Ort", Fields.fromTable(with(Role.CITY), Art.KUNDEN).customers.last().city)
        assertEquals(listOf("TEST Mia  Lindenweg 4  34567  TEST-Ort"), Fields.unread(with(Role.PHONE), Art.KUNDEN))
    }

    private fun prices(list: String, row: String): Pair<List<List<String?>>, List<String>> {
        val t = Fields.table("$list\n$row", Art.ARTIKEL)
        return Fields.fromTable(t, Art.ARTIKEL).products.map { listOf(it.name, it.unit, it.price) } to Fields.unread(t, Art.ARTIKEL)
    }
    private val three = "Artikel  Einheit  Preis\nTEST Buche  rm  95,00 €\nTEST Eiche  rm  105,00 €"
    private val threeRead = listOf(listOf("TEST Buche", "rm", "95.00"), listOf("TEST Eiche", "rm", "105.00"))

    @Test fun priceWithAGapInside() = assertEquals(threeRead to listOf("TEST Kamin  Stk  1  250,00 €"), prices(three, "TEST Kamin  Stk  1  250,00 €"))
    @Test fun priceInTheUnitColumn() = assertEquals(threeRead to listOf("TEST Birke  85,00 €"), prices(three, "TEST Birke  85,00 €"))
    @Test fun unitInTheNameColumn() = assertEquals(threeRead to listOf("rm  85,00 €"), prices(three, "rm  85,00 €"))
    @Test fun priceAsArticle() = assertEquals(threeRead to listOf("TEST Birke  85,00 €"),
        prices("Nr  Artikel  Einheit  Preis\n1  TEST Buche  rm  95,00 €\n2  TEST Eiche  rm  105,00 €", "TEST Birke  85,00 €"))
    @Test fun currencyInItsOwnCellIsStillAPrice() = assertEquals((threeRead + listOf(listOf("TEST Birke", "rm", "85.00"))) to emptyList<String>(), prices(three, "TEST Birke  rm  85,00  €"))

    // ---- a gap inside the price, in a row with all its cells: 1 250,00 € must not become 250,00 € ----
    private fun assertPriceNamed(list: String, row: String) =
        assertEquals(prices(list, "TEST Ende  rm  5,00 €").first.dropLast(1) to listOf(row), prices(list, row))
    @Test fun digitsBeforeThePrice() = listOf("TEST Birke  rm  1 250,00 €", "TEST Birke  rm  12 250,00", "TEST Birke  rm  1 250,00 EUR").forEach { assertPriceNamed(three, it) }
    @Test fun digitsInTheUnitBeforeThePrice() {
        assertPriceNamed(three, "TEST Birke  1  250,00 €")
        assertPriceNamed("Artikel  Einheit  Preis  Lager\nTEST Buche  rm  95,00 €  4\nTEST Eiche  rm  105,00 €  2", "TEST Birke  1  250,00 €  3")
    }
    @Test fun usualPricesStay() {
        for ((written, price) in listOf("1.250,00 €" to "1250.00", "€ 250,00" to "250.00", "EUR 250,00" to "250.00", "250,00" to "250.00", "ab 250,00 €" to "250.00"))
            assertEquals((threeRead + listOf(listOf("TEST Birke", "rm", price))) to emptyList<String>(), prices(three, "TEST Birke  rm  $written"))
        // Two digits before the comma cannot be the rest of a thousand.
        assertEquals((threeRead + listOf(listOf("TEST Birke", "1", "50.00"))) to emptyList<String>(), prices(three, "TEST Birke  1  50,00 €"))
        // The sign between the digits: nothing was torn.
        assertEquals((threeRead + listOf(listOf("TEST Birke", "1", "250.00"))) to emptyList<String>(), prices(three, "TEST Birke  1  € 250,00"))
        // A list that has numbers there: „100“, „1000“ pieces.
        val pieces = "Artikel  Einheit  Preis\nTEST Buche  100  95,00 €\nTEST Eiche  1000  105,00 €"
        assertEquals(listOf("TEST Birke", "1", "250.00") to emptyList<String>(), prices(pieces, "TEST Birke  1  250,00 €").let { it.first.last() to it.second })
    }

    @Test fun emptyTextGivesEmptySuggestion() {
        val h = Fields.document("", Art.BELEG, today = today)
        assertNull(h.gross); assertNull(h.party)
    }

    /** Net price, then gross: one cell not read moves the others, and the gross price looked like the net one. Every cell of every row left out once. */
    @Test fun twoPriceColumnsNeverSwapTheirPrices() {
        val rows = listOf("TEST Buche;rm;90,00;107,10", "TEST Eiche;rm;100,00;119,00", "TEST Birke;Sack;5,00;5,95").map { it.split(";") }
        for (head in listOf("Artikel;Einheit;Netto;Brutto", "Artikel;Einheit;Preis netto;Preis brutto", null)) {
            fun read(all: List<List<String>>) = Fields.table((listOfNotNull(head?.split(";")) + all).joinToString("\n") { it.joinToString("   ") }, Art.ARTIKEL)
            assertEquals("$head", rows.map { ScannerHandover.Product(it[0], it[1], it[2].replace(',', '.')) }, Fields.fromTable(read(rows), Art.ARTIKEL).products)
            for (r in rows.indices) for (c in 2..3) {
                val t = read(rows.mapIndexed { i, cells -> if (i == r) cells.filterIndexed { x, _ -> x != c } else cells })
                val got = Fields.fromTable(t, Art.ARTIKEL).products
                assertEquals("$head: row $r without cell $c is not taken", rows.map { it[0] } - rows[r][0], got.map { it.name })
                assertEquals("$head: it is named", listOf(rows[r].filterIndexed { x, _ -> x != c }.joinToString("  ")), Fields.unread(t, Art.ARTIKEL))
            }
        }
    }
    /** One price column: a row without its unit stays readable as before when the price stands in its place. */
    @Test fun onePriceColumnIsAsBefore() {
        val t = Fields.table("Artikel   Preis   Einheit\nTEST Buche   90,00   rm\nTEST Eiche   100,00   rm\nTEST Birke   5,00", Art.ARTIKEL)
        assertEquals(listOf("90.00", "100.00", "5.00"), Fields.fromTable(t, Art.ARTIKEL).products.map { it.price })
        assertEquals(emptyList<String>(), Fields.unread(t, Art.ARTIKEL))
    }
}
