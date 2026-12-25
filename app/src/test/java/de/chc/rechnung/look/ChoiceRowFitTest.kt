package de.chc.rechnung.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import de.chc.rechnung.createMainThreadComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.ui.components.ChoiceRow
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The labels of every [ChoiceRow] in the apps, with the most parts per line each place asks for (null = the default). */
internal val CHOICES: List<Pair<List<String>, Int?>> = listOf(
    listOf("Brutto (Endpreis)", "Netto") to null,
    listOf("Anzahl", "Zeit", "Länge", "Fläche", "Volumen", "Gewicht", "Pauschal") to null,
    listOf("Verkauf", "Einkauf", "beides") to null,
    listOf("Stück", "Paar", "Festmeter", "Raummeter", "+ eigene") to null,
    listOf("Auswahlliste", "Zahl", "Text") to null,
    listOf("Letzter Monat", "Letztes Quartal", "Dieses Jahr", "Letztes Jahr") to 2,
    listOf("Überweisung", "Bar", "Sonstiges") to null,
    listOf("wöchentlich", "14-tägig", "monatlich") to null,
    listOf("Rechnung", "Abschlagsrechnung", "Schlussrechnung") to 2,
    listOf("Einzeln", "Zusammengefasst") to 2,
    listOf("Alle Artikel", "Warengruppe „TEST Brennholz“", "Preistabelle „TEST Kaminholz“") to 2,
    listOf("um %", "um € je Einheit") to 2,
    listOf("Alle 2 Wochen", "Monatlich", "Vierteljährlich", "Halbjährlich", "Jährlich") to 2,
    listOf("Ganzjährig\nJan–Dez", "Winter\nOkt–März", "Sommer\nApr–Sep", "Eigene\nMonate wählen") to 2,
    listOf("Am 1. des Monats", "Genauer Tag", "Tage nach Rechnung") to 3,
    listOf("An einem Wochentag", "Tage nach Rechnung") to 3,
    listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So") to 4,
    listOf("Tag im Monat", "Wochentag") to 2,
    listOf("1.", "2.", "3.", "4.", "Letzter") to 5,
    listOf("Wie Android", "Immer hell", "Immer dunkel") to 3,
    listOf("Auf Vordruck drucken", "Formular-Layout", "Eigenes Layout") to null,
    listOf("Alle", "Kunden", "Lieferanten") to 3,
    listOf("Kunde", "Lieferant", "beides") to 3,
    listOf("Ja, sammeln", "Nein") to null,
    listOf("Ware/Material", "Betriebsausgabe") to 2,
    listOf("19 %", "7 %", "0 %") to null,
    // Places that ask for more parts per line on a wide screen.
    listOf("Rechnung", "Abschlagsrechnung", "Schlussrechnung") to 3,
    listOf("Ganzjährig\nJan–Dez", "Winter\nOkt–März", "Sommer\nApr–Sep", "Eigene\nMonate wählen") to 4,
)

/** Finding 11 of the look check of 24.12.2026: with large text the labels of the choice buttons were cut. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class ChoiceRowFitTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private var shown by mutableStateOf(CHOICES.first())
    private var selected by mutableStateOf<String?>(null)

    private fun start(scale: Float, width: Int) {
        RuntimeEnvironment.setFontScale(scale)
        compose.setContent {
            RechnungTheme {
                Column(Modifier.width(width.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val (options, most) = shown
                    if (most == null) ChoiceRow(options, selected, { it }, { selected = it })
                    else ChoiceRow(options, selected, { it }, { selected = it }, maxPerRow = most)
                }
            }
        }
    }

    private fun parts(): List<SemanticsNode> = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).fetchSemanticsNodes()
    private fun places(): List<Rect> = parts().map { it.boundsInRoot }
    private fun cut(): List<String> {
        compose.waitForIdle()
        val root = compose.onAllNodes(isRoot()).fetchSemanticsNodes().last()
        val texts = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().last()
        return LookAudit.audit(root, texts, compose.density.density, null, 0, 0).filter { it.kind == "CUT" || it.kind == "BREAK" || it.kind == "OVERLAP" }
            .map { "„${it.what.replace('\n', '/')}“ (selected: ${selected?.replace('\n', '/')}): ${it.detail}" }
    }

    /** Every label is whole, whichever part is chosen, and choosing one moves nothing. */
    private fun check(scale: Float, width: Int = 328) {
        start(scale, width)
        val wrong = mutableListOf<String>()
        CHOICES.forEach { choice ->
            shown = choice; selected = null
            wrong += cut()
            val before = places()
            assertEquals(choice.first.size, before.size)
            choice.first.forEachIndexed { i, option ->
                compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))[i].performSemanticsAction(SemanticsActions.OnClick)
                wrong += cut()
                assertEquals("chosen", option, selected)
                assertEquals("read as chosen", listOf(i), parts().indices.filter { parts()[it].config.getOrNull(SemanticsProperties.Selected) == true })
                if (places() != before) wrong += "${choice.first}: choosing „$option“ moves the parts"
            }
            val density = compose.density.density
            before.groupBy { it.top }.values.forEach { line -> assertEquals("one height per line in ${choice.first}", 1, line.map { it.height }.distinct().size) }
            assertTrue("at least 44 dp high", before.all { it.height >= 44 * density - 1 })
        }
        assertEquals("${wrong.size} problems\n" + wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun phone100() = check(1f)
    @Test fun phone130() = check(1.3f)
    @Test fun phone150() = check(1.5f)
    @Test fun phone200() = check(2f)
    /** Inside a card or a dialog there is less room. */
    @Test fun narrow100() = check(1f, 280)
    @Test fun narrow200() = check(2f, 280)
    @Config(qualifiers = "w1333dp-h800dp-land-hdpi") @Test fun tablet100() = check(1f, 800)
    @Config(qualifiers = "w1333dp-h800dp-land-hdpi") @Test fun tablet200() = check(2f, 800)
}
