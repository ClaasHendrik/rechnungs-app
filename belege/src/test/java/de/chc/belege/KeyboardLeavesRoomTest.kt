package de.chc.belege

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.keyboard
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The owner, TF 146: with the keyboard open „Speichern“ could not be reached. The form scrolls to its end above the keyboard. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KeyboardLeavesRoomTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun kontorThere() { FakeKontor(compose.activity.application as RechnungApp).install(); KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED } }
    @After fun reset() { KontorStatus.probe = KontorStatus::check }

    @Test fun amountAndSaveStayAboveTheKeyboard() {
        compose.setContent { RechnungTheme { BelegeAppRoot(onExit = {}, startNew = true) } }
        val amount = hasText("Betrag brutto (€)") and hasSetTextAction()
        compose.waitUntil(30_000) { compose.onAllNodes(amount).fetchSemanticsNodes().isNotEmpty() }
        val edge = compose.onRoot().getUnclippedBoundsInRoot().bottom - 320.dp
        compose.onNode(amount).performScrollTo().performClick()
        compose.keyboard(320, barDp = 24)
        val field = compose.onNode(amount).getUnclippedBoundsInRoot().bottom
        val save = compose.onNode(hasText("Beleg speichern")).performScrollTo().getUnclippedBoundsInRoot()
        println("KEYBOARD edge $edge, amount ends $field, save ${save.top} to ${save.bottom}")
        assertTrue("the amount being typed is covered: $field, keyboard from $edge", field <= edge)
        assertTrue("„Speichern“ is covered: ${save.bottom}, keyboard from $edge", save.bottom <= edge)
        compose.keyboard(0, barDp = 24)
        assertTrue(compose.onAllNodesWithText("Beleg speichern").fetchSemanticsNodes().isNotEmpty())
    }
}
