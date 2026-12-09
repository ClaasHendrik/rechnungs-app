package de.chc.rechnung.guide

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Screenshots for "Belege & Ausgaben" (0.9.6, tablet). TEST data only. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class R097BelegeTest : GuideHarness() {
    @Test fun belege() {
        seedBase()
        runBlocking {
            app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME"))
            val y = LocalDate.now().year
            Belege.saveExpense(app, Expense(date = LocalDate.of(y, 1, 8), supplier = "TEST Tankstelle", gross = 80.5, category = "FUEL"), null)
            Belege.saveExpense(app, Expense(date = LocalDate.of(y, 1, 12), supplier = "TEST Baumarkt", gross = 49.9, category = "TOOLS", paidWith = "CARD"), null)
            Belege.file(app, "ka_test.pdf").writeBytes("%PDF-1.4".toByteArray())
            app.database.bankStatementDao().upsert(BankStatement(year = y, month = 1, fileName = "ka_test.pdf"))
        }
        startApp()
        waitForText("Beleg erfassen")
        shot("R97_Belege_01_home", 1, text("Beleg erfassen"))
        scrollTo(text("Belege & Ausgaben ansehen")); tap(text("Belege & Ausgaben ansehen"))
        waitForText("TEST Tankstelle")
        shot("R97_Belege_02_liste", 2, text("TEST Tankstelle"))
        tap(compose.onAllNodes(hasText("Kontoauszüge", substring = true))[0])
        waitForText("Geschäftskonto", substring = true)
        shot("R97_Belege_03_kontoauszuege", 3, text("Geschäftskonto", substring = true))
        tap(compose.onAllNodesWithText("Kontoauszug hinzufügen", useUnmergedTree = true)[0])
        waitForText("PDF aus dem Online-Banking oder Foto")
        shot("R97_Belege_04_kontoauszug_neu", 4, text("PDF aus dem Online-Banking oder Foto"))
        tap(compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Zurück"))[0])
        tap(compose.onAllNodes(hasText("Belege (", substring = true))[0])
        tap(compose.onAllNodesWithText("Beleg erfassen", useUnmergedTree = true)[0])
        waitForText("Foto oder PDF des Belegs")
        shot("R97_Belege_05_beleg_neu", 5, text("Foto oder PDF des Belegs"))
    }
}
