package de.chc.rechnung.load

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.einkauf.ProductSource
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.einkauf.PurchaseOrderLine
import de.chc.rechnung.einkauf.PurchaseOrderStatus
import de.chc.rechnung.einkauf.StockItem
import de.chc.rechnung.termine.Appointment
import de.chc.rechnung.termine.AppointmentWorker
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import java.time.LocalDate
import kotlin.random.Random

/**
 * C7 load test: a TEST business after ten years. Deterministic (fixed seed). Every name starts with "TEST".
 * The counts named in the work package are fixed; the others are assumptions and listed in the report.
 */
object TenYearData {
    data class Scale(
        val customers: Int = 1500, val suppliers: Int = 120, val products: Int = 300,
        val invoices: Int = 5000, val openShare: Double = 0.05, val orders: Int = 3000, val offers: Int = 1500,
        val projects: Int = 600, val timeEntries: Int = 10_000, val receipts: Int = 3000, val bankLines: Int = 20_000,
        val receivedInvoices: Int = 1000, val purchaseOrders: Int = 800, val appointments: Int = 5000,
        /** Over how long the documents are spread, and from when. */
        val days: Int = 3650, val start: LocalDate = LocalDate.of(2017, 1, 2),
    )

    private val FIRST = listOf("Maximilian", "Christiane", "Wolfgang", "Annemarie", "Sebastian", "Katharina", "Friedrich", "Johanna")
    private val LAST = listOf("Mustermann", "Schmidt-Beispiel", "Musterberger", "Probstheim", "Testhausen", "Beispielmeier")
    private val STREETS = listOf("Obere Bahnhofstraße", "Am Sportplatz", "Lindenweg", "Kirchgasse", "Industriestraße")
    private val CITIES = listOf("Neustadt an der Weinstraße", "Musterdorf", "Beispielstadt", "Waldhausen", "Elmstein")
    private val GOODS = listOf("Brennholz Buche 33 cm, ofenfertig getrocknet", "Brennholz Eiche 25 cm, gespalten",
        "Anzündholz im Netz, 8 kg", "Holzbriketts Hartholz, Paket 10 kg", "Anfahrt und Lieferung frei Haus", "Stapeln vor Ort")

