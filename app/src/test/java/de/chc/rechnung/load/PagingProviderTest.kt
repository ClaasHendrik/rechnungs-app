package de.chc.rechnung.load

import android.os.Bundle
import android.os.Parcel
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.Order
import de.chc.rechnung.verbund.KontorBelegeHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorBelegeContract as B
import de.chc.verbund.KontorZeitenContract as Z

/** Kontor's real handlers answer the long lists in pages; without the paging extras everything comes as before. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PagingProviderTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Before fun init() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    }

    private fun bytes(b: Bundle): Int {
        val p = Parcel.obtain()
        return try { p.writeBundle(b); p.dataSize() } finally { p.recycle() }
    }

    /** Reads all pages as a module app does and checks each one is small. Returns the ids in the order they came. */
    private fun ids(rows: Int, call: (Bundle) -> Bundle?, list: (String) -> org.json.JSONArray): List<Long> =
        VerbundPaging.all(rows) { extras ->
            val answer = call(extras)!!
            assertTrue("page of ${bytes(answer)} bytes", bytes(answer) < 512 * 1024)
            val a = list(answer.getString("json")!!)
            (0 until a.length()).map { a.getJSONObject(it).getLong("id") } to VerbundPaging.next(answer)
        }

    @After fun fresh() = AppDatabase.closeAndReset() // the next test starts with an empty database

    @Test fun timeEntries() = runBlocking {
        val project = app.database.projectDao().upsert(Project(name = "TEST Projekt"))
        val dao = app.database.timeEntryDao()
        repeat(450) { dao.upsert(TimeEntry(projectId = project, date = LocalDate.of(2026, 1, 1 + it % 28), minutes = 60, worker = "TEST", description = "TEST Arbeit $it")) }
        for (request in listOf(JSONObject().put("op", Z.ENTRIES_ALL), JSONObject().put("op", Z.ENTRIES_FOR_PROJECT).put("projectId", project))) {
            val got = ids(VerbundPaging.ROWS, { KontorZeitenHandlers.call(app, Z.DAO, request.toString(), it) }) { JSONObject(it).getJSONArray("ok") }
            assertEquals(dao.getAll().map { it.id }.sorted(), got)
            val whole = KontorZeitenHandlers.call(app, Z.DAO, request.toString())!!
            assertEquals(450, JSONObject(whole.getString(Z.KEY_JSON)!!).getJSONArray("ok").length())
            assertNull(VerbundPaging.next(whole))
        }
    }

    @Test fun kontorListsForZeiten() = runBlocking {
        de.chc.rechnung.guide.GuideSeed.base(app)
        val db = app.database
        val template = db.invoiceTemplateDao().getDefault()!!.id
        val customer = db.customerDao().upsert(Customer(name = "TEST 0", contactRole = ContactRole.KUNDE))
        // Suppliers in between must not shorten a page.
        for (i in 1..449) db.customerDao().upsert(Customer(name = "TEST $i", contactRole = if (i % 3 == 0) ContactRole.LIEFERANT else ContactRole.BEIDES))
        repeat(450) { i ->
            val day = LocalDate.of(2026, 1, 1 + i % 28)
            db.orderDao().upsert(Order(customerId = customer, orderDate = day))
            db.offerDao().upsert(Offer(customerId = customer, offerDate = day))
            db.invoiceDao().upsert(Invoice(customerId = customer, templateId = template, invoiceDate = day))
        }
        for (method in listOf(Z.CUSTOMERS, Z.ORDERS, Z.OFFERS, Z.INVOICES)) {
            val got = ids(VerbundPaging.ROWS, { KontorZeitenHandlers.call(app, method, null, it) }) { org.json.JSONArray(it) }
            val whole = org.json.JSONArray(KontorZeitenHandlers.call(app, method, null)!!.getString(Z.KEY_JSON)!!)
            assertEquals(method, (0 until whole.length()).map { whole.getJSONObject(it).getLong("id") }.sorted(), got)
            assertTrue(method, got.size >= 300)
        }
    }

    @Test fun receipts() = runBlocking {
        val dao = app.database.expenseDao()
        repeat(450) { dao.upsert(Expense(date = LocalDate.of(2026, 1, 1 + it % 28), supplier = "TEST $it", gross = 10.0)) }
        val between = JSONObject().put("op", B.EXPENSES_BETWEEN).put("from", "2026-01-01").put("to", "2026-01-14")
        for (request in listOf(JSONObject().put("op", B.EXPENSES_ALL), between)) {
            val got = ids(VerbundPaging.ROWS, { KontorBelegeHandlers.call(app, B.DAO, request.toString(), it) }) { JSONObject(it).getJSONArray("ok") }
            val whole = JSONObject(KontorBelegeHandlers.call(app, B.DAO, request.toString(), null)!!.getString(B.KEY_JSON)!!).getJSONArray("ok")
            assertEquals((0 until whole.length()).map { whole.getJSONObject(it).getLong("id") }.sorted(), got)
            assertTrue(got.isNotEmpty())
        }
    }

    @Test fun bankLines() = runBlocking {
        val dao = app.database.bankLineDao()
        repeat(450) { dao.insert(BankLine(bookingDate = LocalDate.of(2026, 1, 1), amount = 10.0, counterparty = "TEST $it", dedupeKey = "TEST-$it", source = "CSV")) }
        for (op in listOf(B.BANK_ALL, B.BANK_OPEN, B.BANK_OPEN_INCOMING)) {
            val request = JSONObject().put("op", op).toString()
            val got = ids(VerbundPaging.ROWS, { KontorBelegeHandlers.call(app, B.DAO, request, it) }) { JSONObject(it).getJSONArray("ok") }
            assertEquals(op, dao.getAll().map { it.id }.sorted(), got)
            val whole = KontorBelegeHandlers.call(app, B.DAO, request, null)!!
            assertEquals(450, JSONObject(whole.getString(B.KEY_JSON)!!).getJSONArray("ok").length())
            assertNull(VerbundPaging.next(whole))
        }
        assertNotNull(VerbundPaging.request(VerbundPaging.extras(0, 5)))
    }
}
