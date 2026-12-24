package de.chc.rechnung.screens

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.robolectric.RuntimeEnvironment
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

/**
 * Shared parts of the screen walks (C4): reminders, customer page, payment booking. Every button a walk taps is first
 * scrolled to and must then be fully inside the screen – that is the reachability check of the large-font and dark
 * variants. Invented TEST data only.
 */
abstract class ScreenWalk : GuideHarness() {

    /** The phone's font size setting; unlike [fontScaleOverride] it reaches the dialogs too. */
    protected open val systemFontScale: Float = 1f

    @Before fun setFontScale() = RuntimeEnvironment.setFontScale(systemFontScale)

    protected val eur: NumberFormat = NumberFormat.getCurrencyInstance(Locale.GERMANY)

    protected fun seedCustomer(): Long {
        seedBase()
        return runBlocking { GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA) }
    }

    /** A finalized invoice dated [daysAgo] days back, due 14 days after that. */
    protected fun invoice(customerId: Long, daysAgo: Long, qty: Double = 2.0, installments: Int = 1): Long = runBlocking {
        val id = GuideSeed.draft(app, customerId, qty)
        val date = LocalDate.now().minusDays(daysAgo)
        val draft = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.invoiceRepository.saveDraft(
            draft.invoice.copy(invoiceDate = date, performanceDate = date, firstDueDate = date.plusDays(14), installmentCount = installments),
            draft.lineItems.map { it.copy(id = 0) }
        )
        app.invoiceRepository.finalize(id, date)
        id
    }

    protected fun number(id: Long): String = runBlocking { app.database.invoiceDao().getById(id)!!.invoiceNumber!! }

    protected fun gross(id: Long): Double = runBlocking {
        val inv = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        TaxCalculator.totalsFor(inv.invoice, inv.lineItems).grossTotal.toDouble()
    }

    protected fun paid(id: Long): Double = runBlocking { app.database.paymentDao().getForInvoice(id).sumOf { it.amount } }

    protected fun waitDb(condition: suspend () -> Boolean) {
        compose.waitUntil(UI_TIMEOUT_MS) { runBlocking { condition() } }
        compose.waitForIdle()
    }

    /** Scrolls to [node], checks that all of it is on the screen and large enough to hit, then taps it. */
    protected fun press(node: SemanticsNodeInteraction) {
        reachable(node)
        tap(node)
    }

    protected fun reachable(node: SemanticsNodeInteraction) {
        // A page can still load something above the button and push it a little: scroll again until it stays.
        fun whole() = node.fetchSemanticsNode().let { it.boundsInRoot.width >= it.size.width - 1 && it.boundsInRoot.height >= it.size.height - 1 }
        for (attempt in 1..5) { scrollTo(node); if (whole()) break; Thread.sleep(200); compose.waitForIdle() }
        node.assertIsDisplayed()
        val n = node.fetchSemanticsNode()
        val shown = n.boundsInRoot
        assertTrue("cut off: ${shown.width}x${shown.height} of ${n.size}", shown.width >= n.size.width - 1 && shown.height >= n.size.height - 1)
    }

    /** The first clickable node with exactly this text, once it is there. */
    protected fun button(label: String): SemanticsNodeInteraction {
        val matcher = hasText(label) and hasClickAction()
        waitFor(matcher)
        return compose.onAllNodes(matcher)[0]
    }

    /** Same, for dialog buttons: the dialog is the last window, so take the last match. */
    protected fun dialogButton(label: String): SemanticsNodeInteraction {
        val matcher = hasText(label) and hasClickAction()
        waitFor(matcher)
        val all = compose.onAllNodes(matcher)
        return all[all.fetchSemanticsNodes().size - 1]
    }

    protected fun row(text: String): SemanticsNodeInteraction {
        val matcher = hasText(text, substring = true) and hasClickAction()
        waitFor(matcher)
        return compose.onAllNodes(matcher)[0]
    }

    protected fun maria(): Customer = GuideSeed.TEST_MARIA
}
