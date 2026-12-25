package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ui.components.Unfinished
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectOutputStream

/**
 * The slots here were written by the code of 771: a new receipt that was only opened, and one with a typed shop, each with and
 * without small-business VAT. Only the first kind may go without a question. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class EmptySlotOf771Test {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun slot(name: String): Unfinished.Slot {
        File(app.filesDir, "unfinished").mkdirs()
        File(app.filesDir, "unfinished/expense.bin").writeBytes(javaClass.getResourceAsStream("/unfinished771/$name.bin")!!.readBytes())
        return Unfinished.read(app, "expense")!!
    }
    @After fun clear() = Unfinished.clearAll(app)

    @Test fun onlyTheEmptyOneGoesSilently() {
        for (n in listOf("ku", "vat")) {
            assertTrue("empty-$n", Unfinished.nothingEntered(slot("empty-$n")))
            assertFalse("typed-$n", Unfinished.nothingEntered(slot("typed-$n")))
            assertNotNull("typed-$n can still be read", Unfinished.unpackAll(slot("typed-$n").payload))
        }
    }

    @Test fun anySingleChangedValueIsOffered() {
        val empty = slot("empty-ku")
        val values = Unfinished.unpackAll(empty.payload)!!
        val byApp = setOf("loaded", "draftLoaded", "kleinunternehmer")
        for (key in values.keys) {
            if (key.substringBefore(':').substringAfterLast('.') in byApp) continue
            assertFalse(key, Unfinished.nothingEntered(with(empty, values + (key to arrayOf<Any?>("state", "TEST")))))
        }
        assertFalse("a value this version does not know", Unfinished.nothingEntered(with(empty, values + ("BelegeScreens.ExpenseEditorScreen.other:1" to arrayOf<Any?>("state", "")))))
        assertFalse("another record", Unfinished.nothingEntered(Unfinished.Slot("expense", 5, empty.savedAt, empty.payload)))
        assertFalse("can't be read", Unfinished.nothingEntered(Unfinished.Slot("expense", 0, empty.savedAt, byteArrayOf(1, 2))))
        assertFalse("another day than it was kept", Unfinished.nothingEntered(Unfinished.Slot("expense", 0, empty.savedAt + 3 * 86_400_000L, empty.payload)))
    }

    @Test fun whatCantBeReadIsNeverTheSameInput() {
        assertFalse(Unfinished.sameInput(byteArrayOf(1), byteArrayOf(2)))
        assertFalse(Unfinished.sameInput(null, byteArrayOf(2)))
        assertEquals(true, Unfinished.sameInput(slot("empty-ku").payload, slot("empty-ku").payload))
        assertFalse(Unfinished.sameInput(slot("empty-ku").payload, slot("typed-ku").payload))
    }

    private fun with(s: Unfinished.Slot, values: Map<String, Any?>): Unfinished.Slot {
        val bytes = ByteArrayOutputStream().also { o -> ObjectOutputStream(o).use { it.writeObject(java.util.TreeMap(values)) } }.toByteArray()
        return Unfinished.Slot(s.type, s.recordId, s.savedAt, bytes)
    }
}
