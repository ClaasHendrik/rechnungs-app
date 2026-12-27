package de.chc.rechnung.safety

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.InvoicePreviewScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate

/**
 * Second check of e9c40b45 and b6db16d3: the folder for shared files is really blocked (a file lies in its place), Downloads hands out
 * nothing or is full. Every way out of an issued invoice, tapped twice, then once more when it works again. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", shadows = [CountedPdf::class, CountedPdfPage::class])
open class WaysOutBreakTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val folder get() = java.io.File(app.cacheDir, "invoices")
    private var customer = 0L
    @Before fun seed() = runBlocking {
        androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").run { isAccessible = true; (get(null) as MutableMap<*, *>).clear() }
        CountedPdf.reset(); ShadowToast.reset(); Unfinished.clearAll(app); if (app.database.invoiceTemplateDao().getDefault() == null || app.database.customerDao().getAll().isEmpty()) GuideSeed.base(app); OddDownloads.files.clear(); OddDownloads.state = OddDownloads.State.FINE
        customer = app.database.customerDao().upsert(Customer(name = "TEST Kunde", street = "Testweg", houseNumber = "1", postalCode = "24937", city = "Flensburg", email = "test@example.de", customerNumber = "T-${System.nanoTime()}"))
    }
    @After fun clear() { CountedPdf.reset(); Unfinished.clearAll(app); folder.deleteRecursively() }
    private fun idle() = Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun until(c: () -> Boolean) = compose.waitUntil(20_000) { idle(); c() }
    private fun texts() = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("any") { true }).fetchSemanticsNodes().flatMap { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }.orEmpty().map { it.text } }
    private fun there(t: String) = texts().any { it == t }
    private fun handedOn() = Shadows.shadowOf(compose.activity).nextStartedActivity
    private fun twice(m: androidx.compose.ui.test.SemanticsMatcher) { until { compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
        val a = compose.onAllNodes(m)[0].fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!; compose.runOnUiThread { a(); a() }; compose.waitForIdle() }
    private fun menu(t: String) { compose.onAllNodes(hasContentDescription("Weitere Aktionen"))[0].performClick(); compose.waitForIdle(); twice(hasText(t) and androidx.compose.ui.test.hasClickAction()) }
    private fun block() { folder.deleteRecursively(); folder.writeText("TEST") }
    private fun free() { folder.delete() }
    private fun log() = de.chc.rechnung.domain.ExportLog.file(app).takeIf { it.exists() }?.readLines().orEmpty().size
    private fun said() = texts().firstOrNull { "konnte nicht" in it || "icht gespeichert" in it || "fehlgeschlagen" in it }

    private fun issued(): Long = runBlocking { app.invoiceRepository.finalize(GuideSeed.draft(app, customer, qty = 2.0)).id }.also { id ->
        compose.setContent { RechnungTheme { InvoicePreviewScreen(id, {}) } }; until { compose.onAllNodes(hasContentDescription("Weitere Aktionen")).fetchSemanticsNodes().isNotEmpty() && texts().any { it.startsWith("Rechnung ") } } }
    private fun sharing(name: String, act: () -> Unit) {
        issued(); block(); val n = log(); act(); until { said() != null }
        println("ZZ $name: „${said()}“, lines in the export log ${log() - n}"); assertNull(name, handedOn()); assertEquals(0, CountedPdf.open.size)
        free(); act(); until { handedOn() != null }; assertEquals("$name: the file", true, folder.listFiles()!!.single().length() > 0)
    }
    @Test fun share() = sharing("share") { twice(hasContentDescription("Teilen/Exportieren")) }
    @Test fun email() = sharing("e-mail") { menu("Per E-Mail senden"); until { there("Senden") }
        compose.onNode(hasSetTextAction() and hasText("Empfänger", substring = true)).performTextReplacement("test@example.de"); twice(hasText("Senden") and androidx.compose.ui.test.hasClickAction()) }
    @Test fun xmlShare() = sharing("XML share") { menu("E-Rechnung (XML) teilen") }

    private fun saving(name: String, item: String, good: String) {
        org.robolectric.Robolectric.buildContentProvider(OddDownloads::class.java).create("media"); issued()
        for (state in listOf(OddDownloads.State.NO_FILE, OddDownloads.State.FULL)) {
            OddDownloads.state = state; val n = log(); menu(item); until { said() != null }
            println("ZZ $name $state ${OddDownloads.files.size}: „${said()}“"); assertEquals(0, texts().count { good in it }); assertEquals("$name: no file stays", 0, OddDownloads.files.size); assertEquals(n, log())
            var shown = 0; while (said() != null && shown++ < 400) { compose.mainClock.advanceTimeBy(500); idle(); compose.waitForIdle() }
        }
        OddDownloads.state = OddDownloads.State.FINE; menu(item); until { texts().any { good in it } }; until { OddDownloads.files.size == 2 }; assertEquals(true, OddDownloads.files.values.all { it.length() > 0 })
    }
    @Test fun pdfSaved() = saving("PDF saved", "Als PDF speichern", "Als PDF im Downloads-Ordner gespeichert")
    @Test fun xmlSaved() = saving("XML saved", "E-Rechnung (XML) speichern", "Im Downloads-Ordner gespeichert")

    /** A cancelled order still has its delivery note; a deleted one says so and hands nothing on. */
    @Test fun deliveryNoteOfADeletedOrder() {
        val id = runBlocking { app.orderRepository.save(Order(customerId = customer, notes = "TEST alt"), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))) }
        compose.setContent { RechnungTheme { OrderEditorScreen(id, {}) } }; until { compose.onAllNodes(hasText("TEST alt")).fetchSemanticsNodes().isNotEmpty() }
        block(); twice(hasContentDescription("Lieferschein") or (hasText("Lieferschein") and androidx.compose.ui.test.hasClickAction())); until { ShadowToast.getTextOfLatestToast()?.startsWith("PDF konnte") == true }; val number = runBlocking { app.database.orderDao().getById(id)!!.deliveryNoteNumber }
        println("ZZ delivery note refused: „${ShadowToast.getTextOfLatestToast()}“, number $number"); free(); twice(hasContentDescription("Lieferschein") or (hasText("Lieferschein") and androidx.compose.ui.test.hasClickAction())); until { handedOn() != null }; assertEquals(number, runBlocking { app.database.orderDao().getById(id)!!.deliveryNoteNumber })
        runBlocking { app.orderRepository.delete(app.database.orderDao().getById(id)!!) }; while (handedOn() != null) Unit; twice(hasContentDescription("Lieferschein") or (hasText("Lieferschein") and androidx.compose.ui.test.hasClickAction())); until { texts().any { it.startsWith("Dieser Auftrag wurde inzwischen gelöscht") } }; assertNull(handedOn())
    }
}

@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi", shadows = [CountedPdf::class, CountedPdfPage::class])
class WaysOutBreakTabletTest : WaysOutBreakTest()
