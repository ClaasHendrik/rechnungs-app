package de.chc.belege

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.chc.rechnung.belege.BelegeEntry
import de.chc.rechnung.ui.theme.RechnungTheme

/**
 * Belege & Ausgaben as its own app, step 1: the same screens as in Kontor (overview with receipts and bank
 * statements, receipt editor, statement editor), on the app's own database. Three screens only, so a small
 * saveable state instead of a navigation graph.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RechnungTheme { BelegeAppRoot(onExit = { finish() }) } }
    }
}

/** Which screen is open: overview, or the editor of one receipt / statement (id 0 = new). */
private enum class Page { OVERVIEW, EXPENSE, STATEMENT }

@Composable
fun BelegeAppRoot(onExit: () -> Unit) {
    // Kontor present? Checked again whenever the app comes to the front (the user may just have installed it).
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var kontor by rememberSaveable { mutableStateOf<KontorStatus.State?>(null) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            kontor = withContext(Dispatchers.IO) { KontorStatus.probe(context) }
        }
    }
    val notice: (@Composable () -> Unit)? = when (kontor) {
        null, KontorStatus.State.CONNECTED -> null
        else -> { { KontorNotice(kontor!!) } }
    }
    CompositionLocalProvider(BelegeEntry.LocalReadOnlyNotice provides notice) { BelegeScreens(onExit) }
}

/** Calm hint while Kontor is missing (Claas 18.12.: read-only + „Kontor installieren“). */
@Composable
private fun KontorNotice(state: KontorStatus.State) {
    val context = LocalContext.current
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Belege & Ausgaben arbeitet zusammen mit Kontor", fontWeight = FontWeight.Bold)
            Text(
                if (state == KontorStatus.State.MISSING)
                    "Bitte installieren Sie Kontor. Bis dahin können Sie Ihre Belege und Kontoauszüge ansehen, aber keine neuen erfassen."
                else
                    "Kontor ist installiert, antwortet aber nicht. Bitte aktualisieren Sie Kontor. Bis dahin können Sie Ihre Belege ansehen.",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = { KontorStatus.openPlayPage(context) }) {
                Text(if (state == KontorStatus.State.MISSING) "Kontor installieren" else "Kontor aktualisieren")
            }
        }
    }
}

@Composable
private fun BelegeScreens(onExit: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.OVERVIEW) }
    var id by rememberSaveable { mutableStateOf(0L) }
    var statementsTab by rememberSaveable { mutableStateOf(false) }
    val back = { page = Page.OVERVIEW }
    when (page) {
        Page.OVERVIEW -> BelegeEntry.Overview(
            onBack = onExit,
            onOpenExpense = { id = it; statementsTab = false; page = Page.EXPENSE },
            onOpenStatement = { id = it; statementsTab = true; page = Page.STATEMENT },
            statementsTab = statementsTab
        )
        Page.EXPENSE -> { BackHandler(onBack = back); BelegeEntry.ExpenseEditor(id, onDone = back) }
        Page.STATEMENT -> { BackHandler(onBack = back); BelegeEntry.StatementEditor(id, onDone = back) }
    }
}
