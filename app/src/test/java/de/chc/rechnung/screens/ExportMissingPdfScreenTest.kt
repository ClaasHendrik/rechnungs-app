package de.chc.rechnung.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.screens.TaxAdvisorExportScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * After the export the page says which invoices have no PDF in the file, for both buttons. Every PDF fails here, because the test
 * environment cannot write one. Pictures with SHOTS=<folder>.
 */
abstract class ExportMissingPdfScreen(private val name: String, override val systemFontScale: Float) : ScreenWalk() {
    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test fun thePageNamesThem() {
        val customer = seedCustomer(); val day = TaxAdvisorExport.presets()[1].from.plusDays(3)
        val numbers = runBlocking { (0..1).map { d -> GuideSeed.draft(app, customer).let { app.invoiceRepository.finalize(it, day.plusDays(d.toLong())); app.database.invoiceDao().getById(it)!!.invoiceNumber!! } } }
        val saved = File(app.cacheDir, "TEST-saved.zip").apply { writeText("") }
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(code: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                dispatchResult(code, Activity.RESULT_OK, Intent().setData(Uri.fromFile(saved)))
            } } }
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) { RechnungTheme { TaxAdvisorExportScreen(onBack = {}) } } }
        waitFor(hasText("2 Rechnungen · Brutto", substring = true))
        // Its hints come later than the sums and push the buttons down: until then a button can move away while it is looked at.
        compose.waitUntil("the check for completeness is done", UI_TIMEOUT_MS) { there("Wird geprüft …") == 0 }
        val sentence = "Bei 2 Rechnungen fehlt die PDF-Datei: ${numbers.joinToString(", ")}. Die Listen und Summen sind vollständig."
        for (label in listOf("Per E-Mail senden", "Als Datei speichern")) {
            press(button(label))
            var seen = false
            try { waitFor(hasText(sentence, substring = true), 20_000)
                // All of it on the screen without scrolling by hand.
                val node = compose.onAllNodes(hasText(sentence, substring = true), useUnmergedTree = true)[0]
                for (i in 1..20) { compose.waitForIdle(); node.fetchSemanticsNode().let { seen = it.boundsInRoot.height >= it.size.height - 1 }; if (seen) break; Thread.sleep(50) } } finally { System.getenv("SHOTS")?.let { captureScreenRoboImage("$it/${name}_${label.take(3)}.png") } }
            assertTrue("on the screen after „$label“", seen)
            assertEquals("said once", 1, there(sentence)); assertEquals("saved", if (label.startsWith("Als")) 1 else 0, there("Gespeichert: "))
        }
    }
}
private const val PHONE = "w360dp-h740dp-xhdpi"
private const val TABLET = "w1333dp-h800dp-land-hdpi"
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class ExportMissingPdfPhone100Test : ExportMissingPdfScreen("phone_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class ExportMissingPdfPhone200Test : ExportMissingPdfScreen("phone_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class ExportMissingPdfTablet100Test : ExportMissingPdfScreen("tablet_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class ExportMissingPdfTablet200Test : ExportMissingPdfScreen("tablet_200", 2f)
