package de.chc.verbund

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PendingRequestsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sent = mutableListOf<String>()
    private fun send(what: String, answered: Boolean, now: Long = 1_000L) =
        PendingRequests.send(context, what, now = now) { sent += it.getString(PendingRequests.EXTRA)!!; Bundle().takeIf { answered } }

    @Test fun keyStaysUntilKontorAnswers() {
        send("""save{"createdAt":1,"a":1}""", answered = false)
        send("""save{"createdAt":2,"a":1}""", answered = true)
        send("""save{"createdAt":3,"a":1}""", answered = true)
        send("""save{"a":2}""", answered = false)
        send("""save{"a":2}""", answered = false, now = 1_000L + 3_600_000L)
        assertEquals("the retry after a lost answer", sent[0], sent[1])
        assertNotEquals("equal content after an answer is a new record", sent[1], sent[2])
        assertNotEquals("forgotten after an hour", sent[3], sent[4])
    }

    /** One save of a form with its own key; [gone]: the page is closed while Kontor still works on it. */
    private fun form(own: SaveKey, what: String, answered: Boolean = true, gone: Boolean = false, now: Long = 1_000L): Boolean {
        val asked = CountDownLatch(1); val go = CountDownLatch(1); var told = false
        runBlocking {
            val page = launch(Dispatchers.Default + own) {
                val answer = PendingRequests.ask(context, what, now = now) {
                    sent += it.getString(PendingRequests.EXTRA)!!; asked.countDown(); go.await(); Bundle().takeIf { answered }
                }
                told = answer != null
            }
            asked.await(); if (gone) page.cancel(); go.countDown(); page.join()
        }
        return told
    }

    @Test fun aRebuiltFormAsksWithItsOwnKey() {
        val own = SaveKey()
        assertFalse("the page is gone", form(own, "supplier", gone = true))
        assertEquals("the form can keep the key it was sent with", sent[0], own.value)
        val kept = own.value
        assertTrue(form(SaveKey(kept), "supplier"))
        assertTrue("back after Kontor has answered, and hours later", form(SaveKey(kept), "supplier", now = 9 * 3_600_000L))
        assertEquals(setOf(kept), sent.toSet())
    }

    @Test fun anotherFormIsAnotherRecord() {
        form(SaveKey(), "supplier")
        form(SaveKey(), "supplier")
        form(SaveKey(), "supplier", gone = true)
        form(SaveKey(), "supplier")
        assertEquals("each typed on purpose, also after a page left while saving", 4, sent.toSet().size)
    }

    @Test fun lostAnswerKeepsTheKeyForTheSameContent() {
        assertFalse(form(SaveKey(), "supplier", answered = false))
        assertTrue(form(SaveKey(), "supplier", now = 3_000L))
        assertEquals("typed again after a lost answer", sent[0], sent[1])
        form(SaveKey(), "other", answered = false)
        form(SaveKey(), "other", now = 1_000L + 3_600_000L)
        assertNotEquals("forgotten after an hour", sent[2], sent[3])
        // Came back after hours, and that answer is lost as well: the next tap is still the same save.
        form(SaveKey("TEST-K"), "late", answered = false, now = 9 * 3_600_000L)
        form(SaveKey(), "late", now = 9 * 3_600_000L + 1)
        assertEquals("TEST-K", sent.last())
    }

    @Test fun aSaveFromAFormKeepsItsKeyHoweverLate() {
        fun save(form: String, what: String, answered: Boolean, now: Long) =
            PendingRequests.send(context, what, now = now, form = form) { sent += it.getString(PendingRequests.EXTRA)!!; Bundle().takeIf { answered } }
        save("form 1", "hours", answered = false, now = 1_000L)
        save("form 1", "hours", answered = true, now = 9 * 3_600_000L)
        assertEquals("hours later", sent[0], sent[1])
        save("form 1", "crew", answered = true, now = 9 * 3_600_000L)
        save("form 2", "hours", answered = true, now = 9 * 3_600_000L)
        assertEquals("another call, another content and another form have their own", 3, sent.toSet().size)
    }
}
