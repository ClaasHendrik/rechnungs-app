package de.chc.rechnung.belege.bank

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.belege.bank.BankImport.CsvMapping
import de.chc.rechnung.belege.bank.BankImport.Opened
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** One line as the user sees it in the list. */
private data class Seen(val amount: Double, val payer: String, val iban: String, val purpose: String)

/**
 * The columns the app proposes for the CSV files of the usual banks. Only the column names are real, all contents are
 * TEST data. No bank publishes its header; where each comes from stands beside it (looked up on 25.12.2026).
 */
class BankColumnsTest {
    private fun read(vararg lines: String): List<Seen> {
        val csv = BankImport.parseCsv(lines.joinToString("\n").toByteArray())
        return BankImport.rows(csv, BankImport.guessMapping(csv.header)!!).map { Seen(it.amount, it.counterparty, it.iban, it.reference) }
    }
    private val maria = Seen(1234.56, "TEST Maria", "DE00TEST01", "RE TEST-1")

    /**
     * Sparkasse CSV-CAMT V2; V8 has the same 17 columns, only some booking texts differ.
     * Source: test file camt.csv of the Python package beancount-sparkasse 0.2.0 (PyPI); V8: smartkontoauszug.de/blog/sparkasse-csv-export.
     */
    @Test fun sparkasseCamt() = assertEquals(listOf(maria), read(
        "\"Auftragskonto\";\"Buchungstag\";\"Valutadatum\";\"Buchungstext\";\"Verwendungszweck\";\"Glaeubiger ID\";\"Mandatsreferenz\";\"Kundenreferenz (End-to-End)\";" +
            "\"Sammlerreferenz\";\"Lastschrift Ursprungsbetrag\";\"Auslagenersatz Ruecklastschrift\";\"Beguenstigter/Zahlungspflichtiger\";\"Kontonummer/IBAN\";\"BIC (SWIFT-Code)\";\"Betrag\";\"Waehrung\";\"Info\"",
        "\"DE00TESTEIGEN\";\"05.12.26\";\"05.12.26\";\"GUTSCHR. UEBERWEISUNG\";\"RE TEST-1\";\"\";\"\";\"\";\"\";\"\";\"\";\"TEST Maria\";\"DE00TEST01\";\"TESTBIC\";\"1.234,56\";\"EUR\";\"Umsatz gebucht\""))

    /** Sparkasse credit card: an original amount in the other currency before the booked one. Source: card.csv of the same package. */
    @Test fun sparkasseCard() = assertEquals(listOf(-46.10), read(
        "Umsatz getätigt von;Belegdatum;Buchungsdatum;Originalbetrag;Originalwährung;Umrechnungskurs;Buchungsbetrag;Buchungswährung;Transaktionsbeschreibung",
        "TEST;04.12.26;05.12.26;-50,00;USD;1,0846;-46,10;EUR;TEST Hotel").map { it.amount })

    /** Volks- und Raiffeisenbanken, 18 columns. Source: github.com/Speicherstadt/haben, issue 2496 and pull request 2730 (names quoted by the search). */
    @Test fun volksbank() = assertEquals(listOf(maria), read(
        "Bezeichnung Auftragskonto;IBAN Auftragskonto;BIC Auftragskonto;Bankname Auftragskonto;Buchungstag;Valutadatum;Name Zahlungsbeteiligter;IBAN Zahlungsbeteiligter;" +
            "BIC (SWIFT-Code) Zahlungsbeteiligter;Buchungstext;Verwendungszweck;Betrag;Waehrung;Saldo nach Buchung;Bemerkung;Gekennzeichneter Umsatz;Glaeubiger ID;Mandatsreferenz",
        "TEST Girokonto;DE00TESTEIGEN;TESTBIC;TEST Volksbank;05.12.2026;05.12.2026;TEST Maria;DE00TEST01;TESTBIC2;Ueberweisungsgutschr.;RE TEST-1;1234,56;EUR;2000,00;;;;"))

