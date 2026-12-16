/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** 0.9.4: "Öffnen mit" (VIEW) and "Teilen" (SEND) hand the file to the app; other intents are ignored. */
@RunWith(AndroidJUnit4::class)
class IncomingFilesTest {
    @Test fun offer() {
        IncomingFiles.uri.value = null
        IncomingFiles.offer(Intent(Intent.ACTION_MAIN))
        assertNull(IncomingFiles.uri.value)
        val view = Uri.parse("content://test/rechnung.xml")
        IncomingFiles.offer(Intent(Intent.ACTION_VIEW).setDataAndType(view, "application/xml"))
        assertEquals(view, IncomingFiles.uri.value)
        val shared = Uri.parse("content://test/rechnung.pdf")
        IncomingFiles.offer(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, shared))
        assertEquals(shared, IncomingFiles.uri.value)
    }
}
