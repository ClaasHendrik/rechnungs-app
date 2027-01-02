package de.chc.einkauf

import de.chc.rechnung.ui.theme.installKontorSplash
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import de.chc.einkauf.ui.ArticleScreen
import de.chc.einkauf.ui.ArticlesList
import de.chc.einkauf.ui.InvoiceScreen
import de.chc.einkauf.ui.InvoicesList
import de.chc.einkauf.ui.NewArticleScreen
import de.chc.einkauf.ui.OrderEditorScreen
import de.chc.einkauf.ui.OrderScreen
import de.chc.einkauf.ui.OrdersList
import de.chc.einkauf.ui.SourceEditorScreen
import de.chc.einkauf.ui.SupplierEditorScreen
import de.chc.einkauf.ui.CorrectStockScreen
import de.chc.einkauf.ui.LagerAddScreen
import de.chc.einkauf.ui.LagerList
import de.chc.einkauf.ui.ReorderScreen
import de.chc.einkauf.ui.StockScreen
import de.chc.einkauf.ui.SuppliersList
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.ui.theme.LocalDarkTheme
import de.chc.rechnung.ui.components.absence
import androidx.lifecycle.repeatOnLifecycle
import de.chc.rechnung.ui.components.WithKontorRetry
import de.chc.verbund.KontorConnection
import de.chc.verbund.Verbund
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installKontorSplash(savedInstanceState) // start screen like Kontor (M #40)
        super.onCreate(savedInstanceState)
        setContent { RechnungTheme { EinkaufRoot(onExit = { finish() }) } }
    }

    override fun onResume() {
        super.onResume()
        val app = application as EinkaufApp
        Thread { runCatching { app.refreshLook() } }.start()
    }
}

/** Pages are strings on a small back stack: "home:<tab>", "supplier:<id>", "article:<id>", "source:<id>:<articleId>". */
private fun page(kind: String, vararg ids: Long) = (listOf(kind) + ids.map { it.toString() }).joinToString(":")

