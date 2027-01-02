package de.chc.termine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.KontorAbsence
import de.chc.rechnung.ui.components.KontorNoticeCard
import de.chc.rechnung.ui.components.NOTICE_SHARE
import de.chc.rechnung.ui.components.absence
import androidx.lifecycle.repeatOnLifecycle
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.ui.theme.installKontorSplash
import de.chc.rechnung.ui.theme.LocalDarkTheme
import de.chc.termine.ui.SettingsScreen
import de.chc.termine.ui.TerminEditScreen
import de.chc.termine.ui.TerminScreen
import de.chc.termine.ui.VIEW_STAFF
import de.chc.termine.ui.VIEW_WEEK
import de.chc.termine.ui.WeekScreen
import de.chc.rechnung.ui.components.WithKontorRetry
import de.chc.verbund.KontorConnection
import de.chc.verbund.Verbund
import android.content.Intent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installKontorSplash(savedInstanceState) // start screen like Kontor (M #40)
        super.onCreate(savedInstanceState)
        // A reminder's read that failed earlier says nothing about what this screen is going to show.
        if (savedInstanceState == null) KontorConnection.retry()
        // From a reminder: straight to that appointment.
        val opened = intent?.getLongExtra(Reminders.EXTRA_ID, 0L)?.takeIf { it > 0 }?.let { "termin:$it:${intent.getLongExtra(Reminders.EXTRA_DAY, 0L)}" }
            ?: startFrom(intent, LocalDate.now())
        val fromKontor = intent?.getBooleanExtra(Verbund.EXTRA_FROM_KONTOR, false) == true
        setContent {
            RechnungTheme {
                // „Kontor“ (Claas 20.12.2026, option „D“): started from Kontor we run in its task, so going back is enough.
                TermineRoot(onExit = { finish() }, opened = opened,
                    onKontor = { if (fromKontor) finish() else Verbund.openKontor(this) })
            }
        }
    }

    /** Kontor's „Termin planen“ (customer/order chosen) or „Neuer Termin“: straight into the form, for today. */
    private fun startFrom(intent: Intent?, today: LocalDate): String? {
        if (intent == null) return null
        val c = intent.getLongExtra(Verbund.EXTRA_CUSTOMER_ID, 0L)
        val o = intent.getLongExtra(Verbund.EXTRA_ORDER_ID, 0L)
        return when {
            c > 0 || o > 0 -> "edit:0:${today.toEpochDay()}:$c:$o"
            intent.getStringExtra(Verbund.EXTRA_START) == Verbund.START_NEW -> "edit:0:${today.toEpochDay()}"
            else -> null
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as TermineApp
        Thread { runCatching { app.refreshLook() } }.start()
        app.rescheduleReminders()
    }
}

