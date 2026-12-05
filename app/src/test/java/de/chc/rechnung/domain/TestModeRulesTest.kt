package de.chc.rechnung.domain

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.testing.TestLog
import de.chc.rechnung.domain.testing.TestMode
import de.chc.rechnung.ui.checks.FieldCheck
import de.chc.rechnung.ui.checks.FormCheckState
import de.chc.rechnung.ui.checks.Weight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 0.9.5: which strictness lets what through, and what lands in the test log. */
@RunWith(AndroidJUnit4::class)
class TestModeRulesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val missingCity = listOf(
        FieldCheck("name", "Name", "", Weight.MUST, true),
        FieldCheck("city", "Ort", "bitte eintragen", Weight.COMPLETENESS, false)
    )

    private fun state(s: TestMode.Strictness, enabled: Boolean = true) =
        FormCheckState(app, "Test", TestMode.Config(enabled, TestMode.Style.LEISE, s, false))

    @Test fun strictness() {
        TestLog.clear(app)
        var saved = 0
        state(TestMode.Strictness.STRENG).apply {
            attemptSave(scope, missingCity) { saved++ }
            assertEquals(0, saved)
            assertFalse(canOverride(missingCity))
            attemptSave(scope, missingCity, force = true) { saved++ } // force is ignored when strict
            assertEquals(0, saved)
        }
        state(TestMode.Strictness.HINWEIS).apply {
            attemptSave(scope, missingCity) { saved++ }
            assertEquals(0, saved)
            assertTrue(canOverride(missingCity))
            attemptSave(scope, missingCity, force = true) { saved++ }
            assertEquals(1, saved)
        }
        state(TestMode.Strictness.FREI).apply { attemptSave(scope, missingCity) { saved++ } }
        assertEquals(2, saved)
        // MUST is never overridable.
        val noName = listOf(FieldCheck("name", "Name", "bitte eintragen", Weight.MUST, false))
        state(TestMode.Strictness.FREI).apply { attemptSave(scope, noName, force = true) { saved++ } }
        assertEquals(2, saved)

        val outcomes = TestLog.entries(app).map { it.strictness + ":" + it.outcome }
        assertTrue(outcomes.toString(), "HINWEIS:OVERRIDDEN" in outcomes)
        assertTrue(outcomes.toString(), "FREI:SAVED_WITH_WARNING" in outcomes)
        assertTrue(TestLog.entries(app).single { it.outcome == "OVERRIDDEN" }.isOverride)
        // Off: nothing logged, behaves like STRENG.
        TestLog.clear(app)
        state(TestMode.Strictness.FREI, enabled = false).apply { attemptSave(scope, missingCity) { saved++ } }
        assertEquals(2, saved)
        assertTrue(TestLog.entries(app).isEmpty())
    }

    @Test fun numberSeriesAndMandatory() {
        val s = de.chc.rechnung.data.BusinessSettings(businessName = "TEST", street = "Weg", postalCode = "12345", city = "Ort", taxNumber = "")
        val items = InvoiceMandatory.items(s, null)
        assertEquals(listOf("ownTaxId", "customerAddress"), items.filter { !it.ok }.map { it.id })
        assertTrue(InvoiceMandatory.firstProblem(s, null)!!.contains("Steuernummer"))
    }
}
