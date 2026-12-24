package de.chc.rechnung.look

import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.ui.screens.ImportInvoiceScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 771 (found by M3): „Alte Rechnung importieren“ – the payment term next to the date was squeezed to nothing at larger text. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2400dp-xhdpi")
class OldInvoiceFieldsTest : GuideHarness() {
    @Test fun dateAndPaymentTermHaveRoom() {
        seedBase()
        var width by mutableStateOf(360)
        var scale by mutableStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                RechnungTheme { Box(Modifier.requiredWidth(width.dp)) { ImportInvoiceScreen(0L, onDone = {}) } }
            }
        }
        waitFor(hasText("Zahlungsziel (Tage)"))
        val bad = mutableListOf<String>()
        for ((w, s) in listOf(360 to 1f, 320 to 1f, 360 to 1.3f, 411 to 1.5f, 360 to 2f)) {
            width = w; scale = s
            compose.waitForIdle()
            val term = compose.onNode(hasText("Zahlungsziel (Tage)")).fetchSemanticsNode().boundsInRoot
            val date = compose.onAllNodes(hasText("Rechnungsdatum"))[0].fetchSemanticsNode().boundsInRoot
            val px = compose.density.density
            if (term.width / px < 120 || date.width / px < 120 || term.overlaps(date)) bad += "$w dp, text $s: term ${term.width / px} dp, date ${date.width / px} dp"
        }
        assertTrue(bad.toString(), bad.isEmpty())
    }
}
