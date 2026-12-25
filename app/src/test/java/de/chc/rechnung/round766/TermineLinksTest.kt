package de.chc.rechnung.round766

import android.app.Activity
import android.content.Intent
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.round764.installExtraApps
import de.chc.rechnung.ui.screens.PlanAppointmentButton
import de.chc.rechnung.verbund.ModuleApps
import de.chc.verbund.Verbund
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** Termine „D“ (Claas 20.12.2026): separate apps, direct buttons both ways – Kontor's side. */
@RunWith(AndroidJUnit4::class)
class TermineLinksTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun planOpensTermineInKontorsTaskWithCustomerAndOrder() {
        installExtraApps("de.chc.termine")
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertTrue(ModuleApps.open(a, ModuleApps.TERMINE, customerId = 3L, orderId = 9L))
        val i = shadowOf(a).nextStartedActivity
        assertEquals("de.chc.termine", i.component?.packageName ?: i.`package`)
        assertEquals(3L, i.getLongExtra(Verbund.EXTRA_CUSTOMER_ID, 0L))
        assertEquals(9L, i.getLongExtra(Verbund.EXTRA_ORDER_ID, 0L))
        assertTrue(i.getBooleanExtra(Verbund.EXTRA_FROM_KONTOR, false)) // Termine's „Kontor“ just goes back
        assertEquals(0, i.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test fun planButtonOnlyWithTermineInstalled() {
        rule.setContent { PlanAppointmentButton(customerId = 3L) }
        rule.onNodeWithText("Termin planen (in Termine)").assertDoesNotExist()
    }

    @Test fun planButtonOpensTermine() {
        installExtraApps("de.chc.termine")
        rule.setContent { PlanAppointmentButton(customerId = 3L, orderId = 9L) }
        rule.onNodeWithText("Termin planen (in Termine)").performClick()
        val i = shadowOf(rule.activity).nextStartedActivity
        assertEquals(9L, i.getLongExtra(Verbund.EXTRA_ORDER_ID, 0L))
    }
}
