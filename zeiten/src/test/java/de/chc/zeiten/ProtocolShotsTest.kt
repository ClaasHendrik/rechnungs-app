package de.chc.zeiten

import android.os.Bundle
import com.github.takahirom.roborazzi.captureScreenRoboImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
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
import de.chc.verbund.KontorZeitenContract as C

/**
 * Screenshots for the web test protocol (app chip „Zeiten“), phone and tablet: `build/protocol-shots/<device>/ZP_*.png`.
 * Fake Kontor with TEST data only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ZeitenShotsBase(private val device: String) {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()

    private fun fakeKontor(method: String, arg: String?): Bundle? = when (method) {
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Anna", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY -> C.bundle(C.productsJson(listOf(C.Product(9, "TEST Arbeitszeit", "Std.", "45.00", "STANDARD"))))
        C.OFFERS -> if (arg == null) C.bundle(C.docsJson(listOf(C.Doc(3, "AN-1", 5, "2026-12-01", "OFFEN", validUntil = "2026-12-31"))))
            else C.bundle(C.docJson(C.Doc(3, "AN-1", 5, "2026-12-01", "OFFEN", notes = "TEST Notiz", validUntil = "2026-12-31",
                lines = listOf(C.Line(1, "TEST Arbeitszeit", "4", "Std.", "45.00", "STANDARD", 9)))).toString())
        C.ORDERS, C.INVOICES -> C.bundle("[]")
        else -> null
    }

    @Before fun kontorThere() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        kontor = FakeKontor(ApplicationProvider.getApplicationContext(), ::fakeKontor).install()
        compose.activityRule.scenario.recreate()
    }
    @After fun reset() {
        KontorStatus.probe = KontorStatus::check
        kontor.uninstall()
    }
    private lateinit var kontor: FakeKontor

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun shot(name: String) {
        compose.waitForIdle(); Thread.sleep(50); compose.waitForIdle()
        captureScreenRoboImage("build/protocol-shots/$device/$name.png")
    }

    @Test fun shots() = runBlocking {
        waitForText("Zeiten")
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        val pid = Zeiten.projectFromOffer(app, 3)
        listOf(2 to 150, 3 to 240, 4 to 90).forEach { (d, m) ->
            app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, d), minutes = m, productId = 9,
                activity = "TEST Arbeitszeit", hourlyRateNet = 45.0))
        }
        compose.activityRule.scenario.recreate()
        waitForText("AN-1")
        shot("ZP_01_start")
        compose.onAllNodesWithText("AN-1", substring = true, useUnmergedTree = true).onFirst().performClick()
        compose.waitForIdle()
        shot("ZP_02_projekt")
        // TF 164 (M #63 chunk 2): the calm save hint above „Speichern“ in „Zeit erfassen“.
        compose.onAllNodesWithText("Zeit erfassen", useUnmergedTree = true).onFirst().performClick()
        waitForText("Gespeichert wird nur")
        runCatching { compose.onAllNodesWithText("Speichern", useUnmergedTree = true).onFirst().performScrollTo() }
        compose.onAllNodesWithText("Gespeichert wird nur", substring = true, useUnmergedTree = true).onFirst().performScrollTo()
        shot("ZP_04_speichern_hinweis")
    }

    /** Separate test: the Kontor state is kept across a recreate, so „without Kontor“ needs a fresh start. */
    @Test fun withoutKontor() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.MISSING }
        compose.activityRule.scenario.recreate()
        waitForText("Kontor installieren")
        shot("ZP_03_ohne_kontor")
    }
}

@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class ZeitenShotsPhoneTest : ZeitenShotsBase("phone")

@Config(sdk = [34], qualifiers = "w1333dp-h800dp-land-hdpi")
class ZeitenShotsTabletTest : ZeitenShotsBase("tablet")
