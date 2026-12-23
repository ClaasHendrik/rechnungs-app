package de.chc.verbund

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
