package de.chc.scanner

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.scanner.core.ScanStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** ui-rules 7: a removed page can be taken back; otherwise it is gone for good, also after a restart. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PageRemovalTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val store = ScanStore(app)

    @Before fun clear() { store.root.deleteRecursively() }

    private fun modelWithPages(): Pair<ScanModel, File> {
        val model = ScanModel(app)
        val scan = store.newScan()
        (1..3).forEach { n -> model.pages += store.pageFile(scan, n).apply { writeText("page $n") } }
        model.screen = Screen.Pages
        return model to scan
    }

    private fun pageFiles(scan: File) = scan.listFiles().orEmpty().filter { it.name.startsWith("page_") }

    @Test fun undoPutsThePageBackAtItsOldPosition() {
        val (model, scan) = modelWithPages()
        model.deletePage(1)
        assertEquals(listOf("page 1", "page 3"), model.pages.map { it.readText() })
        model.undoDeletion()
        assertEquals(listOf("page 1", "page 2", "page 3"), model.pages.map { it.readText() })
        assertEquals(3, pageFiles(scan).size)
        assertNull(model.removed)
    }

    @Test fun aRemovedPageStaysRemovedAfterARestart() {
        val (model, scan) = modelWithPages()
        model.deletePage(0)
        // The app is closed while „Rückgängig“ is still on screen: a fresh start must not see the page again.
        assertEquals(2, pageFiles(scan).size)
        ScanModel(app)
        assertEquals(2, pageFiles(scan).size)
    }

    @Test fun leavingThePagesScreenDeletesThePhoto() {
        val (model, scan) = modelWithPages()
        model.deletePage(2)
        model.back()
        assertNull(model.removed)
        assertEquals(2, scan.listFiles().orEmpty().size)
    }
}
