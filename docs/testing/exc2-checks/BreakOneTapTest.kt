package de.chc.rechnung.safety

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.ImportedInvoiceScreen
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper


/* For app/src/test/java/de/chc/rechnung/safety, on 42fff1b3. Red there: TmpIssuedElsewhereThenSaveTest, TmpReminderPageRebuiltTest. TEST data only. */
private val STEPS = listOf("INSERT ON invoices", "INSERT ON invoice_line_items", "INSERT ON request_keys", "UPDATE ON invoices", "INSERT ON payments")
abstract class Break : OneTapOneRecord() {
    protected fun sql(q: String) = runBlocking(Dispatchers.IO) { app.database.openHelper.writableDatabase.execSQL(q) }
    protected fun stopAt(step: String) = sql("CREATE TRIGGER tmpstop BEFORE $step BEGIN SELECT RAISE(ABORT, 'TEST stop'); END")
    protected fun go() = sql("DROP TRIGGER IF EXISTS tmpstop")
    protected fun cash(id: Long) = runBlocking { val i = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.invoiceRepository.saveDraft(i.invoice.copy(paymentTerms = de.chc.rechnung.data.PaymentTerms.CASH_ON_DELIVERY), i.lineItems.map { it.copy(id = 0) }) }
    protected fun seqs() = invoices().mapNotNull { it.invoiceSeq }.sorted()
    protected fun say(t: String) = println("ONE $t")
}
/** Stopped at every single write (rolled back as when the app ends there), then the same form again. */
@RunWith(AndroidJUnit4::class)
class TmpStopAtEveryWriteTest : Break() {
    @Test fun once(): Unit = runBlocking {
        seedVat(); val repo = app.invoiceRepository; val made = ArrayList<Long>()
        val proto = app.invoiceRepository.getInvoiceWithLineItems(cash(invoiceDraft()))!!
        repo.finalize(proto.invoice.id); val first = seqs().single()
        STEPS.forEachIndexed { n, step ->
            suspend fun all(): Long { val id = repo.saveDraft(proto.invoice.copy(id = 0), proto.lineItems.map { it.copy(id = 0) }, "TEST-$n"); repo.finalize(id); return id }
            stopAt(step); val e = runCatching { all() }.exceptionOrNull(); go()
            assertEquals("stopped at $step", true, e != null)
            val open = invoices().count { it.status == InvoiceStatus.DRAFT }
            val id = all(); assertEquals(id, all()); made += id
            assertEquals("$step: invoices", n + 2, invoices().size); assertEquals("$step: no gap", (first..first + n + 1).toList(), seqs())
            assertEquals("$step: paid once", listOf(23.8), payments(id))
            say("stop at $step: drafts left before the second try $open, afterwards ${invoices().size} invoices, numbers ${numbers()}")
        }
    }
}
/** Eight pages issue the same invoice at once, beside four others. */
@RunWith(AndroidJUnit4::class)
class TmpManyAtOnceTest : Break() {
    @Test fun once(): Unit = runBlocking {
        seedVat(); val ids = List(5) { cash(invoiceDraft()) }
        repeat(1) { @Suppress("OPT_IN_USAGE") val jobs = (List(8) { ids[0] } + ids.drop(1)).shuffled().map { id -> GlobalScope.launch(Dispatchers.IO) { app.invoiceRepository.finalize(id) } }; jobs.forEach { it.join() } }
        val q = seqs(); assertEquals(5, q.size); assertEquals((q.first()..q.first() + 4).toList(), q); ids.forEach { assertEquals(listOf(23.8), payments(it)) }
        say("eight at once: ${numbers()}")
    }
}
/** Through the page: refused at the number, at the cash payment, for missing data; then tapped again. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class TmpRefusedThenAgainTest : Break() {
    @Test fun once() {
        seedVat(); val id = cash(invoiceDraft()); var shown = 0
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = { shown++ }) } }
        press("Rechnung abschließen (Nummer vergeben)"); val yes = inDialog("Abschließen")
        waitFor(yes)
        for (step in listOf("INSERT ON payments", "UPDATE ON invoices")) { stopAt(step); try { oneTap(yes); settle() } finally { go() }
            say("refused at $step: toast ${toast()}, numbers ${numbers()}, payments ${payments(id)}"); assertEquals(0, numbers().size); assertEquals(0, payments(id).size) }
        val good = runBlocking { app.settingsRepository.settingsFlow.first() }
        runBlocking { app.settingsRepository.save(good.copy(businessName = "", ownerName = "", taxNumber = "", vatId = "")) }
        oneTap(yes); settle(); say("missing data: toast ${toast()}, numbers ${numbers()}"); assertEquals(0, numbers().size)
        runBlocking { app.settingsRepository.save(good) }; settle()
        if (compose.onAllNodes(yes).fetchSemanticsNodes().isEmpty()) { press("Rechnung abschließen (Nummer vergeben)"); waitFor(yes) }
        oneTap(yes); settle()
        assertEquals(1, shown); assertEquals(1, invoices().size); assertEquals(1, numbers().size); assertEquals(listOf(23.8), payments(id))
    }
}
/** The draft is open here and is issued on another page; then „Änderungen speichern“ here. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class TmpIssuedElsewhereThenSaveTest : Break() {
    @Test fun nothingWritten() {
        seedVat(); val id = invoiceDraft(); var shown = 0
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = { shown++ }) } }
        put("Menge", "7"); runBlocking { app.invoiceRepository.finalize(id) }
        var seen: Throwable? = null; val old = Thread.getDefaultUncaughtExceptionHandler(); Thread.setDefaultUncaughtExceptionHandler { _, e -> seen = e }
        val r = runCatching { press("Änderungen speichern (noch keine Nummer)"); settle() }; Thread.setDefaultUncaughtExceptionHandler(old)
        say("issued elsewhere, then saved here: thrown ${r.exceptionOrNull()} / $seen, toast ${toast()}")
        assertEquals(2.0, runBlocking { app.invoiceRepository.getInvoiceWithLineItems(id)!!.lineItems.single().quantity }, 0.0)
        assertEquals("no crash", null, r.exceptionOrNull() ?: seen)
    }
}
/** The page is built anew while the payment is being stored (window made narrower), the dialog opened again and saved again. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class TmpPaymentPageRebuiltTest : Break() {
    @Test fun once() {
        seedVat(); val id = issued(); val wide = mutableStateOf(true); var again = false; var field = ""
        compose.setContent { RechnungTheme { if (wide.value) InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) else androidx.compose.foundation.layout.Box { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } } }
        openPayment()
        whileBusy {
            oneTap(inDialog("Speichern")); redraw(); compose.runOnUiThread { wide.value = false }; redraw()
            val b = button("+ Zahlung erfassen")
            if (compose.onAllNodes(b).fetchSemanticsNodes().isNotEmpty()) { oneTap(b); redraw()
                val s = inDialog("Speichern"); again = compose.onAllNodes(s).fetchSemanticsNodes().any { SemanticsProperties.Disabled !in it.config }
                if (again) { oneTap(s); redraw() } }
        }
        settle(); say("page rebuilt while storing: second dialog usable $again, payments ${payments(id)}")
        assertEquals(listOf(23.8), payments(id))
    }
}
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class TmpReminderPageRebuiltTest : Break() {
    @Test fun once() {
        seedVat(); val id = issued(); val wide = mutableStateOf(true); var again = false
        @androidx.compose.runtime.Composable fun card() = de.chc.rechnung.ui.screens.ReminderCard(id, "TEST", isOpen = true, isOverdue = true, onMessage = {})
        compose.setContent { RechnungTheme { if (wide.value) card() else androidx.compose.foundation.layout.Box { card() } } }
        val open = hasText("erstellen …", substring = true) and hasClickAction(); waitFor(open); oneTap(open); compose.waitForIdle(); val s = inDialog("Erstellen"); waitFor(s)
        whileBusy { oneTap(s); redraw(); compose.runOnUiThread { wide.value = false }; redraw()
            if (compose.onAllNodes(open).fetchSemanticsNodes().isNotEmpty()) { oneTap(open); redraw(); again = compose.onAllNodes(s).fetchSemanticsNodes().any { SemanticsProperties.Disabled !in it.config }; if (again) { oneTap(s); redraw() } } }
        settle(); val l = runBlocking { app.database.reminderDao().observeForInvoice(id).first() }.map { it.level }.sorted()
        say("reminder, page rebuilt while storing: second dialog usable $again, stages $l"); assertEquals(listOf(1), l)
    }
}
/** Kept input continued after more than seven days, when the key is gone. */
@RunWith(AndroidJUnit4::class)
class TmpOldKeyTest : Break() {
    @Test fun once(): Unit = runBlocking {
        seedVat(); val repo = app.invoiceRepository; val p = repo.getInvoiceWithLineItems(invoiceDraft())!!; val new = p.invoice.copy(id = 0); val l = p.lineItems.map { it.copy(id = 0) }
        val id = repo.saveDraft(new, l, "TEST-old"); repo.finalize(id)
        sql("UPDATE request_keys SET createdAt = createdAt - ${8L * 24 * 3_600_000}"); repo.saveDraft(new, l, "TEST-other")
        val second = repo.saveDraft(new, l, "TEST-old"); say("same form after 8 days: same invoice ${second == id}")
    }
}
