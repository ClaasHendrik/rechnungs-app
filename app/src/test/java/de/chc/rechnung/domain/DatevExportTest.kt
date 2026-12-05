package de.chc.rechnung.domain

import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/** DATEV-Format (EXTF) generator rules, reference docs/datev/DATEV_Integration_Reference.md §1 and §5. TEST data only. */
class DatevExportTest {

    private val settings = DatevSettings(beraterNr = "29098", mandantNr = "55003")
    private val created = LocalDateTime.of(2026, 12, 5, 14, 4, 40, 439_000_000)

    private val maria = Customer(id = 1, name = "TEST Maria Muster", street = "Waldweg", houseNumber = "3", postalCode = "12345", city = "Musterstadt", customerNumber = "10001")
    private val gasthaus = Customer(id = 2, name = "TEST Gasthaus \"Zum Wald\"", street = "Hauptstraße", houseNumber = "1", postalCode = "12345", city = "Musterstadt",
        customerNumber = "10002", taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, vatId = "DE123456789")
    private val odd = Customer(id = 3, name = "TEST Alter Kunde", customerNumber = "90001")

    private fun inv(id: Long, no: String, date: LocalDate, c: Customer, ku: Boolean = true, cancels: Long? = null,
                    status: InvoiceStatus = InvoiceStatus.FINALIZED, terms: PaymentTerms = PaymentTerms.DAYS, imported: Boolean = false) =
        Invoice(id = id, invoiceNumber = no, customerId = c.id, templateId = 1, invoiceDate = date, status = status, kleinunternehmerAtIssue = ku,
            customerNumber = c.customerNumber, cancelsInvoiceId = cancels, paymentTerms = terms, isImported = imported,
            importedGrossTotal = if (imported) 50.0 else null)

    private fun line(invId: Long, qty: Double, price: Double, rate: TaxRateType = TaxRateType.STANDARD) =
        InvoiceLineItem(invoiceId = invId, position = 1, description = "TEST Brennholz", quantity = qty, unitPriceNet = price, taxRateType = rate)

    private fun bundle(i: Invoice, c: Customer, vararg lines: InvoiceLineItem, payments: List<Payment> = emptyList()) =
        TaxAdvisorExport.InvoiceBundle(i, lines.toList(), payments, c)

    private fun lines(bytes: ByteArray) = String(bytes, DatevExport.CP1252).split("\r\n").filter { it.isNotEmpty() }

    // ------------------------------------------------------------ field rules

    @Test fun amountsArePositiveWithDecimalComma() {
        assertEquals("1234,50", DatevExport.amount(BigDecimal("1234.5")))
        assertEquals("80,00", DatevExport.amount(BigDecimal("-80")))
        assertEquals("0,01", DatevExport.amount(BigDecimal("0.005")))
        assertTrue(DatevExport.amount(BigDecimal("1234567.89")).matches(Regex("""\d{1,10},\d{2}""")))
    }

    @Test fun textIsQuotedSanitisedAndCut() {
        assertEquals("\"Gasthaus \"\"Zum Wald\"\"\"", DatevExport.text("Gasthaus \"Zum Wald\""))
        assertEquals("\"a b\"", DatevExport.text("a\r\nb"))
        assertEquals("\"abc\"", DatevExport.text("abcdef", 3))
        assertEquals("\"\"", DatevExport.text(null))
    }

    @Test fun belegfeldOnlyAllowedCharacters() {
        assertEquals("2026-001", DatevExport.belegfeld("2026-001"))
        assertEquals("RE-2026-0001-A", DatevExport.belegfeld("RE 2026.0001,A"))
        assertEquals("Mueller-1", DatevExport.belegfeld("Müller 1"))
        assertEquals(36, DatevExport.belegfeld("x".repeat(50)).length)
        assertTrue(DatevExport.belegfeld("a;b:c\"d").matches(Regex("""[A-Za-z0-9_$&%*+\-/]*""")))
    }

    @Test fun datesAndRanges() {
        assertEquals("0302", DatevExport.ttmm(LocalDate.of(2026, 2, 3)))
        assertEquals(LocalDate.of(2026, 1, 1), DatevExport.fiscalYearStart(LocalDate.of(2026, 8, 15), 1))
        assertEquals(LocalDate.of(2025, 7, 1), DatevExport.fiscalYearStart(LocalDate.of(2026, 3, 15), 7))
        assertEquals(10000L..69999L, DatevExport.debtorRange(4))
        assertEquals(100000L..699999L, DatevExport.debtorRange(5))
        assertEquals(10001L, DatevExport.debtorAccount("10001", 4))
        assertNull(DatevExport.debtorAccount("90001", 4))
        assertNull(DatevExport.debtorAccount("K-17", 4))
        assertNull(DatevExport.debtorAccount(null, 4))
    }

