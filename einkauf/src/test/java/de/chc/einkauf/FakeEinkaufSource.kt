package de.chc.einkauf

import de.chc.verbund.KontorEinkaufContract as C
import de.chc.verbund.KontorLagerContract as L

/** Kontor stand-in for tests: keeps TEST data in memory and applies the same rules Z's Kontor side applies. */
class FakeEinkaufSource(var answering: Boolean = true) : EinkaufSource {
    val suppliers = mutableListOf(
        C.Supplier(11, "L-1", "TEST Sägewerk", city = "TEST-Stadt", postalCode = "00000", role = "LIEFERANT",
            details = C.SupplierDetails(ourCustomerNumber = "TEST-KD-4711", deliveryDays = 3, minOrderNet = "150.00")),
        C.Supplier(12, "", "TEST Ölhandel", role = "LIEFERANT"),
    )
    val customers = mutableListOf(C.Supplier(21, "K-1", "TEST Kunde Holzbau", city = "TEST-Dorf", role = "KUNDE"))
    val articles = mutableListOf(
        C.Article(31, "TEST Rundholz Buche", unit = "Festmeter", salesPriceNet = "95.00", taxRate = "REDUCED", use = "BEIDES",
            purchasePriceNet = "62.50", sources = listOf(
                C.Source(1, 31, 11, "RH-01", "62.50", "Festmeter", "1", preferred = true, priceDate = "2026-12-01", leadTimeDays = 3, lastPaidNet = "61.00", lastPaidDate = "2026-11-20"),
                C.Source(2, 31, 12, "", "60.00", "Festmeter", "1"),
            )),
        C.Article(32, "TEST Kettenöl", unit = "Liter", salesPriceNet = "0", taxRate = "STANDARD", use = "EINKAUF",
            sources = listOf(C.Source(3, 32, 12, "", "18.90", "Kanister", "5", preferred = true))),
        C.Article(33, "TEST Brennholz Sack", unit = "Sack", salesPriceNet = "6.50", taxRate = "REDUCED", use = "VERKAUF"),
    )
    val orders = mutableListOf(
        C.Order(41, "B-2026-001", 11, "2026-12-10", "2026-12-15", "TEILWEISE_GELIEFERT", "", listOf(
            C.OrderLine(51, 0, 31, "TEST Rundholz Buche", "20", "Festmeter", "62.50", "REDUCED", "12"))),
        C.Order(42, "B-2026-002", 12, "2026-12-12", null, "GELIEFERT", "", listOf(
            C.OrderLine(52, 0, 32, "TEST Kettenöl", "2", "Kanister", "18.90", "STANDARD", "2"))),
    )
    val invoices = mutableListOf(
        // Builders' merchant invoice: chainsaw oil (goods, known source) and coffee (running costs).
        C.ReceivedInvoice(61, "TEST Ölhandel", "", "TEST-R-9", "2026-12-14", null, "52.55", supplierId = 12,
            lines = listOf(C.InvoiceLine(0, "TEST Kettenöl 5 l Kanister", "2", "Kanister", "37.80", "19"), C.InvoiceLine(1, "TEST Kaffee 1 kg", "1", "Packung", "11.20", "7"))),
        // Sawmill invoice for order B-2026-001 (assigned), one line.
        C.ReceivedInvoice(62, "TEST Sägewerk", "DE000000000", "TEST-R-77", "2026-12-16", null, "802.50", purchaseOrderId = 41, supplierId = 11,
            lines = listOf(C.InvoiceLine(0, "RH-01 Rundholz Buche", "12", "Festmeter", "750.00", "7")),
            splits = listOf(C.Split(0, "WARE", 41, true))),
        // Unknown sender: stays with the Belege, never asked.
        C.ReceivedInvoice(63, "TEST Telefonanbieter", "", "TEST-T-1", "2026-12-01", null, "39.99", supplierId = null,
            lines = listOf(C.InvoiceLine(0, "TEST Mobilfunk Dezember", "1", "", "33.61", "19"))),
    )
    private var nextId = 100L
    val calls = mutableListOf<String>()

    /** Reads that get no answer although the rest does, by function name. */
    val silent = mutableSetOf<String>()
    /** As the real source: a read without an answer is reported (the retry notice). */
    private fun <T> read(name: String, value: () -> T): T? =
        if (answering && name !in silent) value() else { de.chc.verbund.KontorConnection.reportFailedRead(); null }

    override suspend fun suppliers() = read("suppliers") { suppliers.toList() }
    override suspend fun customersOnly() = read("customersOnly") { customers.toList() }
    override suspend fun articles(all: Boolean) = read("articles") { if (all) articles.toList() else articles.filter { it.use != "VERKAUF" || it.sources.isNotEmpty() } }