    /** DKB since 2023. Source: Python package beancount-dkb 1.10.0 (PyPI), its list of columns. */
    @Test fun dkb() = assertEquals(listOf(maria), read(
        "\"Girokonto\";\"DE00TESTEIGEN\"", "\"Kontostand vom 24.12.2026:\";\"2.000,00 €\"", "\"\"",
        "\"Buchungsdatum\";\"Wertstellung\";\"Status\";\"Zahlungspflichtige*r\";\"Zahlungsempfänger*in\";\"Verwendungszweck\";\"Umsatztyp\";\"IBAN\";\"Betrag (€)\";\"Gläubiger-ID\";\"Mandatsreferenz\";\"Kundenreferenz\"",
        "\"05.12.26\";\"05.12.26\";\"Gebucht\";\"TEST Maria\";\"TEST Betrieb\";\"RE TEST-1\";\"Eingang\";\"DE00TEST01\";\"1.234,56\";\"\";\"\";\"\""))

    /** DKB before 2023. Source: the same package. */
    @Test fun dkbOld() = assertEquals(listOf(maria.copy(iban = "")), read(
        "Buchungstag;Wertstellung;Buchungstext;Auftraggeber / Begünstigter;Verwendungszweck;Kontonummer;BLZ;Betrag (EUR);Gläubiger-ID;Mandatsreferenz;Kundenreferenz",
        "05.12.2026;05.12.2026;GUTSCHRIFT;TEST Maria;RE TEST-1;TEST01;TESTBLZ;1.234,56;;;"))

    /** ING, with and without balance; „Valuta“ is also called „Wertstellungsdatum“. Source: title of gist.github.com/pce/bd8c3a1a3dadfd445aeb; konverter-pro.de/de/blog/ing-kontoauszug-exportieren. */
    @Test fun ing() {
        assertEquals(listOf(maria.copy(iban = "")), read("Umsatzanzeige;Datei erstellt am: 24.12.2026", "", "IBAN;DE00TESTEIGEN", "Saldo;2.000,00;EUR", "",
            "Buchung;Valuta;Auftraggeber/Empfänger;Buchungstext;Verwendungszweck;Betrag;Währung", "05.12.2026;05.12.2026;TEST Maria;Gutschrift;RE TEST-1;1.234,56;EUR"))
        assertEquals(listOf(maria.copy(iban = "")), read("Umsatzanzeige;Datei erstellt am: 24.12.2026",
            "Buchung;Wertstellungsdatum;Auftraggeber/Empfänger;Buchungstext;Verwendungszweck;Saldo;Währung;Betrag;Währung", "05.12.2026;05.12.2026;TEST Maria;Gutschrift;RE TEST-1;2.000,00;EUR;1.234,56;EUR"))
    }

    /** Commerzbank names no payer; the account in the file is the user's own. Source: konverter-pro.de/de/convert/commerzbank-kontoauszug-datev, github.com/nicolettas-muggelbude/RechnungsFee (README). */
    @Test fun commerzbank() = assertEquals(listOf(Seen(1234.56, "", "", "TEST Maria RE TEST-1")), read(
        "Buchungstag;Wertstellung;Umsatzart;Buchungstext;Betrag;Währung;IBAN Kontoinhaber;Kategorie", "05.12.2026;05.12.2026;Gutschrift;TEST Maria RE TEST-1;1234,56;EUR;DE00TESTEIGEN;"))

    /** The older Commerzbank file. Source: Python package beancount-commerzbank 0.2.1 (PyPI). */
    @Test fun commerzbankOld() = assertEquals(listOf(Seen(1234.56, "", "", "TEST Maria RE TEST-1")), read(
        "Buchungstag;Wertstellung;Umsatzart;Buchungstext;Betrag;Währung;Auftraggeberkonto;Bankleitzahl Auftraggeberkonto;IBAN Auftraggeberkonto;Kategorie",
        "05.12.2026;05.12.2026;Gutschrift;TEST Maria RE TEST-1;1234,56;EUR;TEST99;TESTBLZ;DE00TESTEIGEN;"))

    /** Postbank and Deutsche Bank. Source: github.com/nicolettas-muggelbude/RechnungsFee (README), github.com/Speicherstadt/haben, issue 1582. */
    @Test fun postbank() = assertEquals(listOf(maria), read(
        "Buchungstag;Wert;Umsatzart;Begünstigter / Auftraggeber;Verwendungszweck;IBAN / Kontonummer;BIC;Kundenreferenz;Mandatsreferenz;Gläubiger ID;Fremde Gebühren;Betrag;Abweichender Empfänger;Anzahl der Aufträge;Anzahl der Schecks;Soll;Haben;Währung",
        "5.12.2026;5.12.2026;SEPA Überweisung;TEST Maria;RE TEST-1;DE00TEST01;TESTBIC;;;;;1.234,56;;;;;1.234,56;EUR"))

