package de.chc.belege

import com.github.takahirom.roborazzi.captureScreenRoboImage
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.createMainThreadAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Screenshots for the web test protocol (app chip „Belege“): `build/protocol-shots/<device>/BA_*.png`. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class BelegeShotsBase(private val device: String) {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()

    @Before fun kontorThere() { FakeKontor(compose.activity.application as RechnungApp).install(); KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }; compose.activityRule.scenario.recreate() }
    @After fun reset() { KontorStatus.probe = KontorStatus::check }

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun shot(name: String) {
        compose.waitForIdle(); Thread.sleep(50); compose.waitForIdle()
        captureScreenRoboImage("build/protocol-shots/$device/$name.png")
    }

    @Test fun shots() {
        waitForText("Belege & Ausgaben")
        val app = compose.activity.application as RechnungApp
        runBlocking {
            val dao = app.database.expenseDao()
            dao.upsert(Expense(id = 1, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0))
            dao.upsert(Expense(id = 2, date = LocalDate.of(2026, 12, 3), supplier = "TEST Baumarkt", gross = 20.0))
            dao.upsert(Expense(id = 3, date = LocalDate.of(2026, 12, 9), supplier = "TEST Forstbedarf", gross = 118.9))
        }
        compose.activityRule.scenario.recreate()
        waitForText("TEST Baumarkt")
        shot("BA_01_start")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Beleg erfassen")), useUnmergedTree = true).onLast().performClick()
        waitForText("Lieferant")
        shot("BA_02_beleg_erfassen")
    }

    /** Separate test: the Kontor state is kept across a recreate, so „without Kontor“ needs a fresh start. */
    @Test fun withoutKontor() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.MISSING }
        compose.activityRule.scenario.recreate()
        waitForText("Kontor installieren")
        shot("BA_03_ohne_kontor")
    }
}

@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class BelegeShotsPhoneTest : BelegeShotsBase("phone")

@Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class BelegeShotsTabletTest : BelegeShotsBase("tablet")
