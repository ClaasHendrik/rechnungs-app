package de.chc.rechnung.ui.checks

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import de.chc.rechnung.domain.testing.TestLog
import de.chc.rechnung.domain.testing.TestMode
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Form checks with switchable presentation (0.9.5 test area). A form lists *all* its rules as [FieldCheck]s,
 * passed or not; [FormCheckState] decides – from the test-mode style and strictness – whether saving goes
 * ahead, needs a "Trotzdem speichern", or is held back, and logs what happened ([TestLog]).
 *
 * With the test area off this behaves like the app did before: hints under the fields, one line at the save
 * button, nothing saved until every rule passes.
 */
enum class Weight {
    /** Never overridable (name, PLZ format). */
    MUST,
    /** Wrong format (customer number, USt-IdNr., IBAN …). */
    FORMAT,
    /** Something is missing (street, house number, city …). */
    COMPLETENESS
}

data class FieldCheck(
    /** Stable id for logging, e.g. "houseNumber". */
    val id: String,
    /** Field name shown to the user, e.g. "Hausnummer". */
    val field: String,
    /** What is wrong, in friendly German – shown only while [ok] is false. */
    val message: String,
    val weight: Weight,
    val ok: Boolean
)

class FormCheckState(private val context: Context, val screen: String, val config: TestMode.Config) {
    val style get() = config.effectiveStyle
    val strictness get() = config.effectiveStrictness

    /** Ids that failed at an earlier save attempt (for CORRECTED / ABANDONED). */
    private val failedBefore = mutableSetOf<String>()
    private var saved = false

    /** Inline hints visible (LEISE after the first attempt, BEIM_SPEICHERN after "Ergänzen"). */
    var showInline by mutableStateOf(false)
    /** Ids of the problems found at the last save attempt; only those still failing are shown. */
    var pendingIds by mutableStateOf<Set<String>>(emptySet())
    var dialogOpen by mutableStateOf(false)

    private val requesters = mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>()

    /** Attach to a field (`Modifier.focusRequester(state.requester("street"))`) so a tap on "Speichern" can jump there. */
    fun requester(id: String): androidx.compose.ui.focus.FocusRequester = requesters.getOrPut(id) { androidx.compose.ui.focus.FocusRequester() }

    /** Moves the cursor to the first missing field that has a requester (focusing also scrolls it into view). */
    fun focusFirstMissing(checks: List<FieldCheck>) {
        val id = checks.firstOrNull { !it.ok && it.id in requesters } ?: return
        runCatching { requesters.getValue(id.id).requestFocus() }
    }

    private fun log(c: FieldCheck, o: TestLog.Outcome) = TestLog.record(context, config, screen, c.field, c.id, o)

    fun logExplicit(id: String, field: String, outcome: TestLog.Outcome) = TestLog.record(context, config, screen, field, id, outcome)

    private fun blocks(c: FieldCheck) = c.weight == Weight.MUST || strictness == TestMode.Strictness.STRENG

    /** Problems from the last attempt that still fail with the current input. */
    fun pending(checks: List<FieldCheck>) = checks.filter { !it.ok && it.id in pendingIds }

    /** True when every current problem may be overridden with "Trotzdem speichern". */
    fun canOverride(checks: List<FieldCheck>) = strictness == TestMode.Strictness.HINWEIS && checks.none { !it.ok && blocks(it) }

    /**
     * Inline hint for one field. MUST and FORMAT problems show live in "Leise" (as before); everything else only
     * once [showInline] is set. "Begleitend" never shows red hints – its card does the job.
     */
    fun inline(checks: List<FieldCheck>, id: String): String? {
        val c = checks.firstOrNull { it.id == id && !it.ok } ?: return null
        return when (style) {
            TestMode.Style.LEISE -> if (c.weight != Weight.COMPLETENESS || showInline) c.message else null
            TestMode.Style.BEIM_SPEICHERN -> if (showInline) c.message else null
            TestMode.Style.BEGLEITEND -> null
        }
    }