    override suspend fun saveSupplier(s: C.Supplier): C.Answer<C.Supplier> {
        calls += "saveSupplier"
        if (!answering) return C.Answer(null, C.NO_ANSWER)
        val fromCustomer = customers.firstOrNull { it.id == s.id }
        val stored = s.copy(id = if (s.id == 0L) nextId++ else s.id, role = if (fromCustomer != null) "BEIDES" else s.role)
        customers.removeAll { it.id == stored.id }
        suppliers.removeAll { it.id == stored.id }; suppliers += stored
        return C.Answer(stored)
    }
    override suspend fun saveArticle(a: C.ArticleUse): C.Answer<C.Article> {
        calls += "saveArticle"
        val stored = C.Article(if (a.id == 0L) nextId++ else a.id, a.name, a.description, a.unit, "0", a.taxRate, a.use)
        articles.removeAll { it.id == stored.id }; articles += stored
        return C.Answer(stored)
    }
    override suspend fun saveSource(s: C.Source): C.Answer<C.Source> {
        calls += "saveSource"
        if (suppliers.none { it.id == s.supplierId }) return C.Answer(null, "Bitte wählen Sie einen Lieferanten.")
        val stored = s.copy(id = if (s.id == 0L) nextId++ else s.id)
        val i = articles.indexOfFirst { it.id == s.productId }
        val a = articles[i]
        var sources = a.sources.filter { it.id != stored.id } + stored
        if (stored.preferred) sources = sources.map { if (it.id != stored.id) it.copy(preferred = false) else it }
        articles[i] = a.copy(sources = sources, purchasePriceNet = if (stored.preferred) stored.purchasePriceNet else a.purchasePriceNet,
            use = if (a.use == "VERKAUF") "BEIDES" else a.use)
        return C.Answer(stored)
    }
    override suspend fun deleteSource(id: Long): C.Answer<Long> {
        calls += "deleteSource"
        articles.replaceAll { a -> a.copy(sources = a.sources.filter { it.id != id }) }
        return C.Answer(id)
    }

    override suspend fun orders() = read("orders") { orders.sortedByDescending { it.number } }
    override suspend fun nextOrderNumber() = read("nextOrderNumber") { number() }
    private fun number() = C.NextNumber(2026, "B-2026-%03d".format(orders.size + 1))

    private fun status(o: C.Order): String = when {
        o.status == "STORNIERT" -> o.status
        o.lines.isNotEmpty() && o.lines.all { it.receivedQuantity.toDouble() >= it.quantity.toDouble() } -> "GELIEFERT"
        o.lines.any { it.receivedQuantity.toDouble() > 0 } -> "TEILWEISE_GELIEFERT"
        else -> "BESTELLT"
    }
    override suspend fun saveOrder(o: C.Order): C.Answer<C.Order> {
        calls += "saveOrder"
        if (suppliers.none { it.id == o.supplierId }) return C.Answer(null, "Bitte wählen Sie einen Lieferanten.")
        val old = orders.firstOrNull { it.id == o.id }
        if (old?.status == "STORNIERT") return C.Answer(null, "Eine stornierte Bestellung kann nicht mehr geändert werden.")
        val id = old?.id ?: nextId++
        val number = old?.number ?: number().number
        // As in Kontor: a line keeps its id and what arrived; only a delivery changes that, and a line with goods stays.
        val before = old?.lines.orEmpty()
        before.firstOrNull { b -> b.receivedQuantity.toDouble() > 0 && o.lines.none { it.id == b.id } }?.let {
            return C.Answer(null, "Von „${it.description}“ sind schon ${it.receivedQuantity} ${it.unit} angekommen. Bitte lassen Sie die Position in der " +
                "Bestellung. Wenn der Rest nicht mehr kommt, setzen Sie die Menge auf ${it.receivedQuantity}.")
        }
        val stored = o.copy(id = id, number = number, lines = o.lines.mapIndexed { i, l ->
            val b = before.firstOrNull { it.id == l.id }
            l.copy(id = b?.id ?: nextId++, position = i, receivedQuantity = b?.receivedQuantity ?: "0")
        })
            .let { it.copy(status = status(it)) }
        orders.removeAll { it.id == id }; orders += stored
        return C.Answer(stored)
    }
    override suspend fun setOrderStatus(c: C.StatusChange): C.Answer<C.Order> {
        calls += "setOrderStatus"
        val i = orders.indexOfFirst { it.id == c.orderId }
        orders[i] = orders[i].copy(status = c.status).let { if (c.status == "STORNIERT") it else it.copy(status = status(it.copy(status = "BESTELLT"))) }
        return C.Answer(orders[i])
    }
    override suspend fun receive(r: C.Receipt): C.Answer<C.Order> {
        calls += "receive"
        val i = orders.indexOfFirst { it.id == r.orderId }
        val o = orders[i].let { o -> o.copy(lines = o.lines.map { l -> r.received[l.id]?.let { l.copy(receivedQuantity = it) } ?: l }) }
        orders[i] = o.copy(status = status(o))
        return C.Answer(orders[i])
    }

