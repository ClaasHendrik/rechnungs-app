package de.chc.rechnung.screens

import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.guide.TABLET
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Write and send a reminder, all three levels: from „Offene Posten“ and from the invoice itself. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ReminderWalk : ScreenWalk() {

    @Test fun allThreeLevels() {
        val maria = seedCustomer()
        val id = invoice(maria, daysAgo = 60)
        startApp()

        goTo("Offene Posten")
        waitForText("Überfällig – älteste zuerst")
        waitForText("Noch nicht gemahnt")

        // Level 1, from the open items page. „Abbrechen“ first: nothing is written.
        press(button("Mahnen"))
        press(button("Zahlungserinnerung erstellen …"))
        press(dialogButton("Abbrechen"))
        assertEquals(0, count(id))

        press(button("Zahlungserinnerung erstellen …"))
        press(dialogButton("Erstellen"))
        waitDb { count(id) == 1 }
        // Sharing is attempted right after saving. Robolectric has no PdfDocument, so here it ends in this message.
        awaitShareAttempt()
        waitForText("Zahlungserinnerung vom ", substring = true)
        waitForText("Zuletzt: Zahlungserinnerung vom ", substring = true)

        // Level 2, from the invoice itself, with a fee.
        tap(row(number(id)))
        press(button("1. Mahnung erstellen …"))
        typeNoFocus(field("Mahngebühr in € (freiwillig)"), "2,50")
        press(dialogButton("Erstellen"))
        waitDb { count(id) == 2 }
        awaitShareAttempt()
        waitForText("1. Mahnung vom ", substring = true)
        waitForText("Gebühr 2,50", substring = true)

        // Level 3.
        press(button("2. Mahnung erstellen …"))
        press(dialogButton("Erstellen"))
        waitDb { count(id) == 3 }
        waitForText("Alle drei Stufen sind verschickt", substring = true)

        // Each letter can be sent again (its share button is there and on the screen), and no fourth one is offered.
        listOf("Zahlungserinnerung", "1. Mahnung", "2. Mahnung").forEach { reachable(desc("$it teilen oder drucken")) }
        assertEquals(0, compose.onAllNodes(hasText("erstellen …", substring = true)).fetchSemanticsNodes().size)
        assertEquals(listOf(1, 2, 3), runBlocking { app.database.reminderDao().getForInvoice(id) }.map { it.level }.sorted())
    }

    /** Waits for the message above and for it to leave again: it lies over the lower part of the screen. */
    private fun awaitShareAttempt() {
        waitForText("PDF konnte nicht erstellt werden", substring = true)
        compose.waitUntil(UI_TIMEOUT_MS) {
            compose.onAllNodes(hasText("PDF konnte nicht erstellt werden", substring = true)).fetchSemanticsNodes().isEmpty()
        }
        compose.waitForIdle()
    }

    private fun count(invoiceId: Long) = runBlocking { app.database.reminderDao().getForInvoice(invoiceId) }.size
}

@Config(qualifiers = PHONE_GUIDE) class ReminderPhoneTest : ReminderWalk()
@Config(qualifiers = TABLET) class ReminderTabletTest : ReminderWalk()
@Config(qualifiers = PHONE_GUIDE) class ReminderLargeFontTest : ReminderWalk() { override val systemFontScale = 1.5f }
@Config(qualifiers = "w360dp-h740dp-night-xhdpi") class ReminderDarkTest : ReminderWalk()
