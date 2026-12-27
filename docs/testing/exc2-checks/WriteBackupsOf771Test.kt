package de.chc.rechnung.restore

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.ReminderPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Made the files in app/src/test/resources/from771, and is run only for that, inside the source of version 771 (a999791a):
 * its own database, both kinds of backup as 771 writes them, and what 771 draws for every letter. TEST data only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34]) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class WriteBackupsOf771Test {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private class Sheet : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
        val out = StringBuilder()
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) { out.append("$x $y ${paint.textSize} $text\n") }
        override fun drawLine(a: Float, b: Float, c: Float, d: Float, paint: Paint) { out.append("$a $b $c $d line\n") }
    }
    private fun d(s: String) = LocalDate.parse(s)
    private var n = 0

    /** An invoice of 330 € (or [price]) with its letters (day, fee) and payments (day, amount), in the order of their days. */
    private suspend fun invoice(date: String, count: Int, every: InstallmentInterval, first: String, letters: List<Pair<String, Double>> = emptyList(), pays: List<Pair<String, Double>> = emptyList(), price: Double = 330.0): Long {
        val c = GuideSeed.addCustomer(app, Customer(customerNumber = "${32000 + ++n}", name = "TEST Kunde 771 %02d".format(n), street = "Testweg", houseNumber = "$n", postalCode = "67471", city = "Elmstein"))
        val t = app.database.invoiceTemplateDao().getDefault()!!
        val id = app.invoiceRepository.saveDraft(Invoice(customerId = c, templateId = t.id, invoiceDate = d(date), performanceDate = d(date), installmentCount = count, installmentInterval = every, firstDueDate = d(first)),
            listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Holz", quantity = 3.0, unit = "Ster", unitPriceNet = price / 3, taxRateType = TaxRateType.REDUCED)))
        app.invoiceRepository.finalize(id, d(date))
        (letters.map { it to true } + pays.map { it to false }).sortedBy { it.first.first }.forEach { (x, letter) ->
            if (letter) Reminders.create(app, id, d(x.first), 10, x.second) else app.invoiceRepository.addPayment(id, x.second, d(x.first), "") }
        return id
    }

    @Test fun write() = runBlocking {
        val m = InstallmentInterval.MONTHLY; val w = InstallmentInterval.WEEKLY; val b = InstallmentInterval.BIWEEKLY; val db = app.database
        GuideSeed.base(app);
        // One payment: no letter, one, two with a fee, all three, paid after the first, a part paid between two.
        invoice("2026-07-01", 1, m, "2026-07-15"); invoice("2026-07-01", 1, m, "2026-07-15", listOf("2026-07-20" to 0.0))
        invoice("2026-07-01", 1, w, "2026-07-15", listOf("2026-07-20" to 0.0, "2026-08-05" to 2.5)); invoice("2026-07-01", 1, b, "2026-07-15", listOf("2026-07-20" to 0.0, "2026-08-05" to 2.5, "2026-08-20" to 5.0))
        invoice("2026-07-02", 1, m, "2026-07-16", listOf("2026-07-20" to 0.0), listOf("2026-07-25" to 330.0)); invoice("2026-07-02", 1, m, "2026-07-16", listOf("2026-07-20" to 0.0, "2026-08-10" to 0.0), listOf("2026-08-01" to 100.0))
        // Instalments, the last day of the month: none, one, two and all three letters, before and after the second instalment was due.
        invoice("2026-08-15", 3, m, "2026-08-31"); invoice("2026-08-15", 3, m, "2026-08-31", listOf("2026-09-05" to 0.0))
        invoice("2026-08-15", 3, m, "2026-08-31", listOf("2026-09-05" to 0.0, "2026-10-05" to 2.5)); invoice("2026-08-15", 3, m, "2026-08-31", listOf("2026-09-05" to 0.0, "2026-09-20" to 2.5, "2026-11-05" to 5.0))
        // First instalment paid between two letters; a part paid; a letter before anything was due (771 allows it).
        invoice("2026-08-16", 3, m, "2026-08-31", listOf("2026-09-05" to 0.0, "2026-10-05" to 0.0), listOf("2026-09-12" to 110.0)); invoice("2026-08-16", 4, w, "2026-08-31", listOf("2026-09-08" to 0.0), listOf("2026-09-02" to 50.0), price = 333.33)
        invoice("2026-08-16", 6, b, "2026-09-15", listOf("2026-09-01" to 0.0), price = 1000.0)
        // Over the turn of the year; a payment taken back after the letter; a cancelled invoice with two letters.
        invoice("2026-11-15", 5, m, "2026-11-30", listOf("2026-12-05" to 0.0, "2027-01-08" to 2.5))
        val back = invoice("2026-11-16", 3, m, "2026-11-30", listOf("2026-12-10" to 0.0), listOf("2026-12-02" to 110.0)); app.invoiceRepository.reversePayment(db.paymentDao().getForInvoice(back).single(), "TEST doppelt", d("2026-12-12"))
        app.invoiceRepository.cancelWithStornoInvoice(invoice("2026-11-17", 3, m, "2026-11-30", listOf("2026-12-05" to 0.0, "2026-12-20" to 2.5)), d("2026-12-21"))
        app.database.invoiceDao().setInternalNote(back, "TEST Notiz")
        File(app.filesDir, "belege").mkdirs(); File(app.filesDir, "belege/TEST-771.jpg").writeBytes(ByteArray(300) { it.toByte() })

        assertEquals(44, db.openHelper.readableDatabase.version)
        val out = File("build/from771").apply { mkdirs() }
        File(out, "letters.txt").writeText(db.invoiceDao().getAll().sortedBy { it.id }.flatMap { i -> db.reminderDao().getForInvoice(i.id).sortedBy { it.id }.map { r ->
            val (data, before) = ReminderPdfRenderer.load(app, r); "=== ${r.id} ${i.invoiceNumber} ${r.level} ${r.date}\n" + Sheet().also { ReminderPdfRenderer.draw(it, r, data, before) }.out } }.joinToString(""))
        backupFile(app, null).copyTo(File(out, "offen.zip"), overwrite = true); backupFile(app, "TEST-Passwort").copyTo(File(out, "geschuetzt.rabk"), overwrite = true)
        println("ZZ ${db.reminderDao().getForInvoice(4).size} ${File(out, "letters.txt").readText().split("===").size - 1} letters; " + out.listFiles()!!.joinToString { "${it.name} ${it.length()}" })
    }
}
