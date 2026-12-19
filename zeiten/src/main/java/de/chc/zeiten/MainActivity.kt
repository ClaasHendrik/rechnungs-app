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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.Text
import de.chc.rechnung.ui.theme.RechnungTheme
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
 * Zeiten & Projekte as its own app, step 1: the same screens as in Kontor on the app's own database; Kontor's
 * customers, offers, orders and hourly items are read over the Verbund, invoices are made by Kontor.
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
fun ZeitenAppRoot(onExit: () -> Unit, start: Pair<String, Long>? = null) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var kontor by rememberSaveable { mutableStateOf<KontorStatus.State?>(null) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            kontor = withContext(Dispatchers.IO) { KontorStatus.probe(context) }
            val settings = (context.applicationContext as de.chc.rechnung.RechnungApp).settingsRepository
            withContext(Dispatchers.IO) {
                when (kontor) {
                    KontorStatus.State.CONNECTED -> {
                        // The Kleinunternehmer flag is Kontor's (shown in the entry form's rate hint).
                        KontorClient.kleinunternehmer(context)?.let { settings.setKleinunternehmer(it) }
                        // The look follows the user's Kontor (style, dark mode, font), like the Belege app (M #37).
                        KontorLook.fromKontor(context)?.forEach { (k, v) -> settings.setUiChoice(k, v) }
                    }
                    KontorStatus.State.MISSING -> KontorLook.CHOICES.forEach { (k, v) -> settings.setUiChoice(k, v) }
                    else -> Unit // „other version“ keeps the last copy
                }
            }
        }
    }
    // Connected: does Kontor still hold Zeiten data that is not here yet? (checked with the Kontor state)
    var offer by remember { mutableStateOf<ZeitenHandover.Offer>(ZeitenHandover.Offer.None) }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(kontor, refresh) {
        offer = if (kontor == KontorStatus.State.CONNECTED) withContext(Dispatchers.IO) { runCatching { ZeitenHandover.offer(context) }.getOrDefault(ZeitenHandover.Offer.None) }
        else ZeitenHandover.Offer.None
    }
    // New entries wait for the take-over, so ids stay the same in both apps (same rule as the Belege app).
    (offer as? ZeitenHandover.Offer.Take)?.let { take ->
        BackHandler { onExit() }
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) { HandoverCard(take) { refresh++ } }
        return
    }
    var stack by rememberSaveable { mutableStateOf(listOf("home")) }
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(start, kontor) {
        if (started || start == null || kontor != KontorStatus.State.CONNECTED) return@LaunchedEffect
        started = true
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
    when (top[0]) {
        "home" -> Column(Modifier.fillMaxSize()) {
            if (kontor != null && kontor != KontorStatus.State.CONNECTED) KontorNotice(kontor!!)
            if (offer is ZeitenHandover.Offer.Both) BothNotice((offer as ZeitenHandover.Offer.Both).info)
            Box(Modifier.weight(1f)) {
                ZeitenScreen(
                    onBack = onExit,
                    onOpenProject = { push(page("project", it)) },
                    onNewProject = { push(page("projectEdit", 0)) },
                    onNewEntry = { push(page("entry", 0, 0)) },
                    onOpenOpenHours = { push("open") },
                )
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
        "projectEdit" -> ProjectEditorScreen(
            id = ids[0],
            onDone = { saved -> stack = stack.dropLast(1).let { s -> if (ids[0] == 0L && saved != null) s + page("project", saved) else s } },
            onNewCustomer = openKontor,
        )
        "entry" -> TimeEntryEditorScreen(id = ids[0], projectId = ids[1], onDone = pop, onNewProject = { push(page("projectEdit", 0)) })
        "open" -> OpenHoursScreen(onBack = pop, onOpenProject = { push(page("project", it)) }, onOpenInvoice = { openRecord(C.KIND_INVOICE, it) })
        "licenses" -> LicensesScreen(onBack = pop)
        else -> stack = listOf("home")
    }
}

/**
 * Customers, offers, orders and invoices are Kontor's: open that record in Kontor (signature-protected entry);
 * with an older Kontor (no entry) or an untrusted one, just open Kontor – or its Play page when it is missing.
 */
private fun openKontor(context: Context, kind: String? = null, id: Long = 0L) {
    val trusted = de.chc.verbund.KontorClient.kontorPackage(context)
    if (kind != null && trusted != null) {
        val opened = runCatching {
            context.startActivity(Intent(C.ACTION_OPEN_RECORD).setPackage(trusted).putExtra(C.EXTRA_KIND, kind).putExtra(C.EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (opened) return
    }
    val pkg = Verbund.KONTOR_PACKAGES.firstOrNull { Verbund.isInstalled(context, it) }
    val launch = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
    if (launch != null) context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) else KontorStatus.openPlayPage(context)
}

/** Calm hint while Kontor is missing: hours can still be recorded; customers and invoices need Kontor. */
@Composable
private fun KontorNotice(state: KontorStatus.State) {
    val context = LocalContext.current
    Card(Modifier.statusBarsPadding().padding(12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zeiten & Projekte arbeitet zusammen mit Kontor", fontWeight = FontWeight.Bold)
            Text(
                if (state == KontorStatus.State.MISSING)
                    "Sie können Projekte und Stunden erfassen. Kunden, Angebote und Rechnungen kommen aus Kontor – bitte installieren Sie Kontor."
                else
                    "Kontor ist installiert, antwortet aber nicht. Bitte aktualisieren Sie Kontor. Stunden erfassen geht weiterhin.",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = { KontorStatus.openPlayPage(context) }) {
                Text(if (state == KontorStatus.State.MISSING) "Kontor installieren" else "Kontor aktualisieren")
            }
        }
    }
}

/** Take-over of the Zeiten data from Kontor. Kontor keeps a copy to look at; new entries happen here afterwards. */
@Composable
private fun HandoverCard(offer: ZeitenHandover.Offer.Take, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val k = offer.info.kontor
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zeiten aus Kontor übernehmen", fontWeight = FontWeight.Bold)
            Text(
                "In Kontor liegen ${k.projects} Projekte mit ${k.entries} Zeiteinträgen. Übernehmen Sie sie hierher – Kontor " +
                    "behält eine Kopie zum Ansehen. Neue Projekte und Stunden erfassen Sie nach der Übernahme hier.",
                style = MaterialTheme.typography.bodyMedium
            )
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Button(enabled = !busy, onClick = {
                busy = true; problem = null
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { ZeitenHandover.take(context, offer.info) } }
                    busy = false
                    r.onSuccess { onDone() }.onFailure {
                        problem = if (it is de.chc.rechnung.zeiten.ZeitenTransfer.Mismatch)
                            "Die Übernahme war nicht vollständig. In Kontor ist nichts verändert – bitte versuchen Sie es noch einmal."
                        else "Übernahme nicht möglich: ${it.message ?: "unbekannter Fehler"}. In Kontor ist nichts verändert."
                    }
                }
            }) { Text(if (busy) "Wird übernommen …" else "Jetzt übernehmen") }
        }
    }
}

/** Kontor still holds Zeiten data, and this app has its own: no automatic merge yet – both stay as they are. */
@Composable
private fun BothNotice(info: ZeitenHandover.Info) {
    Card(Modifier.statusBarsPadding().padding(12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("In Kontor liegen noch Zeiten", fontWeight = FontWeight.Bold)
            Text(
                "Kontor enthält noch ${info.kontor.projects} Projekte, und hier gibt es schon eigene. Zusammenführen geht noch nicht " +
                    "automatisch. Beide Stände bleiben erhalten.",
                style = MaterialTheme.typography.bodyMedium
            )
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
