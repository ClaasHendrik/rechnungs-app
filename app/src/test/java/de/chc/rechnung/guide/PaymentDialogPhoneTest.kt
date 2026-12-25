package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadComposeRule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Regression (29.11.2026): at phone width a dialog containing a text field never let Compose
 * get idle (frozen screen); fixed by [de.chc.rechnung.ui.components.AlertDialog]. Both tests
 * failed with AppNotIdleException before the fix.
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class PaymentDialogPhoneTest : MarketingHarness() {
    @Test fun opensOnPhone() {
        seedMarketing(); startApp()
        waitFor(hasText("2027-005", substring = true) and hasClickAction())
        tap(compose.onAllNodes(hasText("2027-005", substring = true) and hasClickAction())[0])
        waitForText("Bezahlt:", substring = true)
        scrollTo(text("+ Zahlung erfassen"))
        tap(text("+ Zahlung erfassen"))
        waitFor(hasSetTextAction() and hasText("Betrag (€)"))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class PaymentDialogAloneTest {
    @get:org.junit.Rule val compose = createMainThreadComposeRule()
    @Test fun aloneOnPhone() {
        compose.setContent {
            de.chc.rechnung.ui.theme.RechnungTheme {
                de.chc.rechnung.ui.screens.AddPaymentDialog(onDismiss = {}, onSave = { _, _, _, _ -> }, openAmount = java.math.BigDecimal("120.00"), invoiceDate = java.time.LocalDate.now())
            }
        }
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("Betrag (€)")).assertExists()
    }
}
