package de.chc.termine.look

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * C6: the answers of every dialog with two of them, in all apps and Kontor, rebuilt from their labels (as of 24.12.;
 * a label changed later is not noticed here). They never lie over each other and never get cut, „yes“ stands above
 * „no“ when they need two lines, and at normal text size they stand where Material puts them. TEST data only.
 * With LOOK_AUDIT=1 each dialog is also pictured (build/look/dialogs/).
 */
private data class Case(
    val at: String, val yesKind: Char, val yes: String, val noKind: Char, val no: String, val no2: String?,
    /** Keeps the platform's width (`ownWidth = false`). */
    val direct: Boolean = false,
)

private val cases = listOf(
    Case("MainActivity", 'T', "Speichern", 'T', "Verwerfen", null),
    Case("MainActivity", 'T', "Jetzt prüfen", 'T', "Später", null),
    Case("OutgoingUi", 'T', "Rechnung ist bezahlt", 'T', "Rest ist noch offen", null, direct = true),
    Case("BankLinesUi", 'T', "Einlesen", 'T', "Abbrechen", null, direct = true),
    Case("BelegeScreens", 'T', "Korrektur speichern", 'T', "Abbrechen", null),
    Case("EingangAuswahl", 'T', "Weiter", 'T', "Abbrechen", null),
    Case("FormChecks", 'T', "Ergänzen", 'T', "Trotzdem speichern", null),
    Case("BackupScreen", 'O', "Mit Passwort", 'O', "Ohne Passwort", null),
    Case("BackupScreen", 'T', "Ausschalten", 'T', "Abbrechen", null),
    Case("BackupScreen", 'T', "Öffnen", 'T', "Abbrechen", null),
    Case("BackupScreen", 'T', "Festlegen", 'T', "Abbrechen", null),
    Case("BackupWizardScreen", 'T', "Passwort festlegen", 'T', "Trotzdem ohne", null, direct = true),
    Case("BasisdatenScreen", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("CategoriesScreen", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("CustomersScreen", 'T', "Anlegen", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen", 'T', "Abschließen", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen", 'B', "Trotzdem speichern", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen", 'B', "In Katalog speichern", 'T', "Abbrechen", null),
    Case("InvoiceEditorScreen", 'T', "Übernehmen", 'T', "Abbrechen", null),
    Case("InvoicePreviewScreen", 'T', "Senden", 'T', "Abbrechen", null),
    Case("InvoicePreviewScreen", 'T', "Trotzdem speichern", 'T', "Abbrechen", null),
    Case("InvoicePreviewScreen", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("NumberFormatScreen", 'T', "Verstanden – weiter", 'T', "Abbrechen", null),
    Case("NumberFormatScreen", 'T', "Verstanden – Format ändern", 'T', "Abbrechen", null),
    Case("OfferEditorScreen", 'T', "Abschließen", 'T', "Abbrechen", null),
    Case("OfferEditorScreen", 'T', "Umwandeln", 'T', "Abbrechen", null),
    Case("OrderEditorScreen", 'T', "Festschreiben", 'T', "Abbrechen", null),
    Case("OrderEditorScreen", 'T', "Festschreiben und „Geliefert“", 'T', "Abbrechen", null),
    Case("PriceTableDialog", 'T', "Speichern", 'T', "Abbrechen", null),
    Case("PriceTableDialog", 'T', "Anlegen", 'T', "Abbrechen", null),
    Case("PriceToolsUi", 'T', "Auf 19 % ändern", 'T', "Abbrechen", null),
    Case("ProductsScreen", 'B', "Hinzufügen", 'T', "Abbrechen", null),
    Case("RecurringScreens", 'T', "Ja, so übernehmen", 'T', "Ändern", null),
    Case("RecurringScreens", 'T', "Abschließen", 'T', "Abbrechen", null),
    Case("ReminderCard", 'T', "Erstellen", 'T', "Abbrechen", null),
    Case("ZeitenScreens", 'T', "Entwurf erstellen", 'T', "Abbrechen", null),
    Case("OrderScreens", 'T', "Bestellung stornieren", 'T', "Nicht stornieren", null, direct = true),
    Case("TerminScreen", 'T', "Fällt aus", 'T', "Abbrechen", null),
    Case("TerminScreen", 'T', "In den Kalender", 'T', "Jetzt nicht", null),
    Case("CrashReport", 'T', "Fehlerbericht teilen", 'T', "Verwerfen", "Später", direct = true),
    Case("PriceToolsUi bulk", 'T', "Preise ändern", 'T', "Abbrechen", null),
    Case("PriceToolsUi bulk", 'T', "Preis ändern", 'T', "Abbrechen", null),
    Case("SettingsScreen practice data", 'T', "Jetzt löschen", 'T', "Abbrechen", null),
    Case("TerminScreen delivered", 'T', "Als geliefert markieren", 'T', "Nein, nur erledigt", null),
    Case("TerminScreen invoice date", 'T', "Datum übernehmen", 'T', "Nicht übernehmen", null),
)

private val LONG = "TEST Ein langer Text, der gescrollt werden muss. ".repeat(40)

abstract class DialogAnswers(private val cfg: String) {
    @get:Rule val rule = createMainThreadComposeRule()
    private var tapped = ""
    private var current by mutableStateOf(0)
    private var material by mutableStateOf(false)

    @Composable private fun Answer(kind: Char, label: String) {
        val tap = { tapped = label }
        when (kind) {
            'B' -> Button(onClick = tap) { Text(label) }
            'O' -> OutlinedButton(onClick = tap) { Text(label) }
            else -> TextButton(onClick = tap) { Text(label) }
        }
    }

    @Composable private fun Asked(c: Case, long: Boolean) {
        val title: @Composable () -> Unit = { Text(if (long) "Die App wurde unerwartet beendet" else "Frage?") }
        val text: @Composable () -> Unit = {
            if (long) Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) { Text(LONG) } else Text("TEST Text.")
        }
        val yes: @Composable () -> Unit = { Answer(c.yesKind, c.yes) }
        val no: @Composable () -> Unit = {
            if (c.no2 == null) Answer(c.noKind, c.no) else Column { Answer(c.noKind, c.no); Answer(c.noKind, c.no2) }
        }
        val own = !c.direct
        // Material's own, sized like the app's dialog: the reference for normal text size.
        if (material) androidx.compose.material3.AlertDialog(onDismissRequest = {}, confirmButton = yes, dismissButton = no, title = title, text = text,
            modifier = if (own) Modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f) else Modifier,
            properties = DialogProperties(usePlatformDefaultWidth = !own))
        else AlertDialog(onDismissRequest = {}, confirmButton = yes, dismissButton = no, title = title, text = text, ownWidth = own)
    }

    private fun labels(c: Case) = listOfNotNull(c.yes, c.no, c.no2)

    /** Where each button would be, and how much of its height is visible. */
    private fun boxes(c: Case): List<Pair<Rect, Float>> = labels(c).map { label ->
        val n = rule.onNode(hasText(label) and hasClickAction()).fetchSemanticsNode()
        val p = n.positionInRoot
        Rect(p.x, p.y, p.x + n.size.width, p.y + n.size.height) to n.boundsInRoot.height
    }

    private fun show(long: Boolean = false) = rule.setContent { RechnungTheme { key(current, material) { Asked(cases[current], long) } } }
    private fun open(i: Int, asMaterial: Boolean = false) { material = asMaterial; current = i; rule.waitForIdle() }

    private fun problems(c: Case): List<String> {
        val found = boxes(c)
        val names = labels(c)
        val out = mutableListOf<String>()
        fun say(what: String) = out.add("${c.at} „${c.yes}“: $what")
        found.forEachIndexed { i, (box, shown) ->
            if (box.height - shown > 1) say("„${names[i]}“ is cut")
            for (j in i + 1 until found.size) {
                val other = found[j].first
                if (minOf(box.right, other.right) - maxOf(box.left, other.left) > 1 && minOf(box.bottom, other.bottom) - maxOf(box.top, other.top) > 1)
                    say("„${names[i]}“ and „${names[j]}“ overlap")
            }
        }
        val (yes, no) = found[0].first to found[1].first
        if (minOf(yes.bottom, no.bottom) - maxOf(yes.top, no.top) <= 1 && yes.top > no.top) say("„no“ stands above „yes“")
        // A tap near the edge that faces the other answer still means this one.
        found.forEachIndexed { i, (box, _) ->
            for (y in listOf(box.top + 3, box.bottom - 3)) {
                tapped = ""
                rule.onAllNodes(isRoot()).onLast().performTouchInput { click(Offset(box.center.x, y)) }
                rule.waitForIdle()
                if (tapped != names[i]) say("a tap on „${names[i]}“ gives „$tapped“")
            }
        }
        return out.distinct()
    }

    private fun allFine() {
        show()
        val all = cases.indices.flatMap { i ->
            open(i)
            if (looking) captureScreenRoboImage("build/look/dialogs/$cfg-${(rule.density.fontScale * 100).toInt()}/$i.png")
            problems(cases[i])
        }
        assertEquals("", all.joinToString("\n"))
    }

    @Test fun atNormalSize() = allFine()
    @Config(fontScale = 1.5f) @Test fun atOneAndAHalf() = allFine()
    @Config(fontScale = 2f) @Test fun atDoubleSize() = allFine()

    @Test fun atNormalSizeWhereMaterialPutsThem() {
        show()
        val moved = cases.indices.mapNotNull { i ->
            open(i, asMaterial = true); val before = boxes(cases[i]).map { it.first }
            open(i); val after = boxes(cases[i]).map { it.first }
            "${cases[i].at} „${cases[i].yes}“: $before -> $after".takeIf { before != after }
        }
        assertEquals("", moved.joinToString("\n"))
    }

    @Config(fontScale = 2f) @Test fun answersStayBelowALongText() {
        show(long = true)
        val i = cases.indexOfFirst { it.no2 != null }
        open(i)
        assertEquals("", problems(cases[i]).joinToString("\n"))
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class DialogAnswersPhoneTest : DialogAnswers("phone")

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class DialogAnswersTabletTest : DialogAnswers("tablet")

private const val NARROW_PHONE = "w320dp-h640dp-port-xhdpi"

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = NARROW_PHONE)
class DialogAnswersNarrowPhoneTest : DialogAnswers("narrow")
