package de.chc.kontor.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import de.chc.kontor.desktop.ui.AppState
import de.chc.kontor.desktop.ui.Area
import de.chc.kontor.desktop.ui.KontorApp
import de.chc.kontor.desktop.ui.NoPlatform
import de.chc.kontor.desktop.stand.StandStore
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Headless screenshots of every screen with the TEST Stand (no display needed). They double as a smoke test: every
 * screen must compose without throwing. Output: build/shots/<size>/<nn>-<name>.png.
 */
class ScreenshotTest {
    private val shots = File(System.getProperty("kontor.shotsDir") ?: "build/shots")

    private class Size(val name: String, val width: Int, val height: Int, val density: Float)

    // Logical 1366×768 (most common small laptop) rendered at 2× for crisp images, and Full HD at Windows' 125 %.
    private val sizes = listOf(Size("1366x768", 1366, 768, 2f), Size("1920x1080", 1920, 1080, 1.25f))

    private fun newState(): AppState {
        val home = Files.createTempDirectory("kontor-home").toFile()
        return AppState(StandStore(home), fixedToday = TestStand.TODAY, fixedNow = LocalDateTime.of(2026, 12, 6, 9, 15))
    }

    private fun shoot(size: Size, name: String, state: AppState) {
        val w = (size.width * size.density).toInt(); val h = (size.height * size.density).toInt()
        val scene = ImageComposeScene(w, h, Density(size.density)) { KontorApp(state, NoPlatform) }
        try {
            // A few frames so remember/LaunchedEffect and the lazy lists settle.
            repeat(3) { scene.render(it * 50_000_000L) }
            val png = scene.render(200_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
            val dir = File(shots, size.name).apply { mkdirs() }
            File(dir, "$name.png").writeBytes(png)
            assertTrue(png.size > 1000)
        } finally { scene.close() }
    }

    /** The TEST Stand as a file, for the manual Windows test (print/mail/save need PDFs, R1 not yet on the tablet). */
    @Test fun writeTestStandFile() {
        shots.mkdirs(); File(shots, "TEST-Stand.rabk").writeBytes(TestStand.standFile())
    }

    @Test fun allScreens() {
        for (size in sizes) {
            val s = newState()
            shoot(size, "01-willkommen", s)
            s.pick("TEST-Stand.rabk", TestStand.standFile())
            shoot(size, "02-passwort", s)
            s.open(TestStand.PASSWORD)
            shoot(size, "03-home", s)
            s.area = Area.INVOICES; shoot(size, "04-rechnungen", s)
            s.selectedInvoice = 2; shoot(size, "05-rechnung-detail", s)
            s.selectedInvoice = 6; shoot(size, "06-altrechnung-scan", s)
            s.area = Area.PAYMENTS; shoot(size, "07-zahlungen", s)
            s.area = Area.OFFERS; s.selectedOffer = 1; shoot(size, "08-angebot", s)
            s.area = Area.ORDERS; s.selectedOrder = 1; shoot(size, "09-auftrag-lieferschein", s)
            s.area = Area.CUSTOMERS; s.selectedCustomer = 2; shoot(size, "10-kunde", s)
            s.area = Area.PRODUCTS; shoot(size, "11-artikel-preistabelle", s)
            s.area = Area.BELEGE; s.selectedExpense = 1; shoot(size, "12-beleg", s)
            s.area = Area.RECEIVED; s.selectedReceived = 1; shoot(size, "13-e-rechnung", s)
            s.area = Area.EXPORT; shoot(size, "14-steuerberater", s)
            s.setLegible(true); s.area = Area.HOME; shoot(size, "15-home-gut-lesbar", s); s.setLegible(null)
            // Extra states for the test-case page (D-W11).
            s.area = Area.INVOICES; s.selectedInvoice = 4; shoot(size, "18-rechnung-storniert", s)
            s.selectedInvoice = 5; shoot(size, "19-stornorechnung", s)
            s.setHelp(false); s.selectedInvoice = 2; shoot(size, "20-ohne-hilfetexte", s); s.setHelp(true)
            s.area = Area.CUSTOMERS; s.selectedCustomer = null; shoot(size, "21-kunden-liste", s)
            s.area = Area.OFFERS; s.selectedOffer = null; shoot(size, "22-angebote-liste", s)
            s.area = Area.BELEGE; s.selectedExpense = null; shoot(size, "23-belege-liste", s)
            s.close(); shoot(size, "24-willkommen-letzte-staende", s)
        }
    }

    @Test fun standWithoutPdfsAndOld() {
        val s = newState()
        s.pick("TEST-Stand-alt.rabk", TestStand.standFile(withPc = false, createdAt = "2026-11-20T08:00:00"))
        s.open(TestStand.PASSWORD)
        s.area = Area.INVOICES; s.selectedInvoice = 1
        shoot(sizes[0], "16-alter-stand-ohne-pdf", s)
    }

    /** 1366 wide but tall, so the document buttons below the invoice are visible (XML link must not wrap, D-W12). */
    @Test fun documentButtonsAt1366() {
        val s = newState()
        s.pick("TEST-Stand.rabk", TestStand.standFile())
        s.open(TestStand.PASSWORD)
        s.area = Area.INVOICES; s.selectedInvoice = 1
        shoot(Size("1366x768", 1366, 1700, 1f), "25-rechnung-dokument-knoepfe", s)
        s.selectedInvoice = 2
        shoot(Size("1366x768", 1366, 1700, 1f), "26-rechnung-interne-notiz", s)
    }

    @Test fun wrongPassword() {
        val s = newState()
        s.pick("TEST-Stand.rabk", TestStand.standFile())
        s.open("falsch")
        shoot(sizes[0], "17-falsches-passwort", s)
    }
}
