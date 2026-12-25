package de.chc.rechnung.look

import android.graphics.BitmapFactory
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

private const val LONG_NAME = "TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR"
private const val PHONE = "w360dp-h740dp-xhdpi"
private const val PHONE_DARK = "w360dp-h740dp-night-xhdpi"
private const val PHONE_TALL = "w360dp-h3200dp-xhdpi"
private const val PHONE_TALL_DARK = "w360dp-h3200dp-night-xhdpi"
private const val TABLET = "w1333dp-h800dp-land-hdpi"

/**
 * C6 look and accessibility check of Kontor's daily screens. A measuring walk, not a regression test: it only runs
 * with the environment variable LOOK_AUDIT=1 and fails on one finding only, a new
 * button narrower than its longest word ([BrokenButtons]). Output: build/look/<config>/.
 *
 * LOOK_AUDIT=1 ./gradlew testGeneralDebugUnitTest --rerun --tests 'de.chc.rechnung.look.*'
 *
 * (--rerun: Gradle does not see the variable and would otherwise reuse an earlier, skipped result.)
 */
abstract class KontorDailyLook(private val cfg: String, private val fontScale: Float) : GuideHarness() {

    private val outDir: File get() = File(System.getProperty("shots.dir") ?: "build/guide-shots").resolveSibling("look/$cfg").also { it.mkdirs() }

    @Before fun prepare() {
        assumeTrue("measuring walk, set LOOK_AUDIT=1", System.getenv("LOOK_AUDIT") == "1")
        RuntimeEnvironment.setFontScale(fontScale) // the phone's own setting: reaches dialogs too
    }

    // ---------------------------------------------------------------- data (TEST names only)

    private fun seedLook() {
        seedBase()
        runBlocking {
            val db = app.database
            db.customerDao().observeAll().first().forEach { db.customerDao().upsert(it.copy(name = "TEST " + it.name)) }
            val s = app.settingsRepository.settingsFlow.first()
            app.settingsRepository.save(s.copy(landingPage = "HOME", businessName = "TEST Brennholz Mustermann"))
            val long = GuideSeed.addCustomer(
                app, Customer(
                    customerNumber = "10008", name = LONG_NAME, street = "TEST Friedrich-Wilhelm-Raiffeisen-Straße", houseNumber = "112a",
                    postalCode = "02943", city = "Weißwasser/Oberlausitz", phone = "+49 123 456789"
                )
            )
            // A finished, overdue invoice with a large amount; a draft; an offer and an order.
            val done = GuideSeed.draft(app, long, qty = 125.0)
            val date = LocalDate.now().minusDays(40)
            val d = app.invoiceRepository.getInvoiceWithLineItems(done)!!
            app.invoiceRepository.saveDraft(
                d.invoice.copy(invoiceDate = date, performanceDate = date, firstDueDate = date.plusDays(14)),
                d.lineItems.map { it.copy(id = 0) }
            )
            app.invoiceRepository.finalize(done, date)
            val maria = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            GuideSeed.draft(app, maria, qty = 2.0)
            app.offerRepository.saveDraft(
                app.offerRepository.newDraft(long),
                listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche ofenfertig, Lieferung", quantity = 12.0, unit = "Ster", unitPriceNet = 125.0, taxRateType = TaxRateType.STANDARD))
            )
            val order = db.orderDao().upsert(Order(customerId = long))
            db.orderLineItemDao().upsertAll(
                listOf(OrderLineItem(orderId = order, position = 0, description = "TEST Buche ofenfertig, Lieferung", quantity = 8.0, unit = "Ster", unitPriceNet = 125.0, taxRateType = TaxRateType.STANDARD))
            )
        }
    }

    // ---------------------------------------------------------------- walking

    private var started = false

    /**
     * Restarts the app on Start, runs [go] and measures. A busy machine can miss a wait, and the harness throws a rare
     * CalledFromWrongThreadException: each screen gets three tries, then it is written down, not thrown.
     */
    private fun screen(name: String, ready: SemanticsMatcher? = null, go: () -> Unit) {
        var problem: String? = null
        repeat(3) {
            try {
                open(go, ready)
                measure(name, null)
                return
            } catch (e: Throwable) {
                problem = "${e.javaClass.simpleName}: ${e.message?.lineSequence()?.firstOrNull()?.take(200)}"
                System.err.println("LOOK $cfg/$name (try ${it + 1}): $problem")
            }
        }
        runCatching { measure(name, problem) }
            .onFailure { File(outDir, "$name.tsv").writeText("$name\tWALK\t$problem\t\t0\t0\t0\t0\n") }
    }

    private fun open(go: () -> Unit, ready: SemanticsMatcher?) {
        if (started) restartApp() else startApp()
        started = true
        waitForText("To Do")
        go()
        if (ready != null) waitFor(ready, 20_000)
        // Lists and forms fill from database flows.
        Thread.sleep(400); compose.waitForIdle(); Thread.sleep(100); compose.waitForIdle()
    }

    /** Buttons narrower than their longest word that nobody has looked at yet: the one finding these walks fail on. */
    private val broken = mutableListOf<String>()

    private fun noNewBrokenButton() = org.junit.Assert.assertEquals("new buttons narrower than their longest word:\n" + broken.joinToString("\n") + "\n", 0, broken.size)

