package de.chc.rechnung.safety

import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.verbund.KontorEinkaufHandlers
import de.chc.rechnung.verbund.KontorKontakteHandlers
import de.chc.rechnung.verbund.KontorLagerHandlers
import de.chc.rechnung.verbund.KontorTermineHandlers
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.verbund.PendingRequests
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import de.chc.verbund.KontorEinkaufContract as E
import de.chc.verbund.KontorKontakteContract as K
import de.chc.verbund.KontorLagerContract as L
import de.chc.verbund.KontorTermineContract as T
import de.chc.verbund.KontorZeitenContract as Z

/**
 * Every save, change and delete the small apps ask Kontor for is stopped at each of its writes in turn, on the whole
 * database. Kontor says it did not work: then nothing at all may be different, and asking again does it completely.
 * Kontor says it worked: then no write may have been lost on the way. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class EveryWriteStoppedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val sql get() = app.database.openHelper.writableDatabase
    private val tables by lazy {
        sql.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name NOT LIKE 'room_%'")
            .use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
    }
    private val faults = mutableListOf<String>()
    private var stops = 0

    private fun content(): Map<String, List<String>> = tables.associateWith { t ->
        sql.query("SELECT * FROM `$t`").use { c -> buildList { while (c.moveToNext()) add((0 until c.columnCount).joinToString("|") { if (c.isNull(it)) "–" else runCatching { c.getString(it) }.getOrDefault("(data)") }) } }.sorted()
    }

    /** Counts the writes of [ask] and refuses number [at]; answers whether it came that far. */
    private fun refused(at: Int, ask: () -> Bundle?): Pair<Boolean, Bundle?> {
        sql.execSQL("CREATE TABLE test_writes (n INTEGER, hit INTEGER)"); sql.execSQL("INSERT INTO test_writes VALUES (0, 0)")
        for (t in tables) for (w in listOf("INSERT", "UPDATE", "DELETE"))
            sql.execSQL("CREATE TRIGGER `test_${w}_$t` BEFORE $w ON `$t` BEGIN UPDATE test_writes SET n = n + 1; SELECT CASE WHEN (SELECT n FROM test_writes) = $at THEN RAISE(FAIL, 'TEST stop') END; END")
        // FAIL keeps the count when Kontor goes on afterwards; its own transaction still takes everything back.
        try {
            val b = ask()
            val n = sql.query("SELECT n FROM test_writes").use { it.moveToFirst(); it.getInt(0) }
            return (n >= at) to b
        } finally {
            for (t in tables) for (w in listOf("INSERT", "UPDATE", "DELETE")) sql.execSQL("DROP TRIGGER `test_${w}_$t`")
            sql.execSQL("DROP TABLE test_writes")
        }
    }

    private fun json(b: Bundle?) = b?.getString("json")?.let { runCatching { JSONObject(it) }.getOrNull() }
    private fun works(b: Bundle?) = json(b)?.let { it.isNull("error") && it.optBoolean("ok", true) } ?: false

    /** [ask] stopped at its first write, its second, … until it gets through; its last answer. */
    private fun sweep(name: String, files: File? = null, ask: () -> Bundle?): JSONObject {
        val before = content(); val filesBefore = files?.list()?.sorted()
        var at = 1
        while (true) {
            val (stopped, b) = refused(at, ask)
            val after = content()
            if (works(b)) {
                if (stopped) { faults += "$name, stopped at write $at: answered as done"; stops++; at++; if (at < 60) continue }
                assertTrue("$name writes something", after != before || at > 1)
                println("SWEEP $name: ${at - 1} writes")
                return json(b)!!
            }
            stops++
            assertTrue("$name $at: ${json(b)}", json(b)?.optString("error").orEmpty().isNotBlank())
            if (after != before) faults += "$name, stopped at write $at: " + tables.filter { after[it] != before[it] }.joinToString { t ->
                "$t -${(before.getValue(t) - after.getValue(t).toSet()).size} +${(after.getValue(t) - before.getValue(t).toSet()).size}" }
            if (files?.list()?.sorted() != filesBefore) faults += "$name, stopped at write $at: a file is left"
            at++
            check(at < 60) { name }
        }
    }

    private fun value(o: JSONObject) = o.getJSONObject("value")
    private var key = 0
    private fun extras() = Bundle().apply { putString(PendingRequests.EXTRA, "TEST-${key++}") }

    @Test fun nothingIsLeftHalfDone() {
        val customer = runBlocking { GuideSeed.base(app); GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }
        val db = app.database
        fun order() = runBlocking { app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Holz",
            quantity = 2.0, unit = "Ster", unitPriceNet = 90.0, taxRateType = TaxRateType.STANDARD))) }

        // ---- Termine
        fun t(method: String, arg: String, keyed: Boolean = false): () -> Bundle? { val x = if (keyed) extras() else null; return { KontorTermineHandlers.call(app, method, arg, x) } }
        val plain = T.Termin(title = "TEST Liefern", date = "2026-12-22", customerId = customer, workers = listOf("TEST Anna", "TEST Ben"))
        sweep("appointment, new", ask = t(T.SAVE, T.terminJson(plain)))
        val job = value(sweep("appointment, new, keyed", ask = t(T.SAVE, T.terminJson(plain.copy(orderId = order())), true))).getLong("id")
        sweep("appointment, changed", ask = t(T.SAVE, T.terminJson(plain.copy(id = job, title = "TEST neu", orderId = runBlocking { db.appointmentDao().getById(job)!!.orderId }, workers = listOf("TEST Carla")))))
        sweep("appointment, done", ask = t(T.DONE, T.doneJson(T.Done(job, true, "2026-12-22"))))
        sweep("appointment, planned again", ask = t(T.DONE, T.doneJson(T.Done(job, false, "2026-12-22"))))
        sweep("appointment, done with order and invoice date", ask = t(T.DONE, T.doneJson(T.Done(job, true, "2026-12-22", orderDelivered = true, takeDateForInvoice = true))))
        val series = value(sweep("series, new", ask = t(T.SAVE, T.terminJson(T.Termin(title = "TEST Wartung", date = "2026-12-07", repeatRule = "WEEKLY", workers = listOf("TEST Anna")))))).getLong("id")
        sweep("series, day cancelled", ask = t(T.SKIP, T.skipJson(T.Skip(series, "2026-12-21"))))
        sweep("series, day done", ask = t(T.DONE, T.doneJson(T.Done(series, true, "2026-12-14"))))
        sweep("series, day brought back", ask = t(T.SKIP, T.skipJson(T.Skip(series, "2026-12-21", skipped = false))))
        sweep("series, deleted", ask = t(T.DELETE, "$series"))

        // ---- Einkauf & Lager
        fun e(method: String, arg: String?, keyed: Boolean = false): () -> Bundle? { val x = if (keyed) extras() else null; return { KontorEinkaufHandlers.call(app, method, arg, x) } }
        val supplier = value(sweep("supplier, new", ask = e(E.SAVE_SUPPLIER, E.supplierJson(E.Supplier(0, name = "TEST Sägewerk", details = E.SupplierDetails(ourCustomerNumber = "K-77"))), true))).getLong("id")
        sweep("supplier, changed", ask = e(E.SAVE_SUPPLIER, E.supplierJson(E.Supplier(supplier, name = "TEST Sägewerk Kern", details = E.SupplierDetails(ourCustomerNumber = "K-78")))))
        val second = value(sweep("supplier, second", ask = e(E.SAVE_SUPPLIER, E.supplierJson(E.Supplier(0, name = "TEST Holzhof"))))).getLong("id")
        val article = value(sweep("article, new", ask = e(E.SAVE_ARTICLE, E.articleUseJson(E.ArticleUse(0, "TEST Buche", "Festmeter", "REDUCED")), true))).getLong("id")
        sweep("article, changed", ask = e(E.SAVE_ARTICLE, E.articleUseJson(E.ArticleUse(article, "TEST Buche Rundholz", "Festmeter", "REDUCED"))))
        sweep("source, new, preferred", ask = e(E.SAVE_SOURCE, E.sourceJson(E.Source(0, article, supplier, supplierItemNumber = "Rundholz 1 m", purchasePriceNet = "32", preferred = true)), true))
        val other = value(sweep("source, another preferred", ask = e(E.SAVE_SOURCE, E.sourceJson(E.Source(0, article, second, purchasePriceNet = "30", preferred = true))))).getLong("id")
        sweep("source, deleted", ask = e(E.DELETE_SOURCE, "$other"))
        fun l(method: String, arg: String): () -> Bundle? = { KontorLagerHandlers.call(app, method, arg) }
        sweep("stock, kept", ask = l(L.SET_TRACKED, L.trackingJson(L.Tracking(article, true, "5"))))
        sweep("stock, corrected", ask = l(L.CORRECT, L.correctionJson(L.Correction(article, "7", "TEST gezählt"))))
        val lines = listOf(E.OrderLine(position = 0, productId = article, description = "TEST Buche", quantity = "10", unit = "Festmeter", unitPriceNet = "32", taxRate = "REDUCED", supplierItemNumber = "Rundholz 1 m"),
            E.OrderLine(position = 1, description = "TEST Fichte", quantity = "12", unit = "Festmeter", unitPriceNet = "70", taxRate = "REDUCED"))
        val po = E.order(value(sweep("purchase order, new", ask = e(E.SAVE_ORDER, E.orderJson(E.Order(0, supplierId = supplier, orderDate = "2026-12-19", lines = lines)), true))).toString())!!
        sweep("purchase order, changed", ask = e(E.SAVE_ORDER, E.orderJson(po.copy(lines = po.lines.dropLast(1) + E.OrderLine(position = 1, description = "TEST Eiche", quantity = "3", unit = "Festmeter", unitPriceNet = "90", taxRate = "REDUCED")))))
        val now = E.order(E.json(KontorEinkaufHandlers.call(app, E.ORDERS, "${po.id}", null)))!!
        sweep("goods received", ask = e(E.RECEIVE, E.receiptJson(E.Receipt(po.id, now.lines.associate { it.id to it.quantity }))))
        sweep("purchase order, cancelled", ask = e(E.SET_ORDER_STATUS, E.statusChangeJson(E.StatusChange(po.id, "STORNIERT"))))
        sweep("purchase order, back", ask = e(E.SET_ORDER_STATUS, E.statusChangeJson(E.StatusChange(po.id, "BESTELLT"))))
        val xml = File("src/test/resources/einvoice/ubl-xrechnung-sample.xml")
        val invoice = value(sweep("e-invoice, handed over", File(app.filesDir, "received_invoices")) {
            KontorEinkaufHandlers.call(app, E.ADD_RECEIVED_FILE, null, Bundle().apply {
                putParcelable(E.EXTRA_FILE, ParcelFileDescriptor.open(xml, ParcelFileDescriptor.MODE_READ_ONLY)); putString(E.EXTRA_FILE_NAME, "TEST.xml") })
        }).getLong("id")
        sweep("e-invoice, assigned", ask = e(E.ASSIGN_INVOICE, E.assignmentJson(E.Assignment(invoice, po.id))))
        val paid = E.articles(E.json(KontorEinkaufHandlers.call(app, E.ARTICLES, null, null))).first { it.id == article }.sources.first().lastPaidNet
        if (paid != "30.00") faults += "e-invoice, assigned: answered as done, but the price paid was lost ($paid)"
        sweep("e-invoice, lines split", ask = e(E.SAVE_SPLITS, E.splitsJson(E.Splits(invoice, listOf(E.Split(0, "WARE", po.id), E.Split(1, "BETRIEBSAUSGABE"))))))
        sweep("e-invoice, lines split anew", ask = e(E.SAVE_SPLITS, E.splitsJson(E.Splits(invoice, listOf(E.Split(0, "BETRIEBSAUSGABE"))))))
        sweep("e-invoice, not assigned any more", ask = e(E.ASSIGN_INVOICE, E.assignmentJson(E.Assignment(invoice, null))))

        // ---- Zeiten
        fun z(op: String, f: JSONObject.() -> Unit): () -> Bundle? { val x = extras(); val arg = JSONObject().put("op", op).apply(f).toString(); return { KontorZeitenHandlers.call(app, Z.DAO, arg, x) } }
        val project = sweep("project, new", ask = z(Z.PROJECT_UPSERT) { put("row", ZeitenJson.project(Project(name = "TEST Dach", customerId = customer))) }).getLong("ok")
        sweep("project, changed", ask = z(Z.PROJECT_UPSERT) { put("row", ZeitenJson.project(Project(id = project, name = "TEST Dach neu", customerId = customer))) })
        fun hour(id: Long = 0, worker: String, day: Int = 2) = ZeitenJson.entry(TimeEntry(id = id, projectId = project, date = LocalDate.of(2026, 12, day), minutes = 90, worker = worker, hourlyRateNet = 45.0))
        val entry = sweep("hour, new", ask = z(Z.ENTRY_UPSERT) { put("row", hour(worker = "TEST Klaus")) }).getLong("ok")
        sweep("hours for three", ask = z(Z.ENTRIES_UPSERT_ALL) { put("rows", JSONArray(listOf(hour(worker = "TEST Jan"), hour(worker = "TEST Ben"), hour(worker = "TEST Anna")))) })
        sweep("hours, two changed", ask = z(Z.ENTRIES_UPSERT_ALL) { put("rows", JSONArray(listOf(hour(entry, "TEST Klaus", 3), hour(entry + 1, "TEST Jan", 3)))) })
        val x = extras()
        val request = Z.draftRequestJson(Z.DraftRequest(projectId = project, projectName = "TEST Dach neu", customerId = customer, from = "2026-12-02", to = "2026-12-03", templateId = 0,
            lines = listOf(Z.Line(0, "TEST Arbeit", "3", "Stunde", "45.00", "STANDARD", null)), entryIds = listOf(entry, entry + 1)))
        sweep("draft from hours") { KontorZeitenHandlers.call(app, Z.DRAFT_FROM_PROJECT, request, x) }
        sweep("hour, deleted", ask = z(Z.ENTRY_DELETE) { put("id", entry + 2) })
        val lone = sweep("project, second", ask = z(Z.PROJECT_UPSERT) { put("row", ZeitenJson.project(Project(name = "TEST Zaun"))) }).getLong("ok")
        sweep("two hours there", ask = z(Z.ENTRIES_UPSERT_ALL) { put("rows", JSONArray(listOf("TEST Jan", "TEST Ben").map { ZeitenJson.entry(TimeEntry(projectId = lone, date = LocalDate.of(2026, 12, 2), minutes = 60, worker = it)) })) })
        sweep("project, deleted with its hours", ask = z(Z.PROJECT_DELETE) { put("id", lone) })
        val back = JSONObject().put("batchId", "TEST-1").put("mode", "rows")
            .put("projects", JSONArray(listOf(41L, 42L).map { ZeitenJson.project(Project(id = it, name = "TEST Altbau $it", customerId = customer, createdAt = it)) }))
            .put("entries", JSONArray(listOf(91L, 92L).map { ZeitenJson.entry(TimeEntry(id = it, projectId = it - 50, date = LocalDate.of(2026, 12, 2), minutes = 60, createdAt = it)) })).toString()
        sweep("hours handed back") { KontorZeitenHandlers.call(app, Z.HANDBACK, back, null) }

        // ---- Scanner
        fun k(mode: String): () -> Bundle? = { KontorKontakteHandlers.call(app, K.SUPPLEMENT, K.supplementJson(K.Supplement(customer, phone = "0000 $mode", street = "TEST-Weg", houseNumber = "5", postalCode = "00000", city = "TEST-Ort", addressMode = mode))) }
        sweep("contact, further address", ask = k("ADDITIONAL"))
        sweep("contact, address changed", ask = k("CHANGED"))

        println("SWEEP stops $stops")
        assertEquals("nothing half done:\n" + faults.joinToString("\n"), 0, faults.size)
    }
}
