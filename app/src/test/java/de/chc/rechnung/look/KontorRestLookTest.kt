package de.chc.rechnung.look

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.CrashReport
import de.chc.rechnung.CrashReportDialog
import de.chc.rechnung.IncomingFiles
import de.chc.rechnung.RechnungAppRoot
import de.chc.rechnung.ausgang.OutgoingCard
import de.chc.rechnung.ausgang.OutgoingReview
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.bank.BankLinesReview
import de.chc.rechnung.belege.bank.BankStatementImport
import de.chc.rechnung.belege.ui.BelegeScreen
import de.chc.rechnung.belege.ui.ExpenseEditorScreen
import de.chc.rechnung.belege.ui.StatementEditorScreen
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.eingang.Eingang
import de.chc.rechnung.eingang.ui.EingangAuswahl
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.onboarding.ui.EinrichtungScreen
import de.chc.rechnung.onboarding.ui.ErsteSchritteScreen
import de.chc.rechnung.onboarding.ui.ErsterStartFlow
import de.chc.rechnung.onboarding.ui.RundgangScreen
import de.chc.rechnung.onboarding.ui.TrainingScreen
import de.chc.rechnung.pakete.ui.PaketEinrichtungScreen
import de.chc.rechnung.pakete.ui.PaketWahlScreen
import de.chc.rechnung.ui.input.LocalShortcuts
import de.chc.rechnung.ui.legal.LegalTexts
import de.chc.rechnung.ui.screens.*
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.umstieg.TabellenImport
import de.chc.rechnung.umstieg.ui.TabellenImportScreen
import de.chc.rechnung.umstieg.ui.TabellenImportTestHook
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.OpenHoursScreen
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.ProjectScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import de.chc.rechnung.zeiten.ui.ZeitenScreen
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

private const val LONG = "TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR"
private const val PHONE = "w360dp-h740dp-xhdpi"
private const val PHONE_DARK = "w360dp-h740dp-night-xhdpi"
private const val PAGE = "w360dp-h3200dp-xhdpi"
private const val PAGE_DARK = "w360dp-h3200dp-night-xhdpi"
private const val TABLET = "w1333dp-h800dp-land-hdpi"
private const val TABLET_DARK = "w1333dp-h800dp-land-night-hdpi"

/**
 * Look and accessibility check of the Kontor screens and dialogs that [KontorDailyLook] does not visit. A measuring
 * walk, not a regression test: it only runs with LOOK_AUDIT=1 and fails on one finding only, a new
 * button narrower than its longest word ([BrokenButtons]). Each screen is shown on its
 * own, without the navigation bar around it, so on the tablet it is a little wider than in the app. A step that cannot
 * be reached is written down as WALK. Output: build/look/rest_<config>/. LOOK_ONLY=<text>,<text> visits only matching screens.
 *
 * LOOK_AUDIT=1 ./gradlew testGeneralDebugUnitTest --rerun --tests 'de.chc.rechnung.look.Rest*'
 */
abstract class KontorRestLook(private val cfg: String, private val fontScale: Float) : GuideHarness() {
    override val zeitenModule = true

    private val outDir: File
        get() = File(System.getProperty("shots.dir") ?: "build/guide-shots").resolveSibling("look/rest_$cfg").also { it.mkdirs() }

    @Before fun prepare() {
        assumeTrue("measuring walk, set LOOK_AUDIT=1", System.getenv("LOOK_AUDIT") == "1")
        RuntimeEnvironment.setFontScale(fontScale)
    }

    // ---------------------------------------------------------------- walking

    private var shown by mutableStateOf<Pair<Int, @Composable () -> Unit>>(0 to {})
    private var started = false

    private fun screen(name: String, content: @Composable () -> Unit, steps: () -> Unit = {}) {
        if (System.getenv("LOOK_ONLY")?.let { only -> only.split(",").none { it in name } } == true) return
        var problem: String? = null
        for (attempt in 1..2) {
            problem = runCatching { show(content); steps(); settle() }.exceptionOrNull()
                ?.let { "${it.javaClass.simpleName}: ${it.message?.lineSequence()?.firstOrNull()?.take(200)}" } ?: break
        }
        runCatching { measure(name, problem) }.onFailure {
            File(outDir, "$name.tsv").writeText("$name\tWALK\t${problem ?: ""} / ${it.javaClass.simpleName} ${it.message?.take(120)}\t\t0\t0\t0\t0\n")
        }
    }

