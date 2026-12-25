package de.chc.termine.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.LoudConfirmDialog
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.theme.RechnungTheme
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * C6 measurement, not a regression test (only with LOOK_AUDIT=1): the two answers of every Material dialog in the apps
 * and Kontor, rebuilt from their labels, on a 360 dp phone. Writes build/look/dialogs/<size>.tsv. Labels as of 24.12.
 */
private data class Case(val at: String, val yesKind: Char, val yes: String, val noKind: Char, val no: String, val no2: String?)

private val cases = listOf(
    Case("MainActivity.kt:210", 'T', "Speichern", 'T', "Verwerfen", null),
    Case("MainActivity.kt:262", 'T', "Jetzt prüfen", 'T', "Später", null),
    Case("OutgoingUi.kt:203", 'T', "Rechnung ist bezahlt", 'T', "Rest ist noch offen", null),
    Case("BankLinesUi.kt:151", 'T', "Einlesen", 'T', "Abbrechen", null),
    Case("BelegeScreens.kt:445", 'T', "Korrektur speichern", 'T', "Abbrechen", null),
    Case("EingangAuswahl.kt:60", 'T', "Weiter", 'T', "Abbrechen", null),
    Case("FormChecks.kt:215", 'T', "Ergänzen", 'T', "Trotzdem speichern", null),
    Case("BackupScreen.kt:389", 'O', "Mit Passwort", 'O', "Ohne Passwort", null),
    Case("BackupScreen.kt:421", 'T', "Ausschalten", 'T', "Abbrechen", null),
    Case("BackupScreen.kt:431", 'T', "Öffnen", 'T', "Abbrechen", null),
    Case("BackupScreen.kt:505", 'T', "Festlegen", 'T', "Abbrechen", null),
    Case("BackupWizardScreen.kt:288", 'T', "Passwort festlegen", 'T', "Trotzdem ohne", null),
    Case("BasisdatenScreen.kt:240", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("CategoriesScreen.kt:288", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("CustomersScreen.kt:723", 'T', "Anlegen", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen.kt:663", 'T', "Abschließen", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen.kt:957", 'B', "Trotzdem speichern", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen.kt:957", 'B', "In Katalog speichern", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen.kt:1315", 'T', "Übernehmen", 'T', "Abbrechen", null),
    Case("InvoicePreviewScreen.kt:454", 'T', "Senden", 'T', "Abbrechen", null),
    Case("InvoicePreviewScreen.kt:610", 'T', "Trotzdem speichern", 'T', "Abbrechen", null),
    Case("InvoicePreviewScreen.kt:610", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("NumberFormatScreen.kt:141", 'T', "Verstanden – weiter", 'T', "Abbrechen", null),
    Case("NumberFormatScreen.kt:141", 'T', "Verstanden – Format ändern", 'T', "Abbrechen", null),
    Case("OfferEditorScreen.kt:507", 'T', "Abschließen", 'T', "Abbrechen", null),
    Case("OfferEditorScreen.kt:528", 'T', "Umwandeln", 'T', "Abbrechen", null),
    Case("OrderEditorScreen.kt:417", 'T', "Festschreiben", 'T', "Abbrechen", null),
    Case("OrderEditorScreen.kt:417", 'T', "Festschreiben und „Geliefert“", 'T', "Abbrechen", null),
    Case("PriceTableDialog.kt:48", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("PriceTableDialog.kt:48", 'T', "Anlegen", 'T', "Abbrechen", null),
    Case("PriceToolsUi.kt:61", 'T', "Auf 19 % ändern", 'T', "Abbrechen", null),
    Case("ProductsScreen.kt:805", 'B', "Hinzufügen", 'T', "Abbrechen", null),
    Case("RecurringScreens.kt:339", 'T', "Ja, so übernehmen", 'T', "Ändern", null),
    Case("RecurringScreens.kt:430", 'T', "Abschließen", 'T', "Abbrechen", null),
    Case("ReminderCard.kt:119", 'T', "Erstellen", 'T', "Abbrechen", null),
    Case("ZeitenScreens.kt:872", 'T', "Entwurf erstellen", 'T', "Abbrechen", null),
    Case("OrderScreens.kt:404", 'T', "Bestellung stornieren", 'T', "Nicht stornieren", null),
    Case("TerminScreen.kt:149", 'T', "Fällt aus", 'T', "Abbrechen", null),
    Case("TerminScreen.kt:159", 'T', "In den Kalender", 'T', "Jetzt nicht", null),
    Case("CrashReport.kt:94", 'T', "Fehlerbericht teilen", 'T', "Verwerfen", "Später"),
    Case("PriceToolsUi.kt:118", 'T', "Preise ändern", 'T', "Abbrechen", null),
    Case("PriceToolsUi.kt:118", 'T', "Preis ändern", 'T', "Abbrechen", null),
    Case("SettingsScreen.kt:497", 'T', "Jetzt löschen", 'T', "Abbrechen", null),
    Case("TerminScreen before fix", 'T', "Als geliefert markieren", 'T', "Nein, nur erledigt", null),
    Case("TerminScreen before fix", 'T', "Datum übernehmen", 'T', "Nicht übernehmen", null),
)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class DialogAnswersMeasure {
    @get:Rule val rule = createMainThreadComposeRule()
    private var tapped = ""

    @Before fun setUp() = assumeTrue("measuring walk, set LOOK_AUDIT=1", looking)

    @Composable private fun Answer(kind: Char, label: String) {
        val tap = { tapped = label }
        when (kind) {
            'B' -> Button(onClick = tap) { Text(label) }
            'O' -> OutlinedButton(onClick = tap) { Text(label) }
            else -> TextButton(onClick = tap) { Text(label) }
        }
    }

    /** Where the button would be, and how much of its height is visible. */
    private fun box(label: String): Pair<Rect, Float> {
        val n = rule.onNode(hasText(label) and hasClickAction()).fetchSemanticsNode()
        val p = n.positionInRoot
        return Rect(p.x, p.y, p.x + n.size.width, p.y + n.size.height) to n.boundsInRoot.height
    }

    private fun measure(name: String) {
        var current by mutableStateOf(0)
        rule.setContent {
            RechnungTheme {
                key(current) {
                    val c = cases.getOrNull(current)
                    if (c != null) AlertDialog(
                        onDismissRequest = {}, title = { Text("Frage?") }, text = { Text("TEST Text.") },
                        confirmButton = { Answer(c.yesKind, c.yes) },
                        dismissButton = { if (c.no2 == null) Answer(c.noKind, c.no) else Row { Answer(c.noKind, c.no); Answer(c.noKind, c.no2) } },
                    ) else LoudConfirmDialog("Alles löschen?", "Alle Beispieldaten jetzt löschen", { tapped = "yes" }, { tapped = "no" }, dismissLabel = "Nein, lieber behalten") { Text("TEST Text.") }
                }
            }
        }
        val d = rule.density.density
        val lines = (0..cases.size).map { i ->
            current = i; rule.waitForIdle()
            val c = cases.getOrNull(i) ?: Case("LoudConfirmDialog (control)", 'B', "Alle Beispieldaten jetzt löschen", 'T', "Nein, lieber behalten", null)
            val (y, yShown) = box(c.yes)
            val (n, nShown) = box(c.no)
            val across = minOf(y.right, n.right) - maxOf(y.left, n.left)
            val down = minOf(y.bottom, n.bottom) - maxOf(y.top, n.top)
            val overlap = if (across > 1 && down > 1) down / d else 0f
            var hit = ""
            if (overlap > 0) {
                tapped = ""
                val at = Offset((maxOf(y.left, n.left) + minOf(y.right, n.right)) / 2, (maxOf(y.top, n.top) + minOf(y.bottom, n.bottom)) / 2)
                rule.onAllNodes(isRoot()).onLast().performTouchInput { click(at) }
                rule.waitForIdle(); hit = tapped
            }
            listOf(c.at, c.yes, c.no, overlap.toInt(), ((y.height - yShown) / d).toInt(), ((n.height - nShown) / d).toInt(), hit).joinToString("\t")
        }
        File("build/look/dialogs/$name.tsv").apply { parentFile!!.mkdirs() }.writeText(lines.joinToString("\n", postfix = "\n"))
    }

    @Test fun at100() = measure("100")
    @Config(fontScale = 1.5f) @Test fun at150() = measure("150")
    @Config(fontScale = 2f) @Test fun at200() = measure("200")
}
