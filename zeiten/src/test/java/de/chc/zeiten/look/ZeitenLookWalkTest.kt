package de.chc.zeiten.look

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorZeitenContract as C
import de.chc.zeiten.FakeKontor
import de.chc.zeiten.KontorStatus
import de.chc.zeiten.MainActivity
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Zeiten & Projekte: project list, one project, open hours, the two forms. TEST data only. */
abstract class ZeitenLook(private val cfg: String, scale: Float) {
    @get:Rule(order = 0) val textSize = TextSize(scale)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var kontor: FakeKontor
    private val customer = "TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR"

    private fun fakeKontor(method: String, arg: String?): Bundle? = when (method) {
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", customer, "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY -> C.bundle(C.productsJson(listOf(C.Product(9, "TEST Arbeitszeit", "Std.", "45.00", "STANDARD"))))
        C.OFFERS -> if (arg == null) C.bundle(C.docsJson(listOf(C.Doc(3, "AN-1", 5, "2026-12-01", "OFFEN", validUntil = "2026-12-31"))))
            else C.bundle(C.docJson(C.Doc(3, "AN-1", 5, "2026-12-01", "OFFEN", notes = "TEST Notiz", validUntil = "2026-12-31",
                lines = listOf(C.Line(1, "TEST Arbeitszeit", "4", "Std.", "45.00", "STANDARD", 9)))).toString())
        C.ORDERS, C.INVOICES -> C.bundle("[]")
        else -> null
    }

    @Before fun setUp() {
        assumeTrue("measuring walk, set LOOK_AUDIT=1", looking)
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        kontor = FakeKontor(ApplicationProvider.getApplicationContext(), ::fakeKontor).install()
        compose.activityRule.scenario.recreate()
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<RechnungApp>()
            val pid = Zeiten.projectFromOffer(app, 3)
            listOf(2 to 150, 3 to 240, 4 to 90).forEach { (d, m) ->
                app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, d), minutes = m, productId = 9,
                    activity = "TEST Arbeitszeit", hourlyRateNet = 45.0))
            }
        }
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        de.chc.verbund.KontorConnection.retry() // the first read ran before the stand-in was there
        compose.waitForIdle()
    }
    @After fun reset() {
        KontorStatus.probe = KontorStatus::check
        if (::kontor.isInitialized) kontor.uninstall()
    }

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun tap(text: String) {
        val node = compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick(); compose.waitForIdle()
    }
    private fun list() = waitForText("AN-1")
    private fun look(name: String, go: () -> Unit) = compose.look(cfg, name, go)

    @Test fun s01() = look("01_projekte") { list() }
    @Test fun s02() = look("02_projekt") { list(); tap("AN-1") }
    @Test fun s03() = look("03_zeit_erfassen") { list(); tap("AN-1"); tap("Zeit erfassen"); waitForText("Gespeichert wird nur") }
    @Test fun s04() = look("04_projekt_neu") { list(); tap("Neues Projekt") }
    @Test fun s05() = look("05_offene_stunden") { list(); tap("Alle ansehen") }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class ZeitenLookPhone100Test : ZeitenLook("phone_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class ZeitenLookPhone150Test : ZeitenLook("phone_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class ZeitenLookPhone200Test : ZeitenLook("phone_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class ZeitenLookTablet100Test : ZeitenLook("tablet_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class ZeitenLookTablet150Test : ZeitenLook("tablet_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class ZeitenLookTablet200Test : ZeitenLook("tablet_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ZeitenLookPage100Test : ZeitenLook("page_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ZeitenLookPage150Test : ZeitenLook("page_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ZeitenLookPage200Test : ZeitenLook("page_200", 2f)
