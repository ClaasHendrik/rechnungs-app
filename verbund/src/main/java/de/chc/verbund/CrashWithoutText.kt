package de.chc.verbund

import java.util.Collections
import java.util.IdentityHashMap

/**
 * Hands an uncaught error on to Android without its texts. Android keeps the whole printed error, and the Play Store may show it to us
 * if the user shares diagnostics; an error text can hold what somebody typed (`JSONException` quotes its whole input).
 *
 * What goes on is a copy: same stack trace, class names, causes and suppressed errors, no message. Android's own handler still gets
 * it and ends the app as before. Kontor's own report on the phone (CrashReport) is written before and keeps the full text.
 *
 * NOT covered: the phone's own system log. Android writes the original error there before any handler of ours is asked. Other apps
 * can't read it; a bug report the user sends contains it.
 */
object CrashWithoutText {
    /** More errors than this in one crash (causes and suppressed ones together) are left out: the first ones say where it was. */
    internal const val MOST = 50

    /**
     * Call it first thing in the Application's constructor (an `init` block), before the app's own handlers: they then run before this one
     * and still see the original.
     */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        // Without a handler to hand on to, ours would swallow the crash.
        if (previous == null || previous is Handler) return
        Thread.setDefaultUncaughtExceptionHandler(Handler(previous))
    }

    internal class Handler(
        private val previous: Thread.UncaughtExceptionHandler,
        private val copy: (Throwable) -> Throwable = ::withoutText
    ) : Thread.UncaughtExceptionHandler {
        /** Made in advance: after an OutOfMemoryError there may be no room for a new one. */
        private val spare = ErrorWithoutText().apply { stackTrace = emptyArray() }

        override fun uncaughtException(thread: Thread, error: Throwable) {
            val handedOn = try { copy(error) } catch (e: Throwable) { bare(error) }
            previous.uncaughtException(thread, handedOn)
        }

        /** The stack only, never the original; each step may fail on its own. */
        private fun bare(error: Throwable): Throwable {
            try { spare.original = error.javaClass.name } catch (e: Throwable) { /* stays without the name */ }
            try { spare.stackTrace = error.stackTrace } catch (e: Throwable) { /* stays without the stack */ }
            return spare
        }
    }

    internal fun withoutText(error: Throwable): Throwable = copy(error, Collections.newSetFromMap(IdentityHashMap()))!!

    /** Null for an error that is already in the copy (a cause may point back to itself) and beyond [MOST], which also limits the depth. */
    private fun copy(error: Throwable, seen: MutableSet<Throwable>): Throwable? {
        if (seen.size >= MOST || !seen.add(error)) return null
        val cause = error.cause?.let { copy(it, seen) }
        val copy = sameClass(error, cause) ?: ErrorWithoutText(error.javaClass.name, cause)
        copy.stackTrace = error.stackTrace
        for (s in error.suppressed) copy(s, seen)?.let(copy::addSuppressed)
        return copy
    }

    /**
     * The real class where that is safe, so that reports can be grouped by it: only classes of the system (no code of ours runs), only if
     * they can be made without a text, have none of their own then, and take a cause.
     */
    private fun sameClass(error: Throwable, cause: Throwable?): Throwable? {
        val type = error.javaClass
        if (listOf("java.", "android.").none { type.name.startsWith(it) }) return null
        return try {
            val made = type.getConstructor().newInstance() as Throwable
            if (cause != null) made.initCause(cause)
            made.takeIf { it.toString() == type.name }
        } catch (e: Exception) { null }
    }
}

/** Stands for an error whose class can't be made without a text. It prints the name of the original class. */
internal class ErrorWithoutText(@Volatile var original: String? = null, cause: Throwable? = null) : Throwable(null, cause) {
    override fun toString(): String = original ?: "ErrorWithoutText"
}
