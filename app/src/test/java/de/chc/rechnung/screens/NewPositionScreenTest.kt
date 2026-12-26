package de.chc.rechnung.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.data.Product
import de.chc.rechnung.ui.screens.InvoiceEditorScreen
import de.chc.rechnung.ui.screens.OfferEditorScreen
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * TF 09: after a second article is picked, the page is at the new position, not back at the first one: its amount shows 1 and is
 * selected, so that typing overwrites it. Offer, invoice and order. Pictures with SHOTS=<folder>.
 */
abstract class NewPosition(private val name: String, override val systemFontScale: Float) : ScreenWalk() {
    private val amounts = hasText("Menge") and hasSetTextAction()
    private fun texts() = compose.onAllNodes(amounts).fetchSemanticsNodes().map { it.config[SemanticsProperties.EditableText].text }
    private fun pick(article: String) {
        press(button("Aus Katalog"))
        val item = hasText(article, substring = true) and hasClickAction()
        waitFor(item); scrollTo(compose.onAllNodes(item)[0]); tap(compose.onAllNodes(item)[0]); compose.waitForIdle()
    }

    private fun walk(page: String, content: @Composable () -> Unit) {
        seedCustomer()
        runBlocking { for (n in listOf("TEST Buche", "TEST Eiche")) app.database.productDao().upsert(Product(name = n, unit = "Ster", defaultUnitPriceNet = 90.0)) }
        compose.setContent { RechnungTheme { content() } }
        pick("TEST Buche"); waitFor(amounts, 20_000)
        val first = compose.onAllNodes(amounts)[0]; scrollTo(first); tap(first); first.performTextReplacement("5")
        pick("TEST Eiche"); compose.waitUntil(20_000) { texts().size == 2 }
        // Whatever still happens after the dialog has closed; the clock of the test stands still by itself.
        repeat(20) { compose.mainClock.advanceTimeBy(50); compose.waitForIdle() }
        System.getenv("SHOTS")?.let { captureScreenRoboImage("$it/${name}_$page.png") }
        val second = compose.onAllNodes(amounts)[1]; val n = second.fetchSemanticsNode()
        assertEquals("amounts", listOf("5", "1"), texts())
        assertTrue("the new amount is on the screen: ${n.boundsInRoot} of ${n.size}", n.boundsInRoot.height >= n.size.height - 1)
        assertEquals("the new amount has the cursor", listOf(n.id), compose.onAllNodes(isFocused()).fetchSemanticsNodes().map { it.id })
        assertEquals("its 1 is selected", TextRange(0, 1), n.config.getOrNull(SemanticsProperties.TextSelectionRange))
        second.performTextInput("3"); compose.waitForIdle()
        assertEquals("typing overwrites it", listOf("5", "3"), texts())
        // Only once: going back to the first one stays there.
        scrollTo(first); tap(first); first.performTextReplacement("7"); repeat(20) { compose.mainClock.advanceTimeBy(50); compose.waitForIdle() }
        assertEquals(listOf("7", "3"), texts()); assertEquals("5 to 7", first.fetchSemanticsNode().id, compose.onNode(isFocused()).fetchSemanticsNode().id)
    }

    @Test fun offer() = walk("offer") { OfferEditorScreen(0L, onDone = {}, onOpenInvoice = {}, onOpenOffer = {}) }
    @Test fun invoice() = walk("invoice") { InvoiceEditorScreen(0L, onDone = {}, onPreview = {}) }
    @Test fun order() = walk("order") { OrderEditorScreen(0L, onDone = {}) }
}
private const val PHONE = "w360dp-h740dp-xhdpi"
private const val TABLET = "w1333dp-h800dp-land-hdpi"
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class NewPositionPhone100Test : NewPosition("phone_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE) class NewPositionPhone200Test : NewPosition("phone_200", 2f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class NewPositionTablet100Test : NewPosition("tablet_100", 1f)
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET) class NewPositionTablet200Test : NewPosition("tablet_200", 2f)
