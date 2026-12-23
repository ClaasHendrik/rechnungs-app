package de.chc.einkauf

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** 770: a repeated e-invoice is recognised by its content, not by name and size. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReceivedFileMarkTest {
    private val context: android.content.Context = ApplicationProvider.getApplicationContext()
    private fun file(dir: String, text: String): Uri =
        Uri.fromFile(File(context.cacheDir, dir).apply { mkdirs() }.resolve("rechnung.xml").apply { writeText(text) })

    @Test fun sameNameAndSizeButOtherContentIsAnotherFile() {
        val a = fileMark(context, file("a", "TEST Rechnung 1"))
        assertEquals(a, fileMark(context, file("b", "TEST Rechnung 1")))
        assertNotEquals(a, fileMark(context, file("c", "TEST Rechnung 2")))
    }

    @Test fun unreadableFileIsNeverARepeat() {
        val gone = Uri.fromFile(File(context.cacheDir, "TEST-fehlt.xml"))
        assertNotEquals(fileMark(context, gone), fileMark(context, gone))
    }
}
