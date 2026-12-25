/* 758 (Claas 18.12.): open Zeiten projects offered as the „Vorhaben“ of a new Abschlagsrechnung. TEST data only. */
package de.chc.rechnung.round758

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.Modules
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.MARKETING_PHONE
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.ZeitenSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

private suspend fun customerWithProjects(): Long {
    GuideSeed.base(app)
    val c = GuideSeed.addCustomer(app, Customer(customerNumber = "10758", name = "TEST Bauherr Projekt", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
    val dao = app.database.projectDao()
    dao.upsert(Project(name = "TEST Badsanierung Lindenweg 8", customerId = c, createdAt = 2_000))
    dao.upsert(Project(name = "TEST Dach Altbau", customerId = c, createdAt = 1_000, closedAt = LocalDate.of(2026, 11, 1)))
    return c
}

@RunWith(AndroidJUnit4::class)
class OpenProjectNamesTest {
    private val was = Modules.zeiten
    @After fun reset() { Modules.zeiten = was }

    @Test fun openOnlyAndOnlyWithTheModule(): Unit = runBlocking {
        val c = customerWithProjects()
        Modules.zeiten = true
        assertEquals(listOf("TEST Badsanierung Lindenweg 8"), ZeitenSource.openProjectNames(app, c))
        Modules.zeiten = false
        assertTrue(ZeitenSource.openProjectNames(app, c).isEmpty())
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class VorhabenSuggestionTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val was = Modules.zeiten
    @After fun reset() { Modules.zeiten = was }

    @Test fun tapFillsTheVorhaben() {
        Modules.zeiten = true
        val id = runBlocking {
            val c = customerWithProjects()
            val t = app.database.invoiceTemplateDao().getDefault() ?: app.database.invoiceTemplateDao().observeAll().first().first()
            app.invoiceRepository.saveDraft(Invoice(customerId = c, templateId = t.id, invoiceKind = InvoiceKind.PARTIAL, performanceDate = LocalDate.now()), emptyList())
        }
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.InvoiceEditorScreen(invoiceId = id, onDone = {}, onPreview = {}) } }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Aus Ihren Projekten:").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("closed project not offered", compose.onAllNodesWithText("TEST Dach Altbau").fetchSemanticsNodes().isEmpty())
        // 759 (M #41): on a phone the kind chips wrap – „Schlussrechnung“ sits below „Rechnung“, labels uncut.
        val top = { t: String -> compose.onNode(hasText(t) and androidx.compose.ui.test.hasClickAction()).fetchSemanticsNode().boundsInRoot.top }
        assertTrue("Schlussrechnung wraps to a second row", top("Schlussrechnung") > top("Rechnung"))
        compose.onNode(hasText("Art der Rechnung")).performScrollTo(); compose.waitForIdle()
        captureScreenRoboImage("build/guide-shots/758/art_der_rechnung_phone.png")
        compose.onNode(hasText("Aus Ihren Projekten:")).performScrollTo(); compose.waitForIdle()
        captureScreenRoboImage("build/guide-shots/758/vorhaben_1_vorschlag.png")
        compose.onNode(hasText("TEST Badsanierung Lindenweg 8") and !hasSetTextAction()).performClick()
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodes(hasSetTextAction() and hasText("TEST Badsanierung Lindenweg 8")).fetchSemanticsNodes().isNotEmpty() }
        // Once used, the suggestion disappears (it is in the field now).
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Aus Ihren Projekten:").fetchSemanticsNodes().isEmpty() }
        captureScreenRoboImage("build/guide-shots/758/vorhaben_2_uebernommen.png")
    }
}
