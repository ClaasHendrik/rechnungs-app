package de.chc.rechnung.load

import android.content.pm.Signature
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import de.chc.einkauf.KontorEinkaufSource
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.einkauf.StockItem
import de.chc.rechnung.einkauf.StockKind
import de.chc.rechnung.einkauf.StockMovement
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorEinkaufContract as C
import de.chc.verbund.KontorLagerContract as L

/** The Einkauf app's real client against Kontor's real provider: long lists come whole and in Kontor's order. TEST data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PagingEinkaufTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private var pages = 0

    @Before fun up() {
        Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).signatures = arrayOf(Signature("00ff00ff"))
        val db = app.database
        runBlocking {
            val roles = listOf(ContactRole.LIEFERANT, ContactRole.KUNDE, ContactRole.BEIDES)
            val ids = (0 until 700).map { db.customerDao().upsert(Customer(name = "TEST ${700 - it}", contactRole = roles[it % 3], isDraft = it % 50 == 1)) }
            // Newest numbers and files do not follow the ids, so the order must be restored after paging.
            for (i in 0 until 250) {
                val year = if (i % 2 == 0) 2026 else 2025
                db.einkaufDao().upsertOrder(PurchaseOrder(number = "B-$year-${1200 - i}", year = year, seq = 1200 - i, supplierId = ids[0], orderDate = LocalDate.of(year, 1, 1)))
                db.receivedInvoiceDao().upsert(ReceivedInvoice(storedName = "test$i.xml", originalName = "TEST $i", receivedAt = 1_000_000L + i * 7919 % 251,
                    sellerName = "TEST Lieferant", number = "TEST-$i", issueDate = null, dueDate = null, grandTotal = 1.0, currency = "EUR", syntax = "CII", sourceKind = "XML"))
            }
        }
    }

    private fun source(answers: (Long) -> Boolean = { true }, older: Boolean = false) = KontorEinkaufSource(app) { pkg, method, arg, extras ->
        pages++
        if (!answers(VerbundPaging.request(extras)!!.after)) null else Verbund.call(app, pkg, method, arg, if (older) null else extras)
    }

    /** 250 articles to buy and 20 only sold, names against the ids; all kept in stock below the minimum; one with 450 movements. */
    private fun articles(): Long = runBlocking {
        val db = app.database
        val ids = (0 until 270).map { i ->
            db.productDao().upsert(Product(name = "TEST ${if (i % 2 == 0) "a" else "B"} ${900 - i}", productUse = if (i < 250) ProductUse.EINKAUF else ProductUse.VERKAUF))
        }
        for (id in ids.take(250)) db.lagerDao().upsertItem(StockItem(id, true, 10.0, LocalDate.of(2026, 1, 1), 1))
        for (i in 0 until 450) db.lagerDao().insert(StockMovement(productId = ids[0], date = LocalDate.of(2026, 1, 1).plusDays((i * 7 % 90).toLong()),
            quantity = 0.01, kind = StockKind.KORREKTUR, documentKey = null, note = "TEST $i", createdAt = i.toLong()))
        ids[0]
    }

    private fun wholeJson(method: String, arg: String? = null) = C.json(Verbund.call(app, app.packageName, method, arg, null))

    @Test fun articlesAndStockListsComeWholeInKontorsOrder() = runBlocking {
        val busy = articles()
        val src = source()
        assertEquals(C.articles(wholeJson(C.ARTICLES)), src.articles())
        assertEquals(C.articles(wholeJson(C.ARTICLES, "all")), src.articles(all = true))
        assertEquals(L.stocks(wholeJson(L.STOCK)), src.stock())
        assertEquals(L.stocks(wholeJson(L.STOCK, "all")), src.stock(all = true))
        assertEquals(L.movements(wholeJson(L.MOVEMENTS, busy.toString())), src.movements(busy))
        assertEquals(L.reorder(wholeJson(L.REORDER_SUGGESTION)), src.reorderSuggestion())
        assertEquals(250, src.stock()!!.size)
        assertEquals(450, src.movements(busy)!!.size)
        assertEquals(250, src.reorderSuggestion()!!.size)
    }

    @Test fun articlesAndStockListsWithAFailedSecondPageAreNoList() = runBlocking {
        val busy = articles()
        val src = source(answers = { it == 0L })
        assertNull(src.articles())
        assertNull(src.articles(all = true))
        assertNull(src.stock())
        assertNull(src.movements(busy))
        assertNull(src.reorderSuggestion())
    }

    @Test fun articlesAndStockListsFromAnOlderKontorComeAtOnce() = runBlocking {
        val busy = articles()
        val src = source(older = true)
        assertEquals(C.articles(wholeJson(C.ARTICLES, "all")), src.articles(all = true))
        assertEquals(L.stocks(wholeJson(L.STOCK)), src.stock())
        assertEquals(L.movements(wholeJson(L.MOVEMENTS, busy.toString())), src.movements(busy))
        assertEquals(L.reorder(wholeJson(L.REORDER_SUGGESTION)), src.reorderSuggestion())
        assertEquals(4, pages)
    }

    @After fun fresh() = AppDatabase.closeAndReset() // the next test starts with an empty database

    /** What an older app gets: the whole list in one answer. */
    private fun whole(method: String) = C.json(Verbund.call(app, app.packageName, method, null, null))

    @Test fun listsComeWholeAndInKontorsOrder() = runBlocking {
        val src = source()
        val orders = src.orders()!!
        assertEquals(250, orders.size)
        assertEquals(C.orders(whole(C.ORDERS)), orders)
        assertTrue(pages >= 3)
        assertEquals(C.receivedInvoices(whole(C.RECEIVED_INVOICES)), src.receivedInvoices())
        assertEquals(C.suppliers(whole(C.SUPPLIERS)), src.suppliers())
        val customers = src.customersOnly()!!
        assertEquals(C.suppliers(whole(C.CUSTOMERS_ONLY)), customers)
        assertTrue(customers.size > VerbundPaging.ROWS)
    }

    @Test fun aFailedPageGivesNoList() = runBlocking {
        assertNull(source(answers = { it == 0L }).orders())
        assertNull(source(answers = { it == 0L }).receivedInvoices())
    }

    @Test fun anOlderKontorStillAnswersEverythingAtOnce() = runBlocking {
        assertEquals(C.orders(whole(C.ORDERS)), source(older = true).orders())
        assertEquals(1, pages)
    }

    @Test fun rowsAddedAndDeletedBetweenPagesNeitherDoubleNorHideOthers() = runBlocking {
        val db = app.database
        val before = C.orders(whole(C.ORDERS)).map { it.id }.sorted()
        var changed = false
        val src = KontorEinkaufSource(app) { pkg, method, arg, extras ->
            Verbund.call(app, pkg, method, arg, extras).also {
                if (!changed) { changed = true; runBlocking {
                    db.openHelper.writableDatabase.execSQL("DELETE FROM purchase_orders WHERE id IN (${before[3]}, ${before[180]})")
                    db.einkaufDao().upsertOrder(PurchaseOrder(number = "B-2026-9999", year = 2026, seq = 9999, supplierId = db.customerDao().getAll().first().id, orderDate = LocalDate.of(2026, 2, 1)))
                } }
            }
        }
        val got = src.orders()!!.map { it.id }
        assertEquals(got.size, got.toSet().size)
        assertTrue(got.containsAll(before - before[3] - before[180]))
        assertTrue(before[180] !in got)
        assertEquals(1, got.count { it > before.last() })
    }
}
