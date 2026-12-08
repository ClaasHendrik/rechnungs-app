package de.chc.rechnung.pc

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.domain.backup.PcExport
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * The TEST "Stand" for the desktop session (request R2, 06.12.2026): every document type the PC file
 * carries, plus receipts, a bank statement, a received e-invoice and an imported old invoice.
 * TEST data only — every customer, supplier and the business itself carry the TEST prefix.
 */
object PcFixtureSeed {
    const val PASSWORD = "TEST-Passwort-2026"
    val NOV = LocalDate.of(2026, 11, 1)

    data class Ids(val kuInvoice: Long, val vatInvoice: Long, val cancelled: Long, val storno: Long, val offer: Long, val order: Long, val reminder: Long, val imported: Long)

    suspend fun seed(app: RechnungApp): Ids {
        GuideSeed.base(app)
        val db = app.database
        // GuideSeed's sample customers carry plain names; prefix them so nothing here looks like real data.
        db.customerDao().getAll().filter { !it.name.startsWith("TEST") }.forEach { db.customerDao().upsert(it.copy(name = "TEST " + it.name)) }
        val s0 = app.settingsRepository.settingsFlow.first()
        app.settingsRepository.save(s0.copy(businessName = "TEST " + s0.businessName.removePrefix("TEST "), eInvoice = true))
        app.settingsRepository.saveDatev(DatevSettings(beraterNr = "29098", mandantNr = "55003"))
        val anna = GuideSeed.addCustomer(app, Customer(customerNumber = "10101", name = "TEST Anna Holz", street = "Testweg", houseNumber = "3", postalCode = "67471", city = "Elmstein", email = "test@example.org"))
        val firma = GuideSeed.addCustomer(app, Customer(customerNumber = "10102", name = "TEST Firma Ofenbau GmbH", street = "Teststraße", houseNumber = "9", postalCode = "67466", city = "Lambrecht"))

        // 1. Kleinunternehmer invoice (with a partial payment and later a reminder).
        val ku = app.invoiceRepository.finalize(GuideSeed.draft(app, anna, 3.0), NOV.plusDays(2)).id
        db.paymentDao().upsert(Payment(invoiceId = ku, amount = 100.0, date = NOV.plusDays(10), note = "TEST Teilzahlung"))
        // 2. Invoice with VAT: switch the business to regular taxation for this one invoice, then back.
        val s1 = app.settingsRepository.settingsFlow.first()
        app.settingsRepository.save(s1.copy(isKleinunternehmer = false))
        val vat = app.invoiceRepository.finalize(GuideSeed.draft(app, firma, 5.0), NOV.plusDays(5)).id
        db.paymentDao().upsert(Payment(invoiceId = vat, amount = 200.0, date = NOV.plusDays(12), note = "TEST Anzahlung"))
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = true))
        // 3. An invoice cancelled with a Stornorechnung.
        val cancelled = app.invoiceRepository.finalize(GuideSeed.draft(app, anna, 1.0), NOV.plusDays(6)).id
        val storno = app.invoiceRepository.cancelWithStornoInvoice(cancelled, NOV.plusDays(8))

        // 4. Offer.
        val offerDraft = app.offerRepository.newDraft(firma, NOV.plusDays(1)).copy(introText = "TEST Angebot")
        val offerId = app.offerRepository.saveDraft(offerDraft, listOf(
            OfferLineItem(offerId = 0, position = 0, description = "TEST Buche ofenfertig", quantity = 10.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED)
        ))
        app.offerRepository.finalize(offerId, NOV.plusDays(1))

        // 5. Order with a delivery note.
        val orderId = app.orderRepository.save(
            Order(customerId = anna, orderDate = NOV.plusDays(3), notes = "TEST Auftrag", bestaetigtAt = null, geliefertAt = NOV.plusDays(4)),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Eiche ofenfertig", quantity = 2.0, unit = "Ster", unitPriceNet = 105.0, taxRateType = TaxRateType.REDUCED))
        )
        app.orderRepository.deliveryNoteNumber(orderId, app.settingsRepository.settingsFlow.first().numberSeriesCode, NOV.plusDays(4))

        // 6. Reminder on the Kleinunternehmer invoice.
        val reminder = Reminders.create(app, ku, NOV.plusDays(25), 7, 0.0).id

        // 7. Two receipts with photo, one bank statement.
        for ((i, e) in listOf(
            Expense(date = NOV.plusDays(7), supplier = "TEST Tankstelle", gross = 80.5, category = "FUEL"),
            Expense(date = NOV.plusDays(14), supplier = "TEST Baumarkt", gross = 49.99, category = "TOOLS", paidWith = "BANK")
        ).withIndex()) {
            val id = Belege.saveExpense(app, e, null)
            val name = "beleg_test_$i.jpg"
            Belege.file(app, name).writeBytes(TINY_JPEG)
            db.expenseDao().let { it.upsert(it.getById(id)!!.copy(fileName = name)) }
        }
        Belege.file(app, "ka_test_2026_11.pdf").writeBytes(PLACEHOLDER_PDF("TEST Kontoauszug 11/2026"))
        db.bankStatementDao().upsert(BankStatement(year = 2026, month = 11, fileName = "ka_test_2026_11.pdf"))

        // 8. A received e-invoice (public XRechnung sample) and an imported old invoice.
        ReceivedInvoices.add(app, javaClass.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes(), "TEST-Eingangsrechnung.xml")
        val imported = ImportedInvoices.create(app, anna, "TEST-2025-017", LocalDate.of(2025, 12, 3), 240.0, 14,
            ImportedInvoices.PaidState.PAID, 240.0, LocalDate.of(2025, 12, 10), null)

        return Ids(ku, vat, cancelled, storno, offerId, orderId, reminder, imported)
    }

    /** Stand-in for the PDFs (Robolectric has no android.graphics.pdf): a small valid PDF naming the document. */
    val PlaceholderRenderer = PcExport.Renderer { _, d ->
        PcExport.Rendered(PLACEHOLDER_PDF("TEST Platzhalter ${d.type} ${d.number}" + (d.level?.let { " Stufe $it" } ?: "")),
            zugferd = d.type == PcExport.DocType.INVOICE || d.type == PcExport.DocType.STORNO)
    }

    /** Minimal one-page PDF with one line of text. Byte offsets in the xref table are computed. */
    fun PLACEHOLDER_PDF(text: String): ByteArray {
        val safe = text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)").filter { it.code in 32..126 }
        val stream = "BT /F1 14 Tf 60 780 Td ($safe) Tj ET"
        val objs = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>",
            "<< /Length ${stream.length} >>\nstream\n$stream\nendstream",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
        )
        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = objs.mapIndexed { i, o -> sb.length.also { sb.append("${i + 1} 0 obj\n$o\nendobj\n") } }
        val xref = sb.length
        sb.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { sb.append("%010d 00000 n \n".format(it)) }
        sb.append("trailer\n<< /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    /** 1×1 grey JPEG — the receipt "photo". */
    val TINY_JPEG: ByteArray = java.util.Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAAMCAgICAgMCAgIDAwMDBAYEBAQEBAgGBgUGCQgKCgkICQkKDA8MCgsOCwkJDRENDg8QEBEQCgwSExIQEw8QEBD/" +
            "yQALCAABAAEBAREA/8wABgAQEAX/2gAIAQEAAD8A0s8g/9k="
    )
}
