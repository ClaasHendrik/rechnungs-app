/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.ReminderPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Three stages, each with its own deadline; paid or fully reminded invoices are refused; Home shows the stage. */
@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class RemindersTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun threeStages() = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, c, qty = 2.0)
        app.invoiceRepository.finalize(id)
        val inv = app.database.invoiceDao().getById(id)!!
        val late = inv.invoiceDate.plusDays(60)

        assertTrue(HomeSummary.compute(app, late).overdue.single().detail.endsWith("Zahlungserinnerung fällig"))
        val r1 = Reminders.create(app, id, late, Reminders.DEFAULT_DEADLINE_DAYS, 0.0)
        assertEquals(1, r1.level); assertEquals("Zahlungserinnerung", r1.title)
        assertEquals(late.plusDays(10), r1.deadline)
        assertTrue(r1.openAmount > 0)
        assertTrue(HomeSummary.compute(app, late).overdue.single().detail.contains("Zahlungserinnerung läuft bis"))
        assertTrue(HomeSummary.compute(app, late.plusDays(11)).overdue.single().detail.endsWith("1. Mahnung fällig"))

        val r2 = Reminders.create(app, id, late.plusDays(11), 10, 2.5)
        val r3 = Reminders.create(app, id, late.plusDays(25), 7, 5.0)
        assertEquals(listOf("1. Mahnung", "2. Mahnung"), listOf(r2.title, r3.title))
        assertEquals(null, Reminders.nextLevel(app, id))
        try { Reminders.create(app, id, late.plusDays(40), 10, 0.0); fail() } catch (_: Reminders.Problem) {}

        // Texts refer back to the earlier letters; the last one is the urgent one.
        val all = app.database.reminderDao().getForInvoice(id)
        val t3 = ReminderPdfRenderer.bodyText(r3, inv.invoiceNumber!!, "01.01.2027", all)
        assertTrue(t3.contains("Zahlungserinnerung vom") && t3.contains("1. Mahnung vom") && t3.contains("weitere Schritte"))
        // The letter renders (one A4 page).
        val (data, prev) = ReminderPdfRenderer.load(app, r3)
        val bmp = android.graphics.Bitmap.createBitmap(ReminderPdfRenderer.pageWidthPt, ReminderPdfRenderer.pageHeightPt, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bmp).apply { drawColor(android.graphics.Color.WHITE); scale(1f, 1f) }
        ReminderPdfRenderer.draw(android.graphics.Canvas(bmp), r3, data, prev)
        java.io.File("build/guide-shots").mkdirs()
        java.io.FileOutputStream("build/guide-shots/MAHN_02_brief.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }

        // Paid invoices get no reminder.
        val id2 = GuideSeed.draft(app, c, qty = 1.0)
        app.invoiceRepository.finalize(id2)
        val inv2 = app.database.invoiceDao().getById(id2)!!
        app.invoiceRepository.addPayment(id2, 1000.0, inv2.invoiceDate, "")
        try { Reminders.create(app, id2, late, 10, 0.0); fail() } catch (e: Reminders.Problem) { assertTrue(e.message!!.contains("bezahlt")) }
    }
}
