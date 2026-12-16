package de.chc.rechnung.guide

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.ui.legal.LegalTexts
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Marketing screenshots (deck + website, brief of 02.11.2026): tablet landscape at
 * 2666 × 1600 px, light theme, invented data ("Holzhandel Muster"), no markers.
 * Output: build/guide-shots/marketing_*.png (file names as in the brief after the prefix).
 * One shot per class (the app keeps database and settings per process).
 */
const val MARKETING = "w1333dp-h800dp-land-xhdpi"

/** Invented sample business for marketing pictures — never the pilot business's real data. */
object MarketingSeed {
    val COMPANY = GuideSeed.COMPANY.copy(
        businessName = "Holzhandel Muster",
        ownerName = "Jonas Muster",
        street = "Am Sägewerk", houseNumber = "4", postalCode = "79999", city = "Waldkirch-Muster",
        email = "info@holzhandel-muster.example", phone = "+49 7681 123456", phoneLabel = "Tel./WhatsApp",
        taxNumber = "12/345/67890", iban = "DE02 1203 0000 0000 2020 51", bic = "BYLADEM1001", bankName = "Musterbank",
        isKleinunternehmer = true
    )

    val CUSTOMERS = listOf(
        Customer(customerNumber = "10001", name = "Gärtnerei Lindner", street = "Gartenweg", houseNumber = "7", postalCode = "79998", city = "Bachdorf", phone = "+49 7681 22334"),
        Customer(customerNumber = "10002", name = "Familie Kaya", street = "Lindenstraße", houseNumber = "21", postalCode = "79999", city = "Waldkirch-Muster", phone = "+49 151 2345678", email = "kaya@example.de"),
        Customer(customerNumber = "10003", name = "Hofgut Seebach", street = "Seebach", houseNumber = "1", postalCode = "79997", city = "Seebach", phone = "+49 7681 98765", email = "hof@hofgut-seebach.example", notes = "Lieferung über die Hofeinfahrt, Holz unter dem Vordach aufsetzen."),
        Customer(customerNumber = "10004", name = "Pension Waldblick", street = "Höhenweg", houseNumber = "12", postalCode = "79996", city = "Oberau", phone = "+49 7681 55443"),
        Customer(customerNumber = "10005", name = "Familie Brenner", street = "Mühlgasse", houseNumber = "3a", postalCode = "79999", city = "Waldkirch-Muster"),
        Customer(customerNumber = "10006", name = "Schreinerei Ott", street = "Industriestraße", houseNumber = "8", postalCode = "79998", city = "Bachdorf", phone = "+49 7681 77881"),
        Customer(customerNumber = "10007", name = "Familie Wagner", street = "Am Bach", houseNumber = "15", postalCode = "79997", city = "Seebach")
    )

    private fun d(day: Int) = LocalDate.of(2027, 1, day)

