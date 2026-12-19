package de.chc.einkauf

import de.chc.verbund.KontorEinkaufContract as C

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
                C.Source(1, 31, 11, "RH-01", "62.50", "Festmeter", "1", preferred = true, priceDate = "2026-12-01"),
                C.Source(2, 31, 12, "", "60.00", "Festmeter", "1"),
            )),
        C.Article(32, "TEST Kettenöl", unit = "Liter", salesPriceNet = "0", taxRate = "STANDARD", use = "EINKAUF",
            sources = listOf(C.Source(3, 32, 12, "", "18.90", "Kanister", "5", preferred = true))),
        C.Article(33, "TEST Brennholz Sack", unit = "Sack", salesPriceNet = "6.50", taxRate = "REDUCED", use = "VERKAUF"),
    )
    private var nextId = 100L
    val calls = mutableListOf<String>()

    override suspend fun suppliers() = if (answering) suppliers.toList() else null
    override suspend fun customersOnly() = if (answering) customers.toList() else null
    override suspend fun articles(all: Boolean) = if (!answering) null else if (all) articles.toList() else articles.filter { it.use != "VERKAUF" || it.sources.isNotEmpty() }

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
}
