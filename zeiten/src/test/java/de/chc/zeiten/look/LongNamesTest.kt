package de.chc.zeiten.look

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.KontorZeitenContract as C
import de.chc.zeiten.FakeKontor
import de.chc.zeiten.KontorStatus
import de.chc.zeiten.MainActivity
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LONG_PHONE = "w360dp-h6000dp-xhdpi" // so tall that the whole list is drawn and measured
private const val LONG_TABLET = "w1333dp-h4000dp-port-hdpi"

/**
 * Look finding 9 in the Zeiten app: long project and customer names take up to three lines instead of ending in „…“, short ones
 * stay on one. The same check for Kontor: `LongNamesTest` in :app. With LOOK_AUDIT=1 it writes pictures to build/look/namen/.
 * TEST data only.
 */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = LONG_PHONE)
class LongNamesTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private lateinit var kontor: FakeKontor

    @After fun reset() {
        KontorStatus.probe = KontorStatus::check
        if (::kontor.isInitialized) kontor.uninstall()
    }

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
        val rows = (all.filter { (_, r) -> r.layoutInput.text.text.let { it.startsWith("Angebot AN-2026-") || it.startsWith("Auftrag vom 02.12.2026") } })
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
        if (looking) captureScreenRoboImage(File("build/look/namen/$name.png").apply { parentFile!!.mkdirs() }, RoborazziOptions())
    }

    private fun check(name: String, whole: Boolean, beside: List<String>) {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val lines = listOf(C.Line(1, "TEST Arbeitszeit", "4", "Stunde", "45.00", "STANDARD", null))
        val offers = names.indices.map { C.Doc(it + 1L, "AN-2026-02$it", it + 1L, "${LocalDate.now()}", "OFFEN", validUntil = "${LocalDate.now().plusDays(30)}", lines = lines) }
        val orders = names.indices.map { C.Doc(it + 1L, "LS-$it", it + 1L, "2026-12-02", "BESTAETIGT", lines = lines) }
        kontor = FakeKontor(app) { m, arg ->
            fun docs(all: List<C.Doc>) = if (arg == null) C.bundle(C.docsJson(all)) else C.bundle(C.docJson(all.first { it.id.toString() == arg }).toString())
            when (m) {
                C.CUSTOMERS -> C.bundle(C.customersJson(names.mapIndexed { i, n -> C.Customer(i + 1L, "K-$i", n, "TEST-Dorf", "TEST-Weg", "1", "12345") }))
                C.OFFERS -> docs(offers)
                C.ORDERS -> docs(orders)
                C.INVOICES -> C.bundle(C.invoicesJson(listOf(C.Invoice(77, "", "DRAFT", "2026-12-01", 4))))
                C.PRODUCTS_HOURLY -> C.bundle("[]")
                else -> null
            }
        }.install()
        compose.activityRule.scenario.recreate()
        runBlocking { projects(app, names.indices.map { it + 1L }, draft = 77) }
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        de.chc.verbund.KontorConnection.retry() // the first read ran before the stand-in was there
        compose.waitUntil(30_000) { listOf("Abgeschlossene Projekte", "Angebote ohne", "Aufträge ohne", "Laufende").all(::shown) }
        compose.tapAnywhere("Abgeschlossene Projekte", part = true)
        compose.waitUntil(30_000) { shown("TEST Alt") }
        picture("${name}_projekte")
        val found = problems("projects", whole) + buttonProblems(beside)
        compose.tapAnywhere("Alle ansehen", part = true)
        compose.waitUntil(30_000) { shown("Rechnung erstellen") && shown("TEST Entwurf") }
        picture("${name}_offen")
        assertEquals(emptyList<String>(), found + problems("open hours", whole))
    }

    @Config(fontScale = 1f) @Test fun phone100() = check("phone_100", whole = true, beside = names.take(2))
    @Config(fontScale = 1.5f) @Test fun phone150() = check("phone_150", whole = false, beside = emptyList())
    @Config(fontScale = 2f) @Test fun phone200() = check("phone_200", whole = false, beside = emptyList())
    @Config(qualifiers = LONG_TABLET, fontScale = 1f) @Test fun tablet100() = check("tablet_100", whole = true, beside = names)
    @Config(qualifiers = LONG_TABLET, fontScale = 2f) @Test fun tablet200() = check("tablet_200", whole = true, beside = names)
}
