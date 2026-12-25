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

    /** One save of a page; [gone]: the page is closed while Kontor still works on it. [during] runs at that moment. */
    private fun page(what: String, answered: Boolean = true, gone: Boolean = false, now: Long = 1_000L, during: () -> Unit = {}): Boolean {
        val asked = CountDownLatch(1); val go = CountDownLatch(1); var told = false
        runBlocking {
            val page = launch(Dispatchers.Default) {
                val answer = PendingRequests.ask(context, what, now = now) {
                    sent += it.getString(PendingRequests.EXTRA)!!; asked.countDown(); go.await(); Bundle().takeIf { answered }
                }
                told = answer != null
            }
            asked.await(); during(); if (gone) page.cancel(); go.countDown(); page.join()
        }
        return told
    }

    @Test fun keyStaysUntilThePageHasTheAnswer() {
        assertFalse("the page is gone", page("supplier", gone = true))
        assertTrue(page("supplier"))
        assertEquals("the rebuilt page asks with the same key", sent[0], sent[1])
        assertTrue(page("supplier"))
        assertNotEquals("saved again on purpose: a new record", sent[1], sent[2])
    }

    @Test fun lostAnswerKeepsTheKey() {
        assertFalse(page("supplier", answered = false))
        PendingRequests.formOpened(context, now = 2_000L)
        assertTrue(page("supplier", now = 3_000L))
        assertEquals("typed again after a lost answer", sent[0], sent[1])
        page("other", answered = false)
        page("other", now = 1_000L + 3_600_000L)
        assertNotEquals("forgotten after an hour", sent[2], sent[3])
    }

    @Test fun aNewFormMakesANewRecord() {
        page("supplier", gone = true)
        PendingRequests.formOpened(context, now = 2_000L)
        page("supplier", now = 3_000L)
        assertNotEquals("stored before, page left, typed again on purpose", sent[0], sent[1])
        page("order", gone = true, now = 4_000L) { PendingRequests.formOpened(context, now = 5_000L) }
        page("order", now = 6_000L)
        assertNotEquals("the new form was opened before Kontor answered the old one", sent[2], sent[3])
    }
}
