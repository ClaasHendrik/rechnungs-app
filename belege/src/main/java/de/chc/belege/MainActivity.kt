package de.chc.belege

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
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
