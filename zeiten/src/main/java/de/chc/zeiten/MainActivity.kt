package de.chc.zeiten

import de.chc.rechnung.ui.theme.installKontorSplash
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import de.chc.rechnung.ui.components.absence
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.Text
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.ui.theme.LocalDarkTheme
import de.chc.rechnung.zeiten.ui.OpenHoursScreen
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.ProjectScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import de.chc.rechnung.zeiten.ui.ZeitenScreen
import de.chc.verbund.KontorClient
import de.chc.verbund.Verbund
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import de.chc.verbund.KontorZeitenContract as C

/**
 * Zeiten & Projekte as its own app: the same screens as in Kontor; since M #41 every project and hour is stored in
 * Kontor's database, customers, offers, orders and hourly items are read over the Verbund, invoices are made by Kontor.
 * A handful of screens, so a small saveable back stack instead of a navigation graph.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installKontorSplash(savedInstanceState) // start screen like Kontor (M #40)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RechnungTheme { ZeitenAppRoot(onExit = { finish() }, start = startFrom(intent)) } }
    }

    /** Kontor's offer/order screen sent us here (after the move): the project for it is made or opened here. */
    private fun startFrom(intent: Intent?): Pair<String, Long>? = when {
        intent == null -> null
        intent.hasExtra(EXTRA_OFFER_ID) -> "offer" to intent.getLongExtra(EXTRA_OFFER_ID, 0L)
        intent.hasExtra(EXTRA_ORDER_ID) -> "order" to intent.getLongExtra(EXTRA_ORDER_ID, 0L)
        // Kontor's „Zeit erfassen“ (storyboard proposal 1): straight into a new entry.
        intent.getStringExtra(de.chc.verbund.Verbund.EXTRA_START) == de.chc.verbund.Verbund.START_NEW -> "new" to 0L
        else -> null
    }

    companion object {
        // Same names as Kontor's ZeitenMoved.EXTRA_*.
        const val EXTRA_OFFER_ID = "de.chc.zeiten.extra.OFFER_ID"
        const val EXTRA_ORDER_ID = "de.chc.zeiten.extra.ORDER_ID"
    }
}

/** One page of the back stack: kind + ids ("project:5", "entry:0:5" = new entry in project 5). */
private fun page(kind: String, vararg ids: Long) = (listOf(kind) + ids.map { it.toString() }).joinToString(":")

@Composable
fun ZeitenAppRoot(onExit: () -> Unit, start: Pair<String, Long>? = null) = DarkBackground { ZeitenAppPages(onExit, start) }

/**
 * The window behind the app is always light, whatever the look chosen in Kontor. In dark mode this paints everything
 * that no page covers (beside or below a page, around a notice). Light mode keeps the window as it is.
 */
@Composable
private fun DarkBackground(content: @Composable () -> Unit) {
    val dark = LocalDarkTheme.current
    Surface(
        Modifier.fillMaxSize(),
        color = if (dark) MaterialTheme.colorScheme.background else Color.Transparent,
        contentColor = if (dark) MaterialTheme.colorScheme.onBackground else LocalContentColor.current,
        content = content,
    )
}