    override suspend fun receivedInvoices() = read("receivedInvoices") { invoices.toList() }
    override suspend fun assignInvoice(a: C.Assignment): C.Answer<C.ReceivedInvoice> {
        calls += "assignInvoice"
        val i = invoices.indexOfFirst { it.id == a.invoiceId }
        invoices[i] = invoices[i].copy(purchaseOrderId = a.orderId)
        return C.Answer(invoices[i])
    }
    override suspend fun saveSplits(s: C.Splits): C.Answer<C.ReceivedInvoice> {
        calls += "saveSplits"
        val i = invoices.indexOfFirst { it.id == s.invoiceId }
        invoices[i] = invoices[i].copy(splits = s.splits.sortedBy { it.lineIndex })
        return C.Answer(invoices[i])
    }
    var fileAnswer: C.Answer<C.ReceivedInvoice> = C.Answer(null, "Diese Rechnung ist schon gespeichert.")
    override suspend fun addReceivedFile(uri: android.net.Uri): C.Answer<C.ReceivedInvoice> { calls += "addReceivedFile"; return fileAnswer }

    // ---- Lager: Kontor's stock_items + append-only stock_movements, as in Z's Lager.kt -------------------------------
    data class Item(val tracked: Boolean, val minStock: String?, val since: String?)
    val items = mutableMapOf(
        31L to Item(true, "10", "2026-12-01"),
        32L to Item(true, "2", "2026-12-01"),
    )
    val movements = mutableListOf(
        L.Movement(1, 31, "2026-12-15", "12", "WARENEINGANG", "po:41", "Bestellung B-2026-001"),
        L.Movement(2, 31, "2026-12-17", "-5", "LIEFERUNG", "order:12", "Auftrag AU-2026-012"),
        L.Movement(3, 32, "2026-12-14", "10", "WARENEINGANG", "po:42", "Bestellung B-2026-002"),
    )
    private fun qty(productId: Long) = movements.filter { it.productId == productId }.fold(java.math.BigDecimal.ZERO) { s, m -> s + m.quantity.toBigDecimal() }
    private fun stockOf(a: C.Article): L.Stock {
        val it = items[a.id]
        val q = qty(a.id)
        val below = it?.tracked == true && it.minStock != null && q < it.minStock.toBigDecimal()
        return L.Stock(a.id, a.name, a.unit, it?.tracked == true, q.stripTrailingZeros().toPlainString(), it?.minStock, below, it?.since)
    }
    override suspend fun stock(all: Boolean) = read("stock") { articles.map(::stockOf).filter { all || it.tracked }.sortedBy { it.name } }
    override suspend fun movements(productId: Long) = read("movements") { movements.filter { it.productId == productId }.sortedByDescending { it.id } }
    override suspend fun reorderSuggestion(): List<L.ReorderLine>? = read("reorderSuggestion") {
        articles.map(::stockOf).filter { it.below }.map { st ->
            val missing = st.minStock!!.toBigDecimal() - st.quantity.toBigDecimal()
            val src = articles.first { it.id == st.productId }.sources.firstOrNull { it.preferred }
            val packs = src?.let { missing.divide(it.packQuantity.toBigDecimal(), 0, java.math.RoundingMode.CEILING).toPlainString() }
            L.ReorderLine(st.productId, st.name, st.unit, st.quantity, st.minStock!!, missing.toPlainString(), src?.supplierId, src?.id,
                src?.supplierItemNumber.orEmpty(), src?.packUnit.orEmpty(), src?.packQuantity ?: "1", src?.purchasePriceNet, packs)
        }
    }
    override suspend fun setTracked(t: L.Tracking): C.Answer<L.Stock> {
        calls += "setTracked"
        if (!answering) return C.Answer(null, C.NO_ANSWER)
        val old = items[t.productId]
        items[t.productId] = Item(t.tracked, t.minStock, if (t.tracked) old?.since ?: java.time.LocalDate.now().toString() else old?.since)
        return C.Answer(stockOf(articles.first { it.id == t.productId }))
    }
    override suspend fun correct(c: L.Correction): C.Answer<L.Stock> {
        calls += "correct"
        if (!answering) return C.Answer(null, C.NO_ANSWER)
        val diff = c.newQuantity.toBigDecimal() - qty(c.productId)
        if (diff.signum() != 0) movements += L.Movement(nextId++, c.productId, java.time.LocalDate.now().toString(), diff.toPlainString(), "KORREKTUR", note = c.note)
        return C.Answer(stockOf(articles.first { it.id == c.productId }))
    }

    var pdfDir: java.io.File? = null
    override suspend fun orderPdf(orderId: Long): C.Answer<java.io.File> {
        calls += "orderPdf:$orderId"
        val dir = pdfDir ?: return C.Answer(null, C.NO_ANSWER)
        val o = orders.first { it.id == orderId }
        return C.Answer(java.io.File(dir, "Bestellung-${o.number}.pdf").apply { writeText("%PDF-1.4 TEST") })
    }
}
