package de.chc.einkauf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import de.chc.verbund.KontorConnection
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.einkauf.EinkaufApp
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.actionButton

@Composable
internal fun einkaufApp(): EinkaufApp = LocalContext.current.applicationContext as EinkaufApp

/**
 * „Saving“ of a form. A new record: a page rebuilt while saving (phone turned) is still saving, asks again with the same
 * key and closes with the answer, so nobody can change and store a second time what is stored already. Kontor silent or
 * refusing: the form is there as typed. An existing record is not read again yet at that moment, so its form just comes
 * back. The key is forgotten after an hour, so a page that comes back much later does not save by itself.
 */
@Composable
internal fun rememberSaving(isNew: Boolean): androidx.compose.runtime.MutableState<Boolean> {
    if (!isNew) return androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    return androidx.compose.runtime.saveable.rememberSaveable(saver = androidx.compose.runtime.saveable.Saver(
        save = { if (it.value) System.currentTimeMillis() else 0L },
        restore = { at: Long -> androidx.compose.runtime.mutableStateOf(at > 0 && System.currentTimeMillis() - at < 30 * 60_000L) },
    )) { androidx.compose.runtime.mutableStateOf(false) }
}

/** For a form that makes a new record: tells [de.chc.verbund.PendingRequests] once that it was opened, not when it is rebuilt after a turn. */
@Composable
internal fun NewFormOpened(isNew: Boolean) {
    val app = einkaufApp()
    var told by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (isNew && !told) { told = true; de.chc.verbund.PendingRequests.formOpened(app) } }
}

/** Counts „Noch einmal versuchen“: a screen that keys its read on it reads Kontor again. */
@Composable
internal fun kontorRetries(): Int = KontorConnection.retries.collectAsState().value

/**
 * Instead of a form that cannot be shown yet (its data is on the way, or did not come): never an empty form that looks
 * like an empty record. [text] null while reading; the retry notice sits below.
 */
@Composable
internal fun WaitingScreen(title: String, onBack: () -> Unit, text: String?) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) { text?.let { Hint(it) } }
    }
}

/** A form page: top bar with back, scrolling fields, a calm error text and one „Speichern“ button at the end. */
@Composable
internal fun FormScreen(
    title: String, onBack: () -> Unit, saveEnabled: Boolean, onSave: () -> Unit, error: String?,
    extra: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onSave, enabled = saveEnabled, modifier = Modifier.actionButton()) { Text("Speichern") }
            extra()
        }
    }
}

@Composable
internal fun Section(title: String) =
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp).semantics { heading() })

@Composable
internal fun Field(
    label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), number: Boolean = false,
    singleLine: Boolean = true, supporting: String? = null, onChange: (String) -> Unit,
) = OutlinedTextField(
    value, onChange, modifier, label = { Text(label) },
    supportingText = supporting?.let { { Text(it) } },
    keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
    singleLine = singleLine, maxLines = if (singleLine) 1 else 5,
)