    /**
     * Runs [save] if the rules allow it; otherwise presents the problems in the configured style.
     * [force] = the user chose "Trotzdem speichern" (only honoured where [canOverride]).
     */
    fun attemptSave(scope: CoroutineScope, checks: List<FieldCheck>, force: Boolean = false, save: suspend () -> Unit) {
        val failing = checks.filter { !it.ok }
        val blocked = failing.any { blocks(it) } || (strictness == TestMode.Strictness.HINWEIS && failing.isNotEmpty() && !force)
        if (blocked) {
            failing.forEach { log(it, TestLog.Outcome.BLOCKED); failedBefore += it.id }
            pendingIds = failing.map { it.id }.toSet()
            when (style) {
                TestMode.Style.LEISE -> showInline = true
                TestMode.Style.BEIM_SPEICHERN -> dialogOpen = true
                TestMode.Style.BEGLEITEND -> Unit
            }
            if (style != TestMode.Style.BEIM_SPEICHERN) focusFirstMissing(checks)
            return
        }
        checks.filter { it.ok && it.id in failedBefore }.forEach { log(it, TestLog.Outcome.CORRECTED) }
        val outcome = if (force) TestLog.Outcome.OVERRIDDEN else TestLog.Outcome.SAVED_WITH_WARNING
        failing.forEach { log(it, outcome) }
        saved = true
        dialogOpen = false
        pendingIds = emptySet()
        scope.launch {
            save()
            if (!force && failing.isNotEmpty()) Toast.makeText(
                context, "Gespeichert. Noch offen: " + failing.joinToString(", ") { it.field }, Toast.LENGTH_LONG
            ).show()
        }
    }

    /** "Ergänzen" in the dialog. */
    fun goBack(checks: List<FieldCheck>) {
        pending(checks).forEach { log(it, TestLog.Outcome.WENT_BACK) }
        dialogOpen = false
        showInline = true
        focusFirstMissing(checks)
    }

    /** "Als Entwurf speichern": logs which checks were still open; the caller saves the draft. */
    fun saveDraft(scope: CoroutineScope, checks: List<FieldCheck>, save: suspend () -> Unit) {
        checks.filter { !it.ok }.forEach { log(it, TestLog.Outcome.DRAFT_SAVED) }
        saved = true
        dialogOpen = false
        pendingIds = emptySet()
        scope.launch { save() }
    }

    /** Leaving the form: logs ABANDONED for problems seen but never saved. */
    fun onLeave(checks: List<FieldCheck>) {
        if (saved) return
        checks.filter { it.id in failedBefore }.forEach { log(it, TestLog.Outcome.ABANDONED) }
    }
}

@Composable
fun rememberFormChecks(screen: String): FormCheckState {
    val app = rechnungApp()
    val config by remember { TestMode.flow(app.settingsRepository) }.collectAsState(initial = null)
    val c = config ?: TestMode.OFF
    return remember(c) { FormCheckState(app, screen, c) }
}

/** Call once per form: logs abandoned problems when the form goes away. */
@Composable
fun LeaveTracker(state: FormCheckState, checks: () -> List<FieldCheck>) {
    val latest = rememberUpdatedState(checks)
    DisposableEffect(state) { onDispose { state.onLeave(latest.value()) } }
}

