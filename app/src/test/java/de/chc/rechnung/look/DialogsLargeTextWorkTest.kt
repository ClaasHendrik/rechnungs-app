package de.chc.rechnung.look

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.BackupWizardScreen
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.TimeEntry
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** „Rechnung abschließen?“ for a customer without a number: at twice the text size the date of supply, which has to be checked, and
 * the field for the number were not on the screen. Now the whole way works: read, scroll, fill in, issue. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class IssueDialogLargeTextTest : DialogsLargeText() {
    @Test fun theNumberCanBeFilledInAndTheInvoiceIssued() {
        seedBase()
        val customer = firstCustomer()
        val id = runBlocking {
            app.database.customerDao().upsert(customer.copy(customerNumber = null))
            GuideSeed.draft(app, customer.id)
        }
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) } }
        press("Rechnung abschließen (Nummer vergeben)")
        shownWhole("Danach kann sie nicht mehr geändert werden")
        shownWhole("Leistungsdatum:")
        shownWhole("hat noch keine Kundennummer")
        val field = hasSetTextAction() and hasText("Kundennummer") and hasAnyAncestor(isDialog())
        compose.onNode(field).performScrollTo().assertIsDisplayed().performTextReplacement("4711")
        compose.waitForIdle()
        everyTextShownWhole()
        val issue = hasText("Abschließen") and hasClickAction() and hasAnyAncestor(isDialog())
        compose.onNode(issue).assertIsDisplayed().performClick()
        compose.waitUntil(UI_TIMEOUT_MS) { runBlocking { app.database.invoiceDao().getById(id)?.status == InvoiceStatus.FINALIZED } }
        assertEquals("4711", runBlocking { app.database.customerDao().getById(customer.id)?.customerNumber })
    }
}

/** „Als Artikel speichern“ from a line of the invoice: what is taken over, and the two fields. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class SaveAsProductDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        val id = runBlocking { GuideSeed.draft(app, firstCustomer().id) }
        compose.setContent { RechnungTheme { InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) } }
        press("Frei")
        val empty = hasSetTextAction() and hasText("Beschreibung", substring = true)
        waitFor(empty)
        val fields = compose.onAllNodes(empty)
        fields[fields.fetchSemanticsNodes().size - 1].performScrollTo().performTextReplacement("TEST Anfahrt Weißwasser")
        press("Als Artikel speichern")
        everyTextShownWhole()
    }
}

/** „Per E-Mail senden“: the note below the fields says what happens next. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class MailDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        val id = runBlocking {
            // With an address in it the first field has its two-line label above.
            app.database.customerDao().upsert(firstCustomer().copy(email = "test@example.invalid"))
            GuideSeed.draft(app, firstCustomer().id).also {
                val d = app.invoiceRepository.getInvoiceWithLineItems(it)!!
                val date = LocalDate.now().minusDays(40)
                app.invoiceRepository.saveDraft(d.invoice.copy(invoiceDate = date, performanceDate = date, firstDueDate = date.plusDays(14)), d.lineItems.map { l -> l.copy(id = 0) })
                app.invoiceRepository.finalize(it, date)
            }
        }
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onOpenDetails = {}) } }
        press("Weitere Aktionen")
        press("E-Mail", part = true)
        everyTextShownWhole()
    }
}

/** „Zahlungserinnerung erstellen“ for an overdue invoice: the hint about costs below the last field. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ReminderDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        val id = runBlocking {
            GuideSeed.draft(app, firstCustomer().id).also {
                val d = app.invoiceRepository.getInvoiceWithLineItems(it)!!
                val date = LocalDate.now().minusDays(40)
                app.invoiceRepository.saveDraft(d.invoice.copy(invoiceDate = date, performanceDate = date, firstDueDate = date.plusDays(14)), d.lineItems.map { l -> l.copy(id = 0) })
                app.invoiceRepository.finalize(it, date)
            }
        }
        compose.setContent { RechnungTheme { InvoicePreviewScreen(invoiceId = id, onBack = {}, onOpenDetails = {}) } }
        press("erstellen …", part = true)
        everyTextShownWhole()
    }
}

/** An offer whose hours are already billed: the question before it becomes an order ends with what to check. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class OfferToOrderDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        val id = runBlocking {
            val line = OfferLineItem(offerId = 0, position = 0, description = "TEST Holzspalten vor Ort", quantity = 12.0, unit = "Stunde", unitPriceNet = 55.0, taxRateType = TaxRateType.STANDARD)
            // The name of the customer is part of the sentence.
            val customer = firstCustomer()
            app.database.customerDao().upsert(customer.copy(name = "TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR"))
            app.offerRepository.saveDraft(app.offerRepository.newDraft(customer.id), listOf(line)).also {
                app.offerRepository.finalize(it)
                val project = Zeiten.projectFromOffer(app, it)
                app.database.timeEntryDao().upsert(TimeEntry(projectId = project, date = LocalDate.now(), minutes = 120, hourlyRateNet = 55.0))
                Zeiten.createInvoice(app, project, Zeiten.InvoiceMode.GROUPED)
            }
        }
        compose.setContent { RechnungTheme { OfferEditorScreen(offerId = id, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) } }
        press("In Auftrag umwandeln")
        shownWhole("schon Stunden abgerechnet")
        everyTextShownWhole()
    }
}

/** „Ohne Passwort in die Cloud?“: who is responsible, and what is advised, stood below the edge. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class NoPasswordDialogLargeTextTest : DialogsLargeText() {
    @Test fun everyTextIsShown() {
        seedBase()
        compose.setContent { RechnungTheme { BackupWizardScreen(onDone = {}) } }
        press("Weiter")
        press("trotzdem weiter", part = true)
        press("Ohne Passwort")
        shownWhole("Wir empfehlen ein Passwort")
        everyTextShownWhole()
    }
}
