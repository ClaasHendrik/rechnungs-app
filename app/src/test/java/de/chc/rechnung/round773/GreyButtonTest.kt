/* Rule 22 „a grey button says why“: one test per form that was repaired in 773. TEST data only. */
package de.chc.rechnung.round773

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

private const val PHONE = "w411dp-h891dp-xxhdpi"

abstract class GreyButtonRig {
    @get:Rule val compose = createMainThreadComposeRule()
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    protected fun show(content: @Composable () -> Unit) {
        compose.setContent { RechnungTheme { content() } }
        compose.waitForIdle()
    }
    protected fun see(text: String, substring: Boolean = false) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }
    protected fun gone(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    protected fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label, substring = true))
    /** The grey button stays tappable (rule 22). */
    protected fun tapGrey(label: String) {
        compose.onNodeWithText(label).assertIsEnabled().performClick()
        compose.waitForIdle()
    }
}

// ------------------------------------------------------------- forms without Kontor data

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class ConsentGreyTest : GreyButtonRig() {
    @Test fun welcome() {
        var accepted = false
        show { de.chc.rechnung.ui.screens.ConsentScreen(onAccepted = { accepted = true }) }
        see("Noch offen: alle drei Häkchen")
        compose.onNodeWithText("Weiter").performScrollTo()
        tapGrey("Weiter")
        assertFalse(accepted)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class PasswordGreyTest : GreyButtonRig() {
    @Test fun newBackupPassword() {
        val set = mutableListOf<String>()
        show { de.chc.rechnung.ui.screens.PasswordSetupDialog(onDismiss = {}, onSet = { set += it }) }
        see("Noch offen: Passwort (mindestens", substring = true)
        tapGrey("Festlegen")
        assertEquals(emptyList<String>(), set)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class CategoryGreyTest : GreyButtonRig() {
    @Test fun newCategory() {
        show { de.chc.rechnung.ui.screens.CategoriesScreen(onBack = {}) }
        compose.onNodeWithContentDescription("Neue Kategorie").performClick(); compose.waitForIdle()
        see("Noch offen: Name")
        tapGrey("Speichern")
        see("Noch offen: Name")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class ContactsGreyTest : GreyButtonRig() {
    @Test fun exportWithoutCustomers() {
        show { de.chc.rechnung.ui.screens.ContactsTransferScreen(onBack = {}) }
        see("Noch offen: mindestens ein Kunde")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class PriceTableGreyTest : GreyButtonRig() {
    @Test fun noPriceTableYet() {
        show { de.chc.rechnung.ui.screens.BasisdatenScreen({}, {}, {}, {}) }
        see("Noch offen: eine Preistabelle mit Einträgen")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class NumberFormatGreyTest : GreyButtonRig() {
    @Test fun nothingChangedYet() {
        show { de.chc.rechnung.ui.screens.NumberFormatScreen(onBack = {}) }
        see("Noch nichts geändert.")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class SwitchOverGreyTest : GreyButtonRig() {
    @Test fun lastNumberAndTurnover() {
        runBlocking { GuideSeed.base(app) }
        show { de.chc.rechnung.ui.screens.UmstiegScreen({}, {}, {}, {}) }
        see("Noch offen: Laufende Nummer")
        // Two turnover fields; the first one is this year's.
        compose.onAllNodes(hasSetTextAction() and hasText("vor Kontor (€)", substring = true))[0].performScrollTo().performTextInput("viel")
        see("als Betrag, z. B. 12500", substring = true)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class TrainingGreyTest : GreyButtonRig() {
    @Test fun exercisesWaitForPracticeData() {
        show { de.chc.rechnung.onboarding.ui.TrainingScreen({}, {}, {}) }
        see("Noch offen: Übungsdaten (Knopf oben)")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class OldInvoiceGreyTest : GreyButtonRig() {
    @Test fun importForm() {
        var done = false
        show { de.chc.rechnung.ui.screens.ImportInvoiceScreen(0L, onDone = { done = true }) }
        see("Noch offen: Kunde, Gesamtbetrag")
        compose.onNodeWithText("Importierte Rechnung speichern").performScrollTo()
        tapGrey("Importierte Rechnung speichern")
        assertFalse(done)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class StatementGreyTest : GreyButtonRig() {
    @Test fun bankStatement() {
        var done = false
        show { de.chc.rechnung.belege.ui.StatementEditorScreen(0L, onDone = { done = true }) }
        see("Noch offen: PDF oder Foto")
        compose.onNodeWithText("Kontoauszug speichern").performScrollTo()
        tapGrey("Kontoauszug speichern")
        assertFalse(done)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class ReversalGreyTest : GreyButtonRig() {
    @Test fun reversingAPaymentNeedsAReason() {
        val reversed = mutableListOf<String>()
        show {
            de.chc.rechnung.ui.screens.PaymentsCard(
                null, null, listOf(Payment(id = 1, invoiceId = 1, amount = 10.0)), onAddPayment = {},
                onReversePayment = { _, reason -> reversed += reason },
            )
        }
        compose.onNodeWithText("Stornieren").performClick(); compose.waitForIdle()
        see("Noch offen: Grund")
        tapGrey("Zahlung stornieren")
        assertEquals(emptyList<String>(), reversed)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class BulkPriceGreyTest : GreyButtonRig() {
    @Test fun noChangeEntered() {
        show {
            de.chc.rechnung.ui.screens.BulkPriceDialog(
                listOf(Product(id = 1, name = "TEST Artikel", defaultUnitPriceNet = 10.0)), emptyList(), emptyMap(), true, onDismiss = {})
        }
        see("Noch offen: eine Änderung, die mindestens einen Preis trifft")
    }
}

// ------------------------------------------------------------- forms with Kontor data (one seeded class each)

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class OptionRenameGreyTest : GreyButtonRig() {
    @Test fun renameAndDuplicateEntry() {
        val name = runBlocking {
            GuideSeed.base(app)
            app.database.attributeCategoryDao().observeAll().first().first { it.name == "Holzart" }.name
        }
        show { de.chc.rechnung.ui.screens.CatalogOptionsScreen(name, onBack = {}) }
        see("Buche")
        field("Neuer Eintrag").performTextInput("Buche")
        see("Diesen Eintrag gibt es schon.")
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Umbenennen"))[0].performClick(); compose.waitForIdle()
        field("Neuer Name").performTextClearance()
        see("Noch offen: Neuer Name")
        compose.onNode(hasText("Speichern") and androidx.compose.ui.test.hasClickAction()).assertIsEnabled().performClick(); compose.waitForIdle()
        see("Noch offen: Neuer Name")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class RecurringGreyTest : GreyButtonRig() {
    @Test fun setUpAndEdit() {
        val (invoiceId, planId) = runBlocking {
            GuideSeed.base(app)
            val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA))
            app.invoiceRepository.finalize(id)
            RecurringInvoices.createFromInvoice(app, id, "TEST Lieferung", RecurringInterval.MONTHLY, LocalDate.of(2027, 2, 1), 0xFFF, null)
            id to app.database.recurringInvoiceDao().observeAll().first().single().id
        }
        var page by androidx.compose.runtime.mutableStateOf(0)
        show {
            if (page == 0) de.chc.rechnung.ui.screens.RecurringSetupPage(invoiceId, onDismiss = {}, onCreated = {})
            else de.chc.rechnung.ui.screens.RecurringEditScreen(planId, onBack = {})
        }
        see("Wie oft?")
        field("Bezeichnung").performTextClearance()
        see("Noch offen: Bezeichnung")
        compose.onNodeWithText("Einrichten").performScrollTo()
        tapGrey("Einrichten")
        page = 1; compose.waitForIdle()
        see("Positionen", substring = true)
        compose.onAllNodes(hasSetTextAction() and hasText("Beschreibung"))[0].performScrollTo().performTextClearance()
        see("Noch offen: je Position Beschreibung, Menge und Preis")
        compose.onNodeWithText("Speichern").performScrollTo()
        tapGrey("Speichern")
        runBlocking { assertFalse(app.database.recurringInvoiceDao().linesFor(planId).any { it.description.isBlank() }) }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class ReminderGreyTest : GreyButtonRig() {
    @Test fun reminderWithoutDeadline() {
        val id = runBlocking {
            GuideSeed.base(app)
            val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA))
            app.invoiceRepository.finalize(id)
            id
        }
        show { de.chc.rechnung.ui.screens.ReminderCard(id, "TEST-1", isOpen = true, isOverdue = true, onMessage = {}) }
        compose.onNodeWithText("erstellen …", substring = true).performClick(); compose.waitForIdle()
        field("Neue Frist in Tagen").performTextClearance()
        see("Noch offen: Neue Frist in Tagen")
        tapGrey("Erstellen")
        runBlocking { assertEquals(0, app.database.reminderDao().observeForInvoice(id).first().size) }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class ImportDeleteGreyTest : GreyButtonRig() {
    @Test fun deletingAnImportedInvoiceNeedsTheTick() {
        val id = runBlocking {
            GuideSeed.base(app)
            ImportedInvoices.create(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA), "TEST-ALT-1", LocalDate.now(), 100.0, 14,
                ImportedInvoices.PaidState.OPEN, 0.0, LocalDate.now(), null)
        }
        show { de.chc.rechnung.ui.screens.ImportedInvoiceScreen(id, onBack = {}) }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Import löschen") and androidx.compose.ui.test.isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Import löschen").performClick(); compose.waitForIdle()
        see("Noch offen: Häkchen zur Aufbewahrungsfrist")
        tapGrey("Import löschen")
        see("Noch offen: Häkchen zur Aufbewahrungsfrist")
    }
}


@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class EmailGreyTest : GreyButtonRig() {
    @Test fun sendingNeedsARecipient() {
        val id = runBlocking {
            GuideSeed.base(app)
            val id = GuideSeed.draft(app, GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA))
            app.invoiceRepository.finalize(id)
            id
        }
        show { de.chc.rechnung.ui.screens.InvoicePreviewScreen(id, onBack = {}) }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Weitere Aktionen")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Weitere Aktionen").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Per E-Mail senden").performClick(); compose.waitForIdle()
        see("Noch offen: Empfänger") // TEST Maria has no e-mail address
        tapGrey("Senden")
        see("Noch offen: Empfänger")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class ContactCardGreyTest : GreyButtonRig() {
    @Test fun addingToAContactNeedsAChoice() {
        runBlocking { GuideSeed.base(app); GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(phone = "")) }
        val query = de.chc.verbund.KontorKontakteContract.Query(name = "TEST Maria Beispiel", street = "Hauptstraße", houseNumber = "1",
            postalCode = "67471", city = "Elmstein", phone = "+49 123 456789")
        show { de.chc.rechnung.ui.screens.ContactMatchCard(app, query) }
        see("Das ist es")
        compose.onNodeWithText("Das ist es").performClick(); compose.waitForIdle()
        see("Telefon:", substring = true)
        compose.onNodeWithText("Telefon:", substring = true).performClick(); compose.waitForIdle() // take the tick away
        see("Noch offen: Wählen Sie oben, was übernommen werden soll")
        tapGrey("Im Kontakt ergänzen")
        runBlocking { assertEquals("", app.database.customerDao().observeAll().first().single { it.name == "TEST Maria Beispiel" }.phone) }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = PHONE)
class PracticeDeleteGreyTest : GreyButtonRig() {
    @Test fun deletingPracticeDataNeedsTheTick() {
        runBlocking { GuideSeed.base(app); de.chc.rechnung.onboarding.ErsterStart.createPracticeData(app) }
        show { de.chc.rechnung.ui.screens.SettingsScreen(initialTab = 1) }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Übungsdaten löschen …").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Übungsdaten löschen …").performScrollTo().performClick(); compose.waitForIdle()
        see("Noch offen: Häkchen „Ich habe verstanden“")
    }
}
