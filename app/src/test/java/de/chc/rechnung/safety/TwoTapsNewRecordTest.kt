/* 773: two quick taps on „Speichern“ of a new record make one record. One test per class, as in OneTapOneRecordTest. TEST data only. */
package de.chc.rechnung.safety

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.RecurringSetupPage
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewReceiptTwoTapsTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val before = count()
        compose.setContent { RechnungTheme { ExpenseEditorScreen(0L, onDone = {}) } }
        put("Lieferant / Geschäft", "TEST Baumarkt"); put("Betrag brutto (€)", "10,00")
        twoTapsAtOnce(button("Beleg speichern"))
        assertEquals("one receipt", before + 1, count())
    }
    private fun count() = runBlocking { app.database.expenseDao().observeAll().first().size }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class NewPlanTwoTapsTest : OneTapOneRecord() {
    @Test fun once() {
        seedVat(); val id = issued()
        compose.setContent { RechnungTheme { RecurringSetupPage(id, onDismiss = {}, onCreated = {}) } }
        twoTapsAtOnce(button("Einrichten"))
        assertEquals("one plan", 1, runBlocking { app.database.recurringInvoiceDao().observeAll().first().size })
    }
}
