/* One test per class: the app keeps its database per process (forkEvery = 1). TEST data only. */
package de.chc.rechnung.round772

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.safety.OneTapOneRecord
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The card with the letters on the page of an invoice in 3 monthly instalments, of which the first was due [ago] days before today. */
abstract class InstallmentLettersCard : OneTapOneRecord() {
    protected fun page(ago: Long, paid: Double = 0.0, letters: (Long) -> List<Reminder> = { emptyList() }): Long {
        seedVat(); val first = LocalDate.now().minusDays(ago)
        val id = runBlocking {
            val d = invoiceDraft(); val i = app.invoiceRepository.getInvoiceWithLineItems(d)!!
            app.invoiceRepository.saveDraft(i.invoice.copy(installmentCount = 3, firstDueDate = first), i.lineItems); app.invoiceRepository.finalize(d)
            if (paid > 0) app.invoiceRepository.addPayment(d, paid, LocalDate.now(), "")
            letters(d).forEach { app.database.reminderDao().upsert(it) }; d
        }
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onDuplicated = {}) } }
        return id
    }
    protected fun count(t: String) = compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().size
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class LettersNotYetTest : InstallmentLettersCard() {
    @Test fun saidInsteadOfOffered() {
        page(-3); waitForText("Es ist noch keine Rate überfällig. Die nächste ist am", substring = true)
        assertEquals(0, count("erstellen …")); assertEquals("said once", 0, count("Noch nicht fällig."))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class LettersStartAgainTest : InstallmentLettersCard() {
    /** The first instalment (7,93 €) had a letter and is paid, the second one is missed. */
    @Test fun friendlyForTheNext() {
        val id = page(40, 7.93) { d -> listOf(Reminder(invoiceId = d, level = 1, date = LocalDate.now().minusDays(30), deadline = LocalDate.now().minusDays(20), openAmount = 7.93, firstInstallment = 1)) }
        waitForText("Zahlungserinnerung erstellen …"); press("Zahlungserinnerung erstellen …"); waitFor(inDialog("Erstellen")); oneTap(inDialog("Erstellen")); settle()
        val r = runBlocking { app.database.reminderDao().getForInvoice(id) }.maxBy { it.id }
        assertEquals(listOf(1, 2, 7.93), listOf(r.level, r.firstInstallment, r.openAmount)); waitForText("1. Mahnung erstellen …")
    }
}
