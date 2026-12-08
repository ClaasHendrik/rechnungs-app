package de.chc.kontor.desktop.data

import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.data.UnitEntity
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * Everything in one Stand, read once into memory (a small business has hundreds to a few thousand
 * rows). W1 is read-only (D-W5), so an immutable snapshot is all the screens need.
 */
class StandData(
    val customers: List<Customer>,
    val products: List<Product>,
    val invoices: List<Invoice>,
    val invoiceItems: List<InvoiceLineItem>,
    val payments: List<Payment>,
    val orders: List<Order>,
    val orderItems: List<OrderLineItem>,
    val offers: List<Offer>,
    val offerItems: List<OfferLineItem>,
    val units: List<UnitEntity>,
    val priceGroups: List<PriceMatrixGroup>,
    val categories: List<AttributeCategory>,
    val options: List<AttributeOption>,
    val reminders: List<Reminder>,
    val received: List<ReceivedInvoice>,
    val expenses: List<Expense>,
    val statements: List<BankStatement>,
    /** Level B: id of the tablet installation that wrote the Stand (device_info, schema 25+); null before. */
    val tabletDeviceId: String? = null,
) {
    val customerById: Map<Long, Customer> = customers.associateBy { it.id }
    val invoiceById: Map<Long, Invoice> = invoices.associateBy { it.id }
    val itemsByInvoice: Map<Long, List<InvoiceLineItem>> = invoiceItems.groupBy { it.invoiceId }.mapValues { (_, v) -> v.sortedBy { it.position } }
    val paymentsByInvoice: Map<Long, List<Payment>> = payments.groupBy { it.invoiceId }.mapValues { (_, v) -> v.sortedBy { it.date } }
    val remindersByInvoice: Map<Long, List<Reminder>> = reminders.groupBy { it.invoiceId }.mapValues { (_, v) -> v.sortedBy { it.level } }
    val itemsByOrder: Map<Long, List<OrderLineItem>> = orderItems.groupBy { it.orderId }.mapValues { (_, v) -> v.sortedBy { it.position } }
    val itemsByOffer: Map<Long, List<OfferLineItem>> = offerItems.groupBy { it.offerId }.mapValues { (_, v) -> v.sortedBy { it.position } }

    fun customerName(id: Long): String = customerById[id]?.name ?: "–"

    /** A copy with some lists replaced (Level B overlay of the PC's pending changes). */
    fun with(
        customers: List<Customer> = this.customers, invoices: List<Invoice> = this.invoices, orders: List<Order> = this.orders,
        offers: List<Offer> = this.offers, expenses: List<Expense> = this.expenses, products: List<Product> = this.products,
    ) = StandData(customers, products, invoices, invoiceItems, payments, orders, orderItems, offers, offerItems, units,
        priceGroups, categories, options, reminders, received, expenses, statements, tabletDeviceId)

    companion object {
        /** Opens [dbFile] read-only and loads every table the desktop shows. */
        fun load(dbFile: File): StandData {
            Class.forName("org.sqlite.JDBC")
            val url = "jdbc:sqlite:file:${dbFile.absolutePath.replace('\\', '/')}?mode=ro&immutable=1"
            return DriverManager.getConnection(url).use { load(it) }
        }

        fun load(c: Connection): StandData = StandData(
            customers = RowMapper.readAll(c, Customer::class),
            products = RowMapper.readAll(c, Product::class),
            invoices = RowMapper.readAll(c, Invoice::class),
            invoiceItems = RowMapper.readAll(c, InvoiceLineItem::class),
            payments = RowMapper.readAll(c, Payment::class),
            orders = RowMapper.readAll(c, Order::class),
            orderItems = RowMapper.readAll(c, OrderLineItem::class),
            offers = RowMapper.readAll(c, Offer::class),
            offerItems = RowMapper.readAll(c, OfferLineItem::class),
            units = RowMapper.readAll(c, UnitEntity::class),
            priceGroups = RowMapper.readAll(c, PriceMatrixGroup::class),
            categories = RowMapper.readAll(c, AttributeCategory::class),
            options = RowMapper.readAll(c, AttributeOption::class),
            reminders = RowMapper.readAll(c, Reminder::class),
            received = RowMapper.readAll(c, ReceivedInvoice::class),
            expenses = RowMapper.readAll(c, Expense::class),
            statements = RowMapper.readAll(c, BankStatement::class),
            tabletDeviceId = RowMapper.readAll(c, de.chc.rechnung.data.DeviceInfo::class).firstOrNull()?.deviceId?.ifBlank { null },
        )


        /** Entity classes the desktop reads – the schema contract test checks each against the Room schema JSON. */
        val ENTITY_CLASSES = listOf(
            Customer::class, Product::class, Invoice::class, InvoiceLineItem::class, Payment::class, Order::class,
            OrderLineItem::class, Offer::class, OfferLineItem::class, UnitEntity::class, PriceMatrixGroup::class,
            AttributeCategory::class, AttributeOption::class, Reminder::class, ReceivedInvoice::class, Expense::class,
            BankStatement::class, de.chc.rechnung.data.DeviceInfo::class,
        )
    }
}
