package de.chc.rechnung.guide

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Raw screens for the Play Store listing of Kontor (phone, 7" and 10" tablet), TEST data of 2027.
 * Run through tools/store-page/make.sh, which also adds the headline band. Output:
 * build/guide-shots/store__<size>__<nn>.png. Kontor only: the module areas are switched off.
 */
abstract class StoreShots(private val size: String, private val areaW: Int, private val areaH: Int) : MarketingHarness() {
    override val belegeModule = false

    private fun name(nr: String) = "store__${size}__$nr"

    private fun seed(): Map<String, Long> = runBlocking {
        // Dates of 2027 that are never in the future: the last two weeks before today, but not before 1 January 2027.
        val ids = MarketingSeed.base(app, prefix = "TEST ", date = { day -> maxOf(LocalDate.of(2027, 1, 1), LocalDate.now().minusDays(21L - day)) })
        val db = app.database
        val customers = db.customerDao().getAll()
        fun customer(n: String) = customers.first { it.name == "TEST $n" }.id
        val buche = db.productDao().observeAll().first().first { it.name.startsWith("Buche · ofenfertig") && it.name.endsWith("Lieferung") }

        val offer = app.offerRepository.saveDraft(
            app.offerRepository.newDraft(customer("Pension Waldblick")),
            listOf(OfferLineItem(offerId = 0, position = 0, description = buche.name, quantity = 10.0, unit = buche.unit,
                unitPriceNet = buche.defaultUnitPriceNet, taxRateType = buche.defaultTaxRate, sourceProductId = buche.id))
        )
        app.offerRepository.finalize(offer)

        listOf("Familie Wagner" to 3.0, "Hofgut Seebach" to 6.0).forEach { (who, qty) ->
            val order = app.orderRepository.save(
                Order(customerId = customer(who), orderDate = maxOf(LocalDate.of(2027, 1, 1), LocalDate.now().minusDays(3))),
                listOf(OrderLineItem(orderId = 0, position = 0, description = buche.name, quantity = qty, unit = buche.unit,
                    unitPriceNet = buche.defaultUnitPriceNet, taxRateType = TaxRateType.STANDARD, sourceProductId = buche.id))
            )
            app.orderRepository.markStages(order, bestaetigtAt = LocalDate.now())
        }
        ids
    }

    private fun row(t: String) = compose.onAllNodes(hasText(t, substring = true) and hasClickAction())[0]

    private fun open(dest: String?) {
        seed(); startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        if (dest != null) goTo(dest)
    }

    private fun take(nr: String) {
        Thread.sleep(500); compose.waitForIdle()
        shot(name(nr))
    }

    protected fun s01() {
        open(null)
        tap(row("TEST Schreinerei Ott"))
        waitForText("Positionen")
        scrollTo(text("Positionen"))
        scrollToTop(text("Positionen"))
        take("01")
    }

    /** The finished invoice as a page. */
    protected fun s02(): Unit = runBlocking {
        val ids = seed()
        val (template, data) = InvoiceRenderDataLoader.load(app, ids.getValue("003"))!!
        val t = InvoiceRenderDataLoader.pdfTemplate(app, template)
        val margin = areaW * 0.03f
        val scale = minOf((areaW - 2 * margin) / 595f, (areaH - 2 * margin) / 842f)
        val out = Bitmap.createBitmap(areaW, areaH, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            drawColor(Color.rgb(0xF4, 0xF5, 0xF7))
            translate((areaW - 595 * scale) / 2f, (areaH - 842 * scale) / 2f)
            scale(scale, scale)
            drawRect(0f, 0f, 595f, 842f, Paint().apply { color = Color.WHITE })
            InvoicePdfRenderer.drawPage(this, t, data)
        }
        val dir = File(System.getProperty("shots.dir") ?: "build/guide-shots").apply { mkdirs() }
        File(dir, name("02") + ".png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Unit
    }

    protected fun s03() { open("Offene Posten"); waitForText("TEST Hofgut Seebach", substring = true); take("03") }

    protected fun s04() {
        open("Angebote")
        waitForText("TEST Pension Waldblick", substring = true)
        tap(row("TEST Pension Waldblick"))
        take("04")
    }

    protected fun s05() {
        open("Kunden")
        waitForText("TEST Familie Brenner", substring = true)
        // Phone: the list itself; tablets: list and one customer side by side.
        if (size != "phone") tap(row("TEST Familie Brenner"))
        take("05")
    }

    protected fun s06() {
        open("Aufträge")
        waitForText("TEST Familie Wagner", substring = true)
        if (size != "phone") tap(row("TEST Familie Wagner"))
        take("06")
    }

    protected fun s07() {
        seed()
        runBlocking { app.settingsRepository.saveDatev(de.chc.rechnung.data.DatevSettings(beraterNr = "1234567", mandantNr = "10001")) }
        configureBackup()
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Export für Steuerberater")
        tap(text("Dieses Jahr"))
        take("07")
    }

    private fun configureBackup() {
        de.chc.rechnung.domain.backup.BackupConfig(app).apply {
            setTarget(de.chc.rechnung.domain.backup.BackupConfig.TargetKind.FOLDER, android.net.Uri.parse("content://example/tree/backup"), "TEST Speicherordner")
            password = "beispiel-passwort"
            recordSuccess("x", LocalDate.now().atTime(6, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), "Rechnungen_Sicherung_${LocalDate.now()}.zip")
        }
    }

    protected fun s08() {
        seed()
        configureBackup()
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        goTo("Datensicherung")
        take("08")
    }
}

// One class per picture: the app keeps its database per process, so a second test in the same class would meet old data.

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_01Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s01() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_02Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s02() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_03Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s03() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_04Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s04() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_05Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s05() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_06Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s06() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_07Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s07() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h540dp-port-xxhdpi")
class StorePhone_08Test : StoreShots("phone", 1080, 1620) { @Test fun shot(): Unit = s08() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_01Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s01() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_02Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s02() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_03Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s03() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_04Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s04() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_05Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s05() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_06Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s06() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_07Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s07() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h450dp-land-xhdpi")
class StoreTablet7_08Test : StoreShots("tablet7", 1920, 900) { @Test fun shot(): Unit = s08() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_01Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s01() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_02Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s02() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_03Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s03() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_04Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s04() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_05Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s05() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_06Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s06() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_07Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s07() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1280dp-h600dp-land-xhdpi")
class StoreTablet10_08Test : StoreShots("tablet10", 2560, 1200) { @Test fun shot(): Unit = s08() }
