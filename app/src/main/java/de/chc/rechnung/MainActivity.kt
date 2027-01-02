package de.chc.rechnung

import de.chc.rechnung.ui.go
import de.chc.rechnung.ui.back
import de.chc.rechnung.verbund.ModuleApps as MA
import android.os.Bundle
import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.DetailStack
import de.chc.rechnung.ui.components.ListDetailLayout
import de.chc.rechnung.ui.components.isLandscape
import de.chc.rechnung.ui.components.isTablet
import de.chc.rechnung.ui.components.rememberDetailStack
import de.chc.rechnung.ui.input.LocalShortcuts
import de.chc.rechnung.ui.input.OnShortcut
import de.chc.rechnung.ui.input.Shortcut
import de.chc.rechnung.ui.input.ShortcutRegistry
import de.chc.rechnung.ui.legal.LegalTexts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import de.chc.rechnung.ui.components.AppScaffoldWithBottomNav
import de.chc.rechnung.ui.navigation.Screen
import de.chc.rechnung.ui.screens.*
import de.chc.rechnung.ui.theme.RechnungTheme

private const val SPLASH_MIN_MS = 750L

class MainActivity : ComponentActivity() {
    /** Keyboard shortcuts of the visible screens (see ui.input.Keyboard). */
    private val shortcuts = ShortcutRegistry()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Start screen (0.9.7, Claas 06.12.2026): Android shows it only on a real start. On a fresh start it stays
        // at least 0.75 s so the logos register; after a configuration change / restored state it is not held.
        val splash = installSplashScreen()
        if (savedInstanceState == null) {
            val shownAt = android.os.SystemClock.uptimeMillis()
            splash.setKeepOnScreenCondition { android.os.SystemClock.uptimeMillis() - shownAt < SPLASH_MIN_MS }
        }
        super.onCreate(savedInstanceState)
        // L1 (pre-launch audit): deliberately NOT set during the current testing phase - it
        // would also block testers' own screenshots of bugs, which they need to report them.
        // Re-add before public launch (see docs/decisions-log.md, 21.11.2026) - needs
        // `import android.view.WindowManager` back plus:
        // window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        // 772: only on a real start. Android repeats the old request when it rebuilds the window or reopens it from the
        // overview; a file still waiting for an answer comes back through „openFile“ in RechnungAppRoot.
        if (savedInstanceState == null) { if ((intent.flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) offerFile(IncomingFiles.fileOf(intent)) }
        else offerFile(IncomingFiles.waitingIn(savedInstanceState))
        // 745: module switch „Belege & Ausgaben“ (stored choice, or "auto" = on if receipts already exist).
        lifecycleScope.launch {
            val a = application as RechnungApp
            Modules.loadBelege(a)
            de.chc.rechnung.verbund.ModuleApps.loadOpenInApp(a)
            // 746: Geld › „Offene Posten“/„Mahnungen“ used to store a preset filter of the invoice list that then stuck
            // ("Offen"/"Überfällig" under Verkauf › Rechnungen). Reset it once; afterwards only the user's own chip choice counts.
            if (a.settingsRepository.uiChoice("invoices_view_reset_746", "").first().isEmpty()) {
                a.settingsRepository.setUiChoice("invoices_view", "ALL")
                a.settingsRepository.setUiChoice("invoices_view_reset_746", "done")
            }
        }
        setContent {
            RechnungTheme {
                // Belege moved to the separate app (Z, design §8): Kontor's Belege screens turn read-only with a pointer.
                val belegeMovedAt by de.chc.rechnung.verbund.BelegeMoved.flow(this@MainActivity).collectAsState()
                val belegeNotice: (@Composable () -> Unit)? = if ((belegeMovedAt ?: 0L) > 0L) { { de.chc.rechnung.verbund.BelegeMoved.Notice() } } else null
                // Zeiten moved to the separate app (S, Z #39): the same for Kontor's Zeiten screens.
                val zeitenMovedAt by de.chc.rechnung.verbund.ZeitenMoved.flow(this@MainActivity).collectAsState()
                val zeitenNotice: (@Composable () -> Unit)? = if ((zeitenMovedAt ?: 0L) > 0L) { { de.chc.rechnung.verbund.ZeitenMoved.Notice() } } else null
                CompositionLocalProvider(LocalShortcuts provides shortcuts, de.chc.rechnung.belege.BelegeEntry.LocalReadOnlyNotice provides belegeNotice,
                    de.chc.rechnung.zeiten.ui.LocalZeitenReadOnly provides zeitenNotice) {
                    LegalGate { RechnungAppRoot() }
                    CrashReportDialog()
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        offerFile(IncomingFiles.fileOf(intent))
    }

    /** The file this window brought along. */
    private var broughtFile: android.net.Uri? = null
    private fun offerFile(uri: android.net.Uri?) { if (uri != null) { broughtFile = uri; IncomingFiles.uri.value = uri } }

    /** Nobody has taken the file yet (consent page, first setup): it must not get lost if Android ends Kontor now. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (broughtFile != null && broughtFile == IncomingFiles.uri.value) outState.putParcelable(IncomingFiles.EXTRA_FILE, broughtFile)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Esc: handled on key-down by the visible screen (detail pane closes, else one step back —
        // never leaves the app from the start screen); the matching key-up is swallowed.
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) shortcuts.handleKeyEvent(event)
            return true
        }
        if (shortcuts.handleKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }
}

/** First start (and after a change of the terms): the confirmation screen comes before anything else. */
@Composable
internal fun LegalGate(content: @Composable () -> Unit) {
    val app = de.chc.rechnung.ui.rechnungApp()
    val version by app.settingsRepository.consentVersionFlow.collectAsState(initial = -1)
    when {
        version < 0 -> Box(Modifier.fillMaxSize())
        version < LegalTexts.VERSION -> ConsentScreen(onAccepted = {})
        else -> content()
    }
}

@Composable
internal fun RechnungAppRoot() {
    val navController = rememberNavController()
    val app = de.chc.rechnung.ui.rechnungApp()
    // 0.9.4: a PDF/XML opened or shared from another app goes into "Empfangene E-Rechnungen".
    val incoming by IncomingFiles.uri.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // 727 (review M4): an incoming file is shown first and only saved after "Speichern" – no app on the device can plant
    // a supplier invoice in the books unnoticed. Only content:// links (no file://), at most 20 MB (review L6).
    var pendingIncoming by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<IncomingFiles.Pending?>(null) }
    var eingangDatei by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<de.chc.rechnung.eingang.Eingang.Datei?>(null) }
    val incomingScope = androidx.compose.runtime.rememberCoroutineScope()
    // A sibling app (Zeiten) asked to open one record (S, verbund/OpenRecordActivity; checked there).
    val openRecord by de.chc.rechnung.verbund.OpenRecordActivity.pending.collectAsState()
    // 772: there can be two Kontor windows (its own and one inside a sibling app). Hidden windows keep running, so only the
    // one the user looks at may take a file or a record; before, the hidden one took it and the user saw nothing.
    // And only once the pages exist (they come after the first setup and the settings): Kontor crashed on a jump before that.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    // Everything that follows from taking it has to start inside [take]: taking it restarts the effect, which may end right after.
    suspend fun whenSeenAndReady(take: () -> Unit) { navController.currentBackStackEntryFlow.first(); lifecycle.withResumed { take() } }
    LaunchedEffect(openRecord) {
        val record = openRecord ?: return@LaunchedEffect
        val (kind, id) = record
        whenSeenAndReady {
            if (de.chc.rechnung.verbund.OpenRecordActivity.pending.compareAndSet(record, null)) navController.go(when (kind) {
                de.chc.verbund.KontorZeitenContract.KIND_OFFER -> Screen.OfferEditor.withId(id)
                de.chc.verbund.KontorZeitenContract.KIND_ORDER -> Screen.OrderEditor.withId(id)
                de.chc.verbund.KontorZeitenContract.KIND_RECEIVED_INVOICE -> Screen.ReceivedInvoice.withId(id)
                else -> Screen.InvoiceEditor.withId(id)
            })
        }
    }
    // The file the user has not decided about yet: offered again if Android ends Kontor in the meantime.
    var openFile by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<android.net.Uri?>(null) }
    LaunchedEffect(Unit) { openFile?.let { IncomingFiles.uri.compareAndSet(null, it) } }
    fun takeFile(uri: android.net.Uri) {
        if (!IncomingFiles.uri.compareAndSet(uri, null)) return
        openFile = uri
        // Z 749: the read runs in the root scope so it is not cancelled midway.
        incomingScope.launch {
            // A file already in the chooser stays the open one.
            fun failed(text: String) { if (openFile == uri) openFile = eingangDatei?.uri; android.widget.Toast.makeText(ctx, text, android.widget.Toast.LENGTH_LONG).show() }
            if (uri.scheme != android.content.ContentResolver.SCHEME_CONTENT) {
                failed("Diese Datei kann nicht übernommen werden. Bitte über „Teilen“ aus der anderen App senden.")
                return@launch
            }
            val (bytes, name) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val size = runCatching {
                    ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
                        ?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
                }.getOrNull()
                val b = if (size != null && size > IncomingFiles.MAX_BYTES) null
                    else runCatching { ctx.contentResolver.openInputStream(uri)?.use { IncomingFiles.readCapped(it) } }.getOrNull()
                val n = runCatching {
                    ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull().orEmpty()
                b to n
            }
            if (bytes == null) {
                failed("Die Datei konnte nicht gelesen werden (oder ist größer als 20 MB).")
                return@launch
            }
            // ---- Z 749 (M #12): any shared file – Kontor guesses what it is, the user picks where it goes.
            val read = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { de.chc.rechnung.eingang.ui.eingangLesen(uri, name, bytes) }
            // A slow file must not replace the one opened after it. While that one is still being read, it is shown until then:
            // the later one may turn out unreadable.
            if (eingangDatei != null && openFile != uri) return@launch
            if (openFile == null) openFile = uri
            eingangDatei = read
        }
    }
    LaunchedEffect(incoming) { incoming?.let { uri -> whenSeenAndReady { takeFile(uri) } } }
    eingangDatei?.let { d ->
        de.chc.rechnung.eingang.ui.EingangAuswahl(d, belege = de.chc.rechnung.Modules.belege, onDismiss = { eingangDatei = null; openFile = null }) { ziel ->
            eingangDatei = null
            openFile = null
            val E = de.chc.rechnung.eingang.Eingang
            when (ziel) {
                de.chc.rechnung.eingang.Eingang.Ziel.E_RECHNUNG -> incomingScope.launch {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { de.chc.rechnung.einvoice.EInvoiceReader.read(d.bytes) } }.fold(
                        onSuccess = { pendingIncoming = IncomingFiles.Pending(d.bytes, d.name, it) },
                        onFailure = { e ->
                            val msg = (e as? de.chc.rechnung.einvoice.EInvoiceReader.NotAnEInvoice)?.message ?: "Die Datei konnte nicht gelesen werden."
                            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
                        })
                }
                else -> {
                    E.uebergeben(de.chc.rechnung.eingang.Eingang.Uebergabe(ziel, d.uri, d.name, d.bytes))
                    navController.go(when (ziel) {
                        de.chc.rechnung.eingang.Eingang.Ziel.KUNDEN -> Screen.UmstiegImport.of("KUNDEN")
                        de.chc.rechnung.eingang.Eingang.Ziel.ARTIKEL -> Screen.UmstiegImport.of("ARTIKEL")
                        de.chc.rechnung.eingang.Eingang.Ziel.ALTE_RECHNUNGEN_TABELLE -> Screen.UmstiegImport.of("RECHNUNGEN")
                        de.chc.rechnung.eingang.Eingang.Ziel.KONTOAUSZUG -> Screen.EingangKontoauszug.route
                        de.chc.rechnung.eingang.Eingang.Ziel.BELEG -> Screen.Expense.withId(0L)
                        else -> Screen.ImportInvoice.withCustomer(0L)
                    })
                }
            }
        }
    }
    // ---- end Z 749
    pendingIncoming?.let { p ->
        val inv = p.invoice
        de.chc.rechnung.ui.components.AlertDialog(
            onDismissRequest = { pendingIncoming = null },
            title = { androidx.compose.material3.Text("E-Rechnung übernehmen?") },
            text = {
                androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) { androidx.compose.material3.Text(
                    "Von: ${inv.seller.name.ifBlank { "unbekannt" }}\n" +
                        "Rechnungsnummer: ${inv.number.ifBlank { "–" }}\n" +
                        "Datum: ${inv.issueDate?.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")) ?: "–"}\n" +
                        "Betrag: ${(inv.duePayable ?: inv.grandTotal)?.let { it.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " " + inv.currency.ifBlank { "EUR" } } ?: "–"}\n" +
                        "Datei: ${p.name.ifBlank { "ohne Namen" }}\n\n" +
                        "Speichern Sie die Rechnung nur, wenn Sie sie erwartet haben. Sie wird dann aufbewahrt und beim Export an den Steuerberater mitgegeben."
                ) }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    pendingIncoming = null
                    incomingScope.launch {
                        val message = when (val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { de.chc.rechnung.domain.ReceivedInvoices.add(app, p.bytes, p.name) }) {
                            is de.chc.rechnung.domain.ReceivedInvoices.AddResult.Added -> { navController.go(Screen.ReceivedInvoice.withId(r.id)); "E-Rechnung gespeichert." }
                            is de.chc.rechnung.domain.ReceivedInvoices.AddResult.Duplicate -> { navController.go(Screen.ReceivedInvoice.withId(r.existingId)); "Diese Rechnung ist schon gespeichert." }
                            is de.chc.rechnung.domain.ReceivedInvoices.AddResult.NotAnEInvoice -> r.reason
                        }
                        android.widget.Toast.makeText(ctx, message, android.widget.Toast.LENGTH_LONG).show()
                    }
                }) { androidx.compose.material3.Text("Speichern") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingIncoming = null }) { androidx.compose.material3.Text("Verwerfen") } }
        )
    }
    val tablet = isTablet()
    val landscape = isLandscape()
    // Bring the price list in line with the catalogs once per app start (cheap; also catches edits made under "Merkmale").
    LaunchedEffect(Unit) {
        de.chc.rechnung.domain.backup.BackupScheduler.ensureScheduled(app)
        de.chc.rechnung.domain.DefaultTemplates.ensure(app)
        de.chc.rechnung.domain.UnitSeeds.ensureSeeded(app.database)
        de.chc.rechnung.domain.UnitSeeds.addNewDefaults(app.database, app.settingsRepository)
        de.chc.rechnung.domain.PriceMatrixGroups.ensureBrennholz(app.database)
        de.chc.rechnung.domain.Lieferzonen.migrateOnce(app)
        de.chc.rechnung.domain.PriceMatrix.syncAll(app.database)
        // 727 (review H1): invoices issued before 727 get their archived copy once. Not in Robolectric tests (they archive at finalize).
        if (android.os.Build.FINGERPRINT != "robolectric") kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { de.chc.rechnung.domain.IssuedArchive.archiveMissing(app) }
        // 730: drafts for recurring invoices whose period has ended (catches up missed periods).
        if (android.os.Build.FINGERPRINT != "robolectric") runCatching { de.chc.rechnung.domain.RecurringInvoices.createDue(app) }
    }
    // Stream D (module session): on a fresh install the first start (welcome → package → walkthrough) comes first –
    // after the start-up jobs above (default Vordruck, units, backup schedule), before the app shell.
    if (de.chc.rechnung.onboarding.ui.ErsterStartGate(navController)) return
    // 747 block 2 (module session): subscription state, read once at start (debug source until billing is in).
    val aboContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { de.chc.rechnung.domain.Abo.load(aboContext) }
    val recurringCreated by de.chc.rechnung.domain.RecurringInvoices.lastCreated.collectAsState()
    if (recurringCreated > 0) de.chc.rechnung.ui.components.AlertDialog(
        onDismissRequest = { de.chc.rechnung.domain.RecurringInvoices.lastCreated.value = 0 },
        title = { androidx.compose.material3.Text("Wiederkehrende Rechnungen") },
        text = {
            androidx.compose.material3.Text(
                (if (recurringCreated == 1) "1 Rechnung zum Prüfen wurde" else "$recurringCreated Rechnungen zum Prüfen wurden") +
                    " angelegt. Bitte ansehen und abschließen – es wurde noch nichts verschickt."
            )
        },
        confirmButton = {
            de.chc.rechnung.ui.components.TextButton(onClick = {
                de.chc.rechnung.domain.RecurringInvoices.lastCreated.value = 0
                de.chc.rechnung.ui.navigation.TabNavigation.openInTab(navController, Screen.Verkauf.route, Screen.Recurring.route)
            }) { androidx.compose.material3.Text("Jetzt prüfen") }
        },
        dismissButton = {
            de.chc.rechnung.ui.components.TextButton(onClick = { de.chc.rechnung.domain.RecurringInvoices.lastCreated.value = 0 }) { androidx.compose.material3.Text("Später") }
        }
    )
    val listWidth = if (landscape) 400.dp else 320.dp
    // Lowest-priority Esc: one step back within the app (screens/panes registered later win).
    OnShortcut(Shortcut.ESCAPE) { if (navController.previousBackStackEntry != null) navController.back() }
    // 0.7.2: the app opens on Home; "landingPage" (not offered in Optionen yet) can switch it to Rechnungen.
    val landing by androidx.compose.runtime.remember { app.settingsRepository.settingsFlow.map { it.landingPage } }.collectAsState(initial = null)
    // 743 (menu B): Start is always the bottom of the stack; "Rechnungen" as landing page opens Verkauf → Rechnungen once.
    val start = when (landing) { null -> return; else -> Screen.Home.route }
    val openedLanding = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    AppScaffoldWithBottomNav(navController) { modifier ->
        NavHost(navController = navController, startDestination = start, modifier = modifier) {

            composable(Screen.Home.route) {
                // 721: everything opened from Home lives in its own tab, so "Home" always means the start page.
                fun inTab(tab: Screen, vararg route: String) = de.chc.rechnung.ui.navigation.TabNavigation.openInTab(navController, tab.route, *route)
                val V = Screen.Verkauf; val G = Screen.Geld; val B = Screen.Betrieb
                HomeScreen(
                    onNewInvoice = { inTab(V, Screen.Invoices.route, Screen.InvoiceEditor.withId(0L)) },
                    onNewCustomer = { inTab(Screen.Customers, Screen.CustomerEditor.withId(0L)) },
                    onNewOffer = { inTab(V, Screen.Offers.route, Screen.OfferEditor.withId(0L)) },
                    onNewOrder = { inTab(V, Screen.Orders.route, Screen.OrderEditor.withId(0L)) },
                    onOpenInvoice = { id -> inTab(V, Screen.Invoices.route, Screen.InvoicePreview.withId(id)) },
                    onOpenDraft = { id -> inTab(V, Screen.Invoices.route, Screen.InvoiceEditor.withId(id)) },
                    onOpenOrder = { id -> inTab(V, Screen.Orders.route, Screen.OrderEditor.withId(id)) },
                    onOpenOffer = { id -> inTab(V, Screen.Offers.route, Screen.OfferEditor.withId(id)) },
                    onOpenBackup = { inTab(B, Screen.Backup.route) },
                    onSetUpBackup = { inTab(B, Screen.BackupWizard.route) },
                    onOpenCustomer = { id -> inTab(Screen.Customers, Screen.CustomerEditor.withId(id)) },
                    // After the move (Z, design §8) new receipts are entered in the Belege app.
                    // Storyboard proposal 1 (Claas 19.12.2026): with the extra app installed (and „in der App öffnen“), these open it.
                    onNewExpense = {
                        if (!MA.openIfWanted(navController.context, MA.BELEGE, startNew = true) && !de.chc.rechnung.verbund.BelegeMoved.openBelegeApp(navController.context))
                            inTab(G, Screen.Belege.route, Screen.Expense.withId(0L))
                    },
                    onOpenBelege = { if (!MA.openIfWanted(navController.context, MA.BELEGE)) inTab(G, Screen.Belege.route) },
                    onNewTimeEntry = { if (!MA.openIfWanted(navController.context, MA.ZEITEN, startNew = true)) inTab(V, Screen.Zeiten.route, Screen.ZeitenEntry.withId(0L)) },
                    onOpenZeiten = { if (!MA.openIfWanted(navController.context, MA.ZEITEN)) inTab(V, Screen.Zeiten.route) },
                    onOpenZeitenOpen = { inTab(V, Screen.Zeiten.route, Screen.ZeitenOpen.route) },
                    // 773 (A3): a line of „Eingaben noch nicht gespeichert“ opens its form.
                    onOpenWaiting = { type, id ->
                        when (type) {
                            "invoice" -> inTab(V, Screen.Invoices.route, Screen.InvoiceEditor.withId(id))
                            "offer" -> inTab(V, Screen.Offers.route, Screen.OfferEditor.withId(id))
                            "order" -> inTab(V, Screen.Orders.route, Screen.OrderEditor.withId(id))
                            "customer" -> inTab(Screen.Customers, Screen.CustomerEditor.withId(id))
                            "product" -> inTab(B, Screen.Products.route, Screen.ProductEditor.withId(id))
                            "expense" -> inTab(G, Screen.Belege.route, Screen.Expense.withId(id))
                            "project" -> inTab(V, Screen.Zeiten.route, Screen.ZeitenProjectEdit.withId(id))
                            "timeentry" -> inTab(V, Screen.Zeiten.route, Screen.ZeitenEntry.withId(id))
                        }
                    }
                )
            }
            // 743 (menu B, Claas 17.12.2026): area pages Verkauf, Geld, Betrieb (Kunden opens the customer list directly).
            composable(Screen.Verkauf.route) {
                fun go(r: String) = navController.go(r)
                de.chc.rechnung.ui.screens.AreaScreen(
                    // 768 (Claas): bar label „Rechnungen“, page title „Angebote & Rechnungen“ – the word users look for.
                    title = "Angebote & Rechnungen",
                    intro = "Alles vom Angebot bis zur Rechnung.",
                    sections = listOf(de.chc.rechnung.ui.screens.AreaSection(null, listOfNotNull(
                        de.chc.rechnung.ui.screens.AreaEntry("Angebote", "Angebote schreiben, nachfassen, in Auftrag oder Rechnung umwandeln", Icons.Filled.RequestQuote) { go(Screen.Offers.route) },
                        de.chc.rechnung.ui.screens.AreaEntry("Aufträge & Lieferungen", "Aufträge erfassen, Lieferscheine, Lieferungen planen", Icons.Filled.LocalShipping) { go(Screen.Orders.route) },
                        de.chc.rechnung.ui.screens.AreaEntry("Rechnungen", "Rechnungen schreiben, ansehen, Zahlungen eintragen", Icons.Filled.Description) { go(Screen.Invoices.route) },
                        de.chc.rechnung.ui.screens.AreaEntry("Wiederkehrende Rechnungen", "Regelmäßige Rechnungen einrichten und prüfen", Icons.Filled.Repeat) { go(Screen.Recurring.route) },
                        if (de.chc.rechnung.Modules.zeiten) de.chc.rechnung.ui.screens.AreaEntry("Zeiten & Projekte", "Arbeitszeiten je Projekt oder Baustelle erfassen und abrechnen", Icons.Filled.Schedule) { if (!MA.openIfWanted(navController.context, MA.ZEITEN)) go(Screen.Zeiten.route) } else null
                    )))
                )
            }
            composable(Screen.Geld.route) {
                fun go(r: String) = navController.go(r)
                de.chc.rechnung.ui.screens.AreaScreen(
                    title = "Geld",
                    intro = "Was offen ist, was hereinkommt, was hinausgeht – und alles für den Steuerberater.",
                    sections = listOf(de.chc.rechnung.ui.screens.AreaSection(null, listOfNotNull(
                        // 746: one page for what customers still owe – payments and reminder letters included (no preset invoice filter).
                        de.chc.rechnung.ui.screens.AreaEntry("Offene Posten", "Was Kunden noch zahlen müssen: Zahlung eintragen, überfällige mahnen", Icons.Filled.Euro) { go(Screen.OffenePosten.route) },
                        if (!de.chc.rechnung.Modules.belege) null else de.chc.rechnung.ui.screens.AreaEntry("Belege & Ausgaben", "Kassenbons, Quittungen und Kontoauszüge", Icons.Filled.Receipt) { if (!MA.openIfWanted(navController.context, MA.BELEGE)) go(Screen.Belege.route) },
                        de.chc.rechnung.ui.screens.AreaEntry("Empfangene E-Rechnungen", "Rechnungen von Lieferanten öffnen, lesen und aufbewahren", Icons.Filled.MarkEmailRead) { go(Screen.ReceivedInvoices.route) },
                        de.chc.rechnung.ui.screens.AreaEntry("Export für Steuerberater", if (de.chc.rechnung.Modules.belege) "Rechnungsliste, Zahlungen, Belege als ZIP – auf Wunsch DATEV" else "Rechnungsliste und Zahlungen als ZIP – auf Wunsch DATEV", Icons.Filled.Outbox) { go(Screen.TaxExport.route) }
                    )))
                )
            }
            composable(Screen.Betrieb.route) {
                fun go(r: String) = navController.go(r)
                val installedApps = androidx.compose.runtime.remember { MA.all.filter { MA.installed(navController.context, it) != null } }
                de.chc.rechnung.ui.screens.AreaScreen(
                    title = "Mehr",
                    intro = "Ihre Firmendaten, was Sie verkaufen, Ihre Daten und Hilfe.",
                    // Storyboard proposal 4 (Claas 19.12.2026): installed extra apps directly under Mehr; the others stay in Zusatzbereiche.
                    sections = listOfNotNull(
                        installedApps.takeIf { it.isNotEmpty() }?.let { apps ->
                            de.chc.rechnung.ui.screens.AreaSection("Zusatz-Apps", apps.map { m ->
                                de.chc.rechnung.ui.screens.AreaEntry("${m.name} öffnen", m.short, moduleIcon(m)) { MA.open(navController.context, m) }
                            })
                        },
                        de.chc.rechnung.ui.screens.AreaSection("Einstellungen", listOf(
                            de.chc.rechnung.ui.screens.AreaEntry("Firmendaten & Steuer", "Adresse, Steuer, Bank, Texte, Nummern, Zahlungsziele, Feiertage", Icons.Filled.Business) { go(Screen.Settings.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Branchenpaket", "Texte, Warengruppen, typische Artikel und Einstellungen für Ihre Branche", Icons.Filled.Category) { go(Screen.Pakete.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Nummernformate", "Aufbau der Rechnungs-, Angebots- und Lieferscheinnummern", Icons.Filled.Tag) { go(Screen.NumberFormats.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Darstellung", "Startseite, hell oder dunkel, Schrift", Icons.Filled.Palette) { go(Screen.SettingsDisplay.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Zusatzbereiche", "Bereiche ein- oder ausschalten, Zusatz-Apps wie Belege & Ausgaben", Icons.Filled.Extension) { go(Screen.Zusatzbereiche.route) }
                        )),
                        de.chc.rechnung.ui.screens.AreaSection("Was ich verkaufe", listOf(
                            de.chc.rechnung.ui.screens.AreaEntry("Artikel & Leistungen", "Was Sie verkaufen, mit Preisen und Einheiten", Icons.Filled.Inventory2) { go(Screen.Products.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Preistabellen & Merkmale", "Preistabellen anlegen, Merkmale wie Sorte oder Größe pflegen", Icons.Filled.TableChart) { go(Screen.Basisdaten.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Vordrucke & Texte", "Papiervordrucke und Layouts für Ihre Dokumente", Icons.Filled.GridView) { go(Screen.Templates.route) }
                        )),
                        de.chc.rechnung.ui.screens.AreaSection("Daten", listOf(
                            de.chc.rechnung.ui.screens.AreaEntry("Umstieg auf Kontor", "Nummern fortsetzen, Umsatz vor Kontor, alte Rechnungen übernehmen", Icons.Filled.MoveDown) { go(Screen.Umstieg.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Datensicherung", "Täglich automatisch sichern, wiederherstellen", Icons.Filled.Backup) { go(Screen.Backup.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("DATEV-Einstellungen", "Berater-/Mandantennummer und Konten – einmal mit dem Steuerberater ausfüllen", Icons.Filled.AccountBalance) { go(Screen.Datev.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Kontakte exportieren / importieren", "Kundenadressen als Datei für Telefonbuch oder andere Programme", Icons.Filled.Contacts) { go(Screen.ContactsTransfer.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Kontor am PC", "Alle Daten und fertigen Dokumente als Datei für den PC", Icons.Filled.Computer) { go(Screen.PcExport.route) }
                        )),
                        de.chc.rechnung.ui.screens.AreaSection("Hilfe", listOf(
                            de.chc.rechnung.ui.screens.AreaEntry("Erste Schritte", "Rundgang, Üben mit Beispieldaten, Einrichten", Icons.Filled.School) { go(Screen.ErsteSchritte.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Rechtliches & Lizenzen", "Nutzungsbedingungen, Datenschutz, Lizenzen, Tastenkürzel", Icons.Filled.Gavel) { go(Screen.Legal.route) },
                            de.chc.rechnung.ui.screens.AreaEntry("Testbereich", "Für Tester: Prüfregeln umschalten, Testprotokoll", Icons.Filled.Science) { go(Screen.TestArea.route) }
                        ))
                    )
                )
            }
            composable(Screen.OffenePosten.route) {
                de.chc.rechnung.ui.screens.OffenePostenScreen(
                    onBack = { navController.back() },
                    onOpenInvoice = { inv -> navController.go(if (inv.isImported) Screen.ImportedInvoice.withId(inv.id) else Screen.InvoicePreview.withId(inv.id)) }
                )
            }
            // 745: switchable modules and the "Umstieg auf Kontor" assistant.
            composable(Screen.Zusatzbereiche.route) {
                de.chc.rechnung.ui.screens.ZusatzbereicheScreen(onBack = { navController.back() })
            }
            composable(Screen.Umstieg.route) {
                de.chc.rechnung.ui.screens.UmstiegScreen(
                    onBack = { navController.back() },
                    onImportInvoices = { navController.go(Screen.ImportInvoice.withCustomer(0L)) },
                    onOpenNumberFormats = { navController.go(Screen.NumberFormats.route) },
                    onOpenContacts = { navController.go(Screen.ContactsTransfer.route) },
                    onImportFile = { art -> navController.go(Screen.UmstiegImport.of(art)) }
                )
            }
            // 747 (module session, block 1): import from Excel/CSV.
            composable(Screen.UmstiegImport.route) { entry ->
                val art = runCatching { de.chc.rechnung.umstieg.TabellenImport.Art.valueOf(entry.arguments?.getString("art").orEmpty()) }
                    .getOrDefault(de.chc.rechnung.umstieg.TabellenImport.Art.KUNDEN)
                de.chc.rechnung.umstieg.ui.TabellenImportScreen(
                    art = art,
                    onBack = { navController.back() },
                    onOpenList = {
                        navController.back()
                        navController.go(when (art) {
                            de.chc.rechnung.umstieg.TabellenImport.Art.KUNDEN -> Screen.Customers.route
                            de.chc.rechnung.umstieg.TabellenImport.Art.ARTIKEL -> Screen.Products.route
                            de.chc.rechnung.umstieg.TabellenImport.Art.RECHNUNGEN -> Screen.OffenePosten.route
                        })
                    }
                )
            }
            // Stream D (module session): first start pages.
            composable(Screen.ErsteSchritte.route) {
                de.chc.rechnung.onboarding.ui.ErsteSchritteScreen(onBack = { navController.back() }, onOpen = { navController.go(it) })
            }
            composable(Screen.Rundgang.route) {
                de.chc.rechnung.onboarding.ui.RundgangScreen(onBack = { navController.back() }, onOpen = { navController.go(it) })
            }
            composable(Screen.Training.route) {
                de.chc.rechnung.onboarding.ui.TrainingScreen(onBack = { navController.back() }, onOpen = { navController.go(it) },
                    onNext = { navController.go(Screen.Einrichtung.route) })
            }
            composable(Screen.Einrichtung.route) {
                de.chc.rechnung.onboarding.ui.EinrichtungScreen(onBack = { navController.back() }, onOpen = { navController.go(it) },
                    onDone = { navController.go(Screen.Home.route) { popUpTo(Screen.Home.route) { inclusive = true } } })
            }
            // 742 (stream B, module session): industry packages.
            composable(Screen.Pakete.route) {
                de.chc.rechnung.pakete.ui.PaketWahlScreen(
                    onBack = { navController.back() },
                    onChoose = { id -> navController.go(Screen.PaketSetup.withId(id)) },
                    onSkip = { navController.back() },
                    skipLabel = "Ohne Paket weiter"
                )
            }
            composable(Screen.PaketSetup.route) {
                de.chc.rechnung.pakete.ui.PaketEinrichtungScreen(
                    packageId = it.arguments?.getString("id").orEmpty(),
                    onBack = { navController.back() },
                    onDone = { navController.back(Screen.Pakete.route, inclusive = true) }
                )
            }
            // 736: module "Zeiten & Projekte".
            composable(Screen.Zeiten.route) {
                // After the move: Kontor's copy is refreshed from the Zeiten app when the area opens (Room flows update the screens).
                val zApp = androidx.compose.ui.platform.LocalContext.current.applicationContext as RechnungApp
                androidx.compose.runtime.LaunchedEffect(Unit) { de.chc.rechnung.verbund.ZeitenMirror.refresh(zApp) }
                de.chc.rechnung.zeiten.ui.ZeitenScreen(
                    onBack = { navController.back() },
                    onOpenProject = { id -> navController.go(Screen.ZeitenProject.withId(id)) },
                    onNewProject = { navController.go(Screen.ZeitenProjectEdit.withId(0L)) },
                    onNewEntry = { navController.go(Screen.ZeitenEntry.withId(0L)) },
                    onOpenOpenHours = { navController.go(Screen.ZeitenOpen.route) }
                )
            }
            // 737: open hours over all projects.
            composable(Screen.ZeitenOpen.route) {
                de.chc.rechnung.zeiten.ui.OpenHoursScreen(
                    onBack = { navController.back() },
                    onOpenProject = { id -> navController.go(Screen.ZeitenProject.withId(id)) },
                    onOpenInvoice = { invoiceId -> navController.go(Screen.InvoiceEditor.withId(invoiceId)) }
                )
            }
            composable(Screen.ZeitenProject.route) {
                val id = it.arguments?.getString("id")?.toLongOrNull() ?: 0L
                de.chc.rechnung.zeiten.ui.ProjectScreen(
                    id = id,
                    onBack = { navController.back() },
                    onEdit = { navController.go(Screen.ZeitenProjectEdit.withId(id)) },
                    onNewEntry = { navController.go(Screen.ZeitenEntry.withId(0L, id)) },
                    onOpenEntry = { entryId -> navController.go(Screen.ZeitenEntry.withId(entryId, id)) },
                    onOpenInvoice = { invoiceId -> navController.go(Screen.InvoiceEditor.withId(invoiceId)) },
                    onOpenOffer = { offerId -> navController.go(Screen.OfferEditor.withId(offerId)) },
                    onOpenOrder = { orderId -> navController.go(Screen.OrderEditor.withId(orderId)) }
                )
            }
            // Rule 3 on disk for the module's two editors (module session; types in Unfinished.TYPES).
            composable(Screen.ZeitenProjectEdit.route) { val id = it.arguments?.getString("id")?.toLongOrNull() ?: 0L
              PersistentEditor("project", id, { navController.back() }) {
                de.chc.rechnung.zeiten.ui.ProjectEditorScreen(
                    id = id,
                    onDone = { saved ->
                        // A new project opens right away; an edited one goes back to where it was opened.
                        if (id == 0L && saved != null && navController.previousBackStackEntry?.destination?.route != Screen.ZeitenEntry.route) {
                            navController.go(Screen.ZeitenProject.withId(saved)) { popUpTo(Screen.ZeitenProjectEdit.route) { inclusive = true } }
                        } else navController.back()
                    },
                    onNewCustomer = { navController.go(Screen.CustomerEditor.withId(0L)) }
                )
            } }
            composable(Screen.ZeitenEntry.route) { val entryId = it.arguments?.getString("id")?.toLongOrNull() ?: 0L
              PersistentEditor("timeentry", entryId, { navController.back() }) {
                de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen(
                    id = entryId,
                    projectId = it.arguments?.getString("projectId")?.toLongOrNull() ?: 0L,
                    onDone = { navController.back() },
                    onNewProject = { navController.go(Screen.ZeitenProjectEdit.withId(0L)) }
                )
            } }
            // 0.9.6: module "Belege & Ausgaben".
            composable(Screen.Belege.route) {
                de.chc.rechnung.belege.BelegeEntry.Overview(
                    onBack = { navController.back() },
                    onOpenExpense = { id -> navController.go(Screen.Expense.withId(id)) },
                    onOpenStatement = { id -> navController.go(Screen.Statement.withId(id)) }
                )
            }
            // Z 749: a bank statement shared to Kontor („Teilen“) – S's import and review page.
            composable(Screen.EingangKontoauszug.route) {
                val u = androidx.compose.runtime.remember { de.chc.rechnung.eingang.Eingang.abholen(de.chc.rechnung.eingang.Eingang.Ziel.KONTOAUSZUG) }
                if (u == null) LaunchedEffect(Unit) { navController.back() }
                else de.chc.rechnung.belege.BelegeEntry.StatementImport(u.uri, onClose = { navController.back() })
            }
            composable(Screen.BelegeStatements.route) {
                de.chc.rechnung.belege.BelegeEntry.Overview(
                    onBack = { navController.back() },
                    onOpenExpense = { id -> navController.go(Screen.Expense.withId(id)) },
                    onOpenStatement = { id -> navController.go(Screen.Statement.withId(id)) },
                    statementsTab = true
                )
            }
            composable(Screen.Expense.route) { PersistentEditor("expense", it.arguments?.getString("id")?.toLongOrNull() ?: 0L, { navController.back() }) {
                de.chc.rechnung.belege.BelegeEntry.ExpenseEditor(id = it.arguments?.getString("id")?.toLongOrNull() ?: 0L, onDone = { navController.back() })
            } }
            composable(Screen.Statement.route) { de.chc.rechnung.ui.components.DraftScope {
                de.chc.rechnung.belege.BelegeEntry.StatementEditor(id = it.arguments?.getString("id")?.toLongOrNull() ?: 0L, onDone = { navController.back() })
            } }

            composable(Screen.Invoices.route) {
                if (tablet) InvoicesTwoPane(navController, listWidth)
                else {
                    OnShortcut(Shortcut.NEW) { navController.go(Screen.InvoiceEditor.withId(0L)) }
                    InvoicesScreen(
                        onBack = { navController.back() },
                        onOpenInvoice = { id -> navController.go(Screen.InvoiceEditor.withId(id)) },
                        onOpenPreview = { id -> navController.go(Screen.InvoicePreview.withId(id)) },
                        onOpenImported = { id -> navController.go(Screen.ImportedInvoice.withId(id)) },
                        onImport = { navController.go(Screen.ImportInvoice.withCustomer(0L)) },
                        onOpenBackup = { navController.go(Screen.Backup.route) },
                        onOpenRecurring = { navController.go(Screen.Recurring.route) }
                    )
                }
            }
            composable(Screen.Recurring.route) {
                de.chc.rechnung.ui.screens.RecurringListScreen(
                    onBack = { navController.back() },
                    onOpenPlan = { id -> navController.go(Screen.RecurringEditor.withId(id)) },
                    onOpenDraft = { id -> navController.go(Screen.InvoiceEditor.withId(id)) }
                )
            }
            composable(Screen.RecurringEditor.route) {
                de.chc.rechnung.ui.screens.RecurringEditScreen(planId = it.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { navController.back() })
            }
            composable(Screen.ImportInvoice.route) {
                val customerId = it.arguments?.getIdArg() ?: 0L
                ImportInvoiceScreen(presetCustomerId = customerId, onDone = { navController.back() })
            }
            composable(Screen.ImportedInvoice.route) {
                val id = it.arguments?.getIdArg() ?: 0L
                ImportedInvoiceScreen(invoiceId = id, onBack = { navController.back() })
            }
            composable(Screen.InvoiceEditor.route) { PersistentEditor("invoice", it.arguments?.getIdArg() ?: 0L, { navController.back() }) {
                InvoiceEditorScreenRoute(navController)
            } }
            composable(Screen.InvoicePreview.route) {
                InvoicePreviewScreenRoute(navController)
            }

            composable(Screen.Offers.route) {
                if (tablet) OffersTwoPane(navController, listWidth)
                else {
                    OnShortcut(Shortcut.NEW) { navController.go(Screen.OfferEditor.withId(0L)) }
                    OffersScreen(onBack = { navController.back() }, onOpenOffer = { id -> navController.go(Screen.OfferEditor.withId(id)) })
                }
            }
            composable(Screen.OfferEditor.route) { PersistentEditor("offer", it.arguments?.getIdArg() ?: 0L, { navController.back() }) {
                val id = it.arguments?.getIdArg() ?: 0L
                OfferEditorScreen(
                    offerId = id,
                    onDone = { navController.back() },
                    onOpenInvoice = { invoiceId -> navController.go(Screen.InvoiceEditor.withId(invoiceId)) },
                    onOpenOffer = { newId ->
                        navController.go(Screen.OfferEditor.withId(newId)) { popUpTo(Screen.OfferEditor.route) { inclusive = true } }
                    },
                    onOpenProject = { projectId -> navController.go(Screen.ZeitenProject.withId(projectId)) },
                    onOpenOrder = { orderId -> navController.go(Screen.OrderEditor.withId(orderId)) }
                )
            } }

            composable(Screen.Orders.route) {
                if (tablet) OrdersTwoPane(navController, listWidth)
                else {
                    OnShortcut(Shortcut.NEW) { navController.go(Screen.OrderEditor.withId(0L)) }
                    OrdersScreen(onBack = { navController.back() }, onOpenOrder = { id -> navController.go(Screen.OrderEditor.withId(id)) })
                }
            }
            composable(Screen.OrderEditor.route) { PersistentEditor("order", it.arguments?.getIdArg() ?: 0L, { navController.back() }) {
                val id = it.arguments?.getIdArg() ?: 0L
                OrderEditorScreen(
                    orderId = id,
                    onDone = { navController.back() },
                    onOpenInvoice = openStoredInvoice(navController),
                    onOpenOrder = { newId -> navController.back(); navController.go(Screen.OrderEditor.withId(newId)) },
                    onOpenProject = { projectId -> navController.go(Screen.ZeitenProject.withId(projectId)) }
                )
            } }

            composable(Screen.Customers.route) {
                if (tablet) CustomersTwoPane(navController, listWidth)
                else {
                    OnShortcut(Shortcut.NEW) { navController.go(Screen.CustomerEditor.withId(0L)) }
                    CustomersScreen(
                        onOpenCustomer = { id -> navController.go(Screen.CustomerEditor.withId(id)) },
                        onOpenHistory = { id -> navController.go(Screen.CustomerHistory.withId(id)) },
                        onOpenContactsTransfer = { navController.go(Screen.ContactsTransfer.route) }
                    )
                }
            }
            composable(Screen.CustomerEditor.route) { PersistentEditor("customer", it.arguments?.getIdArg() ?: 0L, { navController.back() }) {
                CustomerEditorScreenRoute(navController)
            } }
            composable(Screen.CustomerHistory.route) {
                val id = it.arguments?.getIdArg() ?: 0L
                CustomerHistoryScreen(
                    customerId = id,
                    onBack = { navController.back() },
                    onOpenInvoice = openStoredInvoice(navController),
                    onOpenImported = { invoiceId -> navController.go(Screen.ImportedInvoice.withId(invoiceId)) },
                    onImport = { cid -> navController.go(Screen.ImportInvoice.withCustomer(cid)) },
                    onOpenProject = { projectId -> navController.go(Screen.ZeitenProject.withId(projectId)) },
                    onOpenOffer = { offerId -> navController.go(Screen.OfferEditor.withId(offerId)) },
                    onOpenOrder = { orderId -> navController.go(Screen.OrderEditor.withId(orderId)) }
                )
            }

            composable(Screen.Products.route) {
                // Opened from Optionen → Basisdaten (not via the rail): show ← back there (D26).
                val back: (() -> Unit)? = { navController.back() } // 743: always a page of Betrieb (rule 4)
                if (tablet) ProductsTwoPane(navController, back)
                else {
                    OnShortcut(Shortcut.NEW) { navController.go(Screen.ProductEditor.withId(0L)) }
                    ProductsScreen(
                        onOpenProduct = { id -> navController.go(Screen.ProductEditor.withId(id)) },
                        onOpenCategories = { navController.go(Screen.Categories.route) },
                        onOpenBasisdaten = { navController.go(Screen.Basisdaten.route) },
                        onBack = back
                    )
                }
            }
            composable(Screen.ProductEditor.route) { PersistentEditor("product", it.arguments?.getIdArg() ?: 0L, { navController.back() }) {
                ProductEditorScreenRoute(navController)
            } }
            composable(Screen.Categories.route) {
                CategoriesScreen(onBack = { navController.back() })
            }

            composable(Screen.Templates.route) {
                OnShortcut(Shortcut.NEW) { navController.go(Screen.TemplateEditor.withId(0L)) }
                val back: (() -> Unit)? = { navController.back() } // 743: always a page of Betrieb (rule 4)
                TemplatesScreen(onOpenTemplate = { id -> navController.go(Screen.TemplateEditor.withId(id)) }, onBack = back)
            }
            composable(Screen.TemplateEditor.route) {
                TemplateEditorScreenRoute(navController)
            }

            composable(Screen.Settings.route) { de.chc.rechnung.ui.components.DraftScope {
                SettingsScreen(
                    onOpenBasisdaten = { navController.go(Screen.Basisdaten.route) },
                    onOpenBackup = { navController.go(Screen.Backup.route) },
                    onOpenContacts = { navController.go(Screen.ContactsTransfer.route) },
                    onOpenTaxExport = { navController.go(Screen.TaxExport.route) },
                    onOpenPc = { navController.go(Screen.PcExport.route) },
                    onOpenNumberFormats = { navController.go(Screen.NumberFormats.route) },
                    onOpenBelege = { navController.go(Screen.Belege.route) },
                    onOpenZeiten = { navController.go(Screen.Zeiten.route) },
                    onOpenPakete = { navController.go(Screen.Pakete.route) },
                    onOpenDatev = { navController.go(Screen.Datev.route) },
                    onOpenReceived = { navController.go(Screen.ReceivedInvoices.route) },
                    onOpenLegal = { navController.go(Screen.Legal.route) },
                    onOpenTestArea = { navController.go(Screen.TestArea.route) },
                    onBack = { navController.back() }
                )
            } }
            composable(Screen.SettingsForInvoice.route) { de.chc.rechnung.ui.components.DraftScope {
                SettingsScreen(
                    onOpenNumberFormats = { navController.go(Screen.NumberFormats.route) },
                    onBack = { navController.back() },
                    onCompleteReturn = { navController.back() }
                )
            } }
            composable(Screen.SettingsDisplay.route) { de.chc.rechnung.ui.components.DraftScope {
                SettingsScreen(onBack = { navController.back() }, initialTab = 1)
            } }
            composable(Screen.Legal.route) {
                LegalScreen(onBack = { navController.back() }, onOpenDoc = { doc -> navController.go(Screen.LegalDoc.withDoc(doc)) })
            }
            composable(Screen.LegalDoc.route) {
                LegalDocScreen(docId = it.arguments?.getString("docId").orEmpty(), onBack = { navController.back() })
            }
            composable(Screen.Backup.route) { BackupScreen(onBack = { navController.back() }, onOpenLog = { navController.go(Screen.ExportLog.route) }, onSetUp = { navController.go(Screen.BackupWizard.route) }) }
            composable(Screen.BackupWizard.route) { de.chc.rechnung.ui.screens.BackupWizardScreen(onDone = { navController.back() }) }
            composable(Screen.ExportLog.route) { de.chc.rechnung.ui.screens.ExportLogScreen(onBack = { navController.back() }) }
            composable(Screen.TestArea.route) { de.chc.rechnung.ui.screens.TestAreaScreen(onBack = { navController.back() }) }
            composable(Screen.ReceivedInvoices.route) {
                de.chc.rechnung.ui.screens.ReceivedInvoicesScreen(onBack = { navController.back() }, onOpen = { id -> navController.go(Screen.ReceivedInvoice.withId(id)) })
            }
            composable(Screen.ReceivedInvoice.route) {
                de.chc.rechnung.ui.screens.ReceivedInvoiceScreen(id = it.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { navController.back() })
            }
            composable(Screen.TaxExport.route) {
                TaxAdvisorExportScreen(
                    onBack = { navController.back() },
                    onOpenInvoice = { id -> navController.go(Screen.InvoicePreview.withId(id)) },
                    onOpenReceived = { id -> navController.go(Screen.ReceivedInvoice.withId(id)) },
                    onOpenBackup = { navController.go(Screen.Backup.route) },
                    onOpenDatev = { navController.go(Screen.Datev.route) },
                    onOpenBelege = { navController.go(Screen.BelegeStatements.route) }
                )
            }
            composable(Screen.NumberFormats.route) { de.chc.rechnung.ui.screens.NumberFormatScreen(onBack = { navController.back() }) }
            composable(Screen.PcExport.route) { de.chc.rechnung.ui.screens.PcExportScreen(onBack = { navController.back() }, onOpenBackup = { navController.go(Screen.Backup.route) }) }
            composable(Screen.Datev.route) { de.chc.rechnung.ui.screens.DatevSettingsScreen(onBack = { navController.back() }) }
            composable(Screen.ContactsTransfer.route) { ContactsTransferScreen(onBack = { navController.back() }) }
            composable(Screen.Basisdaten.route) {
                BasisdatenScreen(
                    onBack = { navController.back() },
                    onOpenTemplates = { navController.go(Screen.Templates.route) },
                    onOpenCatalog = { name -> navController.go(Screen.Catalog.withName(name)) },
                    onOpenProducts = { navController.go(Screen.Products.route) }
                )
            }
            composable(Screen.Catalog.route) {
                val name = it.arguments?.getString("catalogName").orEmpty()
                CatalogOptionsScreen(catalogName = name, onBack = { navController.back() })
            }
        }
        // 743 (menu B): Start stays at the bottom of the stack; the landing page "Rechnungen" opens Verkauf →
        // Rechnungen in the same frame the graph is set (SideEffect, not a later LaunchedEffect), so nothing can
        // run in between.
        androidx.compose.runtime.SideEffect {
            if (landing == "INVOICES" && !openedLanding.value) {
                openedLanding.value = true
                de.chc.rechnung.ui.navigation.TabNavigation.openInTab(navController, Screen.Verkauf.route, Screen.Invoices.route)
            }
        }
    }
}

// --- Tablet: list on the left, the opened item on the right (see ui.components.TwoPane). ---

@Composable
private fun DetailPaneShortcuts(stack: DetailStack) {
    OnShortcut(Shortcut.ESCAPE, enabled = !stack.isEmpty) { stack.pop() }
}

@Composable
private fun InvoicesTwoPane(navController: NavHostController, listWidth: androidx.compose.ui.unit.Dp) {
    val stack = rememberDetailStack("invoices")
    OnShortcut(Shortcut.NEW) { stack.reset("editor:0") }
    ListDetailLayout(
        listWidth = listWidth,
        list = {
            InvoicesScreen(
                        onBack = { navController.back() },
                onOpenInvoice = { id -> stack.reset("editor:$id") },
                onOpenPreview = { id -> stack.reset("preview:$id") },
                onOpenImported = { id -> stack.reset("imported:$id") },
                onImport = { stack.reset("import:0") },
                onOpenBackup = { navController.go(Screen.Backup.route) },
                onOpenRecurring = { navController.go(Screen.Recurring.route) },
                selectedId = stack.selectedId
            )
        },
        detail = stack.top?.let { entry ->
            {
                DetailPaneShortcuts(stack)
                val id = DetailStack.idOf(entry)
                key(entry) {
                    when (DetailStack.kindOf(entry)) {
                        "editor" -> PersistentEditor("invoice", id, { stack.pop() }, storeKey = "draft:invoices:$entry") { InvoiceEditorScreen(
                            invoiceId = id,
                            onDone = { stack.pop() },
                            onOpenSettings = { navController.go(Screen.SettingsForInvoice.route) },
                            onPreview = { previewId ->
                                // A new invoice now has an id: keep the editor below the preview pointing at it.
                                if (id == 0L) stack.replaceTop("editor:$previewId")
                                stack.push("preview:$previewId")
                            }
                        ) }
                        "preview" -> InvoicePreviewScreen(
                            invoiceId = id,
                            onBack = { stack.pop() },
                            onDuplicated = { newId -> stack.reset("editor:$newId") },
                            onOpenInvoice = { otherId -> stack.reset("preview:$otherId") },
                            // Opened from the list (bottom of the stack): the read-only details are one step further.
                            onOpenDetails = if (stack.entries.size == 1) ({ stack.push("editor:$id") }) else null
                        )
                        "imported" -> ImportedInvoiceScreen(invoiceId = id, onBack = { stack.pop() })
                        "import" -> ImportInvoiceScreen(presetCustomerId = id, onDone = { stack.pop() })
                    }
                }
            }
        },
        emptyText = "Rechnung links auswählen oder mit + (Strg + N) eine neue anlegen."
    )
}

@Composable
private fun OffersTwoPane(navController: NavHostController, listWidth: androidx.compose.ui.unit.Dp) {
    val stack = rememberDetailStack("offers")
    OnShortcut(Shortcut.NEW) { stack.reset("editor:0") }
    ListDetailLayout(
        listWidth = listWidth,
        list = {
            OffersScreen(onBack = { navController.back() }, onOpenOffer = { id -> stack.reset("editor:$id") }, selectedId = stack.selectedId)
        },
        detail = stack.top?.let { entry ->
            {
                DetailPaneShortcuts(stack)
                val id = DetailStack.idOf(entry)
                key(entry) {
                    PersistentEditor("offer", id, { stack.pop() }, storeKey = "draft:offers:$entry") { OfferEditorScreen(
                        offerId = id,
                        onDone = { stack.pop() },
                        onOpenInvoice = { invoiceId -> navController.go(Screen.InvoiceEditor.withId(invoiceId)) },
                        onOpenOffer = { newId -> stack.reset("editor:$newId") },
                        onOpenOrder = { orderId -> navController.go(Screen.OrderEditor.withId(orderId)) }
                    ) }
                }
            }
        },
        emptyText = "Angebot links auswählen oder mit + (Strg + N) ein neues anlegen."
    )
}

@Composable
private fun OrdersTwoPane(navController: NavHostController, listWidth: androidx.compose.ui.unit.Dp) {
    val stack = rememberDetailStack("orders")
    OnShortcut(Shortcut.NEW) { stack.reset("editor:0") }
    ListDetailLayout(
        listWidth = listWidth,
        list = {
            OrdersScreen(onBack = { navController.back() }, onOpenOrder = { id -> stack.reset("editor:$id") }, selectedId = stack.selectedId)
        },
        detail = stack.top?.let { entry ->
            {
                DetailPaneShortcuts(stack)
                val id = DetailStack.idOf(entry)
                key(entry) {
                    PersistentEditor("order", id, { stack.pop() }, storeKey = "draft:orders:$entry") { OrderEditorScreen(
                        orderId = id,
                        onDone = { stack.pop() },
                        onOpenInvoice = openStoredInvoice(navController),
                        onOpenOrder = { newId -> stack.reset("editor:$newId") },
                        onOpenProject = { projectId -> navController.go(Screen.ZeitenProject.withId(projectId)) }
                    ) }
                }
            }
        },
        emptyText = "Auftrag links auswählen oder mit + (Strg + N) einen neuen anlegen."
    )
}

@Composable
private fun CustomersTwoPane(navController: NavHostController, listWidth: androidx.compose.ui.unit.Dp) {
    val stack = rememberDetailStack("customers")
    OnShortcut(Shortcut.NEW) { stack.reset("customer:0") }
    ListDetailLayout(
        listWidth = listWidth,
        list = {
            CustomersScreen(
                onOpenCustomer = { id -> stack.reset("customer:$id") },
                onOpenHistory = { id -> stack.reset("history:$id") },
                onOpenContactsTransfer = { navController.go(Screen.ContactsTransfer.route) },
                selectedId = stack.selectedId
            )
        },
        detail = stack.top?.let { entry ->
            {
                DetailPaneShortcuts(stack)
                val id = DetailStack.idOf(entry)
                key(entry) {
                    when (DetailStack.kindOf(entry)) {
                        "customer" -> PersistentEditor("customer", id, { stack.pop() }, storeKey = "draft:customers:$entry") { CustomerEditorScreen(
                            customerId = id,
                            onDone = { stack.pop() },
                            onOpenHistory = { cid -> stack.push("history:$cid") }
                        ) }
                        "history" -> CustomerHistoryScreen(
                            customerId = id,
                            onBack = { stack.pop() },
                            onOpenInvoice = openStoredInvoice(navController),
                            onOpenImported = { invoiceId -> navController.go(Screen.ImportedInvoice.withId(invoiceId)) },
                            onImport = { cid -> navController.go(Screen.ImportInvoice.withCustomer(cid)) },
                            onOpenProject = { projectId -> navController.go(Screen.ZeitenProject.withId(projectId)) },
                            onOpenOffer = { offerId -> navController.go(Screen.OfferEditor.withId(offerId)) },
                            onOpenOrder = { orderId -> navController.go(Screen.OrderEditor.withId(orderId)) }
                        )
                    }
                }
            }
        },
        emptyText = "Kunden links auswählen oder mit + (Strg + N) einen neuen anlegen."
    )
}

@Composable
private fun ProductsTwoPane(navController: NavHostController, onBack: (() -> Unit)? = null) {
    val stack = rememberDetailStack("products")
    OnShortcut(Shortcut.NEW) { stack.reset("product:0") }
    ListDetailLayout(
        listWidth = null,
        list = {
            ProductsScreen(
                onOpenProduct = { id -> stack.reset("product:$id") },
                onOpenCategories = { navController.go(Screen.Categories.route) },
                onOpenBasisdaten = { navController.go(Screen.Basisdaten.route) },
                selectedId = stack.selectedId,
                onBack = onBack
            )
        },
        detail = stack.top?.let { entry ->
            {
                DetailPaneShortcuts(stack)
                key(entry) {
                    PersistentEditor("product", DetailStack.idOf(entry), { stack.pop() }, storeKey = "draft:products:$entry") {
                        ProductEditorScreen(productId = DetailStack.idOf(entry), onDone = { stack.pop() })
                    }
                }
            }
        },
        emptyText = "Preise links direkt in der Preistabelle eintippen.\nEine Position antippen, um Einheit und Steuersatz zu bearbeiten, oder mit + eine neue anlegen."
    )
}

/**
 * 744 (interface rule 3): an editor whose unfinished input is kept on disk – one per form type – and in the form again when it
 * is opened (773: the line under the title bar says so). Saved changes of an existing record are only offered while it can still be
 * edited (an invoice without a number, an offer draft, an unconfirmed order …).
 */
@Composable
private fun PersistentEditor(type: String, id: Long, onBack: () -> Unit, storeKey: String? = null, content: @Composable () -> Unit) {
    val app = de.chc.rechnung.ui.rechnungApp()
    // 747 (module session, Claas 17.12.): free version – a new customer only while one of the free ones is left.
    if (type == "customer" && id == 0L && de.chc.rechnung.domain.Kostenlos.aktiv) {
        val free by androidx.compose.runtime.produceState<Boolean?>(null) { value = de.chc.rechnung.domain.Kostenlos.kundeMoeglich(app) }
        when (free) {
            null -> return
            false -> { de.chc.rechnung.ui.screens.KostenlosGrenzeScreen(onBack); return }
            true -> Unit
        }
    }
    de.chc.rechnung.ui.components.DraftScope(
        persistAs = type, recordId = id, onBack = onBack, storeKey = storeKey,
        stillEditable = { rid -> de.chc.rechnung.ui.screens.editableNow(app, type, rid) }, content = content
    )
}

// --- Small route wrappers that pull the Long id argument out of the back stack entry. ---
// Kept separate from NavHost{} bodies above to keep argument parsing in one obvious place per screen.

@Composable
private fun InvoiceEditorScreenRoute(navController: NavHostController) {
    val id = navController.currentBackStackEntry?.arguments?.getIdArg() ?: 0L
    InvoiceEditorScreen(
        invoiceId = id,
        onDone = { navController.back() },
        onOpenSettings = { navController.go(Screen.SettingsForInvoice.route) },
        onPreview = { previewId ->
            // A new invoice now has an id: replace "new" by that invoice, so "back" from the preview returns to it.
            if (id == 0L) navController.go(Screen.InvoiceEditor.withId(previewId)) { popUpTo(Screen.InvoiceEditor.route) { inclusive = true } }
            navController.go(Screen.InvoicePreview.withId(previewId))
        }
    )
}

/**
 * An invoice opened from an order or from a customer's history (772): without a number it opens in the editor, where it can be
 * finished; with one its preview opens. The page can still know a draft that has been deleted since: that one is not opened.
 */
@Composable
private fun openStoredInvoice(navController: NavHostController): (Long) -> Unit {
    val app = de.chc.rechnung.ui.rechnungApp()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    return { id ->
        scope.launch {
            val invoice = app.database.invoiceDao().getById(id)
            when {
                invoice == null -> de.chc.rechnung.ui.screens.toastOnMain(app, "Diese Rechnung gibt es nicht mehr.")
                invoice.isImported -> navController.go(Screen.ImportedInvoice.withId(id)) { launchSingleTop = true }
                invoice.invoiceNumber == null -> navController.go(Screen.InvoiceEditor.withId(id)) { launchSingleTop = true }
                else -> navController.go(Screen.InvoicePreview.withId(id)) { launchSingleTop = true }
            }
        }
    }
}

@Composable
private fun InvoicePreviewScreenRoute(navController: NavHostController) {
    val id = navController.currentBackStackEntry?.arguments?.getIdArg() ?: 0L
    val fromEditor = navController.previousBackStackEntry?.destination?.route == Screen.InvoiceEditor.route
    InvoicePreviewScreen(
        invoiceId = id,
        onBack = { navController.back() },
        onDuplicated = { newId ->
            navController.go(Screen.InvoiceEditor.withId(newId)) {
                popUpTo(Screen.Invoices.route)
            }
        },
        onOpenInvoice = { otherId -> navController.go(Screen.InvoicePreview.withId(otherId)) { popUpTo(Screen.Invoices.route) } },
        onOpenDetails = if (fromEditor) null else ({ navController.go(Screen.InvoiceEditor.withId(id)) })
    )
}

@Composable
private fun CustomerEditorScreenRoute(navController: NavHostController) {
    val id = navController.currentBackStackEntry?.arguments?.getIdArg() ?: 0L
    CustomerEditorScreen(
        customerId = id,
        onDone = { navController.back() },
        onOpenHistory = { customerId -> navController.go(Screen.CustomerHistory.withId(customerId)) }
    )
}

@Composable
private fun ProductEditorScreenRoute(navController: NavHostController) {
    val id = navController.currentBackStackEntry?.arguments?.getIdArg() ?: 0L
    ProductEditorScreen(productId = id, onDone = { navController.back() })
}

@Composable
private fun TemplateEditorScreenRoute(navController: NavHostController) {
    val id = navController.currentBackStackEntry?.arguments?.getIdArg() ?: 0L
    TemplateEditorScreen(templateId = id, onDone = { navController.back() })
}

private fun Bundle.getIdArg(): Long {
    // All of our routes encode the id as the final "/{id}" path segment, which
    // Navigation-Compose exposes as a String argument named after the segment
    // placeholder. Since every route below only has one placeholder, we can
    // fetch it generically by trying the known argument names.
    for (key in listOf("invoiceId", "orderId", "offerId", "customerId", "productId", "templateId")) {
        getString(key)?.toLongOrNull()?.let { return it }
    }
    return 0L
}

/** Files handed to the app by other apps ("Öffnen mit", "Teilen"), picked up by [RechnungAppRoot]. */
internal object IncomingFiles {
    /** 727 (review L6): incoming files above this size are refused instead of read into memory. */
    const val MAX_BYTES = de.chc.rechnung.data.FileLimits.DOCUMENT

    /** A parsed incoming file waiting for "Speichern / Verwerfen" (review M4). */
    class Pending(val bytes: ByteArray, val name: String, val invoice: de.chc.rechnung.einvoice.EInvoiceReader.Invoice)

    /** Reads at most [max] bytes; null if the stream is longer. */
    fun readCapped(input: java.io.InputStream, max: Long = MAX_BYTES): ByteArray? = de.chc.rechnung.data.FileLimits.readCapped(input, max)

    /** A file handed on by [OpenFileActivity]. */
    const val EXTRA_FILE = "de.chc.kontor.extra.FILE"

    /** The file saved by a Kontor window that Android ended before anybody took it. */
    fun waitingIn(saved: Bundle): android.net.Uri? =
        if (android.os.Build.VERSION.SDK_INT >= 33) saved.getParcelable(EXTRA_FILE, android.net.Uri::class.java)
        else @Suppress("DEPRECATION") saved.getParcelable(EXTRA_FILE)

    /** Waits here until the Kontor window the user looks at takes it. */
    val uri = kotlinx.coroutines.flow.MutableStateFlow<android.net.Uri?>(null)

    fun offer(intent: android.content.Intent?) { fileOf(intent)?.let { uri.value = it } }

    /** The file an intent brings along; null if it brings none. */
    fun fileOf(intent: android.content.Intent?): android.net.Uri? = runCatching {
        fun extra(name: String): android.net.Uri? =
            if (android.os.Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(name, android.net.Uri::class.java)
            else @Suppress("DEPRECATION") intent?.getParcelableExtra(name)
        when (intent?.action) {
            android.content.Intent.ACTION_VIEW -> intent.data
            android.content.Intent.ACTION_SEND -> extra(android.content.Intent.EXTRA_STREAM)
            else -> extra(EXTRA_FILE)
        }
    }.getOrNull()
}

/** Icons of the extra apps in Mehr › Zusatz-Apps (storyboard proposal 4). */
private fun moduleIcon(m: de.chc.rechnung.verbund.ModuleApps.ModuleApp) = when (m) {
    de.chc.rechnung.verbund.ModuleApps.BELEGE -> Icons.Filled.Receipt
    de.chc.rechnung.verbund.ModuleApps.ZEITEN -> Icons.Filled.Schedule
    de.chc.rechnung.verbund.ModuleApps.SCANNER -> Icons.Filled.DocumentScanner
    de.chc.rechnung.verbund.ModuleApps.TERMINE -> Icons.Filled.Event
    else -> Icons.Filled.ShoppingCart
}
