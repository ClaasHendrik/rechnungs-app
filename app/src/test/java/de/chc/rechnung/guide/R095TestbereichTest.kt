package de.chc.rechnung.guide

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.testing.TestLog
import de.chc.rechnung.domain.testing.TestMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 0.9.5 test area: entry at the very bottom of Optionen → App, switches, log. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
open class R095TestbereichTest : GuideHarness() {
    @Test fun testbereich() {
        seedBase()
        startApp()
        goTo("Betrieb"); waitForText("Firmendaten & Steuer") // 743: Betrieb › Hilfe › Testbereich
        scrollTo(text("Testbereich"))
        shot("R95_01_eintrag", 1, text("Testbereich"))
        tap(text("Testbereich"))
        waitForText("Testmodus")
        shot("R95_02_aus")
        runBlocking { TestMode.save(app.settingsRepository, TestMode.Config(true, TestMode.Style.BEGLEITEND, TestMode.Strictness.HINWEIS, true)) }
        waitForText("Darstellung der Hinweise")
        shot("R95_03_an")
    }
}

/** Shared flow: new customer with name only, tap "Speichern" → screenshot of how the problems are presented. */
abstract class R095StyleBase(private val style: TestMode.Style, private val strictness: TestMode.Strictness, private val prefix: String) : GuideHarness() {
    protected fun newCustomerNameOnly(plz: String? = null) {
        seedBase()
        runBlocking { TestMode.save(app.settingsRepository, TestMode.Config(true, style, strictness, false)) }
        startApp()
        tap(rail("Kunden")); waitForText("Kundendatenbank")
        tap(desc("Neuer Kunde"))
        waitFor(hasSetTextAction() and hasText("Name"))
        type(field("Name"), "TEST Hof Beispiel")
        // PLZ is never overridable – with it typed, the rest can be skipped with "Trotzdem speichern" (HINWEIS).
        // 722: a PLZ with two places (02730) – the Ort is not filled in automatically, so it stays missing.
        plz?.let { type(field("PLZ"), it) }
        shot("${prefix}_01_vorher")
        scrollTo(text("Speichern")); tap(text("Speichern"))
    }

