package de.chc.rechnung.screens

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Payment
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.components.ownReason
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.RecurringListScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate

/**
 * 771: a refusal written for the user is always shown, also with a placeholder in it or a folder that is gone.
 * One test per class: the database lives as long as the class's JVM.
 */
abstract class Refusals : ScreenWalk() {
    protected val reason = "Bitte im Einleitungs- oder Schlusstext noch ersetzen: {Objekt}"

    /** A draft whose introduction still holds a placeholder the app cannot fill. */
    protected fun openPlaceholder(customerId: Long, recurringId: Long? = null): Long = runBlocking {
        val id = GuideSeed.draft(app, customerId, 2.0)
        val d = app.invoiceRepository.getInvoiceWithLineItems(id)!!
        app.invoiceRepository.saveDraft(d.invoice.copy(introText = "TEST Arbeiten an {Objekt}", recurringId = recurringId), d.lineItems.map { it.copy(id = 0) })
        id
    }

    protected fun why(block: suspend () -> Unit): String? = ownReason(runCatching { runBlocking { block() } }.exceptionOrNull())
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class RefusalFinalizeSaysWhatToReplaceScreenTest : Refusals() {
    @Test fun finalizeSaysWhatToReplace() {
        val id = openPlaceholder(seedCustomer())
        assertEquals(reason, why { app.invoiceRepository.finalize(id, LocalDate.now()) })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class RefusalMissingRecordsAreNamedScreenTest : Refusals() {
    @Test fun missingRecordsAreNamed() {
        seedBase()
        assertEquals("Zahlung nicht gefunden.", why { app.invoiceRepository.reversePayment(Payment(id = 999, invoiceId = 999, amount = 1.0, date = LocalDate.now()), "TEST") })
        assertEquals("Kunde nicht gefunden.", why { ImportedInvoices.create(app, 999, "TEST-1", LocalDate.now(), 10.0, 14, ImportedInvoices.PaidState.OPEN, 0.0, LocalDate.now(), null) })
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class RefusalEditorSaysWhatToReplaceScreenTest : Refusals() {
    @Test fun editorSaysWhatToReplace() {
        val id = openPlaceholder(seedCustomer())
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) } }
        press(button("Rechnung abschließen (Nummer vergeben)"))
        ShadowToast.reset()
        press(dialogButton("Abschließen"))
        compose.waitUntil(UI_TIMEOUT_MS) { ShadowLooper.idleMainLooper(); ShadowToast.getTextOfLatestToast() != null }
        assertEquals(reason, ShadowToast.getTextOfLatestToast())
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class RefusalFinalizingSeveralSaysWhatToReplaceScreenTest : Refusals() {
    @Test fun finalizingSeveralSaysWhatToReplace() {
        val c = seedCustomer()
        val plan = runBlocking {
            app.database.recurringInvoiceDao().upsert(de.chc.rechnung.data.RecurringInvoice(customerId = c, templateId = app.database.invoiceTemplateDao().getDefault()!!.id, name = "TEST Wartung", nextPeriodStart = LocalDate.now()))
        }
        openPlaceholder(c, plan); openPlaceholder(c, plan)
        compose.setContent { RechnungTheme { RecurringListScreen(onBack = {}, onOpenPlan = {}, onOpenDraft = {}) } }
        press(button("Alle 2 abschließen"))
        press(dialogButton("Abschließen"))
        waitForText(reason, substring = true)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class RefusalBackupSaysWhatIsWrongWithTheFolderScreenTest : Refusals() {
    @Test fun backupSaysWhatIsWrongWithTheFolder() {
        seedBase()
        BackupConfig(app).setTarget(BackupConfig.TargetKind.FOLDER, Uri.parse("content://test.gone/tree/1"), "TEST Ordner")
        val r = runBlocking { BackupService.run(app, force = true) }
        val message = (r as BackupService.RunResult.Failed).message
        assertTrue(message, message.startsWith("Backup-Ziel nicht erreichbar. "))
        assertTrue(message, message.contains("Bitte wählen Sie das Sicherungsziel neu aus."))
        assertTrue(message, message.contains("Schreibberechtigung") || message.contains("Ordner wurde nicht gefunden"))
    }
}