@Composable
fun EinkaufRoot(onExit: () -> Unit) = DarkBackground {
    de.chc.rechnung.ui.components.KontorRestoreGuard("Was noch nicht gespeichert war, geben Sie bitte noch einmal ein.") { EinkaufPages(onExit) }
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
private fun EinkaufPages(onExit: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as EinkaufApp
    var stack by rememberSaveable { mutableStateOf(listOf("home")) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    /** Bumped after every save, so lists read Kontor again. */
    var reload by remember { mutableIntStateOf(0) }
    var kontor by remember { mutableStateOf<KontorState?>(null) }
    LaunchedEffect(reload) { kontor = withContext(Dispatchers.IO) { app.kontor(context) } }
    // Not connected: look again when the user comes back (e.g. after updating Kontor).
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { if (kontor != null && kontor != KontorState.CONNECTED) KontorConnection.retry() }
    }
    // „Noch einmal versuchen“: what is on screen reads Kontor again; forms keep what was typed.
    LaunchedEffect(Unit) { KontorConnection.retries.drop(1).collect { reload++ } }
    val push: (String) -> Unit = { stack = stack + it }
    val pop: () -> Unit = { if (stack.size > 1) stack = stack.dropLast(1) else onExit() }
    val saved: () -> Unit = { reload++; pop() }
    BackHandler { pop() }

    // M #41.4: on a tablet (wide window) the list stays on the left and the opened page shows on the right.
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
    /** Opening from a list: on a tablet it replaces the right side instead of stacking pages. */
    val open: (String) -> Unit = { p -> stack = if (wide) listOf("home", p) else stack + p }
    val home: @Composable () -> Unit = {
        Scaffold(topBar = { TopAppBar(title = { Text("Einkauf & Lager") }) }) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                if (kontor != null && kontor != KontorState.CONNECTED) KontorNotice(kontor!!) { KontorConnection.retry() }
                // Five areas: on narrow phones they wrap into a second row, so none is hidden off screen.
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Lieferanten", "Artikel", "Bestellungen", "Rechnungen", "Lager").forEachIndexed { i, label ->
                        FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(label) })
                    }
                }
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        0 -> SuppliersList(reload, onOpen = { open(page("supplier", it)) }, onNew = { open(page("supplier", 0)) },
                            onFromCustomer = { open(page("supplierFromCustomer", it)) })
                        1 -> ArticlesList(reload, onOpen = { open(page("article", it)) }, onNew = { open("newArticle") })
                        2 -> OrdersList(reload, onOpen = { open(page("order", it)) }, onNew = { open(page("orderEdit", 0)) })
                        3 -> InvoicesList(reload, onOpen = { open(page("invoice", it)) }, onChanged = { reload++ })
                        else -> LagerList(reload, onOpen = { open(page("stock", it)) }, onAdd = { open("lagerAdd") }, onReorder = { open("reorder") })
                    }
                }
                TextButton(onClick = { open("licenses") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Open-Source-Lizenzen", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    val pageContent: @Composable (String) -> Unit = { pg ->
    val top = pg.split(":")
    val ids = top.drop(1).map { it.toLong() }
    when (top[0]) {
        "supplier" -> SupplierEditorScreen(id = ids[0], fromCustomer = false, onBack = pop, onSaved = saved)
        "supplierFromCustomer" -> SupplierEditorScreen(id = ids[0], fromCustomer = true, onBack = pop, onSaved = saved)
        "article" -> ArticleScreen(id = ids[0], reload = reload, onBack = pop,
            onOpenSource = { push(page("source", it, ids[0])) }, onNewSource = { push(page("source", 0, ids[0])) })
        "newArticle" -> NewArticleScreen(onBack = pop, onSaved = { id -> reload++; stack = stack.dropLast(1) + page("article", id) })
        "source" -> SourceEditorScreen(id = ids[0], articleId = ids[1], onBack = pop, onSaved = saved)
        "order" -> OrderScreen(id = ids[0], reload = reload, onBack = pop, onEdit = { push(page("orderEdit", ids[0])) }, onChanged = { reload++ })
        "orderEdit" -> OrderEditorScreen(id = ids[0], onBack = pop, onSaved = { saved ->
            reload++
            // A new order opens on its own page; a changed one goes back to it.
            stack = stack.dropLast(1).let { st -> if (ids[0] == 0L) st + page("order", saved) else st }
        })
        "lagerAdd" -> LagerAddScreen(onBack = pop, onOpen = { stack = stack.dropLast(1) + page("stock", it) })
        "stock" -> StockScreen(productId = ids[0], reload = reload, onBack = pop, onCorrect = { push(page("correct", ids[0])) }, onChanged = { reload++ })
        "correct" -> CorrectStockScreen(productId = ids[0], onBack = pop, onSaved = saved)
        "reorder" -> ReorderScreen(reload = reload, onBack = pop, onOrder = { push(page("orderReorder", it)) }, onOpenArticle = { push(page("article", it)) })
        "orderReorder" -> OrderEditorScreen(id = 0, reorderFor = ids[0], onBack = pop, onSaved = { saved ->
            reload++
            stack = stack.dropLast(1) + page("order", saved)
        })
        "invoice" -> InvoiceScreen(id = ids[0], onBack = pop, onSaved = saved)
        "licenses" -> LicensesScreen(onBack = pop)
        else -> stack = listOf("home")
    }
    }
    val topPage = stack.last()
    // A read without an answer is said below. Not while the card above already says why Kontor is not there – but on a
    // phone that card is behind an open page, so the page keeps the notice and its button.
    WithKontorRetry("Einkauf & Lager", show = kontor == null || kontor == KontorState.CONNECTED || (!wide && topPage != "home"),
        absence = kontor?.absence(), onInstall = { de.chc.verbund.Verbund.openKontorStorePage(context) }) {
        // The open page has one place in the tree on narrow and wide screens, so turning a tablet keeps what was typed.
        Row(Modifier.fillMaxSize()) {
            if (wide || topPage == "home") Box((if (wide) Modifier.weight(0.42f) else Modifier.weight(1f)).fillMaxHeight()) { home() }
            if (wide) androidx.compose.material3.VerticalDivider()
            if (wide || topPage != "home") Box((if (wide) Modifier.weight(0.58f) else Modifier.weight(1f)).fillMaxHeight()) {
                if (topPage == "home") EmptyDetail() else androidx.compose.runtime.key(topPage) { pageContent(topPage) }
            }
        }
    }
}

@Composable
private fun EmptyDetail() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text("Wählen Sie links einen Eintrag – er öffnet sich hier.", style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/** Calm notice: Einkauf works with the data in Kontor; the shared notice (storyboard proposal 3). */
@Composable
private fun KontorNotice(state: KontorState, onRetry: () -> Unit) {
    val context = LocalContext.current
    de.chc.rechnung.ui.components.KontorNoticeCard(
        appName = "Einkauf & Lager",
        absence = state.absence() ?: de.chc.rechnung.ui.components.KontorAbsence.SILENT,
        onRetry = onRetry, largestShare = de.chc.rechnung.ui.components.NOTICE_SHARE,
        onInstall = { de.chc.verbund.Verbund.openKontorStorePage(context) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** The licences of everything the Einkauf app ships (assets/licenses/NOTICE.txt). */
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
