package de.chc.belege

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.bank.BankStatementImport
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.domain.KontorLink
import de.chc.rechnung.ui.theme.RechnungTheme
import java.io.File
import java.util.Timer
import kotlin.concurrent.schedule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The question for the columns of an unknown bank's CSV file, on a phone in the Belege app. TEST data only.
 *
 * The dialog has to set its own width (the shared [de.chc.rechnung.ui.components.AlertDialog]). With Android's own
 * dialog width, below 600 dp, a dialog with input fields never finishes measuring: the app freezes and the file cannot
 * be read in (the same as „Zahlung erfassen“ on 29.11.2026). So neither Material's dialog nor a way to keep the
 * platform's width belongs here; without the own width every case below fails.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class BelegeBankCsvColumnsPhoneTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Before fun kontor() { FakeKontor(app).install() }
    @After fun reset() { KontorLink.call = { _, _, _ -> null } }

    /**
     * The limit for one case. A dialog that lays itself out for ever keeps a single wait busy (seen at 2×), so the limits
     * of the waits never apply; this one fails on the main thread, between two layouts.
     */
    private fun within(seconds: Long, case: () -> Unit) {
        val main = Handler.createAsync(Looper.getMainLooper())
        val watch = Timer(true)
        watch.schedule(seconds * 1000) { main.post { throw AssertionError("not finished after $seconds s: the dialog never settles") } }
        try { case() } finally { watch.cancel(); main.removeCallbacksAndMessages(null) }
    }

    private fun waitFor(text: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun readsTheFile(textSize: Float, screen: Float) = within(seconds = 100) {
        RuntimeEnvironment.setFontScale(textSize)
        // The app knows a bank again by its header line and then does not ask, so every case is another bank.
        val bank = System.nanoTime()
        val csv = File(app.cacheDir, "TEST-$bank.csv").apply {
            writeText("Buchungstag;Verwendungszweck;Auftraggeber;Betrag;Zahler $bank\n05.12.26;TEST Zweck $bank;TEST Falsche Spalte;11,50;TEST Maria\n")
        }
        compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(csv), onClose = {}) } } }

        waitFor("Spalten der CSV-Datei")
        val width = compose.onNode(isDialog()).getUnclippedBoundsInRoot().width.value
        assertTrue("the dialog sets its own width, 92 % of $screen dp, not $width dp", width in screen * 0.92f - 1..screen * 0.92f + 1)

        // Large text needs more room than the screen has: the fields scroll, none is squashed.
        for (label in listOf("Datum", "Betrag", "Name (Zahler)", "Verwendungszweck")) {
            val field = compose.onNode(hasText(label) and hasClickAction()).performScrollTo()
            val height = field.getUnclippedBoundsInRoot().height.value
            assertTrue("„$label“ has its full height, not $height dp", height >= 56f)
            field.assertIsDisplayed()
        }

        compose.onNode(hasText("Name (Zahler)") and hasClickAction()).performScrollTo().performClick()
        waitFor("Zahler $bank")
        compose.onAllNodes(hasText("Zahler $bank") and hasClickAction()).onLast().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Einlesen").performClick()
        waitFor("1 neue Buchung eingelesen")

        val line = runBlocking { app.database.bankLineDao().getAll() }.single { it.reference == "TEST Zweck $bank" }
        assertEquals("the name comes from the chosen column", "TEST Maria", line.counterparty)
        assertEquals(11.5, line.amount, 0.001)
    }

    @Test fun phone360() = readsTheFile(1f, 360f)
    @Test fun phone360LargeText() = readsTheFile(2f, 360f)
    @Config(qualifiers = "w411dp-h891dp-xhdpi") @Test fun phone411() = readsTheFile(1f, 411f)
    @Config(qualifiers = "w411dp-h891dp-xhdpi") @Test fun phone411LargeText() = readsTheFile(2f, 411f)
}
