package de.chc.rechnung.load

import android.content.pm.Signature
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import de.chc.einkauf.KontorEinkaufSource
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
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

    private fun source(answers: (Long) -> Boolean = { true }, older: Boolean = false) = KontorEinkaufSource(app) { pkg, method, extras ->
        pages++
        if (!answers(VerbundPaging.request(extras)!!.after)) null else Verbund.call(app, pkg, method, null, if (older) null else extras)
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
        val src = KontorEinkaufSource(app) { pkg, method, extras ->
            Verbund.call(app, pkg, method, null, extras).also {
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
