package de.chc.verbund

import java.io.PrintWriter
import java.io.StringWriter
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CrashWithoutTextTest {
    private val name = "TEST Familie Kern"
    private val before = Thread.getDefaultUncaughtExceptionHandler()
    @After fun putBack() = Thread.setDefaultUncaughtExceptionHandler(before)

    private class OwnError(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

    private fun printed(e: Throwable) = StringWriter().also { e.printStackTrace(PrintWriter(it)) }.toString()
    private fun thrown(block: () -> Unit): Throwable = try { block(); error("nothing thrown") } catch (e: Throwable) { e }

    /** Everything Android reads from an error, in every cause and suppressed one. */
    private fun everything(e: Throwable): String = buildString {
        append(printed(e))
        val todo = ArrayDeque(listOf(e)); var n = 0
        while (todo.isNotEmpty() && n++ < 200) {
            val x = todo.removeFirst()
            append(x).append(x.message).append(x.localizedMessage)
            x.cause?.let(todo::add); todo.addAll(x.suppressed)
        }
    }

    private class Recorder : Thread.UncaughtExceptionHandler {
        val got = mutableListOf<Throwable>()
        override fun uncaughtException(t: Thread, e: Throwable) { got += e }
    }

    @Test fun textIsNowhereInJsonCauseAndSuppressed() {
        val json = thrown { JSONObject("[\"$name\"]") }
        val number = thrown { name.toInt() }
        val error = OwnError("Rechnung für $name", json).apply { addSuppressed(IllegalArgumentException(name, number)) }
        assertTrue(everything(error).contains(name)) // the original does hold it
        val copy = CrashWithoutText.withoutText(error)
        val all = everything(copy)
        assertFalse(all, listOf("TEST", "Familie", "Kern").any { it in all })
        // Still readable: every class and the same lines.
        for (c in listOf(error, json, number, error.suppressed[0])) assertTrue(all, c.javaClass.name in all)
        assertArrayEquals(error.stackTrace, copy.stackTrace)
        assertArrayEquals(json.stackTrace, copy.cause!!.stackTrace)
        assertArrayEquals(number.stackTrace, copy.suppressed[0].cause!!.stackTrace)
    }

    @Test fun onlyTheTextIsMissingInThePrintedReport() {
        val error = IllegalStateException(name, IllegalArgumentException(name))
        assertEquals(printed(error).replace(": $name", ""), printed(CrashWithoutText.withoutText(error)))
        val own = OwnError(name)
        assertEquals(printed(own).replace(": $name", ""), printed(CrashWithoutText.withoutText(own)))
    }

    @Test fun systemClassesKeepTheirRealClass() {
        assertSame(NumberFormatException::class.java, CrashWithoutText.withoutText(thrown { name.toInt() }).javaClass)
        assertSame(android.content.ActivityNotFoundException::class.java,
            CrashWithoutText.withoutText(android.content.ActivityNotFoundException(name)).javaClass)
    }

    /** ClassNotFoundException() refuses a later cause: the cause must not get lost. */
    @Test fun causeStaysWhereTheRealClassRefusesIt() {
        val copy = CrashWithoutText.withoutText(ClassNotFoundException(name, IllegalStateException(name)))
        assertEquals("java.lang.ClassNotFoundException", copy.toString())
        assertEquals("java.lang.IllegalStateException", copy.cause.toString())
    }

    @Test(timeout = 20_000) fun circleEnds() {
        val a = Exception(name); val b = Exception(name, a); a.initCause(b); a.addSuppressed(b)
        val all = everything(CrashWithoutText.withoutText(a))
        assertFalse(all, name in all)
        val self = object : Exception(name) { override val cause: Throwable get() = this }
        assertNull(CrashWithoutText.withoutText(self).cause)
    }

    @Test(timeout = 20_000) fun veryDeepChainEnds() {
        var e: Throwable = Exception(name)
        repeat(200_000) { e = IllegalStateException(name, e) }
        val copy = CrashWithoutText.withoutText(e)
        assertEquals(CrashWithoutText.MOST, generateSequence(copy) { it.cause }.count())
        assertFalse(name in printed(copy))
        val wide = Exception(name).apply { repeat(10_000) { addSuppressed(Exception(name)) } }
        assertEquals(CrashWithoutText.MOST - 1, CrashWithoutText.withoutText(wide).suppressed.size)
    }

    @Test(timeout = 20_000) fun endlessCausesEnd() {
        class Endless : Exception(name) { override val cause: Throwable get() = Endless() }
        assertEquals(CrashWithoutText.MOST, generateSequence(CrashWithoutText.withoutText(Endless())) { it.cause }.count())
    }

    @Test fun outOfMemoryIsHandedOnAsItself() {
        val r = Recorder()
        CrashWithoutText.Handler(r).uncaughtException(Thread.currentThread(), OutOfMemoryError(name))
        assertSame(OutOfMemoryError::class.java, r.got.single().javaClass)
        assertNull(r.got.single().message)
    }

    /** No room for the copy: the error made in advance goes on, with the stack, never the original. */
    @Test fun failedCopyHandsOnABareError() {
        val error = OwnError(name, Exception(name))
        for (failure in listOf(OutOfMemoryError(name), StackOverflowError(), IllegalStateException(name))) {
            val r = Recorder()
            CrashWithoutText.Handler(r) { throw failure }.uncaughtException(Thread.currentThread(), error)
            val got = r.got.single()
            assertArrayEquals(error.stackTrace, got.stackTrace)
            assertEquals(error.javaClass.name, got.toString())
            assertNull(got.cause)
            assertFalse(name in everything(got))
        }
    }

    /** An error that fails when it is read must not stop the app from ending. */
    @Test fun errorThatCannotBeReadIsStillHandedOn() {
        val error = object : Exception(name) { override fun getStackTrace(): Array<StackTraceElement> = throw IllegalStateException(name) }
        val r = Recorder()
        CrashWithoutText.Handler(r).uncaughtException(Thread.currentThread(), error)
        assertFalse(name in everything(r.got.single()))
    }

    @Test fun installHandsOnOnceAndNeverWithoutASystemHandler() {
        val r = Recorder()
        Thread.setDefaultUncaughtExceptionHandler(r)
        CrashWithoutText.install(); CrashWithoutText.install()
        val t = Thread { throw OwnError(name) }
        t.start(); t.join()
        val got = r.got.single()
        assertFalse(name in everything(got))
        Thread.setDefaultUncaughtExceptionHandler(null)
        CrashWithoutText.install()
        assertNull(Thread.getDefaultUncaughtExceptionHandler())
    }
}
