package de.chc.rechnung.ui.components

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import de.chc.verbund.KontorConnection
import de.chc.verbund.KontorMark

/** The view models of the pages (the input kept in memory among them) go when the pages go. */
class KontorPageStores : ViewModel() {
    private var at = 0
    private var owner = newOwner()

    fun of(restart: Int): ViewModelStoreOwner {
        if (restart != at) { owner.viewModelStore.clear(); owner = newOwner(); at = restart }
        return owner
    }

    override fun onCleared() = owner.viewModelStore.clear()

    private fun newOwner() = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
}

/**
 * Around the pages of an extra app. When Kontor has restored a backup since they were made ([KontorMark]), the numbers on
 * them may mean other records: pages and dialogs are dropped, the app starts again at its first page and says so, once.
 *
 * [unsaved] says what became of input that was not saved. [content] gets true after such a restart: a record number the
 * app was opened with must not be used again.
 */
@Composable
fun KontorRestoreGuard(unsaved: String, content: @Composable (restarted: Boolean) -> Unit) {
    // Android saves the mark with the pages and gives both back together; without saved pages nothing needs protecting.
    rememberSaveable(saver = Saver<Unit, String>(save = { KontorMark.current().orEmpty() }, restore = { KontorMark.resume(it.ifEmpty { null }) })) {
        KontorMark.forget()
    }
    var restarts by rememberSaveable { mutableIntStateOf(0) }
    var say by rememberSaveable { mutableStateOf(false) }
    val stale by KontorMark.stale.collectAsState()
    LaunchedEffect(stale) {
        if (!stale) return@LaunchedEffect
        KontorMark.startAnew()
        restarts++
        say = true
        KontorConnection.retry()
    }
    val stores: KontorPageStores = viewModel()
    key(restarts) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides stores.of(restarts)) { content(restarts > 0) }
    }
    // Writes are served again once this is seen: by then nothing from a dropped page is still under way.
    val seen = { say = false; KontorMark.confirm() }
    if (say) AlertDialog(
        onDismissRequest = seen,
        title = { Text("Sicherung wiederhergestellt") },
        text = {
            Text(
                "In Kontor wurde eine Sicherung wiederhergestellt. Die App beginnt deshalb wieder auf der Startseite. $unsaved",
                Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = { TextButton(onClick = seen) { Text("OK") } }
    )
}
