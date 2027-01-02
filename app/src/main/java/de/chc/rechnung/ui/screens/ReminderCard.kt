package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.OutlinedButton
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.domain.PaymentStatus
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.print.InvoicePrinting
import de.chc.rechnung.print.ReminderPdfRenderer
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val rEur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val rDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/**
 * Mahnwesen (0.8.0) inside the invoice preview: the letters sent so far (each can be shared again)
 * and a button for the next stage. Shown for issued invoices that are not fully paid, or that
 * already have reminders. [status] says where an invoice in instalments stands; without it: one payment.
 */
@Composable
fun ReminderCard(invoiceId: Long, invoiceNumber: String?, isOpen: Boolean, isOverdue: Boolean, onMessage: (String) -> Unit, status: PaymentStatus? = null) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reminders by app.database.reminderDao().observeForInvoice(invoiceId).collectAsState(initial = emptyList())
    var showCreate by remember { mutableStateOf(false) }
    if (!isOpen && reminders.isEmpty()) return
    val plan = status?.takeIf { it.inInstallments }
    val notYet = plan?.let(Reminders::notYet)
    val next = if (plan != null) Reminders.stage(reminders, plan).nextLevel else ((reminders.maxOfOrNull { it.level } ?: 0) + 1).takeIf { it <= Reminder.MAX_LEVEL }

    fun share(r: Reminder) {
        scope.launch {
            de.chc.rechnung.ui.pdfOrSay(onMessage) {
                val doc = ReminderPdfRenderer.render(app, r)
                val uri = InvoicePrinting.exportToUri(context, ReminderPdfRenderer.fileName(r, invoiceNumber), doc)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "${r.title} teilen oder drucken"))
            }
        }
    }

    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zahlungserinnerung & Mahnung", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (reminders.isEmpty() && notYet == null) {
                Text(
                    if (isOverdue) "Die Rechnung ist überfällig. Sie können eine freundliche Zahlungserinnerung schicken."
                    else "Noch nicht fällig. Eine Erinnerung ist erst nach Ablauf des Zahlungsziels üblich.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            (if (plan != null) reminders.sortedWith(Reminders.inOrder) else reminders.sortedBy { it.level }).forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.title} vom ${r.date.format(rDate)}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Frist ${r.deadline.format(rDate)} · ${de.chc.rechnung.domain.ReminderWords.amountInList(r)}" + if (r.fee > 0) " + Gebühr ${rEur.format(r.fee)}" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { share(r) }) { Icon(Icons.Filled.Share, contentDescription = "${r.title} teilen oder drucken") }
                }
            }
            if (isOpen && notYet != null) {
                Text(notYet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (isOpen && next != null) {
                OutlinedButton(materialDefaults = true, onClick = { showCreate = true }) { Text("${Reminder.levelTitle(next)} erstellen …") }
            } else if (isOpen) {
                Text("Alle drei Stufen sind verschickt. Weitere Schritte (z. B. gerichtliches Mahnverfahren) außerhalb der App.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showCreate) {
        CreateReminderDialog(
            title = Reminder.levelTitle(next ?: Reminder.MAX_LEVEL),
            onDismiss = { showCreate = false },
            onCreate = { days, fee, key -> Reminders.create(app, invoiceId, LocalDate.now(), days, fee, key) },
            onCreated = { showCreate = false; share(it) },
            onError = { showCreate = false; onMessage(de.chc.rechnung.ui.components.ownReason(it) ?: "Erstellen fehlgeschlagen. Bitte versuchen Sie es noch einmal.") }
        )
    }
}

@Composable
private fun CreateReminderDialog(
    title: String, onDismiss: () -> Unit, onCreate: suspend (Long, Double, String) -> Reminder, onCreated: (Reminder) -> Unit, onError: (Exception) -> Unit
) {
    val saving = de.chc.rechnung.ui.components.rememberDialogSave(onSaved = onCreated, onError = onError)
    // As soon as the letter is stored the next stage would show here; the dialog keeps its title until it closes.
    val shown = remember { arrayOf(title) }
    if (!saving.running) shown[0] = title
    var days by remember { mutableStateOf(Reminders.DEFAULT_DEADLINE_DAYS.toString()) }
    var fee by remember { mutableStateOf("") }
    val daysValue = days.trim().toLongOrNull()
    val feeValue = fee.trim().replace(".", "").replace(',', '.').ifBlank { "0" }.toDoubleOrNull()
    val open = de.chc.rechnung.ui.components.openPoints((daysValue == null || daysValue < 1) to de.chc.rechnung.ui.components.OpenPoint("Neue Frist in Tagen"), (feeValue == null || feeValue < 0) to de.chc.rechnung.ui.components.OpenPoint("Mahngebühr als Betrag"))
    AlertDialog(
        onDismissRequest = { if (!saving.running) onDismiss() },
        title = { Text("${shown[0]} erstellen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Datum: heute. Die App speichert das Schreiben und öffnet es danach zum Drucken, Speichern oder Versenden.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = days, onValueChange = { days = it.filter(Char::isDigit).take(3) },
                    label = { Text("Neue Frist in Tagen") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = daysValue == null || daysValue < 1
                )
                OutlinedTextField(
                    value = fee, onValueChange = { fee = it },
                    label = { Text("Mahngebühr in € (freiwillig)") }, placeholder = { Text("0,00") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = feeValue == null || feeValue < 0,
                    supportingText = { Text("Nur tatsächliche Kosten (z. B. Porto); bei der ersten Erinnerung üblicherweise keine.") }
                )
                de.chc.rechnung.ui.components.MissingLine(open)
            }
        },
        confirmButton = {
            de.chc.rechnung.ui.components.GreyTextButton("Erstellen", open, { val d = daysValue; val f = feeValue; if (d != null && f != null) saving.start { onCreate(d, f, saving.key) } }, enabled = !saving.running)
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving.running) { Text("Abbrechen") } }
    )
}