    suspend fun fill(app: RechnungApp, s: Scale = Scale(), seed: Int = 7) {
        val r = Random(seed)
        val db = app.database
        val start = s.start
        fun day(i: Int, of: Int) = start.plusDays(i.toLong() * s.days / of)
        fun <T> List<T>.any() = this[r.nextInt(size)]
        fun price() = (r.nextInt(500, 25_000)) / 100.0

        val template = db.invoiceTemplateDao().getDefault()!!.id
        val customers = db.withTransaction {
            (1..s.customers).map { i ->
                db.customerDao().upsert(Customer(
                    customerNumber = "${20000 + i}", name = "TEST ${FIRST.any()} ${LAST.any()} $i", street = STREETS.any(),
                    houseNumber = "${r.nextInt(1, 99)}", postalCode = "67${r.nextInt(100, 999)}", city = CITIES.any(),
                    email = "kunde$i@beispiel.example", phone = "+49 6325 ${r.nextInt(100000, 999999)}",
                    notes = if (i % 5 == 0) "TEST Hofeinfahrt links, bitte vorher anrufen." else ""))
            }
        }
        val suppliers = db.withTransaction {
            (1..s.suppliers).map { i ->
                db.customerDao().upsert(Customer(customerNumber = "${70000 + i}", name = "TEST Sägewerk ${LAST.any()} GmbH $i",
                    street = STREETS.any(), houseNumber = "${r.nextInt(1, 99)}", postalCode = "67${r.nextInt(100, 999)}", city = CITIES.any(),
                    email = "bestellung$i@lieferant.example", contactRole = ContactRole.LIEFERANT, iban = "DE021203000000002020" + "%02d".format(i % 100)))
            }
        }
        val products = db.withTransaction {
            (1..s.products).map { i ->
                val bought = i % 3 == 0
                db.productDao().upsert(Product(name = "TEST ${GOODS.any()} Nr. $i", description = "TEST Beschreibung für Artikel $i, ofenfertig, geliefert",
                    unit = if (i % 20 == 0) "Std." else "SRM", defaultUnitPriceNet = price(), catalogGroup = "Brennholz",
                    productUse = if (bought) ProductUse.BEIDES else ProductUse.VERKAUF, purchasePriceNet = if (bought) price() else null))
            }
        }
        db.withTransaction {
            products.filterIndexed { i, _ -> i % 3 == 2 }.forEach { p ->
                db.einkaufDao().upsertSource(ProductSource(productId = p, supplierId = suppliers.any(), supplierItemNumber = "A-$p", purchasePriceNet = price(), preferred = true))
                db.lagerDao().upsertItem(StockItem(p, tracked = true, minStock = 5.0, trackedSince = start))
            }
        }

        // Invoices: numbered, with three lines on average; the last [openShare] stay unpaid.
        val invoices = ArrayList<Long>(s.invoices)
        val open = (s.invoices * s.openShare).toInt()
        db.withTransaction {
            for (i in 0 until s.invoices) {
                val date = day(i, s.invoices)
                val draft = Invoice(customerId = customers.any(), templateId = template, invoiceDate = date, performanceDate = date,
                    invoiceNumber = null, status = InvoiceStatus.DRAFT)
                val id = db.invoiceDao().upsert(draft)
                var total = 0.0
                db.invoiceLineItemDao().upsertAll((1..r.nextInt(1, 6)).map { pos ->
                    val q = r.nextInt(1, 12).toDouble(); val p = price(); total += q * p
                    InvoiceLineItem(invoiceId = id, position = pos, description = GOODS.any(), quantity = q, unit = "SRM", unitPriceNet = p, taxRateType = TaxRateType.STANDARD)
                })
                db.invoiceDao().upsert(draft.copy(id = id, invoiceNumber = "${date.year}-${i + 1}", invoiceYear = date.year, invoiceSeq = i + 1,
                    status = InvoiceStatus.FINALIZED))
                if (i < s.invoices - open) db.paymentDao().upsert(Payment(invoiceId = id, amount = Math.round(total * 100) / 100.0, date = date.plusDays(10)))
                invoices += id
            }
        }

        val offers = db.withTransaction {
            (0 until s.offers).map { i ->
                val id = db.offerDao().upsert(Offer(customerId = customers.any(), offerDate = day(i, s.offers), offerNumber = "AN-${i + 1}", offerSeq = i + 1,
                    offerYear = day(i, s.offers).year, introText = "TEST vielen Dank für Ihre Anfrage, gern bieten wir Ihnen an:"))
                db.offerLineItemDao().upsertAll((1..3).map { pos ->
                    OfferLineItem(offerId = id, position = pos, description = GOODS.any(), quantity = 2.0, unit = "SRM", unitPriceNet = price(), taxRateType = TaxRateType.STANDARD)
                })
                id
            }
        }
        val orders = db.withTransaction {
            (0 until s.orders).map { i ->
                val date = day(i, s.orders)
                val done = i < s.orders * 97 / 100
                val id = db.orderDao().upsert(Order(customerId = customers.any(), orderDate = date, bestaetigtAt = date,
                    geliefertAt = if (done) date.plusDays(5) else null, notes = if (i % 4 == 0) "TEST bitte vormittags liefern" else ""))
                db.orderLineItemDao().upsertAll((1..2).map { pos ->
                    OrderLineItem(orderId = id, position = pos, description = GOODS.any(), quantity = 3.0, unit = "SRM", unitPriceNet = price(),
                        taxRateType = TaxRateType.STANDARD, sourceProductId = products.any())
                })
                id
            }
        }

        val projects = db.withTransaction {
            (0 until s.projects).map { i ->
                db.projectDao().upsert(Project(name = "TEST Baustelle ${STREETS.any()} $i", customerId = customers.any(),
                    notes = "TEST Zufahrt über den Hof", closedAt = if (i < s.projects - 30) day(i, s.projects).plusDays(60) else null))
            }
        }
        db.withTransaction {
            db.timeEntryDao().upsertAll((0 until s.timeEntries).map { i ->
                TimeEntry(projectId = projects[(i.toLong() * s.projects / s.timeEntries).toInt()], date = day(i, s.timeEntries),
                    startMinute = 7 * 60, endMinute = 12 * 60, breakMinutes = 15, minutes = 285, worker = "TEST Geselle ${1 + i % 4}",
                    activity = "Montage und Zuschnitt", hourlyRateNet = 48.0, description = if (i % 3 == 0) "TEST Holz gespalten und gestapelt" else "",
                    invoiceId = if (i < s.timeEntries * 9 / 10) invoices.any() else null)
            })
        }

        db.withTransaction {
            for (i in 0 until s.receipts) {
                val id = db.expenseDao().upsert(Expense(date = day(i, s.receipts), supplier = "TEST Tankstelle ${LAST.any()}", receiptNumber = "BN-${100000 + i}",
                    gross = price(), note = if (i % 4 == 0) "TEST Diesel für Anhänger und Spalter" else "", fileName = "beleg-$i.jpg"))
                if (i % 10 == 0) db.expenseLineDao().insertAll(listOf(
                    ExpenseLine(expenseId = id, taxRate = TaxRateType.STANDARD, gross = 10.0, category = "OTHER"),
                    ExpenseLine(expenseId = id, taxRate = TaxRateType.REDUCED, gross = 5.0, category = "OTHER")))
            }
        }
        db.withTransaction {
            for (i in 0 until s.bankLines) {
                db.bankLineDao().insert(BankLine(bookingDate = day(i, s.bankLines), amount = if (i % 2 == 0) price() else -price(),
                    counterparty = "TEST ${FIRST.any()} ${LAST.any()}", iban = "DE02120300000000202051",
                    reference = "Rechnung ${day(i, s.bankLines).year}-${r.nextInt(1, 5000)} Brennholz, vielen Dank", dedupeKey = "TEST-$i", source = "CAMT",
                    status = if (i < s.bankLines - 300) "BOOKED" else "NEW"))
            }
        }

        val purchaseOrders = db.withTransaction {
            (0 until s.purchaseOrders).map { i ->
                val date = day(i, s.purchaseOrders)
                val id = db.einkaufDao().upsertOrder(PurchaseOrder(number = "B-${date.year}-${i + 1}", year = date.year, seq = i + 1, supplierId = suppliers.any(),
                    orderDate = date, status = if (i < s.purchaseOrders - 25) PurchaseOrderStatus.GELIEFERT else PurchaseOrderStatus.BESTELLT))
                repeat(3) { pos ->
                    db.einkaufDao().upsertLine(PurchaseOrderLine(orderId = id, position = pos + 1, productId = products.any(), description = GOODS.any(),
                        quantity = 10.0, unit = "SRM", unitPriceNet = price(), supplierItemNumber = "A-$pos"))
                }
                id
            }
        }

        // Incoming e-invoices: real XML files (Kontor reads them again for every answer).
        val xml = de.chc.rechnung.einvoice.EInvoiceExport.renderXml(app, invoices.first())!!.xml.toByteArray()
        val dir = de.chc.rechnung.domain.ReceivedInvoices.dir(app)
        db.withTransaction {
            for (i in 0 until s.receivedInvoices) {
                java.io.File(dir, "eingang-$i.xml").writeBytes(xml)
                val date = day(i, s.receivedInvoices)
                db.receivedInvoiceDao().upsert(ReceivedInvoice(storedName = "eingang-$i.xml", originalName = "TEST-Rechnung-$i.xml",
                    receivedAt = date.toEpochDay() * 86_400_000L, sellerName = "TEST Sägewerk ${LAST.any()} GmbH", number = "RE-$i", issueDate = date,
                    dueDate = date.plusDays(14), grandTotal = price(), currency = "EUR", syntax = "CII", sourceKind = "XML",
                    purchaseOrderId = if (i < s.receivedInvoices - 50 && i < purchaseOrders.size) purchaseOrders[i] else null,
                    supplierId = suppliers.any(), paid = i < s.receivedInvoices - 20))
            }
        }

        db.withTransaction {
            for (i in 0 until s.appointments) {
                val date = day(i, s.appointments)
                val id = db.appointmentDao().upsert(Appointment(title = "TEST Liefern und stapeln $i", kind = "LIEFERUNG", date = date, startMinute = 8 * 60,
                    endMinute = 10 * 60, customerId = customers.any(), orderId = if (i % 2 == 0) orders.any() else null,
                    notes = "TEST Tor ist offen", repeatRule = if (i % 250 == 0) "WEEKLY" else null))
                db.appointmentDao().addWorkers(listOf(AppointmentWorker(id, "TEST Geselle ${1 + i % 4}")))
            }
        }
        check(offers.size == s.offers)
    }
}
