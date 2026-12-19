package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Product
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Module upkeep (rule 3, 744): unfinished input in the module's two editors is kept on disk and comes back after a
 * restart with „Weiter bearbeiten“. TEST data only. Tablet and phone.
 */
abstract class GuideZeitenUnfertigBase : GuideHarness() {
    protected abstract val phone: Boolean
    override val zeitenModule = true
    private fun n(name: String) = if (phone) "phone__$name" else name
    private fun waitForSlot(type: String) = compose.waitUntil(UI_TIMEOUT_MS) { Unfinished.read(app, type) != null }

    /** The overview's „Zeit erfassen“ button; its label is only in the unmerged tree. */
    private fun fab() = compose.onAllNodes(hasText("Zeit erfassen"), useUnmergedTree = true)[0]

    private fun seed() = runBlocking {
        app.database.productDao().upsert(Product(name = "TEST Geselle", unit = "Stunde", defaultUnitPriceNet = 55.0, catalogGroup = "Arbeitszeit"))
        Zeiten.saveProject(app, Project(name = "TEST Werkstatt (intern)"))
    }

    @Test fun zeiteintragKommtZurueck() {
        seedBase(); seed()
        startApp()
        goTo("Zeiten & Projekte")
        waitForText("Laufende Projekte")
        tap(fab())
        waitForText("Wer? (mehrere möglich)")
        scrollTo(field("Was wurde gemacht? (optional)"))
        type(field("Was wurde gemacht? (optional)"), "TEST Regal aufgebaut")
        waitForSlot("timeentry")
        assertEquals(0L, Unfinished.read(app, "timeentry")!!.recordId)
        // Like closing the app: the screen state is gone, only the stored slot is left.
        restartApp()
        goTo("Zeiten & Projekte")
        waitForText("Laufende Projekte")
        tap(fab())
        waitForText("Weiter bearbeiten")
        shot(n("ZU01_zeiteintrag_unfertig"), 1, text("Weiter bearbeiten"))
        tap(text("Weiter bearbeiten"))
        waitForText("TEST Regal aufgebaut")
        // The rate list is reloaded, not taken from the stored input: with TEST Geselle there, the empty-list hint is gone.
        scrollTo(text("Tätigkeit / Stundensatz"))
        // The list loads in the background; under load the hint can show for a moment before the rates arrive.
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodes(hasText("Tipp: Stundensätze", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun projektKannGespeichertWerden() {
        seedBase(); seed()
        startApp()
        goTo("Zeiten & Projekte")
        waitForText("Laufende Projekte")
        val add = compose.onAllNodes(hasText("Neues Projekt") and hasClickAction())[0]
        scrollTo(add); tap(add)
        waitForText("Name des Projekts *")
        type(field("Name des Projekts *"), "TEST Carport Sommer")
        waitForSlot("project")
        assertEquals(0L, Unfinished.read(app, "project")!!.recordId)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class GuideZeitenUnfertigTabletTest : GuideZeitenUnfertigBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class GuideZeitenUnfertigPhoneTest : GuideZeitenUnfertigBase() { override val phone = true }
