package de.chc.rechnung.round770

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.onboarding.ErsterStartTexte
import de.chc.rechnung.onboarding.ui.ErsterStartFlow
import de.chc.rechnung.ui.navigation.Screen
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 770: reinstalled or new phone – the first page leads to the backup page, where the data can be restored. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class Round770RestoreAtStartTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun welcomePageOffersTheBackup() {
        var route: String? = "nothing"
        compose.setContent { RechnungTheme { ErsterStartFlow(onFinished = { route = it }) } }
        compose.onNodeWithText(ErsterStartTexte.WIEDERHERSTELLEN).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Screen.Backup.route, route)
    }
}
