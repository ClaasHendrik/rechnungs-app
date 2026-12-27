package de.chc.rechnung.guide

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.LegalGate
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.RechnungAppRoot
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.domain.DefaultTemplates
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.seedFirewoodCategories
import de.chc.rechnung.ui.input.LocalShortcuts
import de.chc.rechnung.ui.input.Shortcut
import de.chc.rechnung.ui.input.ShortcutRegistry
import de.chc.rechnung.ui.legal.LegalTexts
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import java.io.File

/**
 * Screenshot harness for the Kurzanleitung / Handbuch / Testprotokoll images.
 *
 * Renders the real app shell (navigation rail + two panes, real Room DB and
 * DataStore through [RechnungApp]) without an Activity, drives it through the
 * steps of a test case with semantic actions and writes one PNG per step to
 * `build/guide-shots/`. The element the user must tap is marked with a red
 * ring and a numbered circle (number = step number).
 *
 * Only invented sample data is used (see [GuideSeed]).
 * Device: PEAQ PET 11080 = 2000 × 1200 px; the subclasses use the qualifier
 * `w1333dp-h800dp-land-hdpi` (1333 × 800 dp at 1.5×).
 */
abstract class GuideHarness {
    @get:Rule val compose = createMainThreadComposeRule()

    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    protected val shortcuts = ShortcutRegistry()
    private var resetKey by mutableIntStateOf(0)

    private val outDir: File = File(System.getProperty("shots.dir") ?: "build/guide-shots").also { it.mkdirs() }

    /** 741 (Z7): module UI is hidden unless a test covers that module. */
    protected open val zeitenModule: Boolean = false

    /** 745: „Belege & Ausgaben“ is switchable; on by default in tests so existing receipt tests keep their paths. */
    protected open val belegeModule: Boolean = true