@Composable
private fun ZeitenAppPages(onExit: () -> Unit, start: Pair<String, Long>?) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var kontor by rememberSaveable { mutableStateOf<de.chc.verbund.KontorConnection.State?>(null) }
    val retries by de.chc.verbund.KontorConnection.retries.collectAsState()
    LaunchedEffect(lifecycle, retries) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val before = kontor
            kontor = withContext(Dispatchers.IO) { KontorStatus.probe(context) }
            // Back after Kontor was installed or updated: what was read without it is read again, no old notice stays.
            if (before != null && before != de.chc.verbund.KontorConnection.State.CONNECTED && kontor == de.chc.verbund.KontorConnection.State.CONNECTED) de.chc.verbund.KontorConnection.retry()
            val settings = (context.applicationContext as de.chc.rechnung.RechnungApp).settingsRepository
            withContext(Dispatchers.IO) {
                when (kontor) {
                    de.chc.verbund.KontorConnection.State.CONNECTED -> {
                        // The Kleinunternehmer flag is Kontor's (shown in the entry form's rate hint).
                        KontorClient.kleinunternehmer(context)?.let { settings.setKleinunternehmer(it) }
                        // The look follows the user's Kontor (style, dark mode, font), like the Belege app (M #37).
                        KontorLook.fromKontor(context)?.forEach { (k, v) -> settings.setUiChoice(k, v) }
                    }
                    de.chc.verbund.KontorConnection.State.MISSING -> KontorLook.CHOICES.forEach { (k, v) -> settings.setUiChoice(k, v) }
                    else -> Unit // „other version“ keeps the last copy
                }
            }
        }
    }
    // M #41: the data lives in Kontor. Without Kontor there is nothing to show or save: a calm full-page hint.
    // Projects and hours still in this app's old database go back to Kontor first (nothing else until then).
    var pending by remember { mutableStateOf<de.chc.rechnung.zeiten.ZeitenTransfer.Summary?>(null) }
    var refresh by remember { mutableStateOf(0) }
    val handedBack by KontorHandback.finished.collectAsState()
    LaunchedEffect(kontor, refresh, handedBack) {
        pending = if (kontor == de.chc.verbund.KontorConnection.State.CONNECTED) withContext(Dispatchers.IO) { runCatching { KontorHandback.pending(context) }.getOrNull() } else null
    }
    if (kontor != null && kontor != de.chc.verbund.KontorConnection.State.CONNECTED) {
        BackHandler { onExit() }
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) { KontorNotice(kontor!!) }
        return
    }
    pending?.let { p ->
        BackHandler { onExit() }
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) { HandbackCard(p) { refresh++ } }
        return
    }
    var stack by rememberSaveable { mutableStateOf(listOf("home")) }
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(start, kontor) {
        if (started || start == null || kontor != de.chc.verbund.KontorConnection.State.CONNECTED) return@LaunchedEffect
        started = true
        // Only the form on the stack: Back from it returns to Kontor.
        if (start.first == "new") { stack = listOf(page("entry", 0, 0)); return@LaunchedEffect }
        val app = context.applicationContext as de.chc.rechnung.RechnungApp
        val pid = runCatching {
            if (start.first == "offer") de.chc.rechnung.zeiten.Zeiten.projectFromOffer(app, start.second) else de.chc.rechnung.zeiten.Zeiten.projectFromOrder(app, start.second)
        }.getOrNull()
        if (pid != null) stack = listOf("home", page("project", pid))
    }
    val push: (String) -> Unit = { stack = stack + it }
    val pop: () -> Unit = { if (stack.size > 1) stack = stack.dropLast(1) else onExit() }
    BackHandler { pop() }
    val openKontor = { openKontor(context) }
    val openRecord = { kind: String, id: Long -> openKontor(context, kind, id) }
    val top = stack.last().split(":")
    val ids = top.drop(1).map { it.toLong() }
    // Typed input survives rotation and, from disk, the app being ended – the same way as in Kontor.
    val app = context.applicationContext as de.chc.rechnung.RechnungApp
    de.chc.rechnung.ui.components.ForgetClosedDrafts(stack.filter { it.startsWith("projectEdit:") || it.startsWith("entry:") })
    de.chc.rechnung.ui.components.WithKontorRetry("Zeiten & Projekte") { when (top[0]) {
        "home" -> Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                // 773 (A3): input that still waits to be saved is listed on the start page.
                androidx.compose.runtime.CompositionLocalProvider(de.chc.rechnung.ui.components.LocalStartGroup provides {
                    val waiting = de.chc.rechnung.ui.components.rememberWaiting(setOf("project", "timeentry")) { slot -> aboutWaiting(app, slot) }
                    de.chc.rechnung.ui.components.WaitingGroup(waiting.orEmpty()) {
                        push(if (it.type == "project") page("projectEdit", it.recordId) else page("entry", it.recordId, 0))
                    }
                }) {
                    ZeitenScreen(
                        onBack = onExit,
                        onOpenProject = { push(page("project", it)) },
                        onNewProject = { push(page("projectEdit", 0)) },
                        onNewEntry = { push(page("entry", 0, 0)) },
                        onOpenOpenHours = { push("open") },
                    )
                }
            }
            // Licence list: a quiet link below the shared home screen (that screen comes from Kontor's code).
            androidx.compose.material3.TextButton(onClick = { push("licenses") }, modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally)) {
                androidx.compose.material3.Text("Open-Source-Lizenzen", style = MaterialTheme.typography.labelMedium)
            }
        }
        "project" -> ProjectScreen(
            id = ids[0], onBack = pop, onEdit = { push(page("projectEdit", ids[0])) },
            onNewEntry = { push(page("entry", 0, ids[0])) }, onOpenEntry = { push(page("entry", it, ids[0])) },
            onOpenInvoice = { openRecord(C.KIND_INVOICE, it) }, onOpenOffer = { openRecord(C.KIND_OFFER, it) }, onOpenOrder = { openRecord(C.KIND_ORDER, it) },
        )
        "projectEdit" -> KeptEditor("project", ids[0], stack.last(), pop, { rid, loaded -> app.database.projectDao().getById(rid)?.let { it.createdAt == (loaded as? de.chc.rechnung.zeiten.Project)?.createdAt } == true }) {
            ProjectEditorScreen(
                id = ids[0],
                onDone = { saved -> stack = stack.dropLast(1).let { s -> if (ids[0] == 0L && saved != null) s + page("project", saved) else s } },
                onNewCustomer = openKontor,
            )
        }
        // A billed time entry is locked, so its unfinished changes are dropped.
        "entry" -> KeptEditor("timeentry", ids[0], stack.last(), pop, { rid, loaded -> app.database.timeEntryDao().getById(rid)?.let { !it.isBilled && it.createdAt == (loaded as? de.chc.rechnung.zeiten.TimeEntry)?.createdAt } == true }) {
            TimeEntryEditorScreen(id = ids[0], projectId = ids[1], onDone = pop, onNewProject = { push(page("projectEdit", 0)) })
        }
        "open" -> OpenHoursScreen(onBack = pop, onOpenProject = { push(page("project", it)) }, onOpenInvoice = { openRecord(C.KIND_INVOICE, it) })
        "licenses" -> LicensesScreen(onBack = pop)
        else -> stack = listOf("home")
    } }
}

