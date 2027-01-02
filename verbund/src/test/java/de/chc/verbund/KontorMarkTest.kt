package de.chc.verbund

import android.os.Bundle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The extra app's side of the restore mark. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KontorMarkTest {
    @Before fun fresh() = KontorMark.reset()
    @After fun clean() = KontorMark.reset()

    private fun answer(mark: String?, refused: Boolean = false) = KontorMark.receive(Bundle().apply {
        mark?.let { putString(KontorMark.KEY_MARK, it) }; if (refused) putBoolean(KontorMark.KEY_REFUSED, true)
    })
    private fun sent(extras: Bundle? = null) = KontorMark.carry(extras)?.getString(KontorMark.KEY_MARK)

    /** An older Kontor stamps nothing: nothing changes, nothing is added to a call. */
    @Test fun withoutMarksNothingHappens() {
        assertNotNull(answer(null))
        assertNull(KontorMark.carry(null))
        assertFalse(KontorMark.stale.value)
    }

    @Test fun theFirstMarkIsTheOneOfThePages() {
        answer("A")
        assertEquals("A", sent())
        val extras = Bundle().apply { putString("requestKey", "TEST") }
        assertEquals("A", sent(extras))
        assertNull("the caller's extras stay as they were", extras.getString(KontorMark.KEY_MARK))
        answer("A")
        assertFalse(KontorMark.stale.value)
    }

    @Test fun anotherMarkDropsThePagesAndTheOldOneIsSentUntilTheNoticeIsSeen() {
        answer("A")
        assertNull("a refusal is no answer", answer("B", refused = true))
        assertTrue(KontorMark.stale.value)
        KontorMark.startAnew()
        assertFalse(KontorMark.stale.value)
        assertEquals(1, KontorMark.restarts.value)
        assertEquals("A", sent())
        answer("B")
        assertFalse("not dropped a second time", KontorMark.stale.value)
        assertEquals("A", KontorMark.of(0))
        KontorMark.confirm()
        assertEquals("B", sent())
        assertEquals("A", KontorMark.of(0))
    }

    @Test fun pagesBroughtBackByAndroidKeepTheirMark() {
        answer("B")
        KontorMark.resume("A")
        assertEquals("A", sent())
        assertTrue(KontorMark.stale.value)
        KontorMark.reset()
        KontorMark.resume("A")
        assertFalse(KontorMark.stale.value)
        answer("B")
        assertTrue(KontorMark.stale.value)
    }

    @Test fun aFreshStartTakesWhateverKontorSaysNow() {
        answer("A")
        KontorMark.forget()
        answer("B")
        assertEquals("B", sent())
        assertFalse(KontorMark.stale.value)
    }
}
