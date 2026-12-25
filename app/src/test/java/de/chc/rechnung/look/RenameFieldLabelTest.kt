package de.chc.rechnung.look

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.ui.screens.CatalogOptionsScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The field in „Umbenennen“ says what it is for, on screen and for TalkBack, and keeps showing what was typed. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class RenameFieldLabelTest : GuideHarness() {
    private val field = hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(isDialog())

    private fun check(fontScale: Float, name: String) {
        RuntimeEnvironment.setFontScale(fontScale)
        runBlocking(Dispatchers.IO) { app.database.clearAllTables() }
        seedBase()
        val catalog = runBlocking { app.database.attributeCategoryDao().observeAll().first().first() }
        compose.setContent { RechnungTheme { CatalogOptionsScreen(catalogName = catalog.name, onBack = {}) } }
        waitFor(hasContentDescription("Umbenennen"))
        compose.onAllNodes(hasContentDescription("Umbenennen")).onFirst().performClick()
        compose.waitForIdle()
        captureScreenRoboImage("build/look/umbenennen-$name.png")
        fun said() = compose.onNode(field).fetchSemanticsNode().config
        assertEquals("Neuer Name", said().getOrNull(SemanticsProperties.Text).orEmpty().joinToString("|") { it.text })
        compose.onNode(field).performTextReplacement("TEST Birke")
        assertEquals("the typed text is still told", "TEST Birke", said().getOrNull(SemanticsProperties.EditableText)?.text)
        compose.onNode(hasText("Speichern") and androidx.compose.ui.test.hasAnyAncestor(isDialog())).performClick()
        // Not the text: it stands in the field of the dialog already, so waiting for it would not wait for the saving.
        fun saved() = runBlocking { app.database.attributeOptionDao().observeForCategory(catalog.id).first() }.count { it.label == "TEST Birke" }
        compose.waitUntil(UI_TIMEOUT_MS) { saved() > 0 }
        assertEquals("saved once", 1, saved())
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        waitFor(hasText("TEST Birke"))
    }

    @Test fun phone() = check(1f, "phone-100")
    @Test fun phone200() = check(2f, "phone-200")
}