    /**
     * Five finalized invoices 2027-001 … 2027-005 (two paid, one partly paid, two open)
     * and one draft. Returns the ids by label.
     */
    suspend fun base(app: RechnungApp): Map<String, Long> {
        GuideSeed.base(app)
        val db = app.database
        app.settingsRepository.save(COMPANY)
        app.settingsRepository.saveConsent(LegalTexts.VERSION)
        db.customerDao().getAll().forEach { db.customerDao().delete(it) }
        val ids = CUSTOMERS.associate { it.name to db.customerDao().upsert(it) }
        val products = db.productDao().observeAll().first()
        fun p(wood: String, quality: String, delivery: String) =
            products.first { it.name.startsWith("$wood · $quality") && it.name.endsWith(delivery) }
        val template = db.invoiceTemplateDao().getDefault() ?: db.invoiceTemplateDao().observeAll().first().first()

        suspend fun invoice(customer: String, day: Int, vararg lines: Pair<de.chc.rechnung.data.Product, Double>, cash: Boolean = false): Long {
            val inv = Invoice(
                customerId = ids.getValue(customer), templateId = template.id, invoiceDate = d(day), performanceDate = d(day),
                firstDueDate = d(day).plusDays(14), paymentType = if (cash) de.chc.rechnung.data.PaymentType.CASH else de.chc.rechnung.data.PaymentType.TRANSFER,
                kleinunternehmerAtIssue = true
            )
            val items = lines.mapIndexed { i, (prod, qty) ->
                InvoiceLineItem(invoiceId = 0, position = i, description = prod.name, quantity = qty, unit = prod.unit,
                    unitPriceNet = prod.defaultUnitPriceNet, taxRateType = prod.defaultTaxRate,
                    attributeValuesJson = prod.attributeValuesJson, sourceProductId = prod.id)
            }
            return app.invoiceRepository.saveDraft(inv, items)
        }
        val ofen = "ofenfertig (trocken)"
        val out = mutableMapOf<String, Long>()
        out["001"] = invoice("Familie Kaya", 5, p("Buche", ofen, "Lieferung") to 3.0, cash = true)
        out["002"] = invoice("Gärtnerei Lindner", 8, p("Fichte/Kiefer", ofen, "Abholung") to 4.0, p("Birke", ofen, "Abholung") to 1.0)
        out["003"] = invoice("Hofgut Seebach", 12, p("Buche", ofen, "Lieferung") to 6.0, p("Eiche", ofen, "Lieferung") to 2.0, p("Birke", ofen, "Lieferung") to 1.0)
        out["004"] = invoice("Pension Waldblick", 15, p("Buche", ofen, "Lieferung") to 8.0, p("Esche", ofen, "Lieferung") to 2.0)
        out["005"] = invoice("Familie Brenner", 19, p("Eiche", ofen, "Abholung") to 2.0, p("Buche", ofen, "Abholung") to 1.0)
        listOf("001" to 5, "002" to 8, "003" to 12, "004" to 15, "005" to 19).forEach { (k, day) -> app.invoiceRepository.finalize(out.getValue(k), d(day)) }
        // Payments: 001 paid cash, 002 paid by transfer, 005 one payment just recorded (rest open), 003/004 open.
        fun gross(id: Long) = runBlocking {
            val w = app.invoiceRepository.getInvoiceWithLineItems(id)!!
            de.chc.rechnung.domain.TaxCalculator.totalsFor(w.invoice, w.lineItems).grossTotal.toDouble()
        }
        app.invoiceRepository.addPayment(out.getValue("001"), gross(out.getValue("001")), d(5), "bar")
        app.invoiceRepository.addPayment(out.getValue("002"), gross(out.getValue("002")), d(14), "Überweisung")
        app.invoiceRepository.addPayment(out.getValue("005"), 150.0, d(21), "bar, Anzahlung")
        // Draft with three positions from the price list.
        out["draft"] = invoice("Schreinerei Ott", 21, p("Buche", ofen, "Lieferung") to 4.0, p("Eiche", ofen, "Lieferung") to 2.0, p("Fichte/Kiefer", ofen, "Lieferung") to 3.0)
        app.invoiceRepository.saveDraft(app.invoiceRepository.getInvoiceWithLineItems(out.getValue("draft"))!!.invoice.copy(invoiceDate = d(21), performanceDate = d(21)),
            app.invoiceRepository.getInvoiceWithLineItems(out.getValue("draft"))!!.lineItems.map { it.copy(id = 0) })
        return out
    }
}

private fun GuideHarness.row(text: String) = compose.onAllNodes(hasText(text, substring = true) and hasClickAction())[0]

abstract class MarketingHarness : GuideHarness() {
    override val screenshotMode = true