/** 773 (A3): the name of the project a waiting input belongs to; null if its record can no longer be saved. */
private suspend fun aboutWaiting(app: de.chc.rechnung.RechnungApp, slot: de.chc.rechnung.ui.components.Unfinished.Slot): String? {
    fun value(name: String) = de.chc.rechnung.ui.components.Unfinished.value(slot, name)
    if (slot.type == "project") {
        if (slot.recordId != 0L && app.database.projectDao().getById(slot.recordId) == null) return null
        return value("name") as? String ?: ""
    }
    if (slot.recordId != 0L && app.database.timeEntryDao().getById(slot.recordId)?.isBilled != false) return null
    return (value("project") as? Long)?.let { app.database.projectDao().getById(it)?.name } ?: ""
}

@Composable
private fun KeptEditor(type: String, id: Long, key: String, onBack: () -> Unit, sameRecord: suspend (Long, Any?) -> Boolean, content: @Composable () -> Unit) =
    androidx.compose.runtime.key(key) {
        de.chc.rechnung.ui.components.DraftScope(persistAs = type, recordId = id, onBack = onBack, storeKey = key, sameRecord = sameRecord, content = content)
    }

/**
 * Customers, offers, orders and invoices are Kontor's: open that record in Kontor (signature-protected entry);
 * with an older Kontor (no entry) or an untrusted one, just open Kontor – or its Play page when it is missing.
 */
private fun openKontor(context: Context, kind: String? = null, id: Long = 0L) = de.chc.verbund.KontorClient.openInKontor(context, kind, id)

/** Without Kontor: Zeiten & Projekte keeps everything in Kontor (M #41); the shared notice (storyboard proposal 3). */
@Composable
private fun KontorNotice(state: de.chc.verbund.KontorConnection.State) {
    val context = LocalContext.current
    de.chc.rechnung.ui.components.KontorNoticeCard(
        appName = "Zeiten & Projekte",
        absence = state.absence() ?: de.chc.rechnung.ui.components.KontorAbsence.SILENT,
        onInstall = { de.chc.verbund.Verbund.openKontorStorePage(context) },
    )
}

/** „Daten an Kontor zurückgeben“ (M #41.2): projects and hours from the app's old own database go to Kontor, checked, then removed here. */
@Composable
private fun HandbackCard(pending: de.chc.rechnung.zeiten.ZeitenTransfer.Summary, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val projects = if (pending.projects == 1) "1 Projekt" else "${pending.projects} Projekte"
    val entries = if (pending.entries == 1) "1 Zeiteintrag" else "${pending.entries} Zeiteinträgen"
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Daten an Kontor zurückgeben", fontWeight = FontWeight.Bold)
            Text(
                "Zeiten & Projekte speichert jetzt alles in Kontor – so ist alles in einer Datensicherung. In dieser App liegen noch " +
                    "$projects mit $entries. Geben Sie alles an Kontor zurück; danach erfassen Sie wie gewohnt hier.",
                style = MaterialTheme.typography.bodyMedium
            )
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Button(enabled = !busy, onClick = {
                busy = true; problem = null
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { KontorHandback.run(context) } }
                    busy = false
                    r.onSuccess { onDone() }.onFailure {
                        problem = if (it is KontorHandback.Mismatch || it is de.chc.rechnung.data.KontorRefused) it.message
                        else "Zurückgeben hat gerade nicht geklappt. Hier ist nichts gelöscht – bitte versuchen Sie es noch einmal."
                    }
                }
            }) { Text(if (busy) "Wird zurückgegeben …" else "Jetzt an Kontor zurückgeben") }
        }
    }
}

/** The licences of everything the Zeiten app ships (assets/licenses/NOTICE.txt). */
@androidx.compose.runtime.Composable
private fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val text = remember { runCatching { context.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() } }.getOrDefault("") }
    androidx.compose.material3.Scaffold(topBar = {
        de.chc.rechnung.ui.components.TopAppBar(
            title = { androidx.compose.material3.Text("Open-Source-Lizenzen") },
            navigationIcon = {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, "Zurück")
                }
            },
        )
    }) { pad ->
        androidx.compose.foundation.text.selection.SelectionContainer {
            androidx.compose.material3.Text(text, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(pad).fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp))
        }
    }
}