    private fun measure(name: String, problem: String?) {
        val file = File(outDir, "$name.png")
        captureScreenRoboImage(file, RoborazziOptions())
        val bmp = BitmapFactory.decodeFile(file.absolutePath)
        val merged = compose.onAllNodes(isRoot()).fetchSemanticsNodes()
        val unmerged = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        val top = merged.last()
        val offX = if (merged.size > 1) (bmp.width - top.size.width) / 2 else 0
        val offY = if (merged.size > 1) (bmp.height - top.size.height) / 2 else 0
        val found = LookAudit.audit(top, unmerged.last(), compose.density.density, bmp, offX, offY)
        val lines = found.map { it.tsv(name) }.toMutableList()
        if (problem != null) lines.add(0, "$name\tWALK\t$problem\t\t0\t0\t0\t0")
        lines.add("$name\tSEEN\t${merged.size} window(s), ${bmp.width}x${bmp.height}\t\t0\t0\t0\t0")
        val narrow = BrokenButtons.below(unmerged.last())
        narrow.forEach { lines += "$name\tBUTTON\t$it\tnarrower than its longest word\t0\t0\t0\t0" }
        broken += BrokenButtons.unknown(cfg, name, narrow)
        File(outDir, "$name.tsv").writeText(lines.joinToString("\n", postfix = "\n"))
    }

    private fun clickable(text: String) = hasText(text, substring = true) and hasClickAction()

    private fun press(matcher: SemanticsMatcher) {
        waitFor(matcher, 20_000)
        val node = compose.onAllNodes(matcher)[0]
        scrollTo(node)
        tap(node)
    }

    private fun newButton(label: String) = (hasText(label) or hasContentDescription(label)) and hasClickAction()

    private fun openFinishedInvoice() {
        goTo("Rechnungen")
        press(clickable("-001"))
        waitFor(hasContentDescription("Drucken") or hasText("Zahlungserinnerung & Mahnung"), 20_000)
    }

    private fun openDraft() {
        goTo("Rechnungen")
        press(clickable(GuideSeed.TEST_MARIA.name))
        waitFor(hasText("Positionen", substring = true), 20_000)
    }

    // ---------------------------------------------------------------- the screens

    /** One walk over all screens: the data is seeded once (one-time flags outlive a test method in the same JVM). */
    @Test fun walk() {
        seedLook()
        screen("01_start") {}
        screen("02_rechnungen_liste") { goTo("Rechnungen"); waitFor(clickable("-001"), 20_000) }
        screen("03_rechnung_neu", hasText("Positionen", substring = true)) { goTo("Rechnungen"); press(newButton("Neue Rechnung")) }
        screen("04_rechnung_entwurf") { openDraft() }
        screen("05_rechnung_fertig") { openFinishedInvoice() }
        screen("06_dialog_zahlung", isDialog()) { openFinishedInvoice(); press(clickable("Zahlung erfassen")) }
        screen("07_dialog_storno", isDialog()) { openFinishedInvoice(); press(hasContentDescription("Weitere Aktionen") or hasContentDescription("Mehr") and hasClickAction()); press(clickable("Stornieren …")) }
        screen("08_dialog_loeschen", isDialog()) { openDraft(); press(clickable("Rechnung löschen")) }
        screen("09_kunden_liste", hasText(LONG_NAME, substring = true)) { goTo("Kunden") }
        screen("10_kunde_oeffnen", hasText("Kundennummer", substring = true)) { goTo("Kunden"); press(clickable(LONG_NAME)) }
        screen("11_kunde_neu", hasText("Kundennummer", substring = true)) { goTo("Kunden"); press(newButton("Neuer Kunde")) }
        screen("12_angebote_liste", hasText(LONG_NAME, substring = true)) { goTo("Angebote") }
        screen("13_angebot_entwurf", hasText("Positionen", substring = true)) { goTo("Angebote"); press(clickable(LONG_NAME)) }
        screen("14_auftraege_liste", hasText(LONG_NAME, substring = true)) { goTo("Aufträge") }
        screen("15_auftrag", hasText("Positionen", substring = true)) { goTo("Aufträge"); press(clickable(LONG_NAME)) }
        screen("16_artikel_liste", hasText("Preistabellen", substring = true)) { goTo("Artikel & Leistungen") }
        screen("17_artikel_neu", hasText("Bezeichnung", substring = true)) { goTo("Artikel & Leistungen"); press(newButton("Neuen Artikel anlegen")) }
        screen("18_offene_posten", hasText("Zahlung erfassen")) { goTo("Offene Posten") }
        screen("19_bereich_rechnungen", hasText("Aufträge", substring = true)) { goTo("Verkauf") }
        screen("20_bereich_geld", hasText("Offene Posten", substring = true)) { goTo("Geld") }
        screen("21_bereich_mehr", hasText("Firmendaten", substring = true)) { goTo("Mehr") }
        screen("22_einstellungen", hasText("Kleinunternehmer", substring = true)) { goTo("Einstellungen") }
        noNewBrokenButton()
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE)
class LookPhoneTest : KontorDailyLook("phone_100", 1f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE)
class LookPhone150Test : KontorDailyLook("phone_150", 1.5f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE)
class LookPhone200Test : KontorDailyLook("phone_200", 2f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_DARK)
class LookPhoneDarkTest : KontorDailyLook("phone_dark_100", 1f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET)
class LookTabletTest : KontorDailyLook("tablet_100", 1f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET)
class LookTablet200Test : KontorDailyLook("tablet_200", 2f)

/** Very tall window: the whole of each long form is drawn, so text and contrast below the fold are measured too. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_TALL)
class LookWholePageTest : KontorDailyLook("page_100", 1f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_TALL_DARK)
class LookWholePageDarkTest : KontorDailyLook("page_dark_100", 1f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_TALL)
class LookWholePage200Test : KontorDailyLook("page_200", 2f)

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_TALL)
class LookWholePage150Test : KontorDailyLook("page_150", 1.5f)
