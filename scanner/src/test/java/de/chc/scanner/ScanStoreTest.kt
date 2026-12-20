package de.chc.scanner

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import de.chc.scanner.core.ScanStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** M #51.4: [ScanStore] – finished scans are listed newest first, unfinished ones are tidied away, nothing else. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ScanStoreTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val store = ScanStore(ctx)

    @Before fun clear() { store.root.deleteRecursively() }

    private fun scan(id: Long, finished: Boolean): File = File(store.root, id.toString()).apply {
        mkdirs()
        store.pageFile(this, 1).writeText("jpg")
        if (finished) store.pdfFile(this).writeText("pdf")
    }

    @Test fun finishedScansNewestFirst() {
        val old = scan(1_000L, true)
        val new = scan(2_000L, true)
        scan(3_000L, false)
        assertEquals(listOf(new, old), store.finished())
        assertTrue(store.pdfOf(old)!!.name.startsWith("Scan_"))
    }

    @Test fun unfinishedScansAreDroppedButTheCurrentOneIsKept() {
        val done = scan(1_000L, true)
        val current = scan(2_000L, false)
        val stale = scan(3_000L, false)
        store.dropUnfinished(keep = current)
        assertTrue(done.exists())
        assertTrue(current.exists())
        assertFalse(stale.exists())
    }

    @Test fun deleteRemovesTheWholeScan() {
        val s = scan(1_000L, true)
        store.delete(s)
        assertFalse(s.exists())
        assertNull(store.pdfOf(s))
        assertEquals("text.txt", store.textFile(s).name)
    }
}
