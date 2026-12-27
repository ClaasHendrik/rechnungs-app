package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Level B item 2: internal note on an invoice / offer / order. Never printed, never exported; editable even on
 * finalised documents. [load] reads the stored note, [save] writes it (DAO setInternalNote – stamps follow by trigger).
 */
@Composable
fun InternalNoteCard(key: Any, load: suspend () -> String, save: suspend (String) -> Unit, modifier: Modifier = Modifier) {
    // Another document is another card, so that leaving one stores its note.
    androidx.compose.runtime.key(key) { NoteCard(load, save, modifier) }
}

@Composable
private fun NoteCard(load: suspend () -> String, save: suspend (String) -> Unit, modifier: Modifier) {
    var stored by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    // Turned device or page opened again at once: first what the page before still stores, then read.
    LaunchedEffect(Unit) { NoteStore.settled(); load().let { stored = it; text = it } }
    val store by rememberUpdatedState {
        val v = text.trim()
        // Not loaded yet or not touched: nothing to store.
        if (stored != null && v != stored) {
            val before = stored
            stored = v
            // Not stored: the button comes back.
            NoteStore.store({ save(v) }, failed = { if (stored == v) stored = before })
        }
    }
    // Typed and the page left without „Notiz speichern“, or the app put aside: the note is stored all the same.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val watch = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) store() }
        lifecycle.addObserver(watch)
        onDispose { lifecycle.removeObserver(watch); store() }
    }
    if (stored == null) return
    de.chc.rechnung.ui.components.AlignedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Interne Notiz", fontWeight = FontWeight.Bold)
            Text("Nur für Sie – erscheint nie auf dem Dokument, im PDF oder im Export.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Notiz") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            if (text.trim() != stored) TextButton(onClick = { text = text.trim(); store() }) { Text("Notiz speichern") }
        }
    }
}

/** Stores notes one after the other, also when the page is already gone. Used on the main thread only. */
private object NoteStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var last: Job? = null

    fun store(save: suspend () -> Unit, failed: () -> Unit) {
        val before = last
        last = scope.launch { before?.join(); try { save() } catch (_: Exception) { failed() } }
    }
    suspend fun settled() { last?.join() }
}