/** "Begleitend": friendly checklist at the top of the form. Shows nothing in the other styles. */
@Composable
fun ChecklistCard(state: FormCheckState, checks: List<FieldCheck>, what: String, onOverride: () -> Unit, modifier: Modifier = Modifier) {
    if (state.style != TestMode.Style.BEGLEITEND) return
    val open = checks.filter { !it.ok }
    de.chc.rechnung.ui.components.AlignedCard(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                when (open.size) {
                    0 -> "✓ Datensatz ist vollständig."
                    1 -> "Noch 1 Angabe, dann ist der Datensatz vollständig:"
                    else -> "Noch ${open.size} Angaben, dann ist der Datensatz vollständig:"
                },
                fontWeight = FontWeight.Bold
            )
            checks.forEach { c ->
                Text((if (c.ok) "✓  " + c.field else "○  ${c.field} – ${c.message}"), style = MaterialTheme.typography.bodyMedium)
            }
            if (state.pending(checks).isNotEmpty() && state.canOverride(checks)) {
                TextButton(onClick = onOverride) { Text("Trotzdem speichern") }
            }
        }
    }
}

/** "Leise": one line at the save button (plus "Trotzdem speichern" where allowed). Also hosts the "Beim Speichern" dialog. */
@Composable
fun SaveProblems(state: FormCheckState, checks: List<FieldCheck>, onOverride: () -> Unit) {
    val pending = state.pending(checks)
    val canOverride = state.canOverride(checks)
    if (state.style == TestMode.Style.LEISE && pending.isNotEmpty()) {
        Text(
            (if (canOverride) "Bitte prüfen: " else "Bitte die markierten Felder prüfen: ") + pending.joinToString(", ") { it.field } + ".",
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium
        )
        if (canOverride) TextButton(onClick = onOverride) { Text("Trotzdem speichern") }
    }
    if (state.style == TestMode.Style.BEGLEITEND && pending.isNotEmpty() && !canOverride) {
        Text("Bitte zuerst die offenen Punkte oben ergänzen.", style = MaterialTheme.typography.bodyMedium)
    }
    if (state.dialogOpen && pending.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { state.goBack(checks) },
            title = { Text("Fast fertig") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (canOverride) "Diese Angaben fehlen noch oder sehen ungewöhnlich aus:" else "Diese Angaben brauchen wir noch, bevor gespeichert werden kann:")
                    pending.forEach { Text("•  ${it.field}: ${it.message}") }
                }
            },
            confirmButton = { TextButton(onClick = { state.goBack(checks) }) { Text("Ergänzen") } },
            dismissButton = if (canOverride) ({ TextButton(onClick = onOverride) { Text("Trotzdem speichern") } }) else null
        )
    }
}

/**
 * "Speichern" with the look chosen in the test area ([TestMode.ButtonMode]); default (also with the test area off):
 * looks inactive while something is missing but still reacts – the tap shows what is missing and jumps there.
 */
@Composable
fun SaveButton(state: FormCheckState, checks: List<FieldCheck>, label: String, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    val incomplete = checks.any { !it.ok }
    val mode = state.config.effectiveButton
    val looksInactive = incomplete && mode != TestMode.ButtonMode.AKTIV
    // 742: release focus (closes the keyboard) before saving, so a hint card or dialog that appears is fully visible
    // and no removed field keeps focus (also the cause of the R095Begleitend "ActiveParent" flake).
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    de.chc.rechnung.ui.components.Button(
        onClick = { focusManager.clearFocus(); onClick() },
        enabled = !(incomplete && mode == TestMode.ButtonMode.GESPERRT),
        colors = if (looksInactive) androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        ) else androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent
        ),
        modifier = modifier.androidx_semantics(if (looksInactive) "unvollständig – antippen zeigt, was fehlt" else null)
    ) { Text(label) }
}

private fun Modifier.androidx_semantics(state: String?): Modifier =
    if (state == null) this else this.then(androidx.compose.ui.Modifier.semantics { stateDescription = state })

/** Running "Noch offen: …" line under "Speichern" (switchable in the test area, on for everyone else). */
@Composable
fun MissingCounter(state: FormCheckState, checks: List<FieldCheck>) {
    if (!state.config.effectiveCounter) return
    val open = checks.filter { !it.ok }
    Text(
        if (open.isEmpty()) "✓ Datensatz ist vollständig." else "Noch offen: " + open.joinToString(", ") { it.field },
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