/** Pages on a small back stack: "home", "termin:<id>:<epochDay>", "edit:<id>:<epochDay>" (id 0 = new), "licenses". */
@Composable
fun TermineRoot(onExit: () -> Unit, today: LocalDate = LocalDate.now(), opened: String? = null, onKontor: () -> Unit = {}) =
    DarkBackground {
        de.chc.rechnung.ui.components.KontorRestoreGuard("Was noch nicht gespeichert war, geben Sie bitte noch einmal ein.") { restarted ->
            TerminePages(onExit, today, opened.takeUnless { restarted }, onKontor)
        }
    }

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
private fun TerminePages(onExit: () -> Unit, today: LocalDate, opened: String?, onKontor: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as TermineApp
    var stack by rememberSaveable { mutableStateOf(listOfNotNull("home", opened)) }
    var reload by remember { mutableIntStateOf(0) }
    var kontor by remember { mutableStateOf<KontorState?>(null) }
    LaunchedEffect(reload) { kontor = withContext(Dispatchers.IO) { app.kontor(context) } }
    // Not connected: look again when the user comes back (e.g. after updating Kontor).
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { if (kontor != null && kontor != KontorState.CONNECTED) KontorConnection.retry() }
    }
    // „Noch einmal versuchen“: what is on screen reads Kontor again; the form keeps what was typed.
    LaunchedEffect(Unit) { KontorConnection.retries.drop(1).collect { reload++ } }
    // The phone calendar follows Kontor („immer“): at the start, after every retry and with every change Kontor reports.
    LaunchedEffect(Unit) { KontorConnection.retries.collect { app.catchUpCalendar() } }
    LaunchedEffect(Unit) { app.changes().drop(1).conflate().collect { app.catchUpCalendar() } }
    // Live: when the appointments change in Kontor (or anywhere), what is open reads Kontor again. The first emission is the start.
    LaunchedEffect(Unit) { app.changes().drop(1).collect { reload++; app.rescheduleReminders() } }
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    var view by remember { mutableStateOf(app.view ?: if (wide) VIEW_STAFF else VIEW_WEEK) }
    val pop: () -> Unit = { if (stack.size > 1) stack = stack.dropLast(1) else onExit() }
    /** From the week: on a tablet the page replaces the right side instead of stacking. */
    val open: (String) -> Unit = { p -> stack = if (wide) listOf("home", p) else stack + p }
    BackHandler { pop() }

    val home: @Composable () -> Unit = {
        Scaffold(topBar = { TopAppBar(title = { Text("Termine") }, actions = {
            // A clear way back to Kontor, as text (Claas 20.12.2026) – not shown while Kontor is missing (the card says so).
            // Only once known – no brief flash of the button when Kontor turns out to be missing.
            if (kontor != null && kontor != KontorState.MISSING) TextButton(onClick = onKontor,
                modifier = Modifier.semantics { contentDescription = "Kontor öffnen" }) { Text("Kontor") }
            IconButton(onClick = { open("settings") }) { Icon(Icons.Filled.Settings, "Einstellungen") }
        }) }) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                kontor?.takeIf { it != KontorState.CONNECTED }?.let { s ->
                    KontorNoticeCard(
                        appName = "Termine",
                        absence = s.absence() ?: KontorAbsence.SILENT, onRetry = { KontorConnection.retry() }, largestShare = NOTICE_SHARE,
                        onInstall = { Verbund.openKontorStorePage(context) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                Box(Modifier.weight(1f)) {
                    // Without Kontor there is nothing to show or save: only the card above (like Belege and Zeiten).
                    if (kontor != KontorState.MISSING) WeekScreen(reload, today, wide, view, onView = { view = it; app.view = it },
                        onOpen = { id, day -> open("termin:$id:${day.toEpochDay()}") },
                        onNew = { day -> open("edit:0:${day.toEpochDay()}") })
                }
                TextButton(onClick = { open("licenses") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Open-Source-Lizenzen", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    val page: @Composable (String) -> Unit = { pg ->
        val p = pg.split(":")
        when (p[0]) {
            "termin" -> TerminScreen(id = p[1].toLong(), day = LocalDate.ofEpochDay(p[2].toLong()), reload = reload, onBack = pop,
                onEdit = { stack = stack + "edit:${p[1]}:${p[2]}" }, onChanged = { reload++ },
                onDeleted = { reload++; pop() }, askCalendar = p.getOrNull(3) == "neu")
            "edit" -> TerminEditScreen(id = p[1].toLong(), day = LocalDate.ofEpochDay(p[2].toLong()), onBack = pop,
                presetCustomerId = p.getOrNull(3)?.toLongOrNull()?.takeIf { it > 0 }, presetOrderId = p.getOrNull(4)?.toLongOrNull()?.takeIf { it > 0 },
                onSaved = { id ->
                reload++
                // A new appointment opens on its own page; a changed one goes back to it.
                stack = stack.dropLast(1).let { st -> if (p[1] == "0") st + "termin:$id:${p[2]}:neu" else st }
            })
            "licenses" -> LicensesScreen(onBack = pop)
            "settings" -> SettingsScreen(onBack = pop)
            else -> stack = listOf("home")
        }
    }
    val top = stack.last()
    // A read without an answer is said below. Not while the card above already says why Kontor is not there – but on a
    // phone that card is behind an open page, so the page keeps the notice and its button.
    WithKontorRetry("Termine", show = kontor == null || kontor == KontorState.CONNECTED || (!wide && top != "home"),
        absence = kontor?.absence(), onInstall = { Verbund.openKontorStorePage(context) }) {
        // The open page has one place in the tree on narrow and wide screens, so turning a tablet keeps what was typed.
        Row(Modifier.fillMaxSize()) {
            if (wide || top == "home") Box((if (wide) Modifier.weight(0.58f) else Modifier.weight(1f)).fillMaxHeight()) { home() }
            if (wide) androidx.compose.material3.VerticalDivider()
            if (wide || top != "home") Box((if (wide) Modifier.weight(0.42f) else Modifier.weight(1f)).fillMaxHeight()) {
                if (top == "home") Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("Wählen Sie links einen Termin – er öffnet sich hier.", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else androidx.compose.runtime.key(top) { page(top) }
            }
        }
    }
}

/** The licences of everything the Termine app ships (assets/licenses/NOTICE.txt). */
@Composable
private fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val text = remember { runCatching { context.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() } }.getOrDefault("") }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Open-Source-Lizenzen") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })
    }) { pad ->
        SelectionContainer {
            Text(text, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp))
        }
    }
}
