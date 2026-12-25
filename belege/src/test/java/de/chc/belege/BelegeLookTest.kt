package de.chc.belege

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.KontorLookContract
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.domain.KontorLink
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.StyleChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** M #37: the Belege app looks like the user's Kontor; without Kontor it goes back to Nordlicht II. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegeLookTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val settings get() = (compose.activity.application as RechnungApp).settingsRepository
    private fun waitForStyle(id: String) = compose.waitUntil(30_000) { runBlocking { settings.uiChoice(StyleChoice.KEY, StyleChoice.DEFAULT).first() } == id }

    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorLink.call = { _, _, _ -> null } }

    @Test fun followsKontorThenDefaultWithoutIt() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        KontorLink.call = { _, method, _ ->
            if (method == KontorLookContract.METHOD) Bundle().apply {
                putString(StyleChoice.KEY, de.chc.rechnung.ui.theme.styles.NORDLICHT_NOIR.id); putString(DarkChoice.KEY, DarkChoice.DARK)
            } else null
        }
        compose.activityRule.scenario.recreate()
        waitForStyle(de.chc.rechnung.ui.theme.styles.NORDLICHT_NOIR.id)
        compose.waitUntil(10_000) { runBlocking { settings.uiChoice(DarkChoice.KEY, DarkChoice.SYSTEM).first() } == DarkChoice.DARK }

        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.MISSING }
        compose.activityRule.scenario.recreate()
        waitForStyle(StyleChoice.DEFAULT)
    }
}
