package de.chc.rechnung.kept

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.restore.backupFile
import de.chc.rechnung.restore.opened
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.*
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import java.util.TreeMap

/**
 * Rehearsal 772 → today for unfinished input, all eight forms of Kontor, new and changed record (C7, 03.01.2027).
 *
 * resources/kept772/sicherung772.zip was written by the code of 772 (f1345bd3) after typing the input into its forms and leaving
 * them; it holds the database and the 16 kept files. stored772.json is what 772 itself stored when each input was saved. The
 * input per case is listed in docs/testing/kept772-generator.kt.txt. TEST data only.
 *
 * The last three tests look forward (what a later change of a class costs today's kept input) and at restore.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-xhdpi")
class KeptFrom772Test {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private var visit by mutableStateOf<Triple<Long, Int, @Composable (Long) -> Unit>?>(null)
    private var type = ""; private var visits = 0; private var started = false

    @Before fun fresh() {
        // The database is one per process, the test app one per method.
        AppDatabase.closeAndReset()
        IssuedArchive.pdfRenderer = { a, id -> EInvoiceExport.Result(InvoiceRenderDataLoader.load(a, id)!!.second, "%PDF-TEST $id".toByteArray(), false, null) }
    }
    @After fun clear() { Unfinished.clearAll(app); AppDatabase.closeAndReset() }

    private class Case(val name: String, val type: String) {
        val isNew = name.endsWith("-new")
        override fun toString() = name
    }
    private val forms = listOf("product" to "product", "customer" to "customer", "offer" to "offer", "order" to "order",
        "invoice" to "invoice", "receipt" to "expense", "project" to "project", "time" to "timeentry")
    private val changed = forms.map { Case("${it.first}-changed", it.second) }
    private val new = forms.map { Case("${it.first}-new", it.second) }
    private val ids = mapOf("product" to 31L, "customer" to 7L, "offer" to 1L, "order" to 1L, "invoice" to 1L, "expense" to 1L, "project" to 1L, "timeentry" to 1L)
    private val tables = mapOf("product" to "products", "customer" to "customers", "offer" to "offers", "order" to "orders",
        "invoice" to "invoices", "expense" to "expenses", "project" to "projects", "timeentry" to "time_entries")
    private fun id(c: Case) = if (c.isNew) 0L else ids.getValue(c.type)

    private fun resource(n: String) = javaClass.classLoader!!.getResourceAsStream("kept772/$n")!!.readBytes()
    private fun idle() { repeat(6) { Thread.sleep(40); compose.waitForIdle() } }
    private fun nodes(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, part)).fetchSemanticsNodes().size
    private fun there(t: String, part: Boolean = false) = nodes(t, part) > 0
    private fun tap(t: String, part: Boolean = false, last: Boolean = false, index: Int = 0) {
        compose.waitUntil(30_000) { there(t, part) }
        val n = compose.onAllNodes(hasText(t, part))[if (last) nodes(t, part) - 1 else index]
        runCatching { n.performScrollTo() }; n.performClick(); idle()
    }
    private fun texts(n: SemanticsNode): List<String> = listOfNotNull(
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" | ") { it.text },
        n.config.getOrNull(SemanticsProperties.EditableText)?.let { "[${it.text}]" }) + n.children.flatMap { texts(it) }
    private fun screen() = compose.onAllNodes(isRoot()).fetchSemanticsNodes().flatMap { texts(it) }

    /** The device of the user after the update: database, settings and kept files as 772 left them. */
    private fun asLeftBy772(c: Case) {
        visit = null; idle()
        db.openHelper.writableDatabase // a restore needs the database that it replaces
        val f = File.createTempFile("fixture", ".zip", app.cacheDir).apply { writeBytes(resource("sicherung772.zip")) }
        runBlocking {
            BackupService.restore(app, opened(app, f, null))
            // The split of a receipt is not there for a Kleinunternehmer; 772 typed those two cases without.
            app.settingsRepository.save(GuideSeed.COMPANY.copy(isKleinunternehmer = c.type != "expense"))
        }
    }

    private fun form(t: String): @Composable (Long) -> Unit = when (t) {
        "product" -> { r -> ProductEditorScreen(r) {} }
        "customer" -> { r -> CustomerEditorScreen(r, onDone = {}) }
        "offer" -> { r -> OfferEditorScreen(r, {}, {}, {}) }
        "order" -> { r -> OrderEditorScreen(r, {}) }
        "invoice" -> { r -> InvoiceEditorScreen(r, onDone = {}, onPreview = {}) }
        "expense" -> { r -> ExpenseEditorScreen(r) {} }
        "project" -> { r -> ProjectEditorScreen(r, onDone = {}, onNewCustomer = {}) }
        else -> { r -> TimeEntryEditorScreen(r, if (r == 0L) 1L else 0L, {}, {}) }
    }

    private fun open(c: Case) {
        type = c.type
        visit = Triple(id(c), ++visits, form(c.type))
        if (!started) {
            started = true
            compose.setContent { RechnungTheme { visit?.let { (r, n, f) -> key(n) { DraftScope(persistAs = type, recordId = r, storeKey = "v$n") { f(r) } } } } }
        }
        idle()
    }

    private fun save(c: Case) {
        when (c.name) {
            "offer-changed", "invoice-changed" -> tap("Änderungen speichern (noch keine Nummer)")
            "offer-new" -> { tap("Angebot abschließen"); compose.waitUntil(30_000) { there("Angebot abschließen?") }; tap("Abschließen", last = true) }
            "invoice-new" -> { tap("Rechnung abschließen (Nummer vergeben)"); compose.waitUntil(30_000) { there("Rechnung abschließen?") }; tap("Abschließen", last = true) }
            "receipt-changed", "receipt-new" -> tap("Beleg speichern")
            else -> tap("Speichern", last = true)
        }
    }

    private class Result(val questions: List<String>, val saved: Boolean, val messages: List<String>, val before: Map<String, List<String>>, val after: Map<String, List<String>>) {
        val written get() = (before.keys + after.keys).filter { before[it] != after[it] }.toSet()
    }

    /** Opens the form, goes on with what is kept and saves. [mine]: the answer to every question. */
    private fun goOn(c: Case, mine: Boolean = true, elsewhere: suspend (AppDatabase) -> Unit = {}): Result {
        asLeftBy772(c)
        runBlocking { elsewhere(db) }
        val before = dump()
        open(c)
        compose.waitUntil(30_000) { there("Weiter bearbeiten") }
        assertEquals("$c: a value of 772 can't be read", emptyList<String>(), Unfinished.list(app, c.type, id(c)).flatMap { Unfinished.missing(it).orEmpty() })
        assertTrue("$c: offered as incomplete", screen().none { "gemerkt werden" in it })
        tap("Weiter bearbeiten")
        save(c)
        val questions = mutableListOf<String>()
        var messages = emptyList<String>()
        var rounds = 0
        while (true) {
            idle()
            compose.waitUntil(30_000) {
                Unfinished.list(app, c.type, id(c)).isEmpty() || there("Inzwischen geändert") || there("inzwischen gelöscht", part = true)
            }
            messages = screen().filter { "inzwischen gelöscht" in it }
            if (!there("Inzwischen geändert")) break
            assertTrue("$c: asks again and again", ++rounds < 4)
            questions += texts(compose.onAllNodes(isRoot()).fetchSemanticsNodes().last())
            val choice = if (mine) "Ihre Eingabe:" else "Gespeichert:"
            for (i in 0 until nodes(choice, true)) tap(choice, part = true, index = i)
            tap("Speichern", last = true)
        }
        idle()
        val saved = Unfinished.list(app, c.type, id(c)).isEmpty()
        val after = dump()
        visit = null; idle()
        return Result(questions, saved, messages, before, after)
    }

    private val ignored = setOf("createdAt", "changedAt", "rev", "updatedAt", "internalNoteChangedAt", "changedBy", "issuedPdfSha256", "issuedXmlSha256")
    private val children = setOf("invoice_line_items", "offer_line_items", "order_line_items", "expense_lines", "customer_addresses")
    private fun dump(): Map<String, List<String>> {
        val s = db.openHelper.writableDatabase
        val names = s.query("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name != 'room_master_table' AND name != 'request_keys' ORDER BY name").use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        return names.associateWith { t ->
            s.query("SELECT * FROM `$t`").use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val row = sortedMapOf<String, String>()
                        for (i in 0 until c.columnCount) {
                            val n = c.getColumnName(i)
                            if (n !in ignored && !(t in children && n == "id")) row[n] = if (c.isNull(i)) "NULL" else c.getString(i)
                        }
                        add(row.entries.joinToString("\u0001") { "${it.key}=${it.value}" })
                    }
                }.sorted()
            }
        }
    }
    private fun stored772(case: String): Map<String, List<String>> {
        val o = JSONObject(String(resource("stored772.json"))).getJSONObject(case)
        return o.keys().asSequence().associateWith { t ->
            val a = o.getJSONArray(t)
            (0 until a.length()).map { i -> val r = a.getJSONObject(i); r.keys().asSequence().sorted().joinToString("\u0001") { "$it=${r.getString(it)}" } }.sorted()
        }
    }
    private fun field(dump: Map<String, List<String>>, table: String, id: Long, name: String): String? =
        dump.getValue(table).map { r -> r.split("\u0001").associate { it.substringBefore('=') to it.substringAfter('=') } }.singleOrNull { it["id"] == "$id" }?.get(name)

    /** Nothing changed elsewhere: all input is there, and saved it is what 772 would have stored. */
    @Test fun everyInputIsStoredAs772WouldHaveStoredIt() {
        for (c in changed + new) {
            val r = goOn(c)
            assertTrue("$c: not saved, ${r.messages}", r.saved)
            val expected = stored772(c.name)
            for (t in expected.keys + r.written) assertEquals("$c $t", expected[t] ?: r.before[t].orEmpty(), r.after[t].orEmpty())
            val asks = !c.isNew && c.type !in listOf("project", "timeentry")
            assertEquals("$c: questions ${r.questions}", asks, r.questions.isNotEmpty())
        }
    }

    /** 772 kept no start value: the five big forms ask every difference, and „Gespeichert“ everywhere writes nothing. */
    @Test fun answeringTheStoredValueEverywhereChangesNothing() {
        for (c in changed.filter { it.type in listOf("product", "customer", "offer", "order", "invoice") }) {
            val r = goOn(c, mine = false)
            assertTrue("$c", r.saved && r.questions.isNotEmpty())
            if (c.type == "invoice") {
                // A stored draft without a date of supply gets the day the form showed, also when 772 saved it.
                assertEquals(setOf("invoices"), r.written)
                assertEquals("NULL", field(r.before, "invoices", 1, "performanceDate"))
                assertEquals("20820", field(r.after, "invoices", 1, "performanceDate"))
                assertEquals(field(r.before, "invoices", 1, "notes"), field(r.after, "invoices", 1, "notes"))
            } else assertEquals("$c", emptySet<String>(), r.written)
        }
    }

    private fun changeElsewhere(type: String): suspend (AppDatabase) -> Unit = { d ->
        when (type) {
            "product" -> d.productDao().upsert(d.productDao().getById(31)!!.copy(description = "TEST von dort", catalogGroup = "TEST Gruppe dort"))
            "customer" -> d.customerDao().upsert(d.customerDao().getById(7)!!.copy(notes = "TEST von dort", street = "TEST Neuweg dort"))
            "offer" -> d.offerDao().upsert(d.offerDao().getById(1)!!.copy(notes = "TEST von dort", introText = "TEST Einleitung dort"))
            "order" -> d.orderDao().upsert(d.orderDao().getById(1)!!.let { it.copy(notes = "TEST von dort", orderDate = it.orderDate.plusDays(1)) })
            "invoice" -> d.invoiceDao().upsert(d.invoiceDao().getById(1)!!.copy(notes = "TEST von dort", introText = "TEST Einleitung dort"))
            "expense" -> d.expenseDao().upsert(d.expenseDao().getById(1)!!.let { it.copy(supplier = "TEST von dort", date = it.date.plusDays(1), receiptNumber = "TEST-999") })
            "project" -> d.projectDao().upsert(d.projectDao().getById(1)!!.copy(name = "TEST von dort", customerId = 4))
            else -> d.timeEntryDao().upsert(d.timeEntryDao().getById(1)!!.let { it.copy(description = "TEST von dort", date = it.date.plusDays(1)) })
        }
    }
    /** Column the user typed in and that was also changed elsewhere, and one changed elsewhere only. */
    private val both = mapOf("product" to "description", "customer" to "notes", "offer" to "notes", "order" to "notes", "invoice" to "notes",
        "expense" to "supplier", "project" to "name", "timeentry" to "description")
    private val onlyElsewhere = mapOf("product" to "catalogGroup", "customer" to "street", "offer" to "introText", "order" to "orderDate",
        "invoice" to "introText", "expense" to "date", "project" to "customerId", "timeentry" to "date")

    /** Changed elsewhere: asked, and both answers store what they say. */
    @Test fun aChangeElsewhereIsAskedAndBothAnswersHold() {
        for (c in changed) {
            val t = tables.getValue(c.type); val rec = ids.getValue(c.type)
            val stored = goOn(c, mine = false, changeElsewhere(c.type))
            assertTrue("$c", stored.saved)
            assertTrue("$c: ${stored.questions}", stored.questions.any { "Gespeichert: " in it && "TEST von dort" in it })
            for (column in listOf(both.getValue(c.type), onlyElsewhere.getValue(c.type)))
                assertEquals("$c Gespeichert keeps $column", field(stored.before, t, rec, column), field(stored.after, t, rec, column))

            val mine = goOn(c, mine = true, changeElsewhere(c.type))
            assertTrue("$c", mine.saved)
            assertTrue("$c Ihre Eingabe stores the input", field(mine.after, t, rec, both.getValue(c.type)) != "TEST von dort")
            // Without a start value from 772 the five big forms also ask what the user never typed, as „Ihre Eingabe“ with the old value;
            // receipts, projects and hours know the record as it was read and keep such a change without asking.
            val column = onlyElsewhere.getValue(c.type)
            if (c.type in listOf("expense", "project", "timeentry")) assertEquals("$c keeps $column", field(mine.before, t, rec, column), field(mine.after, t, rec, column))
            else assertTrue("$c puts the old $column back", field(mine.before, t, rec, column) != field(mine.after, t, rec, column))
        }
    }

    private fun delete(type: String): suspend (AppDatabase) -> Unit = { d -> d.openHelper.writableDatabase.execSQL("DELETE FROM `${tables.getValue(type)}` WHERE id=${ids.getValue(type)}") }

    @Test fun aRecordDeletedElsewhereIsNotMadeAgain() {
        for (c in changed.filter { it.type !in listOf("product", "customer") }) {
            val r = goOn(c, elsewhere = delete(c.type))
            assertTrue("$c: kept", !r.saved)
            assertTrue("$c: says so ${r.messages}", r.messages.isNotEmpty())
            assertEquals("$c", emptySet<String>(), r.written)
        }
    }

    /** As the code comment in CustomerAddressesStore says, and the article form does the same. */
    @Test fun aDeletedArticleOrCustomerIsSavedAgain() {
        for (c in changed.filter { it.type in listOf("product", "customer") }) {
            val r = goOn(c, elsewhere = delete(c.type))
            assertTrue("$c", r.saved && r.messages.isEmpty() && tables.getValue(c.type) in r.written)
        }
    }

    @Test fun aCustomerNumberTakenMeanwhileIsNotSaved() {
        val c = new.first { it.type == "customer" }
        asLeftBy772(c)
        runBlocking { db.customerDao().upsert(Customer(customerNumber = "10021", name = "TEST Zweiter", street = "TEST Weg", houseNumber = "1", postalCode = "10115", city = "Berlin")) }
        val before = dump()
        open(c)
        tap("Weiter bearbeiten"); save(c); idle()
        assertTrue(there("Nummer 10021 hat schon: TEST Zweiter", part = true))
        assertEquals(before, dump())
        assertEquals("kept", 1, Unfinished.list(app, "customer", 0).size)
    }

    // ------------------------------------------------------------------------------------------------ after a later update

    private fun short(k: String) = k.substringBeforeLast(':').substringAfterLast('.')
    @Suppress("UNCHECKED_CAST")
    private fun values(s: Unfinished.Slot) = TreeMap(ObjectInputStream(ByteArrayInputStream(s.payload)).readObject() as Map<String, ByteArray>)
    private fun bytes(v: Any) = ByteArrayOutputStream().also { b -> ObjectOutputStream(b).use { it.writeObject(v) } }.toByteArray()
    /** The app's classes (enums left out: a new constant costs nothing) inside one stored value. */
    private fun classesIn(value: ByteArray): Set<String> {
        val seen = HashSet<String>()
        if (value.isNotEmpty()) object : ObjectInputStream(ByteArrayInputStream(value)) {
            override fun resolveClass(desc: ObjectStreamClass): Class<*> = super.resolveClass(desc).also {
                if (desc.name.startsWith("de.chc.") && !it.isEnum) seen += it.name.substringAfterLast('.')
            }
        }.use { it.readObject() }
        return seen
    }
    /** The slot as a later app finds it: the values named [lost] hold a class that has another column now. */
    private fun older(s: Unfinished.Slot, lost: Set<String>): Unfinished.Slot {
        val map = values(s)
        map.keys.filter { short(it) in lost }.forEach { k -> map[k] = map.getValue(k).let { it.copyOf(it.size / 2) } }
        return Unfinished.Slot(s.type, s.recordId, s.savedAt, bytes(map))
    }
    /** Today's kept input: 772's, gone on with in today's form and left again. */
    private fun keptByToday(c: Case): Unfinished.Slot {
        asLeftBy772(c); open(c)
        compose.waitUntil(30_000) { there("Weiter bearbeiten") }
        tap("Weiter bearbeiten"); idle()
        visit = null; idle()
        return Unfinished.list(app, c.type, id(c)).single()
    }

    /**
     * For every case and every class in its kept values: is the input still offered when that class gains a column?
     * „hidden“ = not offered and no word about it, the file stays. „offered without …“ = offered with the sentence that something is missing.
     */
    @Test fun whatAClassChangeCosts() {
        val found = mutableListOf<String>()
        for (c in changed + new) {
            val s = keptByToday(c)
            val holds = values(s).entries.flatMap { (k, v) -> classesIn(v).map { it to short(k) } }.groupBy({ it.first }, { it.second })
            for ((cls, names) in holds.toSortedMap()) {
                Unfinished.clearAll(app)
                Unfinished.write(app, older(s, names.toSet()))
                val offered = Unfinished.offered(app, c.type, id(c))
                val what = offered.singleOrNull()?.let { "offered without " + Unfinished.missing(it)!!.map(::short).sorted().joinToString("+") } ?: "hidden"
                if (offered.isEmpty()) assertEquals("the file stays", 1, Unfinished.list(app, c.type, id(c)).size)
                found += "${c.name} $cls: $what"
            }
        }
        assertEquals(EXPECTED_AFTER_A_CLASS_CHANGE.trimIndent().lines(), found)
    }

    /** What is behind three of the lines above when the user opens the form. */
    @Test fun whatTheUserSeesThen() {
        fun damaged(name: String, lost: String) {
            val c = new.first { it.name == name }
            val s = keptByToday(c)
            asLeftBy772(c); Unfinished.clearAll(app)
            Unfinished.write(app, older(s, setOf(lost)))
            open(c); idle()
        }
        // The split is gone; the form holds the whole amount at 19 % and can be saved like that.
        damaged("receipt-new", "splitRows")
        assertTrue(there("Einzelne Angaben konnten nicht gemerkt werden", part = true))
        tap("Weiter bearbeiten")
        assertTrue(there("59,50")); assertTrue(!there("Teil 1")); assertTrue(there("Beleg speichern"))
        visit = null; idle()
        // Offered as if single details were missing, but nothing that was typed is there.
        damaged("customer-new", "form")
        assertTrue(there("Einzelne Angaben konnten nicht gemerkt werden", part = true))
        tap("Weiter bearbeiten")
        assertTrue(!there("TEST Neuer Kunde") && !there("TEST nur vormittags"))
        visit = null; idle()
        // Not offered at all: an empty form, no word about what was typed.
        damaged("offer-new", "current")
        assertTrue(!there("Weiter bearbeiten")); assertTrue(!there("TEST Eiche geliefert")); assertTrue(there("Kunde auswählen"))
    }

    // ------------------------------------------------------------------------------------------------ restore

    /** A restore replaces the kept input together with the records; what is newer than the backup is in the safety copy. */
    @Test fun restoreReplacesKeptInputWithTheRecords() {
        asLeftBy772(changed.first())
        val files = { Unfinished.TYPES.keys.sumOf { Unfinished.list(app, it).size } }
        assertEquals(16, files())
        runBlocking {
            val onTheDevice = files()
            Unfinished.clearAll(app)
            val without = backupFile(app, null) // a backup made while nothing was unfinished
            val f = File.createTempFile("fixture", ".zip", app.cacheDir).apply { writeBytes(resource("sicherung772.zip")) }
            BackupService.restore(app, opened(app, f, null))
            assertEquals(onTheDevice, files())
            val safety = BackupService.restore(app, opened(app, without, null))
            assertEquals("nothing of the device's input is left to meet restored records", 0, files())
            BackupService.restore(app, opened(app, File(BackupService.localDir(app), safety), null))
            assertEquals("all of it is in the safety copy", onTheDevice, files())
        }
    }
}

private const val EXPECTED_AFTER_A_CLASS_CHANGE = """
product-changed AttributeValue: hidden
product-changed AttributeValue${'$'}Number: hidden
product-changed AttributeValue${'$'}SelectOption: hidden
customer-changed AddressDraft: hidden
customer-changed AddressesState: hidden
customer-changed CustomerForm: hidden
offer-changed EditableOrderLine: hidden
offer-changed Offer: hidden
order-changed EditableOrderLine: hidden
invoice-changed AttributeValue: hidden
invoice-changed AttributeValue${'$'}SelectOption: hidden
invoice-changed EditableLine: hidden
receipt-changed Expense: hidden
receipt-changed SplitRow: hidden
project-changed Project: hidden
time-changed TimeEntry: hidden
product-new AttributeValue: offered without attributeValues
product-new AttributeValue${'$'}SelectOption: offered without attributeValues
customer-new AddressesState: offered without addresses
customer-new CustomerForm: offered without form
offer-new EditableOrderLine: offered without lines
offer-new Offer: hidden
order-new EditableOrderLine: offered without lines
invoice-new EditableLine: offered without lines
receipt-new SplitRow: offered without splitRows
"""
