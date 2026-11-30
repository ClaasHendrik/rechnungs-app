package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.Reminders
import de.chc.rechnung.ui.theme.FontChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** 0.8.2 restyle (Nordlicht II): light, dark, legible font and large text — screenshots for review. */
private const val TABS = "w1333dp-h800dp-land-hdpi"
private const val PHONES = "w360dp-h780dp-port-xxhdpi"

internal fun seedStyleData(app: de.chc.rechnung.RechnungApp) = runBlocking {
    val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
    val id = GuideSeed.draft(app, c, qty = 2.0)
    app.invoiceRepository.finalize(id)
    Reminders.create(app, id, LocalDate.now(), Reminders.DEFAULT_DEADLINE_DAYS, 0.0)
    GuideSeed.draft(app, c, qty = 1.0)
    app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME"))
}

abstract class StyleWalk : GuideHarness() {
    abstract val prefix: String
    protected fun walk(legible: Boolean = false) {
        seedBase(); seedStyleData(app)
        if (legible) runBlocking { app.settingsRepository.setUiChoice(FontChoice.KEY, FontChoice.LEGIBLE) }
        startApp()
        waitForText("To Do")
        shot("${prefix}_01_home")
        tap(rail("Rechnungen"))
        waitFor(hasText("-001", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("-001", substring = true) and hasClickAction())[0])
        waitForText("Zahlungserinnerung & Mahnung")
        shot("${prefix}_02_rechnung")
        tap(rail("Optionen")); waitForText("Betrieb")
        shot("${prefix}_03_optionen")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABS)
class StyleLightTest : StyleWalk() { override val prefix = "S1_hell"; @Test fun run() = walk() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-night-hdpi")
class StyleDarkTest : StyleWalk() { override val prefix = "S2_dunkel"; @Test fun run() = walk() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABS)
class StyleLegibleTest : StyleWalk() { override val prefix = "S3_lesbar"; @Test fun run() = walk(legible = true) }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = TABS)
class StyleBigTextTabletTest : StyleWalk() { override val prefix = "S4_gross130_tablet"; override val fontScaleOverride = 1.3f; @Test fun run() = walk() }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONES)
class StyleBigTextPhoneTest : GuideHarness() {
    override val fontScaleOverride = 1.5f
    @Test fun run() {
        seedBase(); seedStyleData(app)
        startApp()
        waitForText("To Do")
        shot("S5_gross150_phone_01_home")
        tap(compose.onAllNodes(hasText("Rechnungen") and androidx.compose.ui.test.isSelectable())[0])
        waitFor(hasText("-001", substring = true) and hasClickAction())
        shot("S5_gross150_phone_02_liste")
        tap(compose.onAllNodes(hasText("-001", substring = true) and hasClickAction())[0])
        waitFor(hasContentDescription("Drucken"))
        shot("S5_gross150_phone_03_rechnung")
    }
}
