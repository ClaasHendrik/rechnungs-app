/* One test per class: the app keeps its database per process (forkEvery = 1). TEST data only. */
package de.chc.rechnung.round772

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.OffenePostenScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** What is said about every instalment, and how much of an invoice is overdue. 3 instalments: 7,93 €, 7,93 €, 7,94 €. */
abstract class InstallmentPages : InstallmentLettersCard() {
    protected val credited = "Zahlungen werden zuerst auf die älteste Rate angerechnet."
    private fun texts() = compose.onAllNodes(SemanticsMatcher("text") { it.config.getOrNull(SemanticsProperties.Text) != null }, useUnmergedTree = true)
        .fetchSemanticsNodes().map { n -> n.config[SemanticsProperties.Text].joinToString(" ") { it.text }.replace('\u00a0', ' ') }
    /** The text after each „N. Rate · date“. */
    protected fun states(): List<String> { val t = texts(); return t.indices.filter { Regex("\\d\\. Rate · .*").matches(t[it]) }.map { t[it + 1] } }
    protected fun openItems(vararg invoices: Pair<Int, Double>): List<String> {
        seedVat()
        runBlocking { for ((count, paid) in invoices) {
            val d = invoiceDraft(); val i = app.invoiceRepository.getInvoiceWithLineItems(d)!!
            app.invoiceRepository.saveDraft(i.invoice.copy(installmentCount = count, firstDueDate = LocalDate.now().minusDays(5)), i.lineItems); app.invoiceRepository.finalize(d)
            if (paid > 0) app.invoiceRepository.addPayment(d, paid, LocalDate.now(), "")
        } }
        compose.setContent { RechnungTheme { OffenePostenScreen({}, {}) } }; waitForText("Fällig seit", substring = true); settle()
        return texts()
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class InstallmentLinesPartlyPaidTest : InstallmentPages() {
    @Test fun whatIsLeftOfEach() {
        page(40, 10.0); waitForText("1. Rate", substring = true); waitForText("noch", substring = true)
        assertEquals(listOf("7,93 € · bezahlt", "noch 5,86 € von 7,93 € · überfällig", "noch 7,94 € · offen"), states()); assertEquals(1, count(credited))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class InstallmentLinesUnpaidTest : InstallmentPages() {
    @Test fun withoutAPaymentNothingIsCredited() {
        page(5); waitForText("noch", substring = true)
        assertEquals(listOf("noch 7,93 € · überfällig", "noch 7,93 € · offen", "noch 7,94 € · offen"), states()); assertEquals(0, count(credited))
    }
}

/** Large text: the words after an instalment stay whole; they go below the date instead of beside it. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class InstallmentLinesLargeTextTest : InstallmentPages() {
    @Test fun wordsStayWhole() {
        RuntimeEnvironment.setFontScale(2f); page(40, 10.0); waitForText("noch", substring = true)
        for (n in compose.onAllNodes(hasText(" · überfällig", substring = true) and hasText("noch", substring = true), useUnmergedTree = true).fetchSemanticsNodes().also { assertEquals(1, it.size) }) {
            val l = mutableListOf<androidx.compose.ui.text.TextLayoutResult>(); n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!(l)
            val s = l[0].layoutInput.text.text
            for (i in 0 until l[0].lineCount - 1) assertTrue("broken inside a word: „${s.substring(l[0].getLineStart(i), l[0].getLineEnd(i))}“", s[l[0].getLineEnd(i) - 1].isWhitespace())
        }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OpenItemsOverduePartTest : InstallmentPages() {
    /** Said only where a part is overdue: not with one payment, not when nothing else is open. */
    @Test fun namedInTheCard() = assertEquals(listOf("Überfällig: 7,93 € (offen 23,80 €)"), openItems(3 to 0.0, 1 to 0.0, 1 to 5.0).filter { it.startsWith("Überfällig: ") })
}
