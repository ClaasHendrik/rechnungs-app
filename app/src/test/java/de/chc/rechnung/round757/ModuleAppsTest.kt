/* 758: module entry points – the list of separate Kontor apps. */
package de.chc.rechnung.round757

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.verbund.ModuleApps
import de.chc.verbund.Verbund
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModuleAppsTest {
    @Test fun listsTheThreeAppsAndNoneIsInstalledHere() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals(listOf("Belege & Ausgaben", "Zeiten & Projekte", "Scanner", "Einkauf & Lager", "Termine"), ModuleApps.all.map { it.name })
        assertEquals(Verbund.TERMINE_PACKAGES, ModuleApps.TERMINE.packages)
        assertEquals(Verbund.BELEGE_PACKAGES, ModuleApps.BELEGE.packages)
        assertEquals(Verbund.EINKAUF_PACKAGES, ModuleApps.EINKAUF.packages)
        ModuleApps.all.forEach {
            assertNull(it.name, ModuleApps.installed(ctx, it))
            assertFalse(it.name, ModuleApps.open(ctx, it))
        }
    }
}
