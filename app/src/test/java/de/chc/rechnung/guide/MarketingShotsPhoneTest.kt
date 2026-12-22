package de.chc.rechnung.guide

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Smartphone counterparts to [MarketingShotsTest] (phone-screenshot brief, Nordlicht II deck):
 * portrait, 360 × 780 dp at xxhdpi (exactly 1080 × 2340 px), same invented "Holzhandel Muster"
 * data as the tablet set so both device sizes show the same customers/numbers/amounts.
 * Output: build/guide-shots/p0*.png.
 */
const val MARKETING_PHONE = "w360dp-h780dp-port-xxhdpi"

private fun GuideHarness.row(text: String) = compose.onAllNodes(hasText(text, substring = true) and hasClickAction())[0]

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class MarketingPhone01Test : MarketingHarness() {
    /** List-only on phone (no two-pane detail), so no row is highlighted — closest match to the tablet shot. */
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasText("2027-003", substring = true) and hasClickAction())
        compose.waitForIdle()
        shot("p01_rechnungsliste")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class MarketingPhone02Test : MarketingHarness() {
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasText("Schreinerei Ott", substring = true) and hasClickAction())
        tap(row("Schreinerei Ott"))
        waitForText("Positionen")
        scrollTo(text("Buche", substring = true))
        scrollToTop(text("Buche", substring = true), marginPx = 160f)
        Thread.sleep(300); compose.waitForIdle()
        shot("p02_rechnung_erfassen")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class MarketingPhone03Test : MarketingHarness() {
    /** Just the customer list (brief asks only for the list on phone, not a selected detail). */
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        tap(rail("Kunden"))
        waitForText("Kunden")
        Thread.sleep(300); compose.waitForIdle()
        shot("p03_kunden")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class MarketingPhone04Test : MarketingHarness() {
    @Test fun shot(): Unit = runBlocking {
        val ids = seedMarketing()
        val (template, data) = InvoiceRenderDataLoader.load(app, ids.getValue("003"))!!
        val t = InvoiceRenderDataLoader.pdfTemplate(app, template)
        writePagePhone("p04_rechnung_pdf.png", t, data)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class MarketingPhone04bTest : MarketingHarness() {
    /** Same invented painter-trade sample as the tablet's 04b, to show the app isn't firewood-only. */
    @Test fun shot(): Unit = runBlocking {
        val business = MarketingSeed.COMPANY.copy(
            businessName = "Malerwerkstatt Beispiel", ownerName = "Lena Beispiel", street = "Farbweg", houseNumber = "9",
            postalCode = "79999", city = "Waldkirch-Muster", email = "info@malerwerkstatt-beispiel.example",
            phone = "+49 7681 445566", phoneLabel = "Tel.", isKleinunternehmer = false, vatId = "DE123456789",
            introText = "Für die ausgeführten Arbeiten berechnen wir Ihnen:",
            closingText = "Vielen Dank für Ihren Auftrag.\nWir freuen uns auf die weitere Zusammenarbeit.",
            confirmationText = ""
        )
        val customer = de.chc.rechnung.data.Customer(customerNumber = "20014", name = "Praxis Dr. Hagen", street = "Bahnhofstraße", houseNumber = "5", postalCode = "79998", city = "Bachdorf")
        fun line(i: Int, d: String, q: Double, u: String, p: Double) = de.chc.rechnung.data.InvoiceLineItem(invoiceId = 0, position = i, description = d, quantity = q, unit = u, unitPriceNet = p, taxRateType = de.chc.rechnung.data.TaxRateType.STANDARD)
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
        writePagePhone("p04b_rechnung_pdf_handwerk.png", t, data)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class MarketingPhone05Test : MarketingHarness() {
    /**
     * Stops short of opening "Zahlung erfassen" (unlike the tablet shot) — the shot was made while
     * that dialog froze at phone width (fixed 29.11.2026, see PaymentDialogPhoneTest) and is kept as is.
     */
    @Test fun shot() {
        seedMarketing(); startApp()
        waitFor(hasText("2027-005", substring = true) and hasClickAction())
        tap(row("2027-005"))
        waitForText("Bezahlt:", substring = true)
        scrollTo(text("+ Zahlung erfassen"))
        Thread.sleep(300); compose.waitForIdle()
        shot("p05_zahlungen")
    }
}

/** Draws one invoice page "contain"-fit and centred on a neutral 1080 × 2340 portrait background. */
internal fun writePagePhone(name: String, t: de.chc.rechnung.data.InvoiceTemplate, data: de.chc.rechnung.print.InvoiceRenderData) {
    val canvasW = 1080; val canvasH = 2340; val margin = 48f
    val nativeW = 595f; val nativeH = 842f
    val scale = minOf((canvasW - 2 * margin) / nativeW, (canvasH - 2 * margin) / nativeH)
    val pageW = (nativeW * scale).toInt(); val pageH = (nativeH * scale).toInt()
    val page = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
    Canvas(page).apply { drawColor(Color.WHITE); scale(scale, scale); de.chc.rechnung.print.InvoicePdfRenderer.drawPage(this, t, data) }
    val out = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
    Canvas(out).apply {
        drawColor(Color.rgb(0xE9, 0xEF, 0xEB))
        val left = (canvasW - pageW) / 2f; val top = (canvasH - pageH) / 2f
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 0, 0, 0) }
        for (i in 1..12) drawRoundRect(RectF(left - i, top - i + 10, left + pageW + i, top + pageH + i + 10), 12f, 12f, shadow.apply { alpha = 8 })
        drawBitmap(page, left, top, null)
    }
    val dir = File(System.getProperty("shots.dir") ?: "build/guide-shots").apply { mkdirs() }
    File(dir, name).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

/** Store listing: the backup page on a phone (same invented set-up as the tablet shot marketing_06). */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class MarketingPhone06Test : MarketingHarness() {
    @Test fun shot() {
        seedMarketing()
        de.chc.rechnung.domain.backup.BackupConfig(app).apply {
            setTarget(de.chc.rechnung.domain.backup.BackupConfig.TargetKind.FOLDER, android.net.Uri.parse("content://example/tree/backup"), "Google Drive › Holzhandel-Sicherung")
            password = "beispiel-passwort"
            recordSuccess("x", LocalDate.of(2027, 1, 21).atTime(6, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), "Rechnungen_Sicherung_2027-01-21.zip")
        }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Datensicherung")
        Thread.sleep(500); compose.waitForIdle()
        shot("p06_backup")
    }
}
