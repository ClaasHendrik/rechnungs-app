package de.chc.rechnung.look

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ui.CustomerProjectsCard
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LONG_PHONE = "w360dp-h6000dp-xhdpi" // so tall that the whole list is drawn and measured
private const val LONG_TABLET = "w1333dp-h4000dp-port-hdpi"

/**
 * Look finding 9 in Kontor: long project and customer names take up to three lines instead of ending in „…“, short ones stay on
 * one; also in the customer history. The same check for the Zeiten app: `LongNamesTest` in :zeiten. With LOOK_AUDIT=1 it writes
 * pictures to build/look/namen/. TEST data only.
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = LONG_PHONE)
class LongNamesTest : GuideHarness() {
    override val zeitenModule = true

    private val forst = "TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR"
    private val names = listOf("TEST Familie Kern", "TEST Familie Bauer", "TEST Hausverwaltung Weinstraße GmbH & Co. KG", forst)

    private suspend fun project(app: RechnungApp, name: String, customer: Long?, invoice: Long? = null, closed: Boolean = false) {
        val id = app.database.projectDao().upsert(Project(name = name, customerId = customer, closedAt = LocalDate.now().takeIf { closed }))
        if (!closed) app.database.timeEntryDao().upsert(TimeEntry(projectId = id, date = LocalDate.now().minusDays(3), minutes = 150, activity = "TEST Arbeitszeit", hourlyRateNet = 45.0, invoiceId = invoice))
    }
    /** Short names, long ones, one in a draft invoice and one closed. */
    private suspend fun projects(app: RechnungApp, customers: List<Long>, draft: Long) {
        project(app, "TEST Carport", customers[0])
        project(app, "TEST Badsanierung Obergeschoss mit Dusche und Fliesen", customers[2])
        project(app, "Auftrag vom 10.12.2026 – $forst", customers[3])
        project(app, "TEST Entwurf für die $forst", customers[3], invoice = draft)
        project(app, "TEST Alt für die $forst", customers[3], closed = true)
    }

    private fun texts() = compose.onAllNodes(SemanticsMatcher("text") { it.config.contains(SemanticsActions.GetTextLayoutResult) }, useUnmergedTree = true).fetchSemanticsNodes().map { n ->
        val r = mutableListOf<TextLayoutResult>()
        n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(r)
        n to r.first()
    }
    private fun SemanticsNode.bottom() = positionInRoot.y + size.height
    private fun shown(text: String) = texts().any { it.second.layoutInput.text.text.contains(text) }

    /** Every name on the page: whole, or at large text only shortened after its third line; a short one stays on one line. */
    private fun problems(page: String, whole: Boolean): List<String> = texts().mapNotNull { (_, r) ->
        val t = r.layoutInput.text.text
        val cut = (0 until r.lineCount).any { r.isLineEllipsized(it) }
        when {
            names.none { it in t } && !t.startsWith("TEST ") -> null
            // Three lines are the limit: this name of 79 characters with „ (abgeschlossen)“ behind it needs a fourth in the customer history.
            page == "customer" && t == "TEST Alt für die $forst (abgeschlossen)" && r.lineCount == 3 -> null
            cut && (whole || r.lineCount < 3) -> "$page: cut in line ${r.lineCount}: $t"
            // In the open hours the customer heading and the second line of a draft have never had a limit.
            r.lineCount > 3 && !(page == "open hours" && (t == forst || t.endsWith("Entwurf öffnen"))) -> "$page: ${r.lineCount} lines: $t"
            t in listOf("TEST Carport", names[0]) && r.lineCount > 1 -> "$page: short name on ${r.lineCount} lines: $t"
            else -> null
        }
    }

    /** „Projekt anlegen“ for offers and orders: beside the text for the customers in [beside], below it for the others. */
    private fun buttonProblems(beside: List<String>): List<String> {
        val all = texts()
        fun starting(s: String) = all.filter { it.second.layoutInput.text.text.startsWith(s) }.map { it.first }
        val rows = (all.filter { (_, r) -> r.layoutInput.text.text.let { it.startsWith("Angebot AN-${LocalDate.now().year}-") || it.startsWith("Auftrag vom 02.12.2026") } })
        val buttons = starting("Projekt anlegen")
        assertEquals("offers and orders", 8, rows.size)
        assertEquals("a button each", rows.size, buttons.size)
        return rows.sortedBy { it.first.positionInRoot.y }.zip(buttons.sortedBy { it.positionInRoot.y }).mapNotNull { (text, button) ->
            val row = text.first
            val expected = beside.any { text.second.layoutInput.text.text.endsWith(it) }
            val isBeside = button.positionInRoot.x >= row.positionInRoot.x + row.size.width
            val isBelow = button.positionInRoot.y >= row.bottom()
            if (if (expected) isBeside else isBelow) null else "button in the wrong place: ${text.second.layoutInput.text.text} ${row.positionInRoot} ${row.size}, button ${button.positionInRoot}"
        }
    }

    private fun picture(name: String) {
        if (System.getenv("LOOK_AUDIT") == "1") captureScreenRoboImage(File("build/look/namen/$name.png").apply { parentFile!!.mkdirs() }, RoborazziOptions())
    }

    /** Once: the tests of this class share one database. */
    private fun seed(): List<Long> = runBlocking {
        val there = app.database.customerDao().getAll().associate { it.name to it.id }
        if (names.all { it in there }) return@runBlocking names.map { there.getValue(it) }
        val ids = names.mapIndexed { i, n -> GuideSeed.addCustomer(app, Customer(customerNumber = "2000$i", name = n, street = "TEST-Weg", houseNumber = "1", postalCode = "12345", city = "TEST-Dorf")) }
        ids.forEach { id ->
            val offer = app.offerRepository.saveDraft(app.offerRepository.newDraft(id), listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Arbeitszeit", quantity = 4.0, unit = "Stunde", unitPriceNet = 45.0, taxRateType = TaxRateType.STANDARD)))
            app.offerRepository.finalize(offer)
            app.orderRepository.save(Order(customerId = id, orderDate = LocalDate.of(2026, 12, 2)), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Arbeitszeit", quantity = 4.0, unit = "Stunde", unitPriceNet = 45.0, taxRateType = TaxRateType.STANDARD)))
        }
        projects(app, ids, GuideSeed.draft(app, ids[3]))
        ids
    }

    private fun check(name: String, scale: Float, whole: Boolean, beside: List<String>) {
        RuntimeEnvironment.setFontScale(scale)
        seedBase(); seed(); startApp(); goTo("Zeiten & Projekte")
        compose.waitUntil(30_000) { listOf("Abgeschlossene Projekte", "Angebote ohne", "Aufträge ohne", "Laufende").all(::shown) }
        tap(compose.onNode(hasText("Abgeschlossene Projekte", substring = true)))
        compose.waitUntil(30_000) { shown("TEST Alt") }
        picture("${name}_projekte")
        val found = problems("projects", whole) + buttonProblems(beside)
        tap(compose.onAllNodes(hasText("Alle ansehen", substring = true))[0])
        compose.waitUntil(30_000) { shown("Rechnung erstellen") && shown("TEST Entwurf") }
        picture("${name}_offen")
        assertEquals(emptyList<String>(), found + problems("open hours", whole))
    }

    private fun history(name: String, scale: Float, whole: Boolean) {
        RuntimeEnvironment.setFontScale(scale)
        seedBase(); val ids = seed()
        compose.setContent { RechnungTheme { Column { ids.forEach { CustomerProjectsCard(it, {}) } } } }
        compose.waitUntil(30_000) { shown("TEST Alt") && shown("TEST Carport") }
        picture("${name}_kunde")
        assertEquals(emptyList<String>(), problems("customer", whole))
    }

    @Test fun phone100() = check("phone_100", 1f, whole = true, beside = names.take(2))
    @Test fun phone150() = check("phone_150", 1.5f, whole = false, beside = emptyList())
    @Test fun phone200() = check("phone_200", 2f, whole = false, beside = emptyList())
    @Config(qualifiers = LONG_TABLET) @Test fun tablet100() = check("tablet_100", 1f, whole = true, beside = names)
    @Config(qualifiers = LONG_TABLET) @Test fun tablet200() = check("tablet_200", 2f, whole = true, beside = names)
    @Test fun history100() = history("phone_100", 1f, whole = true)
    @Test fun history200() = history("phone_200", 2f, whole = false)
}