    @Before
    fun initWorkManager() {
        de.chc.rechnung.Modules.zeiten = zeitenModule
        de.chc.rechnung.Modules.belege = belegeModule
        val config = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, config)
    }

    // ---------------------------------------------------------------- setup

    /** Seeds the base state (company, catalogs, prices, templates, customers) and optionally the consent. */
    protected fun seedBase(consent: Boolean = true) = runBlocking {
        GuideSeed.base(app)
        if (consent) app.settingsRepository.saveConsent(LegalTexts.VERSION)
    }

    /** Shows the whole app exactly as MainActivity does (consent gate, rail, panes). */
    protected fun startApp() {
        compose.setContent {
            key(resetKey) { AppShell() }
        }
        compose.waitForIdle()
        // 0.9.3: the shell draws nothing until the start page setting has loaded; wait for the navigation
        // so a test's first tap cannot land before (and be overridden by) the start-page navigation.
        runCatching {
            compose.waitUntil(UI_TIMEOUT_MS) {
                compose.onAllNodes(androidx.compose.ui.test.isSelectable()).fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.waitForIdle()
        // 743 (menu B): the landing page "Rechnungen" opens Verkauf → Rechnungen right after the first frame; wait for
        // it, so a first tap cannot be overtaken by that navigation.
        val landing = runBlocking { app.settingsRepository.settingsFlow.first().landingPage }
        if (landing == "INVOICES") runCatching {
            compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(hasContentDescription("Neue Rechnung")).fetchSemanticsNodes().isNotEmpty() }
        }
        compose.waitForIdle()
    }

    /** Throws the UI state away (like closing and reopening the app); the data stays. */
    protected fun restartApp() {
        resetKey++
        compose.waitForIdle()
    }

    /** Set while the app is shown; lets a test switch to keyboard mode like a tablet with a hardware keyboard. */
    private var inputModes: androidx.compose.ui.input.InputModeManager? = null

    /** As on the device after the first key press: buttons and switches can receive the focus (frame visible). */
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    protected fun keyboardMode() {
        compose.runOnUiThread { inputModes?.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard) }
        compose.waitForIdle()
    }

    /** Marketing shots: hide long help texts (see LocalScreenshotMode). */
    protected open val screenshotMode: Boolean = false

    /** Simulates the Android text-size setting (e.g. 1.3f = 130 %); null = device default. */
    protected open val fontScaleOverride: Float? = null

    @Composable
    private fun AppShell() {
        inputModes = androidx.compose.ui.platform.LocalInputModeManager.current
        val baseDensity = androidx.compose.ui.platform.LocalDensity.current
        val density = fontScaleOverride?.let { androidx.compose.ui.unit.Density(baseDensity.density, it) } ?: baseDensity
        CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides density) {
        RechnungTheme {
            CompositionLocalProvider(LocalShortcuts provides shortcuts, de.chc.rechnung.ui.components.LocalScreenshotMode provides screenshotMode) {
                LegalGate { RechnungAppRoot() }
            }
        }
        }
    }

    // ---------------------------------------------------------------- finding

    /**
     * 30 s, not 10 s (0.9.3): a cold test JVM drawing its first Compose screen under Robolectric can take
     * longer than 10 s when the machine is busy with other work. 760: 90 s, shared with all Compose tests
     * (see [de.chc.rechnung.UI_WAIT_MS]). A real hang still fails, just later.
     */
    protected val UI_TIMEOUT_MS = de.chc.rechnung.UI_WAIT_MS

    protected fun waitForText(text: String, substring: Boolean = false, timeoutMs: Long = UI_TIMEOUT_MS) = tellingWhatIsShown("text „$text“") {
        compose.waitUntil(timeoutMs) {
            compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    protected fun waitFor(matcher: SemanticsMatcher, timeoutMs: Long = UI_TIMEOUT_MS) = tellingWhatIsShown(matcher.description) {
        compose.waitUntil(timeoutMs) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    /** A wait that ran out fails with what the screen showed instead (771): a rare red run then names its cause itself. */
    private fun tellingWhatIsShown(wanted: String, wait: () -> Unit) {
        try { wait() } catch (e: ComposeTimeoutException) { throw AssertionError("not shown in time: $wanted\n${whatIsShown()}", e) }
    }

    /**
     * Every text on the screen, window by window, the picture's file, and what the app's other threads are doing (a
     * database call that hangs shows there). Never throws: it is only called when something else has already failed.
     */
    protected fun whatIsShown(): String = buildString {
        runCatching {
            compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEachIndexed { i, root ->
                val seen = mutableListOf<String>()
                fun walk(n: SemanticsNode) {
                    n.config.getOrNull(SemanticsProperties.Text)?.forEach { seen += it.text }
                    n.config.getOrNull(SemanticsProperties.EditableText)?.let { seen += "[${it.text}]" }
                    n.config.getOrNull(SemanticsProperties.ContentDescription)?.forEach { seen += "($it)" }
                    n.children.forEach(::walk)
                }
                walk(root)
                appendLine("window ${i + 1} shows: " + seen.joinToString(" | ").ifEmpty { "nothing" })
            }
        }.onFailure { appendLine("the texts could not be read: $it") }
        runCatching {
            val picture = File(outDir, "raw/failed-${this@GuideHarness.javaClass.simpleName}-${System.nanoTime()}.png").also { it.parentFile!!.mkdirs() }
            captureScreenRoboImage(picture, RoborazziOptions())
            appendLine("picture: ${picture.absolutePath}")
        }.onFailure { appendLine("no picture: $it") }
        for ((thread, stack) in Thread.getAllStackTraces()) {
            if (thread === Thread.currentThread() || stack.none { "androidx.room" in it.className || "de.chc" in it.className || "SQLite" in it.className }) continue
            appendLine("thread ${thread.name} (${thread.state}):")
            stack.take(30).forEach { appendLine("    at $it") }
        }
    }

    protected fun text(t: String, substring: Boolean = false): SemanticsNodeInteraction =
        first(hasText(t, substring = substring))

    /** An entry of the navigation rail on the left (Rechnungen, Kunden, Produkte, Vordrucke, Optionen). */
    protected fun rail(label: String): SemanticsNodeInteraction =
        first(hasText(label) and androidx.compose.ui.test.isSelectable())

    /**
     * 743 (menu B): opens a screen by its old main-menu name through the new five areas, so tests read the same as
     * before: Start · Verkauf · Kunden · Geld · Betrieb. "Optionen" = Betrieb → Firmendaten & Steuer (Einstellungen).
     */
    protected val SALES = "Rechnungen"
    protected fun goTo(dest: String) {
        // 745 (option C): a tab tap opens the area page itself; the second tap is harmless (active tab → its start page).
        fun area(a: String) { waitFor(hasText(a) and androidx.compose.ui.test.isSelectable()); tap(rail(a)); tap(rail(a)) }
        // 768: the sales tab is labelled „Rechnungen“ like its entry – an entry is never the (selectable) tab itself.
        fun entry(area: String, e: String) {
            area(area); waitForText(e)
            val node = first(hasText(e) and androidx.compose.ui.test.isSelectable().not())
            scrollTo(node); tap(node)
        }
        when (dest) {
            "Home", "Start" -> area("Start")
            "Kunden" -> area("Kunden")
            "Verkauf", "Rechnungen-Bereich" -> area(SALES) // 768: tab „Verkauf“ renamed „Rechnungen“
            "Geld" -> area(dest)
            "Mehr", "Betrieb" -> area("Mehr") // 762: bottom tab „Betrieb“ renamed „Mehr“
            "Rechnungen", "Angebote", "Wiederkehrende Rechnungen" -> entry(SALES, dest)
            "Aufträge" -> entry(SALES, "Aufträge & Lieferungen")
            "Zeiten & Projekte" -> entry(SALES, dest)
            "Artikel & Leistungen" -> entry("Mehr", dest)
            "Vordrucke" -> entry("Mehr", "Vordrucke & Texte")
            "Optionen", "Einstellungen" -> entry("Mehr", "Firmendaten & Steuer")
            "Darstellung", "Branchenpaket", "Datensicherung", "Testbereich", "Preistabellen & Merkmale", "Rechtliches & Lizenzen",
            "DATEV-Einstellungen", "Kontor am PC", "Nummernformate", "Kontakte exportieren / importieren",
            "Zusatzbereiche", "Umstieg auf Kontor", "Erste Schritte" -> entry("Mehr", dest)
            "Belege & Ausgaben", "Empfangene E-Rechnungen", "Export für Steuerberater", "Offene Posten" -> entry("Geld", dest)
            else -> error("goTo: unknown destination $dest")
        }
    }

    protected fun desc(d: String): SemanticsNodeInteraction = first(hasContentDescription(d))

    /**
     * An entry of the open „⋮“ menu. On a tablet the title bar holds the menu a second time; that one is never placed
     * (its window stays at 0,0) nor drawn, and a frame around its entry would mark an empty place.
     */
    protected fun menuEntry(label: String): SemanticsNodeInteraction {
        waitForText(label)
        val all = compose.onAllNodes(hasText(label) and hasClickAction())
        fun placed() = all.fetchSemanticsNodes().indexOfFirst { n ->
            val w = n.ownerView()?.rootView?.layoutParams as? android.view.WindowManager.LayoutParams
            w != null && (w.x != 0 || w.y != 0)
        }
        compose.waitUntil(UI_TIMEOUT_MS) { placed() >= 0 }
        return all[placed()]
    }

    /** A text field by its label, e.g. field("Name"). */
    protected fun field(label: String): SemanticsNodeInteraction =
        first(hasSetTextAction() and hasText(label))

    /**
     * Waits (up to [UI_TIMEOUT_MS]) for the node instead of failing at once: right after start a cold test
     * JVM may not have drawn the first screen yet (0.9.3, same flakiness as the 10 s waits).
     *
     * 771: every look asks for the nodes anew. A node collection of the test library keeps the answer of its first
     * look, so waiting on one and the same collection never found what came a moment later.
     */
    private fun first(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        waitFor(matcher)
        return compose.onAllNodes(matcher)[0]
    }

    // ---------------------------------------------------------------- acting

    protected fun tap(node: SemanticsNodeInteraction) { node.performClick(); compose.waitForIdle() }
    /**
     * 0.9.12: Robolectric occasionally reports "ActiveParent with no focused child" when focus moves between
     * fields of a long scrolling form (~1 in 4 runs of R095Begleitend). Settle once and retry, only for that case.
     */
    protected fun type(node: SemanticsNodeInteraction, value: String) {
        try { node.performTextInput(value) } catch (e: IllegalArgumentException) {
            if (e.message?.contains("ActiveParent") != true) throw e
            compose.waitForIdle(); node.performClick(); compose.waitForIdle(); node.performTextInput(value)
        }
        compose.waitForIdle()
    }
    /**
     * 741 (Z6): sets text through the field's SetText action – no click, so no focus request. For long scrolling
     * forms where Robolectric's focus bookkeeping throws "ActiveParent with no focused child" (R095Begleitend).
     */
    protected fun typeNoFocus(node: SemanticsNodeInteraction, value: String) {
        val current = node.fetchSemanticsNode().config
            .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText)?.text.orEmpty()
        node.performTextReplacement(current + value)
        compose.waitForIdle()
    }
    /**
     * 760: scrolls the first lazy list to the item matching [matcher], waiting until the list has loaded it. Right
     * after a screen opens the list can still be empty (data comes from a Flow), and performScrollToNode then fails
     * at once with "No node found … in scrollable container" (R081).
     */
    protected fun scrollToNode(matcher: SemanticsMatcher) {
        compose.waitUntil(UI_TIMEOUT_MS) {
            val lists = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())
            val n = lists.fetchSemanticsNodes().size
            (0 until n).any { i -> runCatching { lists[i].performScrollToNode(matcher) }.isSuccess }
        }
        compose.waitForIdle()
    }
    /** An action in the title bar: with its label on a tablet, only an icon (content description) on a phone. */
    private fun barAction(label: String) = (hasText(label) or hasContentDescription(label)) and hasClickAction()
    protected fun waitForBarAction(label: String) = waitFor(barAction(label))
    protected fun barActionNode(label: String): SemanticsNodeInteraction = compose.onAllNodes(barAction(label))[0]
    protected fun scrollTo(node: SemanticsNodeInteraction) = apply { runCatching { node.performScrollTo() }; compose.waitForIdle() }
    protected fun shortcut(s: Shortcut) { compose.runOnUiThread { shortcuts.dispatch(s) }; compose.waitForIdle() }

    // ---------------------------------------------------------------- shooting

    /**
     * Captures the whole screen (incl. dialogs and menus) as `<name>.png`.
     * [targets] get a red ring; the first one also gets the circle with [number].
     */
    /** 768: set by the phone twins of the older tablet-only walks – their pictures get the phone__ prefix. */
    protected open val phonePrefix: Boolean = false

    protected fun shot(name0: String, number: Int? = null, vararg targets: SemanticsNodeInteraction) {
        val name = if (phonePrefix && !name0.startsWith("phone__")) "phone__$name0" else name0
        compose.waitForIdle()
        Thread.sleep(50)
        compose.waitForIdle()
        val rects = targets.map { it.fetchSemanticsNode().screenRect() }
        val raw = File(outDir, "raw/$name.png").also { it.parentFile!!.mkdirs() }
        // 760: a rare CalledFromWrongThreadException came out of the capture (Style* walks, Round730) and passed on
        // rerun. Print the whole stack so the cause can be found, settle once and capture again.
        try { captureScreenRoboImage(raw, RoborazziOptions()) } catch (e: RuntimeException) {
            if (e.javaClass.simpleName != "CalledFromWrongThreadException") throw e
            System.err.println("shot($name): CalledFromWrongThreadException, settling and capturing again"); e.printStackTrace()
            compose.waitForIdle(); Thread.sleep(200); compose.waitForIdle()
            captureScreenRoboImage(raw, RoborazziOptions())
        }
        val bmp = BitmapFactory.decodeFile(raw.absolutePath).copy(Bitmap.Config.ARGB_8888, true)
        if (rects.isNotEmpty()) Markers.draw(bmp, union(rects), number)
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shotLog += name
    }

    private fun union(rects: List<Rect>): Rect = rects.reduce { a, b ->
        Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
    }

    /**
     * Where the node appears in the Roborazzi screen capture. Robolectric reports every window
     * at (0,0), while the capture places dialogs centred and popups (menus) at their
     * LayoutParams x/y — so the window offset is taken from the window's LayoutParams.
     */
    private fun SemanticsNode.screenRect(): Rect {
        val p = positionInWindow
        var dx = 0f
        var dy = 0f
        val root = ownerView()?.rootView
        val lp = root?.layoutParams as? android.view.WindowManager.LayoutParams
        if (root != null && lp != null && lp.type != android.view.WindowManager.LayoutParams.TYPE_BASE_APPLICATION) {
            val screen = compose.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().maxBy { it.size.width * it.size.height }.size
            val g = lp.gravity
            val centred = (g and android.view.Gravity.HORIZONTAL_GRAVITY_MASK) == android.view.Gravity.CENTER_HORIZONTAL &&
                (g and android.view.Gravity.VERTICAL_GRAVITY_MASK) == android.view.Gravity.CENTER_VERTICAL
            if (centred) {
                // Dialog: drawn centred on the screen.
                dx = (screen.width - root.width) / 2f
                dy = (screen.height - root.height) / 2f
            } else {
                // Popup (menus): Robolectric's positionInWindow already subtracts the window
                // location once too often; add it back, then add the window position.
                val loc = IntArray(2).also { root.getLocationOnScreen(it) }
                dx = (loc[0] + lp.x).toFloat()
                dy = (loc[1] + lp.y).toFloat()
            }
        }
        return Rect(p.x + dx, p.y + dy, p.x + dx + size.width, p.y + dy + size.height)
    }

    /** The AndroidComposeView that hosts this node (internal API, reached by reflection). */
    private fun SemanticsNode.ownerView(): android.view.View? = runCatching {
        val layoutNode = javaClass.getMethod("getLayoutNode\$ui_release").invoke(this)!!
        layoutNode.javaClass.getMethod("getOwner\$ui_release").invoke(layoutNode) as android.view.View
    }.getOrNull()

    companion object {
        val shotLog = mutableListOf<String>()
    }
}

