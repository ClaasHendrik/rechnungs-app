package de.chc.rechnung.look

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.IncomingFiles
import de.chc.rechnung.RechnungAppRoot
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.input.LocalShortcuts
import de.chc.rechnung.ui.screens.BackupScreen
import de.chc.rechnung.ui.screens.ContactsTransferScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.screens.PasswordSetupDialog
import de.chc.rechnung.ui.screens.ProductsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** „Auftrag bestätigen und festschreiben?“ cannot be taken back, and already at 150 % the end was missing: that a draft invoice is
 * made, and what to do when something has to change later. */
abstract class FixOrderDialogLargeText(size: Float) : DialogsLargeText(size) {
    @Test fun everyTextIsShownFrom150Percent() {
        seedBase()
        val id = runBlocking {
            app.database.orderDao().upsert(Order(customerId = firstCustomer().id)).also {
                app.database.orderLineItemDao().upsertAll(listOf(OrderLineItem(orderId = it, position = 0, description = "TEST Buche ofenfertig", quantity = 8.0,
                    unit = "Ster", unitPriceNet = 125.0, taxRateType = TaxRateType.STANDARD)))
            }
        }
        compose.setContent { RechnungTheme { OrderEditorScreen(orderId = id, onDone = {}) } }
        waitForText("Unterwegs")
        // The switch has no name of its own: the one at the height of its label.
        val label = compose.onNode(hasText("Unterwegs"), useUnmergedTree = true).performScrollTo().fetchSemanticsNode().positionInRoot.y
        val switches = compose.onAllNodes(isToggleable())
        val at = switches.fetchSemanticsNodes().let { all -> all.indices.minBy { kotlin.math.abs(all[it].positionInRoot.y - label) } }
        switches[at].performClick()
        shownWhole("Stornieren und als neuen Auftrag kopieren")
        everyTextShownWhole()
        press("Abbrechen")
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class FixOrderDialog150Test : FixOrderDialogLargeText(1.5f)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class FixOrderDialog200Test : FixOrderDialogLargeText(2f)

/** „Auf 19 % ändern?“: that invoices already written do not change stood below the edge. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class VatSwitchDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = false)) }
        compose.setContent { RechnungTheme { ProductsScreen(onOpenProduct = {}, onOpenCategories = {}, onOpenBasisdaten = {}, onBack = {}) } }
        press("Auf 19 % ändern")
        shownWhole("Bereits geschriebene Rechnungen")
        everyTextShownWhole()
    }
}

/** An e-invoice handed over by another app: save it only when it was expected. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class IncomingInvoiceDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        compose.setContent { CompositionLocalProvider(LocalShortcuts provides shortcuts) { RechnungAppRoot() } }
        val shared = Uri.parse("content://de.chc.test/rechnung.xml")
        org.robolectric.Shadows.shadowOf(app.contentResolver).registerInputStream(shared, KontorRestLook.EINVOICE.byteInputStream())
        IncomingFiles.uri.value = shared
        waitForText("Datei übernehmen")
        press("Weiter")
        shownWhole("nur, wenn Sie sie erwartet haben")
        everyTextShownWhole()
    }
}

/** A target for the backup was chosen: with or without a password, and that it can be changed later. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class PasswordChoiceDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        val folder = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, android.app.Activity.RESULT_OK, android.content.Intent().setData(Uri.parse("content://de.chc.test/tree/TEST")))
                }
            }
        }
        compose.setContent { RechnungTheme { CompositionLocalProvider(LocalActivityResultRegistryOwner provides folder) { BackupScreen(onBack = {}) } } }
        press("In einem Ordner speichern …")
        shownWhole("Sie können das später jederzeit ändern")
        everyTextShownWhole()
    }
}

/** The two passwords differ: with that line the advice to write it down went below the edge. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class PasswordSetupDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        compose.setContent { RechnungTheme { PasswordSetupDialog(onDismiss = {}, onSet = {}) } }
        for ((field, value) in listOf("Passwort" to "TEST-Passwort", "Wiederholen" to "TEST-anders"))
            compose.onNode(hasSetTextAction() and hasText(field)).performScrollTo().performTextReplacement(value)
        shownWhole("Die Eingaben stimmen nicht überein")
        shownWhole("aufschreiben und sicher aufbewahren")
        everyTextShownWhole()
    }
}

/** A payment above the open amount: the question before it is saved had only its first words. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class PaymentTooHighDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        val id = runBlocking { GuideSeed.draft(app, firstCustomer().id).also { app.invoiceRepository.finalize(it) } }
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onOpenDetails = {}) } }
        press("Zahlung erfassen", part = true)
        val amount = hasSetTextAction() and hasText("Betrag (€)")
        waitFor(amount)
        compose.onNode(amount).performScrollTo().performTextReplacement("99999")
        press("Speichern")
        shownWhole("trotzdem speichern?")
        everyTextShownWhole()
    }
}

/** A receipt the tax adviser has already, changed in three places: the field for the reason had no room left. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ReceiptReasonDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        val id = runBlocking { app.database.expenseDao().upsert(Expense(date = LocalDate.now().minusDays(30), supplier = "TEST Baumarkt", gross = 35.0, exportedAt = 5L)) }
        compose.setContent { RechnungTheme { ExpenseEditorScreen(id = id, onDone = {}) } }
        waitForText("TEST Baumarkt", substring = true)
        compose.onNode(hasSetTextAction() and hasText("Lieferant / Geschäft")).performScrollTo().performTextReplacement("TEST Baumarkt Weißwasser")
        compose.onNode(hasSetTextAction() and hasText("Betrag brutto (€)")).performScrollTo().performTextReplacement("36,00")
        press("7 %")
        press("Beleg speichern")
        everyTextShownWhole()
    }
}

/** „Kontakte“ did not scroll: from 150 % on the button for the import was below the edge of a phone and could not be reached. */
abstract class ContactsPageLargeText(size: Float) : DialogsLargeText(size) {
    @Test fun theImportButtonIsReached() {
        seedBase()
        compose.setContent { RechnungTheme { ContactsTransferScreen(onBack = {}) } }
        val button = compose.onNode(hasText("vCard-Datei auswählen …") and hasClickAction()).performScrollTo().assertIsDisplayed()
        assertTrue("height ${button.fetchSemanticsNode().size}", button.fetchSemanticsNode().boundsInRoot.height >= with(compose.density) { 48f * density })
        compose.onNode(hasText("Einzelne Kontakte direkt", substring = true)).performScrollTo().assertIsDisplayed()
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ContactsPage150Test : ContactsPageLargeText(1.5f)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ContactsPage200Test : ContactsPageLargeText(2f)
