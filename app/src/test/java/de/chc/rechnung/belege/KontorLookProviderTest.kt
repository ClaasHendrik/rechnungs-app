/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.belege

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.FontChoice
import de.chc.rechnung.ui.theme.StyleChoice
import de.chc.rechnung.verbund.KontorVerbundProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** M #37: Kontor tells the Belege app its look – defaults first, then what the user chose. */
@RunWith(AndroidJUnit4::class)
class KontorLookProviderTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun answersStyleDarkModeAndFont(): Unit = runBlocking {
        val p = KontorVerbundProvider().apply { attachInfo(app, null) }
        val before = p.call(KontorLookContract.METHOD, null, null)!!
        assertEquals(StyleChoice.DEFAULT, before.getString(StyleChoice.KEY))
        assertEquals(DarkChoice.SYSTEM, before.getString(DarkChoice.KEY))
        assertEquals(FontChoice.STANDARD, before.getString(FontChoice.KEY))
        app.settingsRepository.setUiChoice(StyleChoice.KEY, de.chc.rechnung.ui.theme.styles.NORDLICHT_NOIR.id)
        app.settingsRepository.setUiChoice(DarkChoice.KEY, DarkChoice.DARK)
        val after = p.call(KontorLookContract.METHOD, null, null)!!
        assertEquals(de.chc.rechnung.ui.theme.styles.NORDLICHT_NOIR.id, after.getString(StyleChoice.KEY))
        assertEquals(DarkChoice.DARK, after.getString(DarkChoice.KEY))
    }
}