    /** Scrolls the scrollable container holding [node] so that [node] sits [marginPx] below its top edge. */
    protected fun scrollToTop(node: androidx.compose.ui.test.SemanticsNodeInteraction, marginPx: Float = 24f) {
        val target = node.fetchSemanticsNode().boundsInRoot
        val scrollables = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.ScrollBy))
        val nodes = scrollables.fetchSemanticsNodes()
        val idx = nodes.indices.filter { nodes[it].boundsInRoot.left <= target.left && nodes[it].boundsInRoot.right >= target.right }
            .minByOrNull { nodes[it].boundsInRoot.width } ?: return
        val delta = target.top - nodes[idx].boundsInRoot.top - marginPx
        scrollables[idx].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, delta) }
        compose.waitForIdle()
    }

    protected fun seedMarketing(): Map<String, Long> = runBlocking { MarketingSeed.base(app) }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class Marketing01Test : MarketingHarness() {
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasText("2027-003", substring = true) and hasClickAction())
        tap(row("2027-003"))
        waitForText("Zahlungen")
        waitFor(hasContentDescription("Rechnung als Seite"))
        Thread.sleep(300); compose.waitForIdle()
        shot("marketing_01_start_rechnungsliste")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class Marketing02Test : MarketingHarness() {
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasText("Schreinerei Ott", substring = true) and hasClickAction())
        tap(row("Schreinerei Ott"))
        waitForText("Positionen")
        scrollTo(text("Positionen"))
        scrollToTop(text("Positionen"))
        Thread.sleep(300); compose.waitForIdle()
        shot("marketing_02_rechnung_erfassen")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class Marketing03Test : MarketingHarness() {
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        tap(rail("Kunden"))
        waitForText("Kundendatenbank")
        tap(row("Hofgut Seebach"))
        waitForText("Kunde bearbeiten")
        Thread.sleep(300); compose.waitForIdle()
        shot("marketing_03_kunden")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class Marketing04Test : MarketingHarness() {
    /** The finished invoice (plain-paper layout) drawn as a page on a neutral 5:3 background. */
    @Test fun shot(): Unit = runBlocking {
        val ids = seedMarketing()
        val (template, data) = InvoiceRenderDataLoader.load(app, ids.getValue("003"))!!
        val t = InvoiceRenderDataLoader.pdfTemplate(app, template)
        val pageH = 1480; val scale = pageH / 842f; val pageW = (595 * scale).toInt()
        val page = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
        Canvas(page).apply { drawColor(Color.WHITE); scale(scale, scale); InvoicePdfRenderer.drawPage(this, t, data) }
        val out = Bitmap.createBitmap(2666, 1600, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            drawColor(Color.rgb(0xE9, 0xEF, 0xEB))
            val left = (2666 - pageW) / 2f; val top = 60f
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 0, 0, 0) }
            for (i in 1..12) drawRoundRect(RectF(left - i, top - i + 10, left + pageW + i, top + pageH + i + 10), 12f, 12f, shadow.apply { alpha = 8 })
            drawBitmap(page, left, top, null)
        }
        val dir = File(System.getProperty("shots.dir") ?: "build/guide-shots").apply { mkdirs() }
        File(dir, "marketing_04_rechnung_pdf.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Unit
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class Marketing05Test : MarketingHarness() {
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasText("2027-005", substring = true) and hasClickAction())
        tap(row("2027-005"))
        waitForText("Bezahlt:", substring = true)
        tap(text("+ Zahlung erfassen"))
        waitFor(androidx.compose.ui.test.hasSetTextAction() and hasText("Betrag (€)"))
        Thread.sleep(300); compose.waitForIdle()
        shot("marketing_05_zahlungen")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class Marketing06Test : MarketingHarness() {
    @Test fun shot() {
        seedMarketing()
        de.chc.rechnung.domain.backup.BackupConfig(app).apply {
            setTarget(de.chc.rechnung.domain.backup.BackupConfig.TargetKind.FOLDER, android.net.Uri.parse("content://example/tree/backup"), "Google Drive › Holzhandel-Sicherung")
            password = "beispiel-passwort"
            recordSuccess("x", java.time.LocalDateTime.of(2027, 1, 21, 6, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), "Rechnungen_Sicherung_2027-01-21.zip")
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        tap(rail("Optionen"))
        waitForText("App")
        tap(compose.onAllNodes(androidx.compose.ui.test.hasText("App") and androidx.compose.ui.test.isSelectable())[0]) // 0.8.0: backup sits on the "App" tab
        waitForText("Datensicherung")
        tap(text("Datensicherung"))
        Thread.sleep(500); compose.waitForIdle()
        shot("marketing_06_backup")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class Marketing04bTest : MarketingHarness() {
    /** A second sample from another trade (painter, with VAT) to show the app is not firewood-only. */
    @Test fun shot(): Unit = runBlocking {
        val business = MarketingSeed.COMPANY.copy(
            businessName = "Malerwerkstatt Beispiel", ownerName = "Lena Beispiel", street = "Farbweg", houseNumber = "9",
            postalCode = "79999", city = "Waldkirch-Muster", email = "info@malerwerkstatt-beispiel.example",
            phone = "+49 7681 445566", phoneLabel = "Tel.", isKleinunternehmer = false, vatId = "DE123456789",
            introText = "Für die ausgeführten Arbeiten berechnen wir Ihnen:",
            closingText = "Vielen Dank für Ihren Auftrag.\nWir freuen uns auf die weitere Zusammenarbeit.",
            confirmationText = ""
        )
        val customer = Customer(customerNumber = "20014", name = "Praxis Dr. Hagen", street = "Bahnhofstraße", houseNumber = "5", postalCode = "79998", city = "Bachdorf")
        fun line(i: Int, d: String, q: Double, u: String, p: Double) = InvoiceLineItem(invoiceId = 0, position = i, description = d, quantity = q, unit = u, unitPriceNet = p, taxRateType = de.chc.rechnung.data.TaxRateType.STANDARD)
        val lines = listOf(
            line(0, "Wartezimmer: Wände spachteln und schleifen", 38.0, "m²", 9.50),
            line(1, "Wände streichen, 2× deckend, Dispersionsfarbe weiß", 38.0, "m²", 12.80),
            line(2, "Türzargen lackieren", 3.0, "Stück", 65.00),
            line(3, "Arbeitszeit Geselle (Abdecken, Reinigung)", 4.5, "Std.", 52.00),
            line(4, "Anfahrt", 1.0, "pauschal", 25.00)
        )
        val data = de.chc.rechnung.print.InvoiceRenderData(
            invoiceNumberOrDraftLabel = "2027-018", invoiceDate = LocalDate.of(2027, 2, 3), performanceDate = LocalDate.of(2027, 1, 29),
            paymentTermsDays = 14, customer = customer, lineItems = lines, business = business, kleinunternehmer = false,
            firstDueDate = LocalDate.of(2027, 2, 17), customerNumber = "20014"
        )
        val t = de.chc.rechnung.data.InvoiceTemplate(name = "Komplette Rechnung", mode = de.chc.rechnung.data.TemplateMode.FULL_LAYOUT)
        writePage("marketing_04b_rechnung_pdf_handwerk.png", t, data)
    }
}

/** Draws one invoice page centred on a neutral 5:3 background (2666 × 1600). */
internal fun writePage(name: String, t: de.chc.rechnung.data.InvoiceTemplate, data: de.chc.rechnung.print.InvoiceRenderData) {
    val pageH = 1480; val scale = pageH / 842f; val pageW = (595 * scale).toInt()
    val page = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
    Canvas(page).apply { drawColor(Color.WHITE); scale(scale, scale); InvoicePdfRenderer.drawPage(this, t, data) }
    val out = Bitmap.createBitmap(2666, 1600, Bitmap.Config.ARGB_8888)
    Canvas(out).apply {
        drawColor(Color.rgb(0xE9, 0xEF, 0xEB))
        val left = (2666 - pageW) / 2f; val top = 60f
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(8, 0, 0, 0) }
        for (i in 1..12) drawRoundRect(RectF(left - i, top - i + 10, left + pageW + i, top + pageH + i + 10), 12f, 12f, shadow)
        drawBitmap(page, left, top, null)
    }
    val dir = File(System.getProperty("shots.dir") ?: "build/guide-shots").apply { mkdirs() }
    File(dir, name).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