    protected fun outcomes() = TestLog.entries(app).map { it.check to it.outcome }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class R095LeiseTest : R095StyleBase(TestMode.Style.LEISE, TestMode.Strictness.HINWEIS, "R95_Leise") {
    @Test fun leise() {
        newCustomerNameOnly(plz = "02730")
        waitForText("Trotzdem speichern")
        scrollTo(text("Trotzdem speichern"))
        shot("R95_Leise_02_nach_speichern", 1, text("Trotzdem speichern"))
        assertTrue(outcomes().toString(), ("houseNumber" to "BLOCKED") in outcomes())
        tap(text("Trotzdem speichern"))
        compose.waitUntil(UI_TIMEOUT_MS) { ("street" to "OVERRIDDEN") in outcomes() }
        compose.waitUntil(UI_TIMEOUT_MS) { runBlocking { app.database.customerDao().observeAll().first().any { it.name == "TEST Hof Beispiel" } } }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class R095DialogTest : R095StyleBase(TestMode.Style.BEIM_SPEICHERN, TestMode.Strictness.HINWEIS, "R95_Dialog") {
    @Test fun dialog() {
        newCustomerNameOnly(plz = "02730")
        waitForText("Fast fertig")
        shot("R95_Dialog_02_fenster", 1, text("Ergänzen"))
        tap(text("Ergänzen"))
        compose.waitForIdle()
        shot("R95_Dialog_03_ergaenzen")
        assertTrue(outcomes().toString(), ("city" to "WENT_BACK") in outcomes())
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class R095BegleitendTest : R095StyleBase(TestMode.Style.BEGLEITEND, TestMode.Strictness.STRENG, "R95_Begleitend") {
    @Test fun begleitend() {
        newCustomerNameOnly()
        compose.waitForIdle()
        scrollTo(text("dann ist der Datensatz vollständig", substring = true))
        shot("R95_Begleitend_02_karte", 1, text("dann ist der Datensatz vollständig", substring = true))
        // STRENG: nothing saved, the card stays.
        runBlocking { assertTrue(app.database.customerDao().observeAll().first().none { it.name == "TEST Hof Beispiel" }) }
        // "Keine Hausnummer" + the rest → saved, corrections logged.
        // 741 (Z6): no click into the fields after the scroll – that click made the test fail about every second run.
        typeNoFocus(field("Straße"), "Am Sportplatz")
        tap(text("Keine Hausnummer (gibt es bei dieser Adresse nicht)", substring = true))
        typeNoFocus(field("PLZ"), "02730"); typeNoFocus(field("Ort"), "Ebersbach-Neugersdorf")
        shot("R95_Begleitend_03_vollstaendig", 1, text("Datensatz ist vollständig", substring = true))
        scrollTo(text("Speichern")); tap(text("Speichern"))
        compose.waitUntil(UI_TIMEOUT_MS) { ("houseNumber" to "EXPLICIT_NONE") in outcomes() }
        assertTrue(outcomes().toString(), ("city" to "CORRECTED") in outcomes())
        compose.waitUntil(UI_TIMEOUT_MS) { runBlocking { app.database.customerDao().observeAll().first().any { it.name == "TEST Hof Beispiel" && it.noHouseNumber } } }
    }
}

/** Test mode off (Steven): today's behaviour + the new address rules, nothing written to the test log. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
open class R095AusTest : GuideHarness() {
    @Test fun aus() {
        seedBase()
        startApp()
        tap(rail("Kunden")); waitForText("Kundendatenbank")
        tap(desc("Neuer Kunde"))
        waitFor(hasSetTextAction() and hasText("Name"))
        type(field("Name"), "TEST Hof Beispiel")
        scrollTo(text("Speichern")); tap(text("Speichern"))
        waitForText("Bitte die markierten Felder prüfen", substring = true)
        shot("R95_Aus_01_streng")
        runBlocking { assertTrue(app.database.customerDao().observeAll().first().none { it.name == "TEST Hof Beispiel" }) }
        assertNull(TestLog.file(app).takeIf { it.exists() })
    }
}

/** Test area off (Steven's default): counter under "Speichern", soft-inactive button, "Als Entwurf speichern". */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
open class R095EntwurfTest : GuideHarness() {
    @Test fun entwurf() {
        seedBase()
        startApp()
        tap(rail("Kunden")); waitForText("Kundendatenbank")
        tap(desc("Neuer Kunde"))
        waitFor(hasSetTextAction() and hasText("Name"))
        type(field("Name"), "TEST Hof Entwurf")
        scrollTo(text("Noch offen:", substring = true))
        shot("R95_Entwurf_01_zaehler", 1, text("Noch offen:", substring = true))
        // Soft-inactive button: a tap does not save, the cursor jumps to the first missing field.
        tap(text("Speichern"))
        runBlocking { assertTrue(app.database.customerDao().observeAll().first().none { it.name == "TEST Hof Entwurf" }) }
        scrollTo(text("Unvollständig speichern"))
        shot("R95_Entwurf_02_knopf", 1, text("Unvollständig speichern"))
        tap(text("Unvollständig speichern"))
        compose.waitUntil(UI_TIMEOUT_MS) { runBlocking { app.database.customerDao().observeAll().first().any { it.name == "TEST Hof Entwurf" && it.isDraft } } }
        waitForText("Unvollständig")
        shot("R95_Entwurf_03_liste", 1, text("TEST Hof Entwurf"))
        // Home lists it as a to-do.
        val s = runBlocking { de.chc.rechnung.domain.HomeSummary.compute(app) }
        assertTrue(s.draftCustomers.any { it.title == "TEST Hof Entwurf" })
    }
}

// 768 (Claas): phone twins – the same walk at phone size, pictures saved as phone__<name> for the test site.
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R095TestbereichTestPhone : R095TestbereichTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R095AusTestPhone : R095AusTest() { override val phonePrefix = true }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class R095EntwurfTestPhone : R095EntwurfTest() { override val phonePrefix = true }