/** Red ring + numbered circle, burned into the PNG. */
object Markers {
    private const val RED = 0xFFD32F2F.toInt()

    fun draw(bmp: Bitmap, r: Rect, number: Int?) {
        val c = Canvas(bmp)
        val scale = bmp.width / 1333f      // 1.0 at mdpi, 1.5 at hdpi
        val pad = 8f * scale
        val ring = RectF(r.left - pad, r.top - pad, r.right + pad, r.bottom + pad)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f * scale; color = RED }
        c.drawRoundRect(ring, 14f * scale, 14f * scale, stroke)
        if (number == null) return
        val radius = 20f * scale
        // Large targets (fields, wide buttons): circle on the top-left corner of the ring.
        // Small targets (icons, rail entries): circle outside, right of the ring (else left), so it hides nothing.
        val small = r.width < 260f * scale || r.height < 40f * scale
        val gap = radius + 6f * scale
        var cx = ring.left
        var cy = ring.top
        if (small) {
            cy = ring.centerY()
            cx = when {
                ring.right + gap + radius < bmp.width -> ring.right + gap
                ring.left - gap - radius > 0 -> ring.left - gap
                else -> ring.left
            }
        }
        cx = cx.coerceIn(radius + 4, bmp.width - radius - 4)
        cy = cy.coerceIn(radius + 4, bmp.height - radius - 4)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RED }
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f * scale }
        c.drawCircle(cx, cy, radius, fill)
        c.drawCircle(cx, cy, radius, outline)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 24f * scale; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        c.drawText(number.toString(), cx, cy - (txt.descent() + txt.ascent()) / 2, txt)
    }
}