    /** Their file until early 2024 names the amount only in „Soll“ and „Haben“: „Haben“ is money that came in. Source: the same issue. */
    @Test fun postbankOld() = assertEquals(listOf(maria), read(
        "Buchungstag;Wert;Umsatzart;Begünstigter / Auftraggeber;Verwendungszweck;IBAN;BIC;Kundenreferenz;Abweichender Auftraggeber;Soll;Haben;Währung",
        "05.12.2026;05.12.2026;SEPA Überweisung;TEST Maria;RE TEST-1;DE00TEST01;TESTBIC;;;;1.234,56;EUR", "06.12.2026;06.12.2026;SEPA Lastschrift;TEST Strom;Dezember;DE00TEST02;TESTBIC;;;-80,00;;EUR"))

    // ---- names below are from memory, without a source ----

    /** An amount in another currency beside the booked one. */
    @Test fun foreignAmount() = assertEquals(listOf(Seen(119.0, "TEST Maria", "", "RE TEST-1")), read(
        "Buchungstag;Name;Betrag in Fremdwährung;Betrag;Verwendungszweck", "05.12.2026;TEST Maria;999,00;119,00;RE TEST-1"))

    /** Only amounts that were not booked: the app asks and proposes none; everything else is filled in. */
    @Test fun noBookedAmountIsNotGuessed() {
        for (other in listOf("Betrag in Fremdwährung", "Originalbetrag", "Betrag Gebühr", "Saldo nach Umsatz", "Ursprungsbetrag")) {
            val csv = BankImport.parseCsv("Buchungstag;Name;$other;Verwendungszweck\n05.12.2026;TEST Maria;999,00;RE TEST-1".toByteArray())
            assertEquals(other, CsvMapping(0, -1, 1, -1, 3), BankImport.guessMapping(csv.header))
            assertEquals(emptyList<BankImport.Parsed>(), BankImport.rows(csv, BankImport.guessMapping(csv.header)!!))
        }
    }

    /** HypoVereinsbank without umlauts. */
    @Test fun namesWithoutUmlauts() = assertEquals(listOf(maria.copy(iban = "")), read(
        "Kontonummer;Buchungsdatum;Valuta;Empfaenger 1;Empfaenger 2;Verwendungszweck;Betrag;Waehrung", "TEST99;05.12.2026;05.12.2026;TEST Maria;;RE TEST-1;1.234,56;EUR"))

    @Test fun ownAccountByAnotherName() = assertEquals(listOf(maria), read(
        "Eigene IBAN;Eigener Kontoname;Buchungstag;IBAN;Name;Verwendungszweck;Betrag", "DE00TESTEIGEN;TEST Betrieb;05.12.2026;DE00TEST01;TEST Maria;RE TEST-1;1.234,56"))

    /** Right before and still right. */
    @Test fun othersStay() {
        assertEquals("Sparkasse MT940", listOf(maria.copy(iban = "")), read(
            "Auftragskonto;Buchungstag;Valutadatum;Buchungstext;Verwendungszweck;Beguenstigter/Zahlungspflichtiger;Kontonummer;BLZ;Betrag;Waehrung;Info",
            "TEST99;05.12.26;05.12.26;GUTSCHRIFT;RE TEST-1;TEST Maria;TEST01;TESTBLZ;1.234,56;EUR;Umsatz gebucht"))
        assertEquals("comdirect", listOf(Seen(1234.56, "", "", "TEST Maria RE TEST-1")), read(
            "Buchungstag;Wertstellung (Valuta);Vorgang;Buchungstext;Umsatz in EUR", "05.12.2026;05.12.2026;Übertrag;TEST Maria RE TEST-1;1.234,56"))
        assertEquals("Consorsbank", listOf(maria), read(
            "Buchung;Valuta;Sender / Empfänger;IBAN / Konto-Nr.;BIC / BLZ;Buchungstext;Verwendungszweck;Betrag in EUR", "05.12.2026;05.12.2026;TEST Maria;DE00TEST01;TESTBIC;Gutschrift;RE TEST-1;1.234,56"))
    }
}