    private fun show(content: @Composable () -> Unit) {
        compose.runOnUiThread { shown = shown.first + 1 to content }
        if (!started) {
            started = true
            compose.setContent {
                RechnungTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { key(shown.first) { shown.second() } } }
            }
        }
        settle()
    }

    /** Lists and forms fill from database flows. */
    private fun settle() { repeat(3) { compose.waitForIdle(); Thread.sleep(120) }; compose.waitForIdle() }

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
        val lines = LookAudit.audit(top, unmerged.last(), compose.density.density, bmp, offX, offY).map { it.tsv(name) }.toMutableList()
        if (problem != null) lines.add(0, "$name\tWALK\t$problem\t\t0\t0\t0\t0")
        lines.add("$name\tSEEN\t${merged.size} window(s), ${bmp.width}x${bmp.height}\t\t0\t0\t0\t0")
        val narrow = BrokenButtons.below(unmerged.last())
        narrow.forEach { lines += "$name\tBUTTON\t$it\tnarrower than its longest word\t0\t0\t0\t0" }
        broken += BrokenButtons.unknown(cfg, name, narrow)
        File(outDir, "$name.tsv").writeText(lines.joinToString("\n", postfix = "\n"))
    }

    private fun named(label: String, part: Boolean = false) = hasText(label, substring = part) or hasContentDescription(label, substring = part)

    /** Taps [label] (text or screen-reader name), also below the fold; the last match, so a dialog wins over the page. */
    private fun press(label: String, part: Boolean = false, last: Boolean = true) {
        val button: SemanticsMatcher = named(label, part) and hasClickAction()
        val end = System.currentTimeMillis() + 6_000
        while (true) {
            compose.waitForIdle()
            val hits = compose.onAllNodes(button)
            val n = hits.fetchSemanticsNodes().size
            if (n > 0) {
                val node = hits[if (last) n - 1 else 0]
                runCatching { node.performScrollTo() }
                node.performSemanticsAction(SemanticsActions.OnClick)
                break
            }
            val lists = compose.onAllNodes(hasScrollToNodeAction())
            for (i in 0 until lists.fetchSemanticsNodes().size) if (runCatching { lists[i].performScrollToNode(button) }.isSuccess) break
            check(System.currentTimeMillis() < end) { "not found: $label" }
            Thread.sleep(100)
        }
        settle()
    }

    private fun fill(label: String, value: String, emptyOnly: Boolean = false) {
        // [emptyOnly]: a new line is filled in, not an old one overwritten.
        val field = hasSetTextAction() and hasText(label, substring = true)
        val empty = field and SemanticsMatcher("empty") { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.EditableText) { androidx.compose.ui.text.AnnotatedString("") }.isEmpty() }
        val m = if (emptyOnly) empty else field
        val end = System.currentTimeMillis() + 6_000
        while (compose.onAllNodes(m).fetchSemanticsNodes().isEmpty() && System.currentTimeMillis() < end) {
            val lists = compose.onAllNodes(hasScrollToNodeAction())
            for (i in 0 until lists.fetchSemanticsNodes().size) if (runCatching { lists[i].performScrollToNode(m) }.isSuccess) break
            compose.waitForIdle(); Thread.sleep(100)
        }
        compose.onAllNodes(m)[0].performTextReplacement(value)
        settle()
    }

    /** The step must have opened a second window. */
    private fun dialog() = check(compose.onAllNodes(isRoot()).fetchSemanticsNodes().size > 1) { "no dialog opened" }

    // ---------------------------------------------------------------- data (TEST names only)

    private var customer = 0L; private var done = 0L; private var draft = 0L; private var stated = 0L; private var plan = 0L
    private var offerDraft = 0L; private var offerDone = 0L; private var offerPaid = 0L; private var order = 0L; private var orderFixed = 0L
    private var old = 0L; private var received = 0L; private var receipt = 0L; private var receiptSent = 0L; private var statement = 0L
    private var project = 0L; private var entry = 0L; private var product = 0L; private var template = 0L

    private fun seed() {
        seedBase()
        runBlocking {
            val db = app.database
            val today = LocalDate.now()
            db.customerDao().observeAll().first().forEach { db.customerDao().upsert(it.copy(name = "TEST " + it.name)) }
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME", businessName = "TEST Brennholz Mustermann"))
            customer = GuideSeed.addCustomer(app, Customer(customerNumber = "10008", name = LONG, street = "TEST Friedrich-Wilhelm-Raiffeisen-Straße",
                houseNumber = "112a", postalCode = "02943", city = "Weißwasser/Oberlausitz", phone = "+49 123 456789", email = "test@example.invalid"))
            suspend fun finished(qty: Double, date: LocalDate): Long {
                val id = GuideSeed.draft(app, customer, qty)
                val d = app.invoiceRepository.getInvoiceWithLineItems(id)!!
                app.invoiceRepository.saveDraft(d.invoice.copy(invoiceDate = date, performanceDate = date, firstDueDate = date.plusDays(14)), d.lineItems.map { it.copy(id = 0) })
                app.invoiceRepository.finalize(id, date)
                return id
            }
            done = finished(125.0, today.minusDays(40))
            stated = finished(2.0, today.minusDays(3))
            draft = GuideSeed.draft(app, customer, 12.0)
            plan = RecurringInvoices.createFromInvoice(app, draft, "TEST Brennholz-Abonnement Winterhalbjahr", RecurringInterval.MONTHLY,
                today.withDayOfMonth(1).minusMonths(2), 0b111111111111, null)
            template = db.invoiceTemplateDao().observeAll().first().first().id
            old = db.invoiceDao().upsert(Invoice(customerId = customer, templateId = template, invoiceNumber = "TEST-ALT-2025-0117", invoiceDate = today.minusYears(1),
                status = InvoiceStatus.FINALIZED, kleinunternehmerAtIssue = true, isImported = true, importedGrossTotal = 12600.0))
            product = db.productDao().observeAll().first().first().id
            val hour = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Holzspalten vor Ort", unit = "Stunde", defaultUnitPriceNet = 55.0, catalogGroup = "Arbeitszeit")))!!
            fun line() = OfferLineItem(offerId = 0, position = 0, description = "TEST Holzspalten vor Ort", quantity = 12.0, unit = "Stunde", unitPriceNet = 55.0,
                taxRateType = TaxRateType.STANDARD, sourceProductId = hour.id)
            offerDraft = app.offerRepository.saveDraft(app.offerRepository.newDraft(customer), listOf(line()))
            offerDone = app.offerRepository.saveDraft(app.offerRepository.newDraft(customer), listOf(line())).also { app.offerRepository.finalize(it) }
            suspend fun newOrder(fixed: Boolean): Long {
                val id = db.orderDao().upsert(Order(customerId = customer))
                db.orderLineItemDao().upsertAll(listOf(OrderLineItem(orderId = id, position = 0, description = "TEST Buche ofenfertig, Lieferung", quantity = 8.0,
                    unit = "Ster", unitPriceNet = 125.0, taxRateType = TaxRateType.STANDARD)))
                if (fixed) db.orderDao().getById(id)?.let { db.orderDao().upsert(it.copy(bestaetigtAt = today)) }
                return id
            }
            order = newOrder(false); orderFixed = newOrder(true)
            received = db.receivedInvoiceDao().upsert(ReceivedInvoice(storedName = "TEST.xml", originalName = "TEST-Rechnung-Forstmaschinen-2026.xml", receivedAt = 0L,
                sellerName = "TEST Forstmaschinen Oberlausitz GmbH", number = "TEST-2026-4711", issueDate = today.minusDays(5), dueDate = today.plusDays(9),
                grandTotal = 1416.5, currency = "EUR", syntax = "UBL", sourceKind = "XML"))
            receipt = db.expenseDao().upsert(Expense(date = today.minusDays(2), supplier = "TEST Tankstelle Oberlausitz", gross = 80.5, category = "FUEL"))
            receiptSent = db.expenseDao().upsert(Expense(date = today.minusDays(30), supplier = "TEST Baumarkt", gross = 35.0, exportedAt = 5L))
            statement = db.bankStatementDao().upsert(BankStatement(year = today.year, month = 11, fileName = "TEST.pdf"))
            fun booking(amount: Double, who: String, key: String) = BankLine(bookingDate = today, amount = amount, counterparty = who, reference = "TEST Verwendungszweck Brennholz", dedupeKey = key, source = "CAMT")
            db.bankLineDao().insert(booking(220.0, LONG, "TEST-1")); db.bankLineDao().insert(booking(35.0, "TEST Unbekannt", "TEST-2"))
            db.bankLineDao().insert(booking(-80.5, "TEST Tankstelle Oberlausitz", "TEST-3")); db.bankLineDao().insert(booking(-1400.0, "TEST Forstmaschinen Oberlausitz GmbH", "TEST-4"))
            project = Zeiten.saveProject(app, Project(name = "TEST Hecke schneiden und Holz spalten, Weißwasser", customerId = customer))
            Zeiten.saveEntries(app, TimeEntry(projectId = project, date = today, startMinute = 450, endMinute = 960, breakMinutes = 30, minutes = 480, productId = hour.id,
                activity = hour.name, hourlyRateNet = 55.0, billable = true, description = "TEST Holz gespalten und gestapelt"), listOf("TEST Mitarbeiter Klaus"))
            // An offer whose hours are already billed: turning it into an invoice or an order asks first.
            offerPaid = app.offerRepository.saveDraft(app.offerRepository.newDraft(customer), listOf(line())).also { app.offerRepository.finalize(it) }
            val billed = Zeiten.projectFromOffer(app, offerPaid)
            db.timeEntryDao().upsert(TimeEntry(projectId = billed, date = today, minutes = 120, hourlyRateNet = 55.0))
            Zeiten.createInvoice(app, billed, Zeiten.InvoiceMode.GROUPED)
            entry = db.timeEntryDao().getAll().first { it.projectId == project }.id
        }
        app.filesDir.resolve("received").apply { mkdirs() }.resolve("TEST.xml").writeText(EINVOICE)
    }

    private fun file(name: String, text: String) = File(app.cacheDir, name).apply { writeText(text) }

    // ---------------------------------------------------------------- the screens

    @Test fun walk() {
        // Empty states first: nothing but the consent is stored.
        runBlocking { app.settingsRepository.saveConsent(LegalTexts.VERSION) }
        val invoices: @Composable () -> Unit = { InvoicesScreen(onBack = {}, onOpenInvoice = {}, onOpenPreview = {}, onOpenImported = {}, onImport = {}, onOpenBackup = {}, onOpenRecurring = {}) }
        screen("a01_leer_rechnungen", invoices)
        screen("a02_leer_kunden", { CustomersScreen(onOpenCustomer = {}, onOpenHistory = {}) })
        screen("a03_leer_angebote", { OffersScreen(onBack = {}, onOpenOffer = {}) })
        screen("a04_leer_auftraege", { OrdersScreen(onBack = {}, onOpenOrder = {}) })
        screen("a05_leer_offene_posten", { OffenePostenScreen(onBack = {}, onOpenInvoice = {}) })
        screen("a06_leer_artikel", { ProductsScreen(onOpenProduct = {}, onOpenCategories = {}, onOpenBasisdaten = {}, onBack = {}) })
        screen("a07_leer_wiederkehrend", { RecurringListScreen(onBack = {}, onOpenPlan = {}, onOpenDraft = {}) })
        screen("a08_leer_e_rechnungen", { ReceivedInvoicesScreen(onBack = {}, onOpen = {}) })
        screen("a09_leer_belege", { BelegeScreen(onBack = {}, onOpenExpense = {}, onOpenStatement = {}) })
        screen("a10_leer_zeiten", { ZeitenScreen(onBack = {}, onOpenProject = {}, onNewProject = {}, onNewEntry = {}) })
        screen("a11_leer_kategorien", { CategoriesScreen(onBack = {}) })
        screen("a12_leer_firmendaten", { SettingsScreen(onBack = {}) })
        screen("a13_leer_rechnung_neu", { InvoiceEditorScreen(invoiceId = 0L, onDone = {}, onPreview = {}) })

        // First start
        screen("b01_zustimmung", { ConsentScreen(onAccepted = {}) })
        screen("b02_dialog_nutzungsbedingungen", { ConsentScreen(onAccepted = {}) }) { press("Nutzungsbedingungen lesen"); dialog() }
        screen("b03_willkommen", { ErsterStartFlow(onFinished = {}) })
        screen("b04_paket_waehlen", { PaketWahlScreen(onBack = {}, onChoose = {}, onSkip = {}) })
        val packet: @Composable () -> Unit = { PaketEinrichtungScreen("de.coors.kontor.paket.brennholz", onBack = {}, onDone = {}) }
        screen("b05_paket_brennholz", packet)
        screen("b06_paket_handwerk", { PaketEinrichtungScreen("de.coors.kontor.paket.handwerk", onBack = {}, onDone = {}) })
        screen("b07_rundgang", { RundgangScreen(onBack = {}, onOpen = {}) })
        screen("b08_ueben", { TrainingScreen(onBack = {}, onOpen = {}, onNext = {}) })
        screen("b09_einrichtung", { EinrichtungScreen(onBack = {}, onOpen = {}, onDone = {}) })
        screen("b10_erste_schritte", { ErsteSchritteScreen(onBack = {}, onOpen = {}) })

        seed()

        // Invoice: dialogs of the daily work
        val editor: @Composable () -> Unit = { InvoiceEditorScreen(invoiceId = draft, onDone = {}, onPreview = {}) }
        screen("c01_dialog_abschliessen", editor) { press("Rechnung abschließen (Nummer vergeben)"); dialog() }
        screen("c02_dialog_artikel_waehlen", editor) { press("Katalog", part = true); dialog() }
        screen("c03_dialog_als_artikel", editor) { press("Frei"); fill("Beschreibung", "TEST Anfahrt Weißwasser", emptyOnly = true); press("Als Artikel speichern"); dialog() }
        screen("c04_dialog_neuer_kunde", editor) { newCustomer() }
        val preview: @Composable () -> Unit = { InvoicePreviewScreen(invoiceId = done, onBack = {}, onOpenDetails = {}) }
        screen("c05_menue_rechnung", preview) { press("Weitere Aktionen") }
        screen("c06_dialog_e_mail", preview) { press("Weitere Aktionen"); press("E-Mail", part = true); dialog() }
        screen("c07_wiederkehrend_einrichten", preview) { press("Weitere Aktionen"); press("iederkehrend", part = true) }
        screen("c08_dialog_erinnerung", preview) { press("erstellen …", part = true); dialog() }
        screen("c09_dialog_zahlung_waehlen", { home() }) { press("Zahlung erfassen", part = true); dialog() }
        screen("c10_dialog_zahlung_zu_hoch", preview) { press("Zahlung erfassen", part = true); dialog(); fill("Betrag (€)", "99999"); press("Speichern") }
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(advanceInvoices = true)) }
        screen("c11_dialog_betrag_aus_angebot", editor) { press("Abschlagsrechnung"); press("Betrag aus Angebot berechnen …"); dialog() }
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(advanceInvoices = false)) }

        // Offer
        val offer: @Composable () -> Unit = { OfferEditorScreen(offerId = offerDraft, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) }
        screen("d01_dialog_angebot_abschliessen", offer) { press("Angebot abschließen"); dialog() }
        screen("d02_dialog_angebot_loeschen", offer) { press("Angebot löschen"); dialog() }
        screen("d03_dialog_angebot_artikel", offer) { press("Katalog", part = true); dialog() }
        val offerFixed: @Composable () -> Unit = { OfferEditorScreen(offerId = offerDone, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) }
        screen("d04_angebot_fertig", offerFixed)
        val offerBilled: @Composable () -> Unit = { OfferEditorScreen(offerId = offerPaid, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) }
        screen("d05_dialog_angebot_rechnung", offerBilled) { press("In Rechnung umwandeln"); dialog() }
        screen("d06_dialog_angebot_auftrag", offerBilled) { press("In Auftrag umwandeln"); dialog() }

        // Order
        val orderOpen: @Composable () -> Unit = { OrderEditorScreen(orderId = order, onDone = {}) }
        screen("e01_dialog_auftrag_festschreiben", orderOpen) { toggle("Bestätigt (festschreiben)"); dialog() }
        screen("e02_dialog_auftrag_loeschen", orderOpen) { press("Auftrag löschen"); dialog() }
        screen("e03_auftrag_fest", { OrderEditorScreen(orderId = orderFixed, onDone = {}) })
        screen("e04_dialog_auftrag_kopieren", { OrderEditorScreen(orderId = orderFixed, onDone = {}) }) { press("tornieren", part = true); dialog() }
        screen("e05_dialog_auftrag_unterwegs", orderOpen) { toggle("Unterwegs"); dialog() }

        // Customer
        val person: @Composable () -> Unit = { CustomerEditorScreen(customerId = customer, onDone = {}) }
        screen("f01_historie", { CustomerHistoryScreen(customerId = customer, onBack = {}, onOpenInvoice = {}) })
        screen("f02_dialog_kunde_loeschen", person) { press("Kunde löschen"); dialog() }
        screen("f03_dialog_kontaktdaten_loeschen", person) { press("Kontaktdaten löschen", part = true); dialog() }
        screen("f04_kunde_unvollstaendig", { CustomerEditorScreen(customerId = 0L, onDone = {}) }) { press("Speichern", part = true) }

        // Recurring and old invoices
        screen("g01_wiederkehrend_liste", { RecurringListScreen(onBack = {}, onOpenPlan = {}, onOpenDraft = {}) })
        screen("g02_dialog_alle_abschliessen", { RecurringListScreen(onBack = {}, onOpenPlan = {}, onOpenDraft = {}) }) { press("abschließen", part = true); dialog() }
        screen("g03_wiederkehrend_bearbeiten", { RecurringEditScreen(planId = plan, onBack = {}) })
        screen("g04_dialog_wiederkehrend_loeschen", { RecurringEditScreen(planId = plan, onBack = {}) }) { press("Löschen"); dialog() }
        screen("g05_alte_rechnung_neu", { ImportInvoiceScreen(presetCustomerId = 0L, onDone = {}) })
        screen("g06_alte_rechnung", { ImportedInvoiceScreen(invoiceId = old, onBack = {}) })
        screen("g07_dialog_alte_rechnung_loeschen", { ImportedInvoiceScreen(invoiceId = old, onBack = {}) }) { press("Import löschen"); dialog() }

        // Money: received e-invoices, receipts, bank
        screen("h01_e_rechnungen", { ReceivedInvoicesScreen(onBack = {}, onOpen = {}) })
        screen("h02_e_rechnung", { ReceivedInvoiceScreen(id = received, onBack = {}) })
        screen("h03_dialog_e_rechnung_loeschen", { ReceivedInvoiceScreen(id = received, onBack = {}) }) { press("Löschen"); dialog() }
        screen("h04_belege", { BelegeScreen(onBack = {}, onOpenExpense = {}, onOpenStatement = {}) })
        screen("h05_kontoauszuege", { BelegeScreen(onBack = {}, onOpenExpense = {}, onOpenStatement = {}, initialTab = 1) })
        screen("h06_beleg", { ExpenseEditorScreen(id = receipt, onDone = {}) })
        screen("h07_dialog_beleg_loeschen", { ExpenseEditorScreen(id = receipt, onDone = {}) }) { press("löschen", part = true); dialog() }
        screen("h08_dialog_korrektur", { ExpenseEditorScreen(id = receiptSent, onDone = {}) }) { fill("Betrag brutto", "36,00"); press("Beleg speichern"); dialog() }
        screen("h09_kontoauszug", { StatementEditorScreen(id = statement, onDone = {}) })
        screen("h10_dialog_kontoauszug_loeschen", { StatementEditorScreen(id = statement, onDone = {}) }) { press("löschen", part = true); dialog() }
        screen("h11_zahlungen_pruefen", { BankLinesReview(onClose = {}, notice = "2 neue Buchungen eingelesen.") })
        screen("h12_dialog_rechnung_zuordnen", { BankLinesReview(onClose = {}) }) { press("Andere", part = true); check(compose.onAllNodes(isRoot()).fetchSemanticsNodes().size > 2) { "no dialog opened" } }
        screen("h13_karte_ausgaben", { OutgoingCard() })
        screen("h14_ausgaben_zuordnen", { OutgoingReview(onClose = {}) })
        screen("h20_dialog_beleg_waehlen", { OutgoingReview(onClose = {}) }) { press("Ohne Vorschlag", part = true); press("Beleg wählen"); check(compose.onAllNodes(isRoot()).fetchSemanticsNodes().size > 2) { "no dialog opened" } }
        val csv = file("TEST-umsaetze.csv", "\"Buchungstag\";\"Verwendungszweck\";\"Beguenstigter/Zahlungspflichtiger\";\"IBAN\";\"Betrag\"\n\"05.12.26\";\"TEST\";\"TEST Maria Beispiel\";\"DE00TEST0000000001\";\"10,00\"\n")
        screen("h15_dialog_csv_spalten", { BankStatementImport(Uri.fromFile(csv), onClose = {}) })
        screen("h16_export_steuerberater", { TaxAdvisorExportScreen(onBack = {}, onOpenInvoice = {}, onOpenReceived = {}, onOpenBackup = {}, onOpenDatev = {}, onOpenBelege = {}) })
        screen("h17_datev", { DatevSettingsScreen(onBack = {}) })
        val pdf = Eingang.Datei(Uri.EMPTY, "TEST-Rechnung-Forstmaschinen-2026.pdf", ByteArray(0), Eingang.Art.PDF)
        screen("h18_dialog_datei_uebernehmen", { EingangAuswahl(pdf, belege = true, onDismiss = {}, onChoose = {}) }) { dialog() }
        val unknown = Eingang.Datei(Uri.EMPTY, "TEST-unbekannt.xyz", ByteArray(0), Eingang.Art.UNBEKANNT)
        screen("h19_dialog_datei_unbekannt", { EingangAuswahl(unknown, belege = true, onDismiss = {}, onChoose = {}) }) { dialog() }
        screen("h22_dialog_beleg_korrektur", { ExpenseEditorScreen(id = receiptSent, onDone = {}) }) {
            fill("Lieferant / Geschäft", "TEST Baumarkt Weißwasser"); fill("Betrag brutto (€)", "36,00"); press("7 %"); press("Beleg speichern"); dialog()
        }
        // The whole app: a file handed over by another app, first where it goes, then what is in it.
        val shared = Uri.parse("content://de.chc.test/rechnung.xml")
        screen("h21_dialog_e_rechnung_uebernehmen", { CompositionLocalProvider(LocalShortcuts provides shortcuts) { RechnungAppRoot() } }) {
            org.robolectric.Shadows.shadowOf(app.contentResolver).registerInputStream(shared, EINVOICE.byteInputStream())
            IncomingFiles.uri.value = shared
            waitFor(hasText("Datei übernehmen"), 20_000); press("Weiter"); waitFor(hasText("E-Rechnung übernehmen?"), 20_000)
        }

        // Goods and prices
        val goods: @Composable () -> Unit = { ProductsScreen(onOpenProduct = {}, onOpenCategories = {}, onOpenBasisdaten = {}, onBack = {}) }
        screen("i01_dialog_neue_preistabelle", goods) { press("Neue Preistabelle"); dialog() }
        screen("i02_dialog_alle_preise", goods) { press("Alle Preise ändern"); dialog() }
        // Asked only of a business that charges VAT.
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = false)) }
        screen("i19_dialog_auf_19_prozent", goods) { press("Auf 19 % ändern"); dialog() }
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(isKleinunternehmer = true)) }
        screen("i03_menue_preistabelle", goods) { press(": Aktionen", part = true, last = false) }
        screen("i04_dialog_preistabelle_aendern", goods) { press(": Aktionen", part = true, last = false); press("Name, Einheit, Steuersatz ändern"); dialog() }
        screen("i05_dialog_preistabelle_loeschen", goods) { press(": Aktionen", part = true, last = false); press("Tabelle löschen …"); dialog() }
        val article: @Composable () -> Unit = { ProductEditorScreen(productId = product, onDone = {}) }
        screen("i06_artikel", article)
        screen("i07_dialog_artikel_loeschen", article) { press("Artikel löschen"); dialog() }
        screen("i08_dialog_eigene_einheit", article) { press("+ eigene"); dialog() }
        screen("i09_preistabellen_merkmale", { BasisdatenScreen(onBack = {}, onOpenTemplates = {}, onOpenCatalog = {}, onOpenProducts = {}) })
        val catalog = runBlocking { app.database.attributeCategoryDao().observeAll().first().first().name }
        val options: @Composable () -> Unit = { CatalogOptionsScreen(catalogName = catalog, onBack = {}) }
        screen("i10_merkmal", options)
        screen("i11_dialog_umbenennen", options) { press("Umbenennen"); dialog() }
        screen("i12_dialog_eintrag_loeschen", options) { press("Löschen"); dialog() }
        val categories: @Composable () -> Unit = { CategoriesScreen(onBack = {}) }
        screen("i13_kategorien", categories)
        screen("i14_dialog_kategorie_neu", categories) { press("Neue Kategorie"); dialog() }
        screen("i15_dialog_kategorie_loeschen", categories) { press("Löschen", last = false); dialog() }
        screen("i16_vordrucke", { TemplatesScreen(onOpenTemplate = {}, onBack = {}) })
        screen("i17_vordruck", { TemplateEditorScreen(templateId = template, onDone = {}) })
        screen("i18_vordruck_neu", { TemplateEditorScreen(templateId = 0L, onDone = {}) })

        // Settings and data
        screen("j01_darstellung", { SettingsScreen(onBack = {}, initialTab = 1) })
        screen("j02_nummernformate", { NumberFormatScreen(onBack = {}) })
        for (n in 1..3) screen("j03_dialog_nummernformat_$n", { NumberFormatScreen(onBack = {}) }) { press("Format ändern …"); repeat(n - 1) { nextStep() }; dialog() }
        screen("j04_zusatzbereiche", { ZusatzbereicheScreen(onBack = {}) })
        screen("j05_umstieg", { UmstiegScreen(onBack = {}, onImportInvoices = {}, onOpenNumberFormats = {}, onOpenContacts = {}, onImportFile = {}) })
        val table: @Composable () -> Unit = { TabellenImportScreen(TabellenImport.Art.KUNDEN, onBack = {}, onOpenList = {}) }
        val list = "kunden.csv" to "Firma;Straße;PLZ;Ort;E-Mail\nTEST Schmidt GmbH;Neue Str. 2;22222;TEST Neustadt;\n$LONG;Lindenweg 4;12345;TEST Köln;test@example.invalid\n".toByteArray(charset("windows-1252"))
        screen("j06_tabelle_waehlen", table)
        screen("j07_tabelle_spalten", table) { TabellenImportTestHook.nextFile = list; press("Datei wählen") }
        screen("j08_tabelle_vorschau", table) { TabellenImportTestHook.nextFile = list; press("Datei wählen"); press("Weiter zur Vorschau") }
        screen("j09_kontakte", { ContactsTransferScreen(onBack = {}) })
        screen("j10_kontor_am_pc", { PcExportScreen(onBack = {}) })
        val backup: @Composable () -> Unit = { BackupScreen(onBack = {}) }
        screen("j11_datensicherung", backup)
        screen("j12_dialog_passwort_festlegen", backup) { toggle("Mit Passwort verschlüsseln"); dialog() }
        screen("j27_dialog_passwort_ungleich", { PasswordSetupDialog(onDismiss = {}, onSet = {}) }) { fill("Passwort", "TEST-Passwort"); fill("Wiederholen", "TEST-anders"); dialog() }
        val folderChosen = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, android.app.Activity.RESULT_OK, android.content.Intent().setData(Uri.parse("content://de.chc.test/tree/TEST")))
                }
            }
        }
        screen("j28_dialog_mit_oder_ohne_passwort", { CompositionLocalProvider(LocalActivityResultRegistryOwner provides folderChosen) { backup() } }) {
            press("In einem Ordner speichern …"); dialog()
        }
        BackupConfig(app).clearTarget()
        val wizard: @Composable () -> Unit = { BackupWizardScreen(onDone = {}) }
        screen("j13_sicherung_assistent", wizard)
        screen("j14_assistent_app", wizard) { press("Weiter") }
        screen("j15_assistent_passwort", wizard) { press("Weiter"); press("trotzdem weiter", part = true) }
        screen("j16_dialog_ohne_passwort", wizard) { press("Weiter"); press("trotzdem weiter", part = true); press("Ohne Passwort"); dialog() }
        screen("j17_assistent_weg", wizard) { press("Weiter"); press("trotzdem weiter", part = true); press("Ohne Passwort"); press("Trotzdem ohne") }
        screen("j18_protokoll", { ExportLogScreen(onBack = {}) })
        screen("j19_rechtliches", { LegalScreen(onBack = {}, onOpenDoc = {}) })
        screen("j20_lizenzen", { LegalDocScreen(docId = "licenses", onBack = {}) })
        screen("j21_nutzungsbedingungen", { LegalDocScreen(docId = LegalTexts.TERMS.id, onBack = {}) })
        screen("j22_testbereich", { TestAreaScreen(onBack = {}) })
        screen("j23_dialog_uebungsdaten", { SettingsScreen(onBack = {}) }) { press("App"); press("Übungsdaten löschen …"); dialog(); waitFor(hasText("Gelöscht werden", substring = true)) }
        screen("j24_kostenlos_grenze", { KostenlosGrenzeScreen(onBack = {}) })
        runBlocking { BackupConfig(app).password = "TEST-passwort" }
        screen("j25_dialog_verschluesselung_aus", backup) { toggle("Mit Passwort verschlüsseln"); dialog() }
        CrashReport.write(app, Thread.currentThread(), IllegalStateException("TEST Absturz"))
        screen("j26_dialog_absturz", { CrashReportDialog() }) { dialog() }

        // Times & projects inside Kontor
        screen("k01_zeiten", { ZeitenScreen(onBack = {}, onOpenProject = {}, onNewProject = {}, onNewEntry = {}) })
        val job: @Composable () -> Unit = { ProjectScreen(id = project, onBack = {}, onEdit = {}, onNewEntry = {}, onOpenEntry = {}, onOpenInvoice = {}, onOpenOffer = {}, onOpenOrder = {}) }
        screen("k02_projekt", job)
        screen("k03_dialog_projekt_rechnung", job) { press("Rechnung erstellen"); dialog() }
        screen("k04_dialog_projekt_loeschen", job) { press("Projekt löschen", part = true); dialog() }
        screen("k05_projekt_bearbeiten", { ProjectEditorScreen(id = project, onDone = {}, onNewCustomer = {}) })
        val time: @Composable () -> Unit = { TimeEntryEditorScreen(id = entry, projectId = project, onDone = {}, onNewProject = {}) }
        screen("k06_zeiteintrag", time)
        screen("k07_dialog_zeiteintrag_loeschen", time) { press("löschen", part = true); dialog() }
        screen("k08_offene_stunden", { OpenHoursScreen(onBack = {}, onOpenProject = {}, onOpenInvoice = {}) })
        noNewBrokenButton()
    }

    @Composable private fun home() = HomeScreen(onNewInvoice = {}, onNewCustomer = {}, onNewOffer = {}, onNewOrder = {}, onOpenInvoice = {}, onOpenDraft = {}, onOpenOrder = {},
        onOpenOffer = {}, onOpenBackup = {}, onSetUpBackup = {}, onOpenCustomer = {}, onNewExpense = {}, onOpenBelege = {}, onNewTimeEntry = {}, onOpenZeiten = {}, onOpenZeitenOpen = {})

    private fun newCustomer() { press("Kunde", part = true, last = false); press("Neu", part = true); dialog() }
    private fun nextStep() = press("Verstanden – weiter")

    /** Switches carry no name of their own (a finding of this walk): the one at the height of [label]. */
    private fun toggle(label: String) {
        runCatching { compose.onAllNodes(hasText(label), useUnmergedTree = true)[0].performScrollTo() }; settle()
        val m = androidx.compose.ui.test.isToggleable()
        waitFor(m, 6_000)
        val all = compose.onAllNodes(m)
        val y = compose.onAllNodes(hasText(label), useUnmergedTree = true).fetchSemanticsNodes().first().positionInRoot.y
        val nodes = all.fetchSemanticsNodes()
        val i = nodes.indices.minBy { kotlin.math.abs(nodes[it].positionInRoot.y - y) }
        runCatching { all[i].performScrollTo() }
        // At 200 % a long label pushes the switch to a width of 0 (a finding of this walk): it is still there for TalkBack.
        if (nodes[i].size.width == 0) all[i].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) else all[i].performClick()
        settle()
    }

    internal companion object {
        const val EINVOICE = """<Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2" xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2" xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
<cbc:ID>TEST-2026-4711</cbc:ID><cbc:IssueDate>2026-12-19</cbc:IssueDate><cbc:DueDate>2027-01-02</cbc:DueDate><cbc:InvoiceTypeCode>380</cbc:InvoiceTypeCode><cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>
<cac:AccountingSupplierParty><cac:Party><cac:PartyName><cbc:Name>TEST Forstmaschinen Oberlausitz GmbH</cbc:Name></cac:PartyName><cac:PostalAddress><cbc:StreetName>TEST Friedrich-Wilhelm-Raiffeisen-Straße 112</cbc:StreetName><cbc:CityName>Weißwasser</cbc:CityName><cbc:PostalZone>02943</cbc:PostalZone></cac:PostalAddress><cac:PartyLegalEntity><cbc:RegistrationName>TEST Forstmaschinen Oberlausitz GmbH</cbc:RegistrationName></cac:PartyLegalEntity></cac:Party></cac:AccountingSupplierParty>
<cac:AccountingCustomerParty><cac:Party><cac:PartyLegalEntity><cbc:RegistrationName>TEST Brennholz Mustermann</cbc:RegistrationName></cac:PartyLegalEntity></cac:Party></cac:AccountingCustomerParty>
<cac:TaxTotal><cbc:TaxAmount currencyID="EUR">226.16</cbc:TaxAmount></cac:TaxTotal>
<cac:LegalMonetaryTotal><cbc:LineExtensionAmount currencyID="EUR">1190.34</cbc:LineExtensionAmount><cbc:TaxExclusiveAmount currencyID="EUR">1190.34</cbc:TaxExclusiveAmount><cbc:TaxInclusiveAmount currencyID="EUR">1416.50</cbc:TaxInclusiveAmount><cbc:PayableAmount currencyID="EUR">1416.50</cbc:PayableAmount></cac:LegalMonetaryTotal>
<cac:InvoiceLine><cbc:ID>1</cbc:ID><cbc:InvoicedQuantity unitCode="C62">2</cbc:InvoicedQuantity><cbc:LineExtensionAmount currencyID="EUR">1190.34</cbc:LineExtensionAmount><cac:Item><cbc:Name>TEST Sägekettenschärfgerät mit Halterung</cbc:Name></cac:Item><cac:Price><cbc:PriceAmount currencyID="EUR">595.17</cbc:PriceAmount></cac:Price></cac:InvoiceLine>
</Invoice>"""
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE) class RestPhone100Test : KontorRestLook("phone_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE) class RestPhone130Test : KontorRestLook("phone_130", 1.3f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE) class RestPhone150Test : KontorRestLook("phone_150", 1.5f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE) class RestPhone200Test : KontorRestLook("phone_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_DARK) class RestPhoneDark100Test : KontorRestLook("phone_dark_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_DARK) class RestPhoneDark200Test : KontorRestLook("phone_dark_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PAGE) class RestPage100Test : KontorRestLook("page_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PAGE) class RestPage130Test : KontorRestLook("page_130", 1.3f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PAGE) class RestPage150Test : KontorRestLook("page_150", 1.5f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PAGE) class RestPage200Test : KontorRestLook("page_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PAGE_DARK) class RestPageDark100Test : KontorRestLook("page_dark_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET) class RestTablet100Test : KontorRestLook("tablet_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET) class RestTablet130Test : KontorRestLook("tablet_130", 1.3f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET) class RestTablet150Test : KontorRestLook("tablet_150", 1.5f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET) class RestTablet200Test : KontorRestLook("tablet_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABLET_DARK) class RestTabletDark100Test : KontorRestLook("tablet_dark_100", 1f)
