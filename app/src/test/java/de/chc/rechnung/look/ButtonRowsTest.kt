package de.chc.rechnung.look

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.bank.BankLinesReview
import de.chc.rechnung.belege.text.DocumentTextSuggestions
import de.chc.rechnung.belege.ui.SuggestionCard
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.TemplateMode
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.BackupAlert
import de.chc.rechnung.ui.screens.BackupScreen
import de.chc.rechnung.ui.screens.BasisdatenScreen
import de.chc.rechnung.ui.screens.ImportInvoiceScreen
import de.chc.rechnung.ui.screens.NumberFormatScreen
import de.chc.rechnung.ui.screens.ProductsScreen
import de.chc.rechnung.ui.screens.TemplateEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.ui.theme.StyleChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Buttons side by side go below each other when there is no room: on every page that had such a row, no button is
 * narrower than its longest word. „Nordlicht Noir“ is the look with the widest buttons (measured over all eight,
 * 25.12.2026), „Nordlicht II“ the one most people use. The windows are very tall, so that a whole page is measured.
 */
abstract class ButtonRows(private val cfg: String, private val fontScale: Float, private val width: Int) : GuideHarness() {
    private class Page(val name: String, val buttons: List<String>, val prepare: () -> Unit = {}, val content: @Composable () -> Unit)

    private var shown by mutableStateOf<Pair<Int, @Composable () -> Unit>>(0 to {})
    private var template = 0L

    private val pages = listOf(
        Page("artikel", listOf("Neue Preistabelle", "Alle Preise ändern")) { ProductsScreen(onOpenProduct = {}, onOpenCategories = {}, onBack = {}) },
        Page("merkmale", listOf("Neue Preistabelle", "Preise unter Artikel & Leistungen eintragen")) {
            BasisdatenScreen(onBack = {}, onOpenTemplates = {}, onOpenCatalog = {}, onOpenProducts = {})
        },
        Page("sicherung", listOf("Mit Assistent neu einrichten", "Ziel entfernen")) { BackupScreen(onBack = {}) },
        Page("sicherung_warnung", listOf("Jetzt sichern", "Einstellungen")) { BackupAlert(onOpenBackup = {}, showNotSetUp = false) },
        Page("nummernformat", listOf("Speichern", "Vorgabe"), prepare = { compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("RE") }) { NumberFormatScreen(onBack = {}) },
        Page("alte_rechnung", listOf("Foto aufnehmen", "Datei wählen")) { ImportInvoiceScreen(presetCustomerId = 0L, onDone = {}) },
        Page("vordruck", listOf("Foto aufnehmen", "Datei importieren", "Entfernen")) { TemplateEditorScreen(templateId = template, onDone = {}) },
        Page("beleg_vorschlag", listOf("Übernehmen", "Verwerfen")) {
            SuggestionCard(DocumentTextSuggestions.Suggestion(supplier = "TEST Baumarkt", gross = 35.0), onTake = {}, onDismiss = {})
        },
        Page("zahlungen", listOf("Buchen", "Andere", "Rechnung wählen", "Ignorieren")) { BankLinesReview(onClose = {}) },
    )

    @Test fun noButtonIsNarrowerThanItsLongestWord() {
        RuntimeEnvironment.setFontScale(fontScale)
        seed()
        compose.setContent {
            RechnungTheme {
                Surface(Modifier.fillMaxHeight().width(width.dp), color = MaterialTheme.colorScheme.background) { key(shown.first) { Box { shown.second() } } }
            }
        }
        val wrong = mutableListOf<String>()
        for (look in listOf("NORDLICHT_NOIR", "NORDLICHT_II")) {
            runBlocking { app.settingsRepository.setUiChoice(StyleChoice.KEY, look) }
            for (page in pages) {
                compose.runOnUiThread { shown = shown.first + 1 to page.content }
                settle(); page.prepare(); settle()
                val roots = { compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes() }
                // The rows appear once the data is there; without them this test would say nothing.
                fun missing() = page.buttons - roots().flatMap { BrokenButtons.all(it) }.toSet()
                runCatching { compose.waitUntil(UI_TIMEOUT_MS) { missing().isEmpty() } }.onFailure { throw AssertionError("$cfg, $look, ${page.name}: not on the page: ${missing()}", it) }
                roots().flatMap { BrokenButtons.below(it) }.toSet()
                    .forEach { wrong += "$cfg, $look, ${page.name}: „$it“" }
            }
        }
        assertEquals("buttons narrower than their longest word:\n" + wrong.joinToString("\n") + "\n", 0, wrong.size)
    }

