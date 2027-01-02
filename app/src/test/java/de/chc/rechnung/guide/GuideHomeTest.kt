package de.chc.rechnung.guide

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Home (0.7.2): To Do with an overdue invoice and a draft, figures for the year, projection on request. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class GuideHomeTest : GuideHarness() {
    @Test fun home() {
        seedBase()
        runBlocking {
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME"))
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val today = LocalDate.now()
            // Issued 40 days ago with 14 days to pay -> overdue; plus one open draft.
            app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 2.0), today.minusDays(40).coerceAtLeast(LocalDate.of(today.year, 1, 1)))
            GuideSeed.draft(app, c, qty = 1.0)
            val s = de.chc.rechnung.domain.HomeSummary.compute(app, today)
            assertEquals(1, s.drafts.size)
        }
        startApp()
        waitForText("To Do")
        waitForText("Rechnungen zum Prüfen (noch ohne Nummer)", substring = true)
        Thread.sleep(300); compose.waitForIdle()
        shot("HOME_01_start")
        // In the first days of a year there is no projection yet (KleinunternehmerLimit.projection).
        if (LocalDate.now().dayOfYear < 14) { compose.onAllNodes(androidx.compose.ui.test.hasText("Hochrechnung bis Jahresende anzeigen")).let { org.junit.Assert.assertEquals(0, it.fetchSemanticsNodes().size) }; return }
        scrollTo(text("Hochrechnung bis Jahresende anzeigen"))
        tap(text("Hochrechnung bis Jahresende anzeigen"))
        compose.onAllNodes(androidx.compose.ui.test.isToggleable())[0].let { tap(it) }
        waitForText("Hochrechnung ${LocalDate.now().year}: ca.", substring = true)
        scrollTo(text("Hochrechnung ${LocalDate.now().year}: ca.", substring = true))
        shot("HOME_02_hochrechnung", 1, text("Hochrechnung ${LocalDate.now().year}: ca.", substring = true))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class GuideHomePhoneTest : GuideHarness() {
    @Test fun homePhone() {
        seedBase()
        runBlocking { app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME")) }
        startApp()
        waitForText("To Do")
        Thread.sleep(300); compose.waitForIdle()
        shot("HOME_03_telefon")
    }
}
