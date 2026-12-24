package de.chc.rechnung

import android.os.Handler
import android.os.Looper
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.InternalTestApi
import androidx.compose.ui.test.internal.DelayPropagatingContinuationInterceptorWrapper
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.Continuation
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

/**
 * [createComposeRule], but effects and recomposition stay on the main thread, as on a phone.
 *
 * The plain rule runs them unconfined: an effect that waited for Room or DataStore continues on *their* thread, and
 * its state change wakes the recomposer there too. The recomposer then asks the test clock for a frame, which is
 * `launch { delay(16); performFrame() }`. If the main thread advances the clock before the database thread has finished
 * suspending in that `delay`, the coroutine does not suspend at all: `performFrame()` runs on the database thread and
 * draws there. Results, only under load: CalledFromWrongThreadException, "The current thread must have a looper!",
 * a broken slot table (ArrayIndexOutOfBounds), or a screen that never becomes ready.
 *
 * Here everything resumed on another thread is handed to the main thread. What is resumed on the main thread runs at
 * once, exactly as with the plain rule.
 *
 * It relies on an internal class of the Compose test library (DelayPropagatingContinuationInterceptorWrapper): after a
 * Compose update, look here first.
 */
@OptIn(ExperimentalTestApi::class)
fun createMainThreadComposeRule(): ComposeContentTestRule = createComposeRule(MainThreadEffects())

/**
 * The test environment takes its dispatcher from this context and then adds its own interceptor to it. A normal
 * dispatcher would stay in the context next to that interceptor and make Room run its queries on the main thread;
 * so [plus] returns the library's interceptor, wrapped, and nothing else.
 */
@OptIn(ExperimentalCoroutinesApi::class)
private class MainThreadEffects : AbstractCoroutineContextElement(MainThreadEffects) {
    private companion object Key : CoroutineContext.Key<MainThreadEffects>

    private val scheduler = TestCoroutineScheduler()
    private val dispatcher = UnconfinedTestDispatcher(scheduler)

    @Suppress("UNCHECKED_CAST")
    override fun <E : CoroutineContext.Element> get(key: CoroutineContext.Key<E>): E? =
        if (key === ContinuationInterceptor) dispatcher as E else super.get(key)

    override fun plus(context: CoroutineContext): CoroutineContext {
        val library = checkNotNull(context as? ContinuationInterceptor) { "expected the test library's interceptor, got $context" }
        return MainThreadInterceptor(library, scheduler)
    }
}

@OptIn(InternalTestApi::class, ExperimentalCoroutinesApi::class)
private class MainThreadInterceptor(
    private val library: ContinuationInterceptor,
    private val scheduler: TestCoroutineScheduler
) : DelayPropagatingContinuationInterceptorWrapper(library) {
    private val waiting = ConcurrentLinkedQueue<Runnable>()
    private val drain = Runnable { while (true) (waiting.poll() ?: break).run() }
    private val clockQueue = StandardTestDispatcher(scheduler)

    override fun <T> interceptContinuation(continuation: Continuation<T>): Continuation<T> =
        MainThreadContinuation(library.interceptContinuation(continuation))

    private fun runOnMain(task: Runnable) {
        waiting.add(task)
        // Both, because tests wait in two ways: waitForIdle runs the main looper, waitUntil only advances the test
        // clock (always on the main thread). Whichever comes first runs the task.
        Handler(Looper.getMainLooper()).post(drain)
        clockQueue.dispatch(scheduler, drain)
    }

    private inner class MainThreadContinuation<T>(private val inner: Continuation<T>) : Continuation<T> {
        override val context: CoroutineContext get() = inner.context
        override fun resumeWith(result: Result<T>) {
            if (Looper.myLooper() == Looper.getMainLooper()) inner.resumeWith(result) else runOnMain { inner.resumeWith(result) }
        }
    }
}
