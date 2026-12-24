package de.chc.rechnung.screens

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.data.FileLimits
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.components.ownReason
import de.chc.rechnung.ui.screens.ImportInvoiceScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 771: failures are said in plain German, never with the system's text. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FailureMessageScreenTest : ScreenWalk() {

    private fun failInserts(table: String) = app.database.openHelper.writableDatabase
        .execSQL("CREATE TRIGGER IF NOT EXISTS test_fail_$table BEFORE INSERT ON $table BEGIN SELECT RAISE(ABORT, 'open failed: ENOENT'); END")

    @org.junit.After fun dropTriggers() = listOf("invoices", "expenses").forEach { app.database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS test_fail_$it") }

    private fun noSystemText() {
        assertEquals(0, compose.onAllNodes(hasText("ENOENT", substring = true)).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodes(hasText("SQLite", substring = true)).fetchSemanticsNodes().size)
    }

    @Test fun onlyOurOwnSentencesAreShown() {
        assertEquals(FileLimits.tooLarge(FileLimits.DOCUMENT), ownReason(IllegalArgumentException(FileLimits.tooLarge(FileLimits.DOCUMENT))))
        assertNull(ownReason(java.io.FileNotFoundException("/data/x.pdf: open failed: ENOENT (No such file or directory)")))
        assertNull(ownReason(SecurityException("Permission Denial: reading com.example.")))
        assertNull(ownReason(IllegalStateException("Only a draft invoice can be finalized")))
        assertNull(ownReason(IllegalArgumentException("Failed requirement.")))
    }

    @Test fun oldInvoiceThatCannotBeSaved() {
        val id = seedCustomer()
        failInserts("invoices")
        compose.setContent { RechnungTheme { ImportInvoiceScreen(id, onDone = {}) } }
        compose.waitForIdle()
        val amount = compose.onNode(hasText("Gesamtbetrag", substring = true) and androidx.compose.ui.test.hasSetTextAction())
        reachable(amount); amount.performTextInput("120")
        press(button("Importierte Rechnung speichern"))
        waitForText("Nicht gespeichert.", substring = true)
        noSystemText()
    }

    @Test fun receiptThatCannotBeSaved() {
        seedBase()
        failInserts("expenses")
        compose.setContent { RechnungTheme { ExpenseEditorScreen(0L, onDone = {}) } }
        compose.waitForIdle()
        val amount = compose.onNode(hasText("Betrag", substring = true) and androidx.compose.ui.test.hasSetTextAction())
        reachable(amount); amount.performTextInput("20")
        val supplier = compose.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[0]
        reachable(supplier); supplier.performTextInput("TEST Laden")
        press(button("Beleg speichern"))
        waitForText("Nicht gespeichert.", substring = true)
        noSystemText()
    }
}