/** Invented sample data only — never the friend's real data. */
object GuideSeed {
    val COMPANY = BusinessSettings(
        // The guide/marketing shots start on the Rechnungen list (pre-0.7.2 behaviour); Home has its own test.
        landingPage = "INVOICES",
        businessName = "Brennholz Mustermann",
        ownerName = "Max Mustermann",
        street = "Waldweg",
        houseNumber = "1",
        postalCode = "29999",
        city = "Musterdorf",
        email = "info@brennholz-mustermann.example",
        phone = "0123 4567890",
        phoneLabel = "Tel./WhatsApp",
        taxNumber = "12/345/67890",
        iban = "DE02 1203 0000 0000 2020 51",
        bic = "BYLADEM1001",
        bankName = "Musterbank",
        isKleinunternehmer = true
    )

    val CUSTOMERS = listOf(
        Customer(customerNumber = "10001", name = "Gasthof Zur Linde GmbH", street = "Dorfstraße", houseNumber = "12", postalCode = "29998", city = "Beispielstadt", phone = "+49 123 111222"),
        Customer(customerNumber = "10002", name = "Familie Schneider", street = "Am Bach", houseNumber = "3", postalCode = "29999", city = "Musterdorf"),
        Customer(customerNumber = "10003", name = "Anna Krüger", street = "Lindenweg", houseNumber = "8", postalCode = "29999", city = "Musterdorf"),
        Customer(customerNumber = "10004", name = "Peter Wagner", street = "Bergstraße", houseNumber = "21", postalCode = "29998", city = "Beispielstadt"),
        Customer(customerNumber = "10005", name = "Hofgut Ellerbrook GbR", street = "Ellerbrook", houseNumber = "1", postalCode = "29997", city = "Waldhausen"),
        Customer(customerNumber = "10006", name = "Sabine Hoffmann", street = "Kirchgasse", houseNumber = "5", postalCode = "29997", city = "Waldhausen")
    )