    private fun settle() { repeat(2) { compose.waitForIdle(); Thread.sleep(80) }; compose.waitForIdle() }

    private fun seed() {
        seedBase()
        runBlocking {
            val db = app.database
            val today = LocalDate.now()
            val customer = GuideSeed.addCustomer(app, Customer(customerNumber = "10008", name = "TEST Kunde", street = "TEST Weg", houseNumber = "1",
                postalCode = "02943", city = "TEST Ort"))
            val invoice = GuideSeed.draft(app, customer, 2.0)
            app.invoiceRepository.finalize(invoice, today)
            val open = app.invoiceRepository.getInvoiceWithLineItems(invoice)!!
            fun booking(amount: Double, who: String, reference: String, key: String) =
                BankLine(bookingDate = today, amount = amount, counterparty = who, reference = reference, dedupeKey = key, source = "CAMT")
            db.bankLineDao().insert(booking(open.lineItems.sumOf { it.quantity * it.unitPriceNet }, "TEST Kunde", "Rechnung ${open.invoice.invoiceNumber}", "TEST-1"))
            db.bankLineDao().insert(booking(35.0, "TEST Unbekannt", "TEST", "TEST-2"))
            val photo = File(app.filesDir, "TEST-Vordruck.png")
            photo.outputStream().use { Bitmap.createBitmap(210, 297, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
            val form = db.invoiceTemplateDao().observeAll().first().first()
            db.invoiceTemplateDao().upsert(form.copy(mode = TemplateMode.OVERLAY_ON_BLANK, backgroundImagePath = photo.path))
            template = form.id
        }
        BackupConfig(app).setTarget(BackupConfig.TargetKind.FOLDER, Uri.parse("content://TEST/ordner"), "TEST Ordner")
        BackupConfig(app).recordError("TEST Ordner nicht erreichbar.", System.currentTimeMillis())
    }
}

private const val TALL_PHONE = "w360dp-h4000dp-xhdpi"
private const val TALL_TABLET = "w1333dp-h2800dp-port-hdpi"

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_PHONE) class ButtonRowsPhone100Test : ButtonRows("phone_100", 1f, 360)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_PHONE) class ButtonRowsPhone130Test : ButtonRows("phone_130", 1.3f, 360)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_PHONE) class ButtonRowsPhone150Test : ButtonRows("phone_150", 1.5f, 360)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_PHONE) class ButtonRowsPhone200Test : ButtonRows("phone_200", 2f, 360)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_TABLET) class ButtonRowsTablet100Test : ButtonRows("tablet_100", 1f, 1333)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_TABLET) class ButtonRowsTablet130Test : ButtonRows("tablet_130", 1.3f, 1333)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_TABLET) class ButtonRowsTablet150Test : ButtonRows("tablet_150", 1.5f, 1333)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_TABLET) class ButtonRowsTablet200Test : ButtonRows("tablet_200", 2f, 1333)

// The left half of the tablet, where lists stand.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_TABLET) class ButtonRowsTabletList100Test : ButtonRows("tablet_liste_100", 1f, 400)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TALL_TABLET) class ButtonRowsTabletList200Test : ButtonRows("tablet_liste_200", 2f, 400)