    @Test fun headerHas31FieldsAndColumnRowsMatchSpec() {
        val h = DatevExport.header(21, "Buchungsstapel", 13, created, settings, LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28), "Rechnungsausgang 02/2026")
        assertEquals(
            "\"EXTF\";700;21;\"Buchungsstapel\";13;20261205140440439;;\"RE\";\"\";\"\";29098;55003;20260101;4;20260201;20260228;" +
                "\"Rechnungsausgang 02/2026\";\"\";1;0;0;\"EUR\";;\"\";;;\"03\";;;\"\";\"\"", h)
        assertEquals(125, DatevExport.BOOKING_COLUMNS.split(";").size)
        assertEquals(254, DatevExport.DEBTOR_COLUMNS.size)
        val d = DatevExport.header(16, "Debitoren/Kreditoren", 5, created, settings, LocalDate.of(2026, 1, 1))
        assertEquals("\"EXTF\";700;16;\"Debitoren/Kreditoren\";5;20261205140440439;;\"RE\";\"\";\"\";29098;55003;20260101;4;;;\"\";\"\";;;;\"EUR\";;\"\";;;\"03\";;;\"\";\"\"", d)
    }

    @Test fun settingsSwitchSkrKeepsCustomAccounts() {
        val s = settings.copy(revenue19 = "8401").withSkr(DatevSettings.Skr.SKR04)
        assertEquals("8401", s.revenue19)
        assertEquals("4185", s.revenueKleinunternehmer)
        assertEquals("1600", s.cashAccount)
        assertEquals(s, DatevSettings.fromMap(s.toMap()))
    }

    // ------------------------------------------------------------ bookings

    @Test fun notConfiguredGivesNoFilesButANote() {
        val r = DatevExport.build(listOf(bundle(inv(1, "2026-001", LocalDate.of(2026, 2, 3), maria), maria, line(1, 2.0, 80.0))), emptyList(),
            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), DatevSettings(), created)
        assertTrue(r.files.isEmpty())
        assertTrue(r.notes.single().text.contains("Beraternummer"))
    }

    @Test fun kleinunternehmerInvoiceAndStorno() {
        val a = bundle(inv(1, "2026-001", LocalDate.of(2026, 2, 3), maria, status = InvoiceStatus.CANCELLED), maria, line(1, 2.0, 80.0))
        val st = bundle(inv(2, "2026-002", LocalDate.of(2026, 2, 10), maria, cancels = 1, status = InvoiceStatus.CANCELLED), maria, line(2, -2.0, 80.0))
        val r = DatevExport.build(listOf(a, st), listOf(a, st), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), settings, created)
        val file = r.files.first { it.first == "EXTF_Buchungsstapel_Rechnungen_2026-02.csv" }
        val rows = lines(file.second)
        assertEquals(4, rows.size)
        rows.drop(2).forEach { assertEquals(125, it.split(";").size) }
        val f1 = rows[2].split(";"); val f2 = rows[3].split(";")
        assertEquals(listOf("160,00", "\"S\"", "\"EUR\""), f1.take(3))
        assertEquals("10001", f1[6]); assertEquals("8195", f1[7]); assertEquals("0302", f1[9]); assertEquals("\"2026-001\"", f1[10])
        assertEquals("\"\"", f1[8]) // no BU key
        assertEquals("0", f1[113]) // not locked
        assertEquals(listOf("160,00", "\"H\""), f2.take(2))
        assertTrue(f2[13], f2[13].startsWith("\"Storno 2026-002 zu 2026-001"))
        assertEquals(2, r.bookingCount)
        // Customer master data with the debtor account.
        val deb = lines(r.files.first { it.first == "EXTF_Debitoren_Kreditoren.csv" }.second)
        assertEquals(3, deb.size)
        val d = deb[2].split(";")
        assertEquals(254, d.size)
        assertEquals("10001", d[0]); assertEquals("\"0\"", d[6]); assertEquals("\"TEST Maria Must\"", d[7])
        assertEquals("\"Waldweg 3\"", d[15]); assertEquals("\"12345\"", d[17]); assertEquals("\"DE\"", d[19]); assertEquals("1", d[25])
        assertEquals("\"\"", d[28]) // no phone on purpose
    }

    @Test fun regularInvoiceSplitsByRateAndUsesFallbackDebtor() {
        val i = inv(5, "2026-010", LocalDate.of(2026, 3, 1), gasthaus, ku = false)
        val b = bundle(i, gasthaus, line(5, 1.0, 100.0, TaxRateType.STANDARD), line(5, 1.0, 50.0, TaxRateType.REDUCED))
        val o = bundle(inv(6, "2026-011", LocalDate.of(2026, 3, 2), odd), odd, line(6, 1.0, 30.0))
        val r = DatevExport.build(listOf(b, o), listOf(b, o), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31), settings, created)
        val rows = lines(r.files.first { it.first.contains("Rechnungen_2026-03") }.second).drop(2).map { it.split(";") }
        assertTrue(rows.any { it[0] == "119,00" && it[7] == "8400" && it[6] == "10002" })
        assertTrue(rows.any { it[0] == "53,50" && it[7] == "8300" })
        assertTrue(rows.any { it[0] == "30,00" && it[6] == "10000" })
        assertTrue(r.notes.any { it.level == DatevExport.Level.WARNING && it.text.contains("90001") })
        val deb = lines(r.files.first { it.first.startsWith("EXTF_Debitoren") }.second).drop(2).map { it.split(";") }
        assertEquals(listOf("10002"), deb.map { it[0] }) // fallback debtor is not exported as master data
        assertEquals("\"2\"", deb[0][6]); assertEquals("\"DE\"", deb[0][8]); assertEquals("\"123456789\"", deb[0][9])
    }

    @Test fun importedInvoicesAreLeftOutWithNote() {
        val imp = bundle(inv(7, "ALT-1", LocalDate.of(2026, 1, 5), maria, imported = true), maria)
        val r = DatevExport.build(listOf(imp), listOf(imp), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), settings, created)
        assertTrue(r.files.isEmpty())
        assertTrue(r.notes.any { it.text.contains("importierte Altrechnung") })
    }

    @Test fun paymentModes() {
        val cashInv = inv(8, "2026-020", LocalDate.of(2026, 4, 1), maria, terms = PaymentTerms.CASH_ON_DELIVERY)
        val bankInv = inv(9, "2026-021", LocalDate.of(2026, 4, 2), maria)
        val cash = bundle(cashInv, maria, line(8, 1.0, 100.0), payments = listOf(Payment(invoiceId = 8, amount = 100.0, date = LocalDate.of(2026, 4, 1))))
        val bank = bundle(bankInv, maria, line(9, 1.0, 40.0), payments = listOf(Payment(invoiceId = 9, amount = 40.0, date = LocalDate.of(2026, 4, 20))))
        val from = LocalDate.of(2026, 4, 1); val to = LocalDate.of(2026, 4, 30)
        fun payRows(mode: DatevSettings.PaymentsMode) = DatevExport.build(listOf(cash, bank), listOf(cash, bank), from, to, settings.copy(payments = mode), created)
            .files.filter { it.first.contains("Zahlungen") }.flatMap { lines(it.second).drop(2) }.map { it.split(";") }
        assertTrue(payRows(DatevSettings.PaymentsMode.NONE).isEmpty())
        val c = payRows(DatevSettings.PaymentsMode.CASH)
        assertEquals(1, c.size)
        assertEquals(listOf("100,00", "\"S\""), c[0].take(2)); assertEquals("1000", c[0][6]); assertEquals("10001", c[0][7]); assertEquals("\"2026-020\"", c[0][10])
        val all = payRows(DatevSettings.PaymentsMode.ALL)
        assertEquals(2, all.size)
        assertTrue(all.any { it[6] == "1200" && it[0] == "40,00" })
    }

    @Test fun settingsProblemsDetectWrongLengths() {
        assertTrue(DatevExport.settingsProblems(settings).isEmpty())
        assertFalse(DatevExport.settingsProblems(settings.copy(revenue19 = "84000")).isEmpty())
        assertFalse(DatevExport.settingsProblems(settings.copy(fallbackDebtor = "9999")).isEmpty())
    }

    /** Writes sample files to build/datev-samples for a check with DATEV's Prüfprogramm (TEST data). */
    @Test fun writeSamples() {
        val a = bundle(inv(1, "2026-001", LocalDate.of(2026, 2, 3), maria, status = InvoiceStatus.CANCELLED), maria, line(1, 2.0, 80.0),
            payments = emptyList())
        val st = bundle(inv(2, "2026-002", LocalDate.of(2026, 2, 10), maria, cancels = 1, status = InvoiceStatus.CANCELLED), maria, line(2, -2.0, 80.0))
        val c = bundle(inv(3, "2026-003", LocalDate.of(2026, 2, 14), gasthaus, terms = PaymentTerms.CASH_ON_DELIVERY), gasthaus, line(3, 3.0, 75.0),
            payments = listOf(Payment(invoiceId = 3, amount = 225.0, date = LocalDate.of(2026, 2, 14))))
        val d = bundle(inv(4, "2026-004", LocalDate.of(2026, 3, 2), maria), maria, line(4, 1.5, 80.0),
            payments = listOf(Payment(invoiceId = 4, amount = 120.0, date = LocalDate.of(2026, 3, 20))))
        val list = listOf(a, st, c, d)
        val r = DatevExport.build(list, list, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), settings.copy(payments = DatevSettings.PaymentsMode.ALL), created)
        val dir = File("build/datev-samples").apply { deleteRecursively(); mkdirs() }
        r.files.forEach { (name, bytes) -> File(dir, name).writeBytes(bytes) }
        File(dir, "Liesmich_DATEV.txt").writeText(DatevExport.readme(settings.copy(payments = DatevSettings.PaymentsMode.ALL), r).replace("\n", "\r\n"))
        assertEquals(5, r.files.size)
    }
}