    /** Created by hand in T03 (gets the next free number 10007); seeded directly for the later cases. */
    val TEST_MARIA = Customer(customerNumber = "10007", name = "TEST Maria Beispiel", street = "Hauptstraße", houseNumber = "1", postalCode = "67471", city = "Elmstein", phone = "+49 123 456789")

    /** Net price per Ster: wood → (quality index → pickup, delivery). */
    private val PRICES = mapOf(
        "Buche" to listOf(110.0 to 125.0, 90.0 to 105.0, 75.0 to 90.0),
        "Eiche" to listOf(105.0 to 120.0, 85.0 to 100.0, 70.0 to 85.0),
        "Birke" to listOf(115.0 to 130.0, 95.0 to 110.0, 80.0 to 95.0),
        "Esche" to listOf(108.0 to 123.0, 88.0 to 103.0, 73.0 to 88.0),
        "Fichte/Kiefer" to listOf(85.0 to 100.0, 70.0 to 85.0, 60.0 to 75.0)
    )

    suspend fun base(app: RechnungApp) {
        // Never load the first user's real customer list into screenshots or tests.
        app.settingsRepository.markOnce("presetCustomersLoaded_v1")
        // These shots still use the pre-0.7.1 Lieferart axis; skip the one-time Lieferzonen conversion.
        app.settingsRepository.markOnce(de.chc.rechnung.domain.Lieferzonen.FLAG)
        app.settingsRepository.save(COMPANY)
        val db = app.database
        seedFirewoodCategories(db, withDeliveryOption = true)
        de.chc.rechnung.domain.UnitSeeds.ensureSeeded(db)
        val group = de.chc.rechnung.domain.PriceMatrixGroups.ensureBrennholz(db)!!
        PriceMatrix.sync(db, group)
        val axes = PriceMatrix.axesFor(db, group)!!
        for (p in db.productDao().observeAll().first()) {
            val key = PriceMatrix.keyOf(p, axes) ?: continue
            val wood = axes.axes[0].options.first { it.id == key.optionIds[0] }.label
            val qi = axes.axes[1].options.indexOfFirst { it.id == key.optionIds[1] }
            val pickup = axes.axes[2].options.first().id == key.optionIds[2]
            val pair = PRICES[wood]?.getOrNull(qi) ?: continue
            db.productDao().upsert(p.copy(defaultUnitPriceNet = if (pickup) pair.first else pair.second))
        }
        DefaultTemplates.ensure(app)
        CUSTOMERS.forEach { db.customerDao().upsert(it) }
    }

    suspend fun addCustomer(app: RechnungApp, c: Customer): Long = app.database.customerDao().upsert(c)

    /** Draft for [customerId]: [qty] Ster Buche ofenfertig, Abholung. */
    suspend fun draft(app: RechnungApp, customerId: Long, qty: Double = 2.0): Long {
        val db = app.database
        val product = db.productDao().observeAll().first().first { it.name.startsWith("Buche · ofenfertig") && it.name.endsWith("Abholung") }
        val template = db.invoiceTemplateDao().getDefault() ?: db.invoiceTemplateDao().observeAll().first().first()
        val invoice = Invoice(customerId = customerId, templateId = template.id, kleinunternehmerAtIssue = true)
        val line = InvoiceLineItem(
            invoiceId = 0, position = 0, description = product.name, quantity = qty, unit = product.unit,
            unitPriceNet = product.defaultUnitPriceNet, taxRateType = product.defaultTaxRate,
            attributeValuesJson = product.attributeValuesJson, sourceProductId = product.id
        )
        return app.invoiceRepository.saveDraft(invoice, listOf(line))
    }
}
