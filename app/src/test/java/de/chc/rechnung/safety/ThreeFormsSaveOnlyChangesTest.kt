package de.chc.rechnung.safety

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.*
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.ui.components.*
import de.chc.rechnung.zeiten.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 773: receipt, project and time entry save only what the user has changed. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ThreeFormsSaveOnlyChangesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val db get() = app.database
    private val day = LocalDate.of(2026, 12, 1)
    private fun answer(c: Clash, mine: Boolean) = mapOf(c.key to ClashAnswer(c.storedValue, mine, c.enteredValue))

    // --- receipt ---
    private fun receipt(exportedAt: Long? = null) = runBlocking {
        db.expenseDao().getById(db.expenseDao().upsert(Expense(date = day, supplier = "TEST Baumarkt", gross = 50.0, exportedAt = exportedAt)))!!
    }
    private fun receiptNow(id: Long) = runBlocking { db.expenseDao().getById(id)!! }
    private fun start(e: Expense, l: List<ExpenseLine> = emptyList()) = ExpenseParts.all.valuesOf(ReceiptRecord(e, l)).let { FormStart(it, it) }
    private fun save(e: Expense, from: Expense, a: Map<String, ClashAnswer> = emptyMap(), lines: List<ExpenseLine> = emptyList(), reason: String? = null, photo: Belege.Attachment? = null) = runBlocking {
        try { Belege.saveExpense(app, e, photo, reason, lines, FormEntry(start(from), a)); emptyList() } catch (q: NeedsAnswer) { q.clashes }
    }
    private val split = listOf(ExpenseLine(expenseId = 0, taxRate = TaxRateType.STANDARD, gross = 40.0, category = "TOOLS"), ExpenseLine(expenseId = 0, taxRate = TaxRateType.REDUCED, gross = 20.0, category = "OTHER"))

    @Test fun receiptKeepsWhatCameFromElsewhere() {
        val opened = receipt()
        runBlocking { Belege.saveExpense(app, opened.copy(gross = 60.0), null, null, split) }
        assertTrue(save(opened.copy(note = "TEST Notiz"), opened).isEmpty())
        assertEquals("TEST Notiz" to 60.0, receiptNow(opened.id).let { it.note to it.gross })
        assertEquals("the split stays", listOf(40.0, 20.0), runBlocking { db.expenseLineDao().forExpense(opened.id) }.map { it.gross })
    }
    @Test fun receiptAsksAndStoresTheAnswer() {
        val opened = receipt(); runBlocking { Belege.saveExpense(app, opened.copy(gross = 60.0), null, null, split) }
        val mine = opened.copy(gross = 55.0)
        val c = save(mine, opened).single(); assertEquals("amount", c.key); assertEquals("nothing written", 60.0, receiptNow(opened.id).gross, 0.0)
        assertTrue(c.stored, c.stored.contains("Summe: 60,00 €"))
        assertTrue(save(mine, opened, answer(c, false)).isEmpty()); assertEquals(60.0, receiptNow(opened.id).gross, 0.0)
        assertTrue(save(mine, opened, answer(c, true)).isEmpty()); assertEquals(55.0, receiptNow(opened.id).gross, 0.0)
        assertEquals("no split left without its amount", 0, runBlocking { db.expenseLineDao().forExpense(opened.id) }.size)
    }
    /** Exported while the form was open: the note goes through, the amount only with a reason; the mark stays. */
    @Test fun receiptExportedMeanwhile() {
        val opened = receipt(); runBlocking { db.expenseDao().markExported(listOf(opened.id), 7L) }
        assertTrue(save(opened.copy(note = "TEST"), opened).isEmpty()); assertEquals(7L, receiptNow(opened.id).exportedAt)
        try { save(opened.copy(gross = 51.0), opened); fail("needs a reason") } catch (e: Belege.ReasonRequired) { assertEquals(listOf("gross"), e.changes.map { it.field }) }
        assertEquals(50.0, receiptNow(opened.id).gross, 0.0)
        save(opened.copy(gross = 51.0), opened, reason = "TEST Tippfehler")
        assertEquals(listOf("50,00" to "51,00"), runBlocking { db.expenseDao().corrections(opened.id) }.map { it.oldValue.take(5) to it.newValue.take(5) })
    }
    /** The reason was given for other values than the ones that would be written now. */
    @Test fun reasonCountsOnlyForWhatWasShown() = runBlocking {
        val opened = receipt(exportedAt = 1L)
        val seen = listOf(Belege.Change("gross", "Betrag", "1", "2"))
        try { Belege.saveExpense(app, opened.copy(gross = 51.0), null, "TEST", emptyList(), FormEntry(start(opened)), seen); fail("asked again") } catch (e: Belege.ReasonRequired) { }
        assertEquals(50.0, receiptNow(opened.id).gross, 0.0)
    }
    private fun photo(c: Int) = Belege.Attachment.Image(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(c) })
    private fun files() = Belege.dir(app).list()!!.toSet()
    /** Saved, but the form never heard of it: the second try asks nothing and leaves no second file. */
    @Test fun samePhotoTwiceIsOnePhoto() {
        val opened = receipt(); val p = photo(0xFF112233.toInt())
        assertTrue(save(opened, opened, photo = p).isEmpty()); val name = receiptNow(opened.id).fileName; val there = files()
        assertTrue(save(opened, opened, photo = p).isEmpty()); assertEquals(name, receiptNow(opened.id).fileName); assertEquals(there, files())
    }
    @Test fun everyReceiptColumnIsInAPartOrHasItsOwnWay() {
        val a = Expense(date = day, supplier = "a", gross = 1.0, createdAt = 1)
        val b = Expense(2, day.plusDays(1), "b", "b", 2.0, TaxRateType.ZERO, "TOOLS", "CARD", "b", "b", true, 2, 2, 2, "b", 2)
        val f = Expense::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        assertEquals(emptyList<String>(), f.filter { it.get(a) == it.get(b) }.map { it.name })
        var r = ReceiptRecord(a, emptyList()); ExpenseParts.all.forEach { r = it.take(r, ReceiptRecord(b, split, true)) }
        assertEquals(setOf("id", "fileName", "inputTaxDeductible", "createdAt", "rev", "changedAt", "changedBy", "exportedAt"), f.filter { it.get(r.expense) != it.get(b) }.map { it.name }.toSet())
        assertEquals(split to true, r.lines to r.newPhoto)
    }

    // --- project ---
    private fun customer(n: String) = runBlocking { db.customerDao().upsert(Customer(name = n)) }
    private fun project(p: Project) = runBlocking { db.projectDao().getById(db.projectDao().upsert(p))!! }
    private fun projectNow(id: Long) = runBlocking { db.projectDao().getById(id)!! }
    private fun save(p: Project, from: Project, a: Map<String, ClashAnswer> = emptyMap()) = runBlocking {
        val v = ProjectParts.all().valuesOf(from)
        try { Zeiten.saveProject(app, p, from, FormEntry(FormStart(v, v), a)); emptyList() } catch (q: NeedsAnswer) { q.clashes }
    }
    @Test fun projectKeepsAndAsks() {
        val opened = project(Project(name = "TEST Dach", notes = "TEST alt"))
        runBlocking { Zeiten.saveProject(app, opened.copy(notes = "TEST dort")); Zeiten.setClosed(app, opened.id, day) }
        assertTrue(save(opened.copy(name = "TEST Keller"), opened).isEmpty())
        assertEquals(listOf("TEST Keller", "TEST dort", day), projectNow(opened.id).let { listOf(it.name, it.notes, it.closedAt) })
        val c = save(opened.copy(notes = "TEST hier"), opened).single(); assertEquals("TEST dort" to "TEST hier", c.stored to c.entered)
        assertTrue(save(opened.copy(notes = "TEST hier"), opened, answer(c, true)).isEmpty()); assertEquals("TEST hier", projectNow(opened.id).notes)
    }
    /** Another customer here, a site address for the old one elsewhere: asked, or the work would be done at the wrong place. */
    @Test fun customerAndSiteAreAskedTogether() {
        val a = customer("TEST Erste"); val b = customer("TEST Zweite")
        val opened = project(Project(name = "TEST Dach", customerId = a))
        runBlocking { Zeiten.saveProject(app, opened.copy(siteAddressEnabled = true, siteCity = "TEST-Dorf")) }
        val c = save(opened.copy(customerId = b), opened)
        assertEquals(setOf("customer", "site"), c.map { it.key }.toSet()); assertEquals(a, projectNow(opened.id).customerId)
        assertTrue(c.single { it.key == "customer" }.let { it.stored.startsWith("TEST Erste") && it.entered.startsWith("TEST Zweite") })
        assertTrue(save(opened.copy(customerId = b), opened, c.associate { it.key to ClashAnswer(it.storedValue, true, it.enteredValue) }).isEmpty())
        assertEquals(b to false, projectNow(opened.id).let { it.customerId to it.siteAddressEnabled })
    }
    @Test fun closingWritesNothingElse() = runBlocking {
        val p = project(Project(name = "TEST Dach", notes = "TEST")); Zeiten.setClosed(app, p.id, day)
        assertEquals(p.copy(closedAt = day), projectNow(p.id)); Zeiten.setClosed(app, p.id, null); assertEquals(p, projectNow(p.id))
    }
    @Test fun everyProjectColumnIsInAPartOrHasItsOwnWay() {
        val a = Project(name = "a", createdAt = 1); val b = Project(2, "b", 2, 2, 2, true, "b", "b", "b", "b", "b", day, 2)
        val f = Project::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        assertEquals(emptyList<String>(), f.filter { it.get(a) == it.get(b) }.map { it.name })
        val r = ProjectParts.all().fold(a) { x, p -> p.take(x, b) }
        assertEquals(setOf("id", "closedAt", "createdAt"), f.filter { it.get(r) != it.get(b) }.map { it.name }.toSet())
    }

    // --- time entry ---
    private fun entryNow(id: Long) = runBlocking { db.timeEntryDao().getById(id)!! }
    private fun entry(): TimeEntry { val p = project(Project(name = "TEST Dach")).id; return runBlocking { TimeEntry(projectId = p, date = day, minutes = 600, worker = "TEST Klaus", hourlyRateNet = 45.0, description = "TEST alt").let { it.copy(id = db.timeEntryDao().upsert(it)) } } }
    private fun save(e: TimeEntry, from: TimeEntry, a: Map<String, ClashAnswer> = emptyMap(), worker: String = e.worker) = runBlocking {
        val v = EntryParts.all().valuesOf(from)
        try { Zeiten.saveEntries(app, e, listOf(worker), from, FormEntry(FormStart(v, v), a)); emptyList() } catch (q: NeedsAnswer) { q.clashes }
    }
    @Test fun entryKeepsAndAsks() {
        val opened = entry(); runBlocking { db.timeEntryDao().upsert(opened.copy(minutes = 480, hourlyRateNet = 50.0)) }
        assertTrue(save(opened.copy(description = "TEST neu"), opened).isEmpty())
        assertEquals(listOf("TEST neu", 480, 50.0), entryNow(opened.id).let { listOf(it.description, it.minutes, it.hourlyRateNet) })
        val c = save(opened.copy(hourlyRateNet = 55.0), opened).single(); assertEquals("rate", c.key); assertEquals(50.0, entryNow(opened.id).hourlyRateNet, 0.0)
        assertTrue(save(opened.copy(hourlyRateNet = 55.0), opened, answer(c, true)).isEmpty()); assertEquals(55.0, entryNow(opened.id).hourlyRateNet, 0.0)
        assertTrue(save(opened, opened, worker = "TEST Petra").isEmpty()); assertEquals("TEST Petra", entryNow(opened.id).worker)
    }
    /** A typed time never goes over one that was shortened elsewhere, not even by an answer. */
    @Test fun timeIsNeverAnsweredWithMine() {
        val opened = entry(); runBlocking { db.timeEntryDao().upsert(opened.copy(minutes = 480)) }
        try { save(opened.copy(minutes = 660), opened); fail("told") } catch (e: Zeiten.TimeChanged) { assertEquals(480, e.stored.minutes) }
        assertEquals(480, entryNow(opened.id).minutes)
    }
    @Test fun everyEntryColumnIsInAPartOrHasItsOwnWay() {
        val a = TimeEntry(projectId = 1, date = day, minutes = 1, createdAt = 1)
        val b = TimeEntry(2, 2, day.plusDays(1), 2, 2, 2, 2, "b", 2, "b", 2.0, TaxRateType.ZERO, false, "b", 2, 2)
        val f = TimeEntry::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        assertEquals(emptyList<String>(), f.filter { it.get(a) == it.get(b) }.map { it.name })
        val r = EntryParts.all().fold(a) { x, p -> p.take(x, b) }
        assertEquals(setOf("id", "invoiceId", "createdAt"), f.filter { it.get(r) != it.get(b) }.map { it.name }.toSet())
    }
}
