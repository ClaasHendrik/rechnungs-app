package de.chc.rechnung.screens

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.data.FileLimits
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.components.ownReason
import de.chc.rechnung.ui.screens.ImportInvoiceScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.ScannerHandoverActivity
import de.chc.verbund.ScannerHandover
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

/**
 * 771: failures are said in plain German, never with the system's text; a file that is too large is said at once.
 * One test per class: the database lives as long as the class's JVM.
 */
abstract class Failures : ScreenWalk() {
    protected fun failInserts(table: String) = app.database.openHelper.writableDatabase
        .execSQL("CREATE TRIGGER IF NOT EXISTS test_fail_$table BEFORE INSERT ON $table BEGIN SELECT RAISE(ABORT, 'open failed: ENOENT'); END")

    @org.junit.After fun dropTriggers() = listOf("invoices", "expenses").forEach { app.database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS test_fail_$it") }

    /** The save runs on another thread and answers on the main thread: let both get on while waiting. */
    protected fun said() = compose.waitUntil(UI_TIMEOUT_MS) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        compose.onAllNodes(hasText("Nicht gespeichert.", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    protected fun noSystemText() {
        assertEquals(0, compose.onAllNodes(hasText("ENOENT", substring = true)).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodes(hasText("SQLite", substring = true)).fetchSemanticsNodes().size)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FailureOnlyOurOwnSentencesAreShownScreenTest : Failures() {
    @Test fun onlyOurOwnSentencesAreShown() {
        assertEquals(FileLimits.tooLarge(FileLimits.DOCUMENT), ownReason(IllegalArgumentException(FileLimits.tooLarge(FileLimits.DOCUMENT))))
        assertNull(ownReason(java.io.FileNotFoundException("/data/x.pdf: open failed: ENOENT (No such file or directory)")))
        assertNull(ownReason(SecurityException("Permission Denial: reading com.example.")))
        assertNull(ownReason(IllegalStateException("Only a draft invoice can be finalized")))
        assertNull(ownReason(IllegalArgumentException("Failed requirement.")))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FailureOldInvoiceThatCannotBeSavedScreenTest : Failures() {
    @Test fun oldInvoiceThatCannotBeSaved() {
        val id = seedCustomer()
        failInserts("invoices")
        compose.setContent { RechnungTheme { ImportInvoiceScreen(id, onDone = {}) } }
        compose.waitForIdle()
        val amount = compose.onNode(hasText("Gesamtbetrag", substring = true) and androidx.compose.ui.test.hasSetTextAction())
        reachable(amount); amount.performTextInput("120")
        press(button("Importierte Rechnung speichern"))
        said()
        noSystemText()
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FailureReceiptThatCannotBeSavedScreenTest : Failures() {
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
        said()
        noSystemText()
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FailureTooLargePdfIsSaidWhenPickedScreenTest : Failures() {
    /** A file another app serves as a PDF of 60 MB; it is never read, the stated size is enough. */
    class HugePdf : ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: Uri) = "application/pdf"
        override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor =
            MatrixCursor(arrayOf(OpenableColumns.SIZE)).apply { addRow(arrayOf<Any>(60L * 1024 * 1024)) }
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
    }

    @Test fun tooLargePdfIsSaidWhenPicked() {
        val id = seedCustomer()
        Robolectric.setupContentProvider(HugePdf::class.java, "test.huge")
        var registry: androidx.activity.result.ActivityResultRegistry? = null
        val pick = object : androidx.activity.result.ActivityResultRegistry() {
            override fun <I, O> onLaunch(code: Int, contract: androidx.activity.result.contract.ActivityResultContract<I, O>, input: I, options: androidx.core.app.ActivityOptionsCompat?) {
                dispatchResult(code, Activity.RESULT_OK, Intent().setData(Uri.parse("content://test.huge/a.pdf")))
            }
        }
        registry = pick
        val owner = object : androidx.activity.result.ActivityResultRegistryOwner { override val activityResultRegistry = registry!! }
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.activity.compose.LocalActivityResultRegistryOwner provides owner) {
                RechnungTheme { ImportInvoiceScreen(id, onDone = {}) }
            }
        }
        compose.waitForIdle()
        press(button("Datei wählen"))
        waitForText(FileLimits.tooLarge(FileLimits.ATTACHMENT))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class FailureTooLargeScannerFileGetsFittingAdviceScreenTest : Failures() {
    @Test fun tooLargeScannerFileGetsFittingAdvice() {
        val big = java.io.File(app.cacheDir, "TEST-gross.pdf")
        java.io.RandomAccessFile(big, "rw").use { it.setLength(FileLimits.DOCUMENT + 1) }
        val intent = Intent().setData(Uri.fromFile(big))
            .putExtra(ScannerHandover.EXTRA_JSON, ScannerHandover(ScannerHandover.Art.BELEG).toJson())
        Robolectric.buildActivity(ScannerHandoverActivity::class.java, intent).create()
        assertEquals("Die Datei vom Scanner ist zu groß (mehr als 20 MB). Bitte scannen Sie weniger Seiten auf einmal.", ShadowToast.getTextOfLatestToast())
    }
}