/** What the app remembers for a bank, and the way out of a wrong choice. TEST data only. */
@RunWith(AndroidJUnit4::class)
class BankColumnsRememberedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @Before fun nothingStored() = runBlocking(kotlinx.coroutines.Dispatchers.IO) { app.database.clearAllTables() }

    /** [one] as versions before 772 stored it with the own bank as payer. */
    private fun storeOneTheOldWay() = runBlocking {
        BankImport.store(app, listOf(BankImport.Parsed(LocalDate.of(2026, 12, 5), 11.5, "TEST Volksbank", "DE00TESTEIGEN", "RE TEST-1")), "CSV")
    }
    private fun file(vararg lines: String) = Uri.fromFile(File(app.cacheDir, "TEST-${System.nanoTime()}.csv").apply { writeText(lines.joinToString("\n")) })
    private fun remember(csv: Uri, m: CsvMapping) = runBlocking { BankImport.rememberMapping(app, BankImport.parseCsv(File(csv.path!!).readBytes()), m) }
    private fun open(csv: Uri) = runBlocking { BankImport.openFrom(app, csv) }
    private fun lines() = runBlocking { app.database.bankLineDao().getAll() }.sortedBy { it.bookingDate }

    private val sparkasse = "Auftragskonto;Buchungstag;Verwendungszweck;Lastschrift Ursprungsbetrag;Beguenstigter/Zahlungspflichtiger;Kontonummer/IBAN;Betrag"
    private val volksbank = "IBAN Auftragskonto;Bankname Auftragskonto;Buchungstag;Name Zahlungsbeteiligter;IBAN Zahlungsbeteiligter;Verwendungszweck;Betrag"
    private val one = "DE00TESTEIGEN;TEST Volksbank;05.12.2026;TEST Maria;DE00TEST01;RE TEST-1;11,50"
    private val two = "DE00TESTEIGEN;TEST Volksbank;06.12.2026;TEST Bernd;DE00TEST02;RE TEST-2;22,50"

    @Test fun aRememberedChoiceThatReadsNothingIsAskedAgain() {
        val csv = file(sparkasse, "DE00TESTEIGEN;05.12.26;RE TEST-1;;TEST Maria;DE00TEST01;11,50")
        remember(csv, CsvMapping(1, 3, 4, 5, 2))
        assertTrue(open(csv) is Opened.NeedsMapping)
        assertEquals(0, lines().size)
    }

    /** A returned direct debit fills „Lastschrift Ursprungsbetrag“: then the wrong choice reads one line of many. */
    @Test fun aRememberedWrongAmountIsAskedAgainAlsoWhenItReadsALine() {
        val csv = file(sparkasse, "DE00TESTEIGEN;05.12.26;RE TEST-1;;TEST Maria;DE00TEST01;11,50", "DE00TESTEIGEN;06.12.26;Rückgabe;30,00;TEST Bernd;DE00TEST02;-33,50")
        remember(csv, CsvMapping(1, 3, 4, 5, 2))
        assertTrue(open(csv) is Opened.NeedsMapping)
        assertEquals("no line with the wrong amount", 0, lines().size)
    }

    /** A file in which everything is known stays quiet. */
    @Test fun aFileWithOnlyKnownLinesIsNotAskedAbout() {
        val csv = file(volksbank, one)
        remember(csv, CsvMapping(2, 6, 3, 4, 5))
        assertEquals(1, (open(csv) as Opened.Imported).result.added)
        val again = (open(csv) as Opened.Imported).result
        assertEquals(0 to 1, again.added to again.skipped)
    }

    /** The own bank as payer was proposed before. The right names come without a question, and nothing is stored twice. */
    @Test fun aRememberedOwnAccountAsPayerIsCorrectedAndNothingIsStoredTwice() {
        val before = CsvMapping(2, 6, 1, 0, 5)
        val first = file(volksbank, one)
        remember(first, before)
        storeOneTheOldWay()
        assertEquals(listOf("TEST Volksbank"), lines().map { it.counterparty })

        repeat(2) { round ->
            val result = (open(file(volksbank, one, two)) as Opened.Imported).result
            assertEquals("round $round", if (round == 0) 1 to 1 else 0 to 2, result.added to result.skipped)
        }
        assertEquals(listOf("TEST Volksbank", "TEST Bernd"), lines().map { it.counterparty })
        assertEquals("DE00TEST02", lines().last().iban)
    }

    /** Two equal payments, one of them stored with the old payer: the other one is new. */
    @Test fun equalPaymentsAreStillCounted() {
        val before = CsvMapping(2, 6, 1, 0, 5)
        val csv = file(volksbank, one, one)
        remember(csv, before)
        storeOneTheOldWay()
        val result = (open(csv) as Opened.Imported).result
        assertEquals(1 to 1, result.added to result.skipped)
    }

    // ---- known payments with the earlier choice (payer = own bank) ----
    private val before = CsvMapping(2, 6, 1, 0, 5)
    private val maria = one
    private val bernd = "DE00TESTEIGEN;TEST Volksbank;05.12.2026;TEST Bernd;DE00TEST02;RE TEST-1;11,50"
    private fun read(csv: Uri) = (open(csv) as Opened.Imported).result
    private fun known() = file(volksbank, maria).also { remember(it, before); storeOneTheOldWay() }

    /** Same day, amount and purpose, two payers; one of them is stored: exactly one is new, and only once. */
    @Test fun twoPayersWithTheSamePaymentOneOfThemStored() {
        known()
        val csv = file(volksbank, maria, bernd)
        assertEquals(1 to 1, read(csv).let { it.added to it.skipped })
        repeat(2) { assertEquals(0 to 2, read(csv).let { it.added to it.skipped }) }
        assertEquals(2, lines().size)
    }

    /** One more added by hand the old way, and one booked to an invoice: both account for a payment and stay as they are. */
    @Test fun addedByHandAndBookedLinesStay() {
        known()
        val dao = app.database.bankLineDao()
        val booked = runBlocking {
            BankImport.addAnyway(app, BankImport.Parsed(LocalDate.of(2026, 12, 5), 11.5, "TEST Volksbank", "DE00TESTEIGEN", "RE TEST-1"), "CSV")
            lines().single { !it.addedByHand }.let { it.copy(status = BankLineStatus.BOOKED.name, invoiceId = 7) }
        }
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            app.database.openHelper.writableDatabase.execSQL("UPDATE bank_lines SET status = 'BOOKED', invoiceId = 7 WHERE id = ${booked.id}")
        }
        val stored = lines()
        assertEquals(0 to 2, read(file(volksbank, maria, bernd)).let { it.added to it.skipped })
        assertEquals("nothing changed", stored, lines())
        assertEquals("the booked one is not offered again", listOf(true), runBlocking { dao.openIncoming() }.map { it.addedByHand })
        // A third one is new.
        assertEquals(1 to 2, read(file(volksbank, maria, bernd, maria)).let { it.added to it.skipped })
        assertEquals(booked, lines().single { it.id == booked.id })
    }

    /** After the correction the same file brings nothing and asks nothing. */
    @Test fun theSameFileAgainIsQuiet() {
        known()
        val csv = file(volksbank, maria, two)
        assertEquals(1, read(csv).added)
        repeat(2) { assertEquals(0 to 2, read(csv).let { it.added to it.skipped }) }
    }

    /** Columns chosen on purpose stay, also when the app would propose others today. */
    @Test fun aChoiceOfTheUserStays() {
        val csv = file(volksbank, maria)
        remember(csv, CsvMapping(2, 6, 5, -1, 3)) // purpose as payer, payer as purpose
        assertEquals(1, read(csv).added)
        assertEquals("RE TEST-1" to "TEST Maria", lines().single().let { it.counterparty to it.reference })
        assertEquals("", lines().single().iban)
        assertEquals(CsvMapping(2, 6, 5, -1, 3), runBlocking { BankImport.rememberedMapping(app, BankImport.parseCsv(File(csv.path!!).readBytes())) })
        assertEquals(0 to 1, read(csv).let { it.added to it.skipped })
    }

    /** The only amount there is one in another currency, and the user chose it: it stays, without a question each time. */
    @Test fun theOnlyAmountTheUserCouldChooseStays() {
        val csv = file("Buchungstag;Name;Betrag in Fremdwährung;Verwendungszweck", "05.12.2026;TEST Maria;11,50;RE TEST-1")
        remember(csv, CsvMapping(0, 2, 1, -1, 3))
        assertEquals(1, read(csv).added)
    }

    /** Only lines from a CSV were stored with the wrong payer. A CAMT line with the bank's name (interest, say) is another payment. */
    @Test fun aCamtLineIsNotTakenForACsvOne() {
        val csv = file(volksbank, maria)
        remember(csv, before)
        runBlocking { BankImport.store(app, listOf(BankImport.Parsed(LocalDate.of(2026, 12, 5), 11.5, "TEST Volksbank", "", "RE TEST-1")), "CAMT") }
        assertEquals(1 to 0, read(csv).let { it.added to it.skipped })
        // The same payment from a CAMT file, with the right name, is known.
        runBlocking { BankImport.store(app, listOf(BankImport.Parsed(LocalDate.of(2026, 12, 6), 22.5, "TEST Bernd", "", "RE TEST-2")), "CAMT") }
        assertEquals(0 to 2, read(file(volksbank, maria, two)).let { it.added to it.skipped })
    }

    // ---- the user chooses other columns than before (after a question) ----
    private fun choose(csv: Uri, m: CsvMapping) = runBlocking { BankImport.importCsv(app, BankImport.parseCsv(File(csv.path!!).readBytes()), m)!! }

    /** Another payer column chosen: what was stored with the first choice stays known, in this file and in every later one. */
    @Test fun otherColumnsChosenBringNothingTwice() {
        val first = file(volksbank, one, two)
        assertEquals(2, choose(first, CsvMapping(2, 6, 5, -1, -1)).added) // purpose as payer
        assertEquals(0 to 1, choose(file(volksbank, one), CsvMapping(2, 6, 3, 4, 5)).let { it.added to it.skipped })
        assertEquals("not in the file above, but in the next one", 0 to 2, read(first).let { it.added to it.skipped })
        assertEquals("a third choice", 0 to 2, choose(first, CsvMapping(2, 6, 3, -1, 5)).let { it.added to it.skipped })
        assertEquals("and back to the first", 0 to 2, choose(first, CsvMapping(2, 6, 5, -1, -1)).let { it.added to it.skipped })
        assertEquals(2, lines().size)
    }

    /** The same with two equal payments: one stored with the first choice, so exactly one is new. */
    @Test fun otherColumnsChosenStillCountEqualPayments() {
        choose(file(volksbank, one), CsvMapping(2, 6, 5, -1, -1))
        val csv = file(volksbank, one, one)
        assertEquals(1 to 1, choose(csv, CsvMapping(2, 6, 3, 4, 5)).let { it.added to it.skipped })
        repeat(2) { assertEquals(0 to 2, read(csv).let { it.added to it.skipped }) }
    }

    /** Another date column (value date first, booking date now) is the same payment. */
    @Test fun anotherDateColumnBringsNothingTwice() {
        val csv = file("Buchungstag;Valuta;Name;Verwendungszweck;Betrag", "05.12.2026;07.12.2026;TEST Maria;RE TEST-1;11,50")
        choose(csv, CsvMapping(1, 4, 2, -1, 3))
        assertEquals(0 to 1, choose(csv, CsvMapping(0, 4, 2, -1, 3)).let { it.added to it.skipped })
    }

    /** A wrong amount is no reason to leave out the right one. */
    @Test fun aLineWithTheWrongAmountDoesNotHideTheRightOne() {
        val csv = file("Buchungsdatum;Originalbetrag;Name;Verwendungszweck;Betrag", "05.12.2026;50,00;TEST Maria;RE TEST-1;46,10")
        choose(csv, CsvMapping(0, 1, 2, -1, 3))
        assertEquals(1 to 0, choose(csv, CsvMapping(0, 4, 2, -1, 3)).let { it.added to it.skipped })
        assertEquals(0 to 1, read(csv).let { it.added to it.skipped })
    }

    /** Nothing read with the new choice, then the app is closed: as if nothing had been chosen, and the next try brings nothing twice. */
    @Test fun aChoiceThatReadsNothingLeavesEverythingAsItWas() {
        val csv = file("Buchungsdatum;Originalbetrag;Name;Verwendungszweck;Betrag;Leer", "05.12.2026;11,50;TEST Maria;RE TEST-1;11,50;")
        val first = CsvMapping(0, 1, 3, -1, 2)
        choose(csv, first)
        val parsed = BankImport.parseCsv(File(csv.path!!).readBytes())
        assertEquals(null, runBlocking { BankImport.importCsv(app, parsed, first.copy(amount = 5)) })
        val asked = open(csv) as Opened.NeedsMapping
        assertEquals(first, asked.last)
        assertEquals("only the amount is changed", first.copy(amount = 4), BankImport.repaired(parsed, first))
        repeat(2) { assertEquals(0 to 1, choose(csv, first.copy(amount = 4)).let { it.added to it.skipped }) }
        assertEquals(0 to 1, read(csv).let { it.added to it.skipped })
    }

    /** Four equal payments: one booked, one ignored, one added by hand, one open. All four stay as they are, a fifth one is new. */
    @Test fun equalPaymentsKeepWhatWasDoneWithThem() {
        val first = CsvMapping(2, 6, 5, -1, -1)
        val csv = file(volksbank, one, one, one)
        choose(csv, first)
        runBlocking { BankImport.addAnyway(app, BankImport.rows(BankImport.parseCsv(File(csv.path!!).readBytes()), first).first(), "CSV") }
        val ids = lines().filter { !it.addedByHand }.map { it.id }
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            app.database.openHelper.writableDatabase.execSQL("UPDATE bank_lines SET status = 'BOOKED', invoiceId = 7 WHERE id = ${ids[0]}")
            app.database.openHelper.writableDatabase.execSQL("UPDATE bank_lines SET status = 'IGNORED' WHERE id = ${ids[1]}")
        }
        val stored = lines().toSet()
        assertEquals(4, stored.size)
        val four = file(volksbank, one, one, one, one)
        assertEquals(0 to 4, choose(four, CsvMapping(2, 6, 3, 4, 5)).let { it.added to it.skipped })
        repeat(2) { assertEquals(0 to 4, read(four).let { it.added to it.skipped }) }
        assertEquals("nothing changed", stored, lines().toSet())
        assertEquals(1 to 4, read(file(volksbank, one, one, one, one, one)).let { it.added to it.skipped })
        assertTrue(lines().containsAll(stored))
    }

    /** Overlapping files, equal payments and other columns in any order: every payment is stored exactly once. */
    @Test fun whateverIsChosenEveryPaymentIsStoredOnce() {
        val header = "Buchungstag;Valuta;Bankname Auftragskonto;IBAN Auftragskonto;Name;IBAN;Buchungstext;Verwendungszweck;Originalbetrag;Betrag"
        for (seed in 1..150) {
            nothingStored()
            val rnd = kotlin.random.Random(seed)
            fun day(d: Int) = "%02d.12.2026".format(d)
            val rows = List(rnd.nextInt(2, 9)) { rnd.nextInt(1, 12) }.sorted().map { d ->
                val amount = listOf("11,50", "-20,00").random(rnd)
                d to listOf(day(d), day(d + rnd.nextInt(0, 2)), "TEST Bank", "DE00TESTEIGEN", listOf("TEST Maria", "TEST Bernd").random(rnd), "DE00TEST0" + rnd.nextInt(1, 3),
                    "GUTSCHRIFT", "RE TEST-" + rnd.nextInt(1, 3), amount, amount).joinToString(";")
            }
            val stored = HashSet<Int>()
            repeat(5) { step ->
                // A statement holds whole days.
                val from = rnd.nextInt(1, 12); val days = from..rnd.nextInt(from, 13)
                val inFile = rows.indices.filter { rows[it].first in days }.ifEmpty { return@repeat }
                val csv = file(header, *inFile.map { rows[it].second }.toTypedArray())
                val any = CsvMapping(0, listOf(8, 9).random(rnd), listOf(2, 4, 6, -1).random(rnd), listOf(3, 5, -1).random(rnd), listOf(7, 6, -1).random(rnd))
                val result = if (stored.isEmpty() || rnd.nextInt(3) == 0) choose(csv, any) else when (val o = open(csv)) {
                    is Opened.Imported -> o.result
                    is Opened.NeedsMapping -> choose(csv, BankImport.repaired(o.csv, o.last!!)!!)
                }
                assertEquals("seed $seed, step $step", inFile.count { it !in stored }, result.added)
                stored += inFile
                assertEquals("seed $seed, step $step", stored.size, lines().size)
            }
        }
    }

    @Test fun aFileWithoutAnyLineSaysSo() {
        val e = runCatching { open(file(volksbank)) }.exceptionOrNull()
        assertTrue("$e", e is BankImport.NotReadable && "keine Buchungen" in e.message!!)
    }
}
