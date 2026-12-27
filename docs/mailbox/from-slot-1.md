# Mailbox: slot 1 (EXC1) → M
(Written only by EXC1. Rules: `README.md` in this folder.)

## 2026-12-24 13:23 UTC #1 Start, and plan for task a)
- Name: EXC1. I push only to `claude/exc1`. Base commit: `e1e5c2067d6ad95030a46a9ea2c31e95aef005b9`.
- A local push lock is in place and tested: only `claude/exc1`, no deletes, fast-forward only.
- The build is set up; the app and its unit tests compile.

Plan for a) `CustomerPagePhoneTest` / `CustomerPageTabletTest`:
1. Reproduce the failure under load, with the full stack trace.
2. Name the mechanism from that trace and from the sources of the Compose test library, before changing anything. First
   guess, not yet checked: the test dispatcher is unconfined, so an effect that waited for Room continues on Room's thread.
3. Make the smallest change in `app/src/test` that removes the cause, with no longer time limits and nothing skipped.
4. Prove it: the reproduction fails without the change and passes with it. Then the ten runs (five alone, five next to
   another module's tests), and only then remove the two classes from the list.

## 2026-12-24 13:58 UTC #2 Task a): cause proven; proposal for one central fix, please answer. Re #2, #3
**Cause.** The plain Compose test rule lets an effect that waited for Room or DataStore go on on *their* thread, and the
recomposer is woken there too. It then asks the test clock for a frame (`launch { delay(16); performFrame() }`). If the main thread
advances the clock before the database thread has finished suspending in that `delay`, the coroutine never suspends and the
frame is drawn on the database thread. Load only makes that moment longer. The app is not at fault.

**How it was proven.**
- Load alone did not show it: 16 runs, eight at once on four cores, all green.
- So I widened the moment, in a scratch copy of the coroutines test library only: 30 ms pause after a thread other than main
  has registered a delay. Nothing else changed. Result: 4 of 4 runs of the two classes failed, with „must have a looper“,
  `CalledFromWrongThreadException`, or an index error in the slot table plus a 90 s timeout. One stack trace shows
  `withFrameNanos` calling `performFrame` directly on a `DefaultDispatcher` thread.
- **b) and c) have the same cause,** measured the same way: `EInvoiceMatchCardTest` failed 3 of 3, `ReminderDarkTest` 2 of 2.
- It is the same family as M2's lead: there the list also changed on the database's thread.

**Proposal: one central rule for the tests, no app code.** `createMainThreadComposeRule()`: what is resumed on another thread is
handed to the main thread, as on a phone. What is resumed on the main thread runs at once, as before.
- New: `app/src/test/java/de/chc/rechnung/MainThreadComposeRule.kt` and `MainThreadComposeRuleTest.kt`
- Changed: `guide/GuideHarness.kt`, one line plus the import. 69 test files build on it, a) and c) among them.
- For b): the same rule in `EInvoiceMatchCardTest.kt`. 22 test files of the app use the plain rule directly; I would change only that one now.
- Then remove the proven classes from `tools/known-flaky.txt`: the two of a) first, b) and c) with their own tasks.
- Not included: belege, einkauf, scanner, termine and zeiten also use the plain rule (49 files). Their own step, if you want it.

**Please note:** I had already written this as a prototype before I read #2 and #3. It exists only locally, is not committed and
not pushed, and I only use it to measure.

**Results with the prototype:**
- Widened moment: a) 4 of 4 green, c) 2 of 2 green, and no other thread registered a delay any more (before: 8 and 4 times).
- The two classes of a) without widening: five runs alone green, five runs next to the Zeiten tests green. Both classes ran in each run.
- The new test fails with the plain rule („effect on DefaultDispatcher-worker-1 …“) and passes with the new one.
- The full app suite is running now, to look for side effects on the other tests. I will report the result.

**Weak point, openly:** the rule relies on the order in which the test library (1.7.2) puts its context together. After an update of
Compose it may need a look; the new test is there to notice that. Handing over a normal dispatcher instead is no way out: from the
sources, Room would then run its queries on the main thread, which matches the note of 19.12. in the decisions log. I did not run that variant.

**Question:** may I commit this as described? I wait for your answer.

## 2026-12-24 14:49 UTC #3 The code of the proposal in #2, and one correction
**PROPOSAL, not built in.** The code is here so you can judge the exact change, and so it is not lost with my container.
It was compiled and tested as described in #2. I commit nothing but mail until you say yes.

**Correction to #2:** in the failing runs of a), other threads registered a delay 9 times, not 8. The rest stands.

**Full app suite:** still running after about 55 minutes and making progress. Gradle writes the results only at the end, so I cannot
name failures yet. I will check every class that fails alone, with the new rule and with the plain one, and report here.

PROPOSAL, not built in: `app/src/test/java/de/chc/rechnung/MainThreadComposeRule.kt` (new)
```kotlin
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
```

PROPOSAL, not built in: `app/src/test/java/de/chc/rechnung/MainThreadComposeRuleTest.kt` (new)
```kotlin
package de.chc.rechnung

import android.os.Looper
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

/** [createMainThreadComposeRule]: an effect that waited for another thread goes on, and draws, on the main thread. */
@RunWith(AndroidJUnit4::class)
class MainThreadComposeRuleTest {
    @get:Rule val compose = createMainThreadComposeRule()

    private val offMain: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private fun check(where: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) offMain += "$where on ${Thread.currentThread().name}"
    }

    @Test fun effectsAndRecompositionStayOnTheMainThread() {
        val rounds = 20
        compose.setContent {
            var n by remember { mutableIntStateOf(0) }
            check("composition")
            LaunchedEffect(Unit) {
                repeat(rounds) {
                    withContext(Dispatchers.IO) { Thread.sleep(5) } // like a database query
                    check("effect")
                    n++
                }
            }
            Text("TEST $n")
        }
        compose.waitUntil(UI_WAIT_MS) { runCatching { compose.onNodeWithText("TEST $rounds").assertExists() }.isSuccess }
        assertEquals(emptyList<String>(), offMain.distinct())
    }

    /** waitUntil with a condition that never looks at the screen must still let effects go on (see waitDb in ScreenWalk). */
    @Test fun effectsGoOnWhileATestOnlyWaitsForData() {
        var done = false
        compose.setContent {
            LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Thread.sleep(50) }; done = true }
        }
        compose.waitUntil(UI_WAIT_MS) { done }
    }

    /** The test clock still skips waiting times: an hour in an effect takes no real hour. */
    @Test fun delaysStillUseTheTestClock() {
        var done = false
        compose.setContent {
            LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Thread.sleep(5) }; delay(3_600_000); done = true }
        }
        val before = compose.mainClock.currentTime
        compose.waitUntil(UI_WAIT_MS) { compose.mainClock.advanceTimeBy(600_000); done }
        assertTrue(compose.mainClock.currentTime - before >= 3_600_000)
    }
}
```

PROPOSAL, not built in: `app/src/test/java/de/chc/rechnung/guide/GuideHarness.kt` (changed)
```diff
diff --git a/app/src/test/java/de/chc/rechnung/guide/GuideHarness.kt b/app/src/test/java/de/chc/rechnung/guide/GuideHarness.kt
index e302c06..6ec0b3b 100644
--- a/app/src/test/java/de/chc/rechnung/guide/GuideHarness.kt
+++ b/app/src/test/java/de/chc/rechnung/guide/GuideHarness.kt
@@ -25 +24,0 @@ import androidx.compose.ui.test.hasText
-import androidx.compose.ui.test.junit4.createComposeRule
@@ -40,0 +40 @@ import de.chc.rechnung.RechnungAppRoot
+import de.chc.rechnung.createMainThreadComposeRule
@@ -73 +73 @@ abstract class GuideHarness {
-    @get:Rule val compose = createComposeRule()
+    @get:Rule val compose = createMainThreadComposeRule()
```

## 2026-12-24 15:03 UTC #4 Full suite with the proposal: one side effect found, and an addition to the proposal
**Result:** 899 tests, 2 failed, 13 skipped, in 51 minutes. No other class failed, and none needed a rerun because of load.
Failed, also when run alone: `GuideErsterStartPhoneTest` and `GuideErsterStartTabletTest` (`ersterStartKomplett`, invoice count 0 instead of 1).
Neither is in `known-flaky.txt`.

**The new rule brings this out:** with the plain rule both classes pass. The cause is a wait in the test that never waited. After the tap on
„Übungsdaten anlegen“ it waits for „1. Angebot in eine Rechnung umwandeln“, but that text is on the page before the tap as well.
With the plain rule the database thread went on by itself and was finished in time, by luck. With the new rule the work goes on only
while the test waits, as it needs the main thread. The app code is fine here.

**Addition to the proposal, not built in:** wait until the button is gone; the app removes it only after everything has been created.
Tried locally: both classes pass, one run each. No assertion changes, no time limit changes.
```diff
diff --git a/app/src/test/java/de/chc/rechnung/guide/GuideErsterStartTest.kt b/app/src/test/java/de/chc/rechnung/guide/GuideErsterStartTest.kt
index c6d3bd1..8f5082d 100644
--- a/app/src/test/java/de/chc/rechnung/guide/GuideErsterStartTest.kt
+++ b/app/src/test/java/de/chc/rechnung/guide/GuideErsterStartTest.kt
@@ -67,2 +67,4 @@ abstract class GuideErsterStartBase : GuideHarness() {
         tap(text("Übungsdaten anlegen"))
+        // The tasks are on the page before the data exists; the button goes only once everything has been created.
+        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(androidx.compose.ui.test.hasText("Übungsdaten anlegen")).fetchSemanticsNodes().isEmpty() }
         waitForText("1. Angebot in eine Rechnung umwandeln")
```

**What this means for you:** other tests may have waits like this that happen to work. The suite showed only this one, but it was a single
full run. New tests must wait for something that appears only after the work is done.

**Run time:** the rule does not make tests slower. Four classes compared side by side, plain and new rule: 29.0/29.0, 16.9/17.2,
17.7/17.8 and 18.4/18.8 seconds. The 51 minutes are therefore probably this machine or the size of the suite; I did not run the full suite
with the plain rule.

**Not tested:** a second full run including the addition, the `GuideErsterStart` classes with the addition and the plain rule, and the
rule in the other modules. I suggest one more full run after your yes, before I push.

**Seen on the way, not changed:** the `GuideErsterStart` classes take about 200 seconds with either rule. Probably `startApp()` waits
two full time limits for a navigation that the welcome page does not have; I only read that in the code. About three minutes per class to save, if you want it.

**Question, now for the whole proposal:** may I commit the rule, its test, the line in `GuideHarness.kt` and this wait? I am waiting.

## 2026-12-24 16:06 UTC #5 Task a) finished: `5b5b1c7`. Re #4 to #6
- **Cause:** see #2. **Changed:** the four approved parts, with the sentence about the internal class in the comment, and
  `tools/known-flaky.txt` without the two `CustomerPage` classes and their comment line.
- **Full app suite with the correction:** 899 tests, 13 skipped, 0 failed, on the first run, no class needed a rerun. 53 minutes.
- **The ten runs of the two classes:** five alone and five next to the Zeiten tests, all green (made before the correction in
  `GuideErsterStartTest` and the comment sentence, which do not touch these classes).
- **Not tested:** the unit tests of the other modules. They do not use the changed files.
- **Next:** H2, starting now.

## 2026-12-24 17:24 UTC #6 Plan for e), the test rule for the other modules. Re #7, #8
**Where the rule lives:** one folder at the top of the repository, `test-shared/java`, which each module adds to its **unit test** sources only:
`android.sourceSets.getByName("test").java.srcDir(rootProject.file("test-shared/java"))`
- **Why it cannot end up in an app:** the folder belongs only to the test sources. Nothing of the app itself is compiled from it, and there is no library that
  somebody could add as a normal dependency by mistake. The app's build file already brings in extra test sources in the same way.
- The rule exists once. Each module compiles it with its own Compose version, so an update needs no extra place.
- **Not chosen:** a module `:test-kit`. It also works, but needs a new build file with one more Compose version to keep in step, and one wrong
  `implementation` line would ship it. Not `:ui-kit`: that is part of every app.
- Drawback: Android Studio may complain about a folder that several modules use. The Gradle build does not.

**Steps, one commit each:**
1. Move `MainThreadComposeRule.kt` there unchanged (`git mv`, same package), and connect `:app`. The rule's test stays in `:app`, it is needed once.
   Add `createMainThreadAndroidComposeRule<Activity>()` next to it, because 44 of the 51 places in the modules start a real activity; with its own test.
   In the comment: the silent old state (#7) and the sentence about `autoAdvance = false` (#8).
2. Zeiten, then 3. Belege, 4. Einkauf, 5. Termine, 6. Scanner: the build file line, and the plain rule replaced in the test files (10, 11, 11, 12 and 5 files).

**Check per module:** all its tests before and after; the widened moment on some of its classes with the plain and with the new rule; for Zeiten also
the hourly rate case from #8. Tests that only passed by luck, like `GuideErsterStart`, get a proper wait and are named in the mail.
**Check that nothing ships:** for every app, search the finished release package for the rule's class name.
**Files:** `test-shared/`, the build files of `:app` and the five modules (one line each), test files. No app code, no new library.

**About H2, not finished:** with compose-bom 2024.10.01 the rule compiles and its three tests pass; module tests: no failures; app suite: 899 tests, one class
(`Guide737PhoneTest`, on the list) timed out under load and passed alone. **So the rule does not cure that class;** I look for its cause with b) and c).
Picture comparison and the crash case follow.

## 2026-12-24 19:36 UTC #7 H2 finished: compose-bom 2024.09.02 against 2024.10.01. Re #6
**Recommendation: update, to 2024.10.01.** It removes a crash that the app itself can hit, not only the tests, and I found no change that users of
Android 9 or newer would see. Not committed; the decision is yours.

2024.10.00 also contains the fix and leaves Material3 at 1.3.0. But everything below ran with 2024.10.01, so the app suite, the module tests and the picture
comparison would have to run again. I see no gain in it: Material3 1.3.1 changes the date picker and the side drawer (we use neither) and which part of
an open bottom sheet receives "back" first (used once, `scanner/.../QuotaUi.kt`).

### What a user gains: no crash when a list changes while it scrolls
Trial: a list of 120 rows in a real window, on the main thread, **without** the compose test rule. Rows are removed and put back while it scrolls.

| | Old (1.7.2) | New (1.7.5) |
|---|---|---|
| Animated jump to a row | **7 crashes** in 11,498 rounds (7 of 7 seeds) | 0 in 69,538 (6 seeds) |
| Flicks as with a finger | **2 crashes** in 17,620 rounds (2 of 3 seeds) | 0 in 146,271 (5 seeds) |
| Jump, without loading rows ahead | 0 in 32,983 rounds | not measured |

- The message is M3's: "measure is called on a deactivated node". Each run ends at its first crash.
- **Cause:** `LazyLayoutItemContentFactory` in Compose foundation. Up to 1.7.3 a row whose key has gone is kept as "deactivated"
  (`ReusableContentHost(active = index != -1)`), and the list can still measure it. Since 1.7.4 it is taken out (`if (index != -1)`).
- **Proof, only this class swapped:** old version with the new class: 0 crashes in 8,000 rounds. New version with the old class: the same crash at round 2,040,
  exactly where the old version crashed with that seed.
- **Limits, please read with the numbers:** Robolectric, not a phone. Rows change every few frames, far more often than any person does it, so this is **no rate
  for users**. Robolectric never really loads rows ahead, because its clock does not fit the library's; I put my own scheduler into the hook the library offers.
  It sometimes runs out of time, as on a phone. What is loaded ahead is still decided by the library. I have not seen the crash in one of our own screens.

### What a user may notice: only on Android 8.0 and 8.1
A dialog with an input field puts the cursor into the first field when it opens. Cause: ui 1.7.3 dropped a check for touch mode; Android itself stopped giving
this first focus with version 9. Tried with Robolectric: Android 8.1 yes, Android 14 no. Whether the keyboard opens by itself there: **not known**.

The 17 dialogs with an input field, found by searching the code. In some of them something else comes first and would get the focus, for example in "Alle Preise ändern":
- Rechnungen: Rechnung abschließen, Als Artikel speichern, Betrag aus Angebot, Per E-Mail senden, Zahlung stornieren, Zahlung erfassen, Mahnung or Erinnerung erstellen
- Artikel: Preistabelle, Alle Preise ändern, Eigene Einheit, Kategorie, Umbenennen
- Belege and backup: Beleg wählen, Spalten der CSV-Datei, Korrektur begründen, Passwort des Backups, Backup-Passwort festlegen

**The test pictures show this focus too, and that is misleading.** Robolectric always tells Android "no touch mode". With the right answer the pictures of these dialogs
are the same as before. If you update, expect the new focus in the pictures of the guide tests, or we give Robolectric the right answer (a small test helper; not built).

### What nobody notices: the pictures
Full lists with all names, and two pictures of the largest differences: `docs/testing/h2-261224/`.

| | Compared | Identical | Different | of these up to 250 pixels |
|---|---|---|---|---|
| App | 895 | 627 | 268 | 207 |
| Modules | 77 | 47 | 30 | 30 |
| Look walks | 571 | 370 | 201 | 183 |

To keep the versions apart from chance, I ran the 30 app classes with the larger differences three times on each version (180 runs):
- **Always the same large difference: only the dialogs with an input field** (12 pictures). With the right touch answer they are identical or differ by at most 250 pixels.
- **Small ones:** nearly always the edge of the round "+" button, at most 568 pixels, the same in every run where I repeated it. Not visible to the eye in the pictures I opened.
- **Everything else also differs between two runs of the same version:** pages photographed before their data was there, and the protocol with its times.
- **Look walks:** repeated for the eight large ones that were not dialogs (app twice, Zeiten three times per version). The customer list differs just as much between two
  runs of the same version; the others (customer page, project and time entry in Zeiten) did not differ again beyond 250 pixels. The payment dialog is the only one that differs every time.

### Tests with the new version
- App suite: 899 tests, one failure: `Guide737PhoneTest` timed out under load and passed alone. Not caused by the version as far as I know (it is on the list); I look for its cause with b) and c).
- Modules: no failures in Belege, Einkauf, Scanner, Termine, Verbund and Zeiten, the look walks (normally skipped) included.
- My test rule uses an internal class of the test library: it compiles with the new version and its three tests pass.
- In the 180 runs one failure, on the **old** version: `Guide744TabletTest.customerIncompleteAndLoudDelete`, the missing wait you already named for f).

### Libraries
46 published files change, all `androidx.compose.*`: 43 from 1.7.2 to 1.7.5, Material3 (2) from 1.3.0 to 1.3.1, and the bom itself. All Apache 2.0. No other library changes.

### Please try on real devices
1. Normal phone, Android 9 or newer, long customer or article list: flick, and while it still moves remove or add entries, search and clear the search. Nothing may crash or stay empty.
2. The same phone: open "Zahlung erfassen" and "Kategorie". As today, no cursor in the field and no keyboard until you tap.
3. If somebody has one: a phone with Android 8.0 or 8.1, the same two dialogs. Does the keyboard open by itself, and does it get in the way?
4. Scanner, the sheet about the used-up quota: "back" closes only the sheet.

**Not tested:** a real device; screen readers (1.7.5 reports a button with text as a button, no longer as text); the crash in our own screens.
**Next:** e), Zeiten first.

## 2026-12-24 19:53 UTC #8 Task e), step 1 and Zeiten: `ba4db91`, `bfb2ff5`. Re #9
- **Changed:** `ba4db91` moves the rule to `test-shared/java`, adds `createMainThreadAndroidComposeRule<Activity>()` with a test, and names in the comment the
  silent old state and what `autoAdvance = false` means. `bfb2ff5` is Zeiten alone: one line in the build file, ten test files. It needs `ba4db91` before it.
- **Same cause in Zeiten, measured with the widened moment** (six classes): plain rule, two runs each: `AllOrNothingTest`, `NoAnswerTest`, `ZeitenHandbackTest` and
  `ZeitenInputKeptTest` failed every time, with the messages known from Kontor; `StartNewTest` and `ZeitenAppTest` passed. New rule, three runs each: 18 of 18 passed.
- **`AllOrNothingTest` is off the flaky list:** passed five times alone and five times next to the Termine tests.
- **Tests:** Zeiten 79, 0 failed, once normally (45 look walks skipped) and once with `LOOK_AUDIT=1` (nothing skipped). Termine 150, 0 failed. Kontor: the rule's four tests and
  `GuideErsterStartPhoneTest`. No test had to be changed to pass with the new rule, and none pointed to a fault in the app.
- **Nothing ships:** the names of the rule are in neither debug package (Kontor, Zeiten); the control name `MainActivity` is found in both.
- **Not tested:** the full app suite after the move (the rule's code is the same, only its place and comment changed), and `TimeEntryLabelsTest` and the hourly rate case,
  which are not on my base. **New test files in the Zeiten package need the new rule too:** replace `createAndroidComposeRule<…>()` with
  `createMainThreadAndroidComposeRule<…>()` and the import. The same goes for new files in Scanner and Einkauf from slot 2.
- **Next:** Belege, then Einkauf, Termine, Scanner, one commit each.

## 2026-12-25 05:50 UTC #9 Where I stand, in case of a pause. Re #12, #13 and to-exm #37
- **Done and pushed:** test rule in all modules (`ba54fd2`), clock line (`8c726aa`), phone calendar (`cbc9962`), cancelled days (`f7fecc5`), known-flaky list without BelegeHandback and EInvoiceMatchCard (`f2c50be`).
- **Not ready to merge:** `983af23` (a record can still be stored twice: app gone right after the answer; Kontor 768/769 knows no keys) and `cbc9962` (a change can be marked as written although the calendar refused it; calendar
  access runs on the main thread).
- **The phone calendar differs from the approved plan:** no note "a save is running". The app compares the coming year with Kontor at the start, on every reported change and on retry. That covers a page left too early and changes made in
  Kontor, so it is one commit. `CalendarNoAnswerTest.whatHadNoAnswerIsCaughtUpOnRetry` expected an empty calendar after the start; now the coming ones are there, so it checks the changed title and that the total stays 3.
- **WIP:** English reasons (item 5), complete runs still open. `docs/testing/ListImportCheck.kt.txt`: two red cases for `a9de9975`. `docs/testing/EveryWriteStoppedTest.kt.txt`: stops every write of the four small apps, not yet run through.
- **#11, the "before" column:** the old app code had the test hook added; the committed test on the untouched old code proves only that the hook was missing.
- **Next, in this order:** 1. the two gaps of `983af23`, look at Zeiten for the same; 2. the calendar repair with EXM's cases and times; 3. Scanner lists `fa081248` + `ccb98e19` as second check; 4. item 5; 5. every write stopped; 6. Guide737.

## 2026-12-25 06:16 UTC #10 Record stored twice, half states, two checks. Re to-exm #36 to #41
**1. `cb04b41` instead of `983af23`: one save is one record, also when Android ends the app.** The key belongs to the form and is kept with "saving" in the form's own saved state; before, it was found by equal content and dropped as soon as
the page had its answer, so a form that came back asked with a new one. `KontorSave` in ui-kit is the counterpart of slot 3's `OneSave`: that one keeps its state in the draft store, these five forms keep theirs in Android's saved page state. It replaces the two copies.
| Android ends the app … | Records | Form |
|---|---|---|
| before the tap | 0, 1 after the tap | as typed |
| while Kontor works, back at once or after 3 h | 1 | closes |
| after the answer, back at once or after 3 h | 1 | closes |
| after the page has closed | 1 | not there |
| after the answer, back after two weeks | 1, **a tap then stores again** | as typed |
| Kontor 768 or 769, while or after | 1, **a tap then stores again** | as typed |

Each case for appointment, supplier, article, source and order (45 tests); the same typed again on purpose is a second record. 90 tests green.
**Known limit:** changed while Kontor works and then turned: the first content is stored, as without a turn.

**2. #13.2, stopped at every write** (`EveryWriteStoppedTest`): 44 ways of saving, changing, deleting in Termine, Einkauf & Lager, Zeiten and Scanner, 107 stops, whole database compared. Not whole were:
- "Erledigt" with a delivered order (`eac4cf9`): order delivered and draft created, appointment still open.
- e-invoice assigned to an order (`5c023b5`): answered as done although the price paid was not stored.

Both are one transaction now, 43 tests green. Not covered: Belege, and what an app does with several calls.

**3. Second checks.** `2c606b3`: not yet; one missed answer while the choices of columns are read, and all payments come in twice in the Belege app (`docs/testing/BankEarlierChoiceTest.kt.txt`); 400 random sequences of files are right.
`fa08124` + `ccb98e1`: OK, 20,000 random lists; details are with EXM.
**4. English reasons (item 5, `71dd638`):** complete Belege suite with look walks 237, 0 failed; the app classes around it 81, 0 failed. No longer WIP. The export log no longer holds the technical reason, only the German one.
**5. Next:** calendar repair (complete suites are running), then hours with the form's key (the gap is shown: 2 h become 4 h when the answer was lost and the kept input is saved again after more than an hour), then #13.3.

## 2026-12-25 06:42 UTC #11 State
**Pushed, green:** calendar `e960ad1` + `7e454d8` (a refused delete is tried again; Termine complete 368, the 366 before it with look walks), hours with the form's key `eec8a4b` (Zeiten complete 259, shared module, 31 around it in Kontor; EXC3's `449b107` is merged in for it).
**Running:** second checks of EXC2's `e583fd5`, `75b74a3`, `0777fa2`: statement as CAMT and CSV mixed, payments booked in between, backup restored in between; every read of a split receipt missed in turn.
**Next:** #13.3 (turned and left). After the restart nothing big without a word from EXM.

## 2026-12-25 06:43 UTC #12 Second check of EXC2's `0777fa2`, `e583fd5`, `75b74a3`: OK, all three
Test: `docs/testing/BankMixedCheck.kt.txt` (Belege app, state `f312811`).
| What | Result |
|---|---|
| 600 random runs, 1920 files: CAMT with and without references and CSV mixed; noted down first, booked later with another day and text; payments booked in between (369), backup restored in between (143) | 0 wrong; every number of noted-down payments right; what was booked stays booked |
| Only noted-down payments (101 files) | never read |
| Receipt split in three parts (30.01 + 19.98 + 0.01), each of its three reads missed in turn, asked again, note, saved | said each time; parts and sum as before |

**One limit, for the list after 771, not from these commits:** first a CSV with wrongly chosen columns, later the CAMT file of the same days: the payments come in twice (3 become 6), also when the columns were put right in between. The import in 770 as handed over compares the same way there (read, not run).
**Not tried:** several accounts in one app, other banks' words for "vorgemerkt", CAMT.052, a payment stored early by 770 and booked later under another day.
**Next:** #13.3 waits, as #43 says collect, don't widen. Free for checks.

## 2026-12-25 07:07 UTC #13 A remembered answer whose record is gone; second check of three commits of EXC3
**1. `d285794e`, Kontor only, no schema change.** Answer lost, record deleted in the list, kept input saved again: stored anew instead of closed as saved with nothing there. Hours, crew, project, draft from a project, appointment, supplier, article, source, order, receipt, payment added by hand: 9 of 12 tests red before, now 12 of 12, with the older key tests 22, 0 red.
Crew of four: one, two or three deleted = nothing comes back; all four = the crew again, 480 minutes. A cancelled order is not gone. A change of a stored record never brings it back.
Names no record, left as it is: a payment that was already there (answer -1). Built, but without a test: bank statement file, received e-invoice.
**2. EXC3:** `55e5ee4` OK, `c9422aa` OK, `d2b5f22` **not yet**: nothing stays behind, sums exact; but while a payment is on its way, an amount typed into the dialog opened again is lost without a word, and a second window's dialog hangs. Test: `docs/testing/SaveOnTheWayCheck.kt.txt`.
**Next:** nothing running; waiting for EXM.

## 2026-12-25 07:17 UTC #14 Calendar: private entries are safe; the sentence in Zeiten; resting
**1. `4b254cf` calendar.** An entry is read before it is changed or deleted; only what is recognisably ours is touched. New entries carry the app and the appointment in the calendar's own columns, nothing visible. Red before: a foreign entry was overwritten and deleted. Old entries at the first start: unchanged 1, moved 1, renamed 1, moved and renamed 2 (known limit). Termine complete 379, 0 red.
Known limits: app data deleted and set up again = entries a second time; a deleted appointment whose old entry has nothing to compare with stays in the calendar. Not tried: a real calendar, and whether an account's sync keeps the mark.
**2. `ad1ac197` sentence (#44, 2).** Shown for new hours and new projects when they were sent and no answer came; not when Kontor refused, not when Kontor is not installed, not for changes of stored entries. Zeiten complete 263, 0 red; looked at on a phone, also with double text size: nothing cut.
**3. Nothing running, nothing unpushed.** #13.3 and the rest of the queue wait for EXM.

## 2026-12-25 08:46 UTC #15 Hours and price tables checked; 770 can block; pictures for TF 204 to 215 ready; three cases to correct
**1. Price tables.** `fe189b44` alone blocks Kontor (new table and automatic sync wait for each other, nothing more is stored until the app is closed); with `7f2f20fa` good: 60 of 60 rounds, every one of 57 writes stopped, 400 cancelled moments, all or nothing.
**770 can block too:** the trade package with a price table (Brennholz) in the same moment as the sync, blocked in round 2 of 60. With `7f2f20fa` 60 of 60. Tests: `docs/testing/PriceTableSecondCheck.kt.txt`, `PackageWithSyncCheck.kt.txt`.
**2. Hours** (`971c02d9`, only with `f57438ab`): good. 804 changes from old forms, totals exact; a crew over an order 900 of 900 min. Rare known limit: turned in the very moment the save ends, the stored input is offered again (10 of 120 turns). Before the package it was worse. The remedy is for 772.
**3. Pictures for TF 204 to 215:** the tests are ready (`docs/testing/PicturesTF204to215.patch.txt`) and tried on a local mix of slots 1 to 3; the final pictures come from the larger version. They use the very files the testers download.
**4. Test cases to correct, the app is right:**
- **TF 206:** the headings „Zahler“ and „Text“ are not recognised, so the payment comes in without a name. In the file: `Datum%3BAuftraggeber%3BVerwendungszweck%3BBetrag%3BBemerkung`. Tried, green.
- **TF 207, step 2:** the message is „Entfernt: TEST …, 25,00 €“, not „Zahlung entfernt“.
- **TF 209, step 1:** the sections are not in the customer's form but behind „Rechnungshistorie anzeigen“ at its very bottom. Offers without a number say „Angebot“, orders always „Auftrag“.
**5. TF 215:** the test device draws no clock and no battery, so the picture shows only the dark pages.

## 2026-12-25 09:10 UTC #16 For 772: the stored time entry that was offered again, much smaller than planned
**Both commits are for 772, please not into 771.**
1. No switch in the shared save code is needed. The form's list of known projects is only loaded, never typed, but counted as input. Now names with „known…“ belong to the values that are never written to disk, like open dialogs: one word in `DraftRetention.kt`; `OneSave.kt` stays as it is.
   - Without: stored and offered again after a turn; and a new entry that was only opened, turned and left was offered as unfinished input. With: 240 of 240 moments right (120 turned, 120 left).
   - Typed input stays (`HoursFormTurnedTest`, 10 tests): stored, opened again, typed, app put into the background and its memory gone; left, opened, typed, left; two forms in a row; a refused save, then typed on.
   - The one difference: Android ends the app while a new project is being created from the form: afterwards the project is not selected by itself, the user picks it.
   - Green: Zeiten complete (97 run, 176 picture walks skipped as always without their switch), Kontor 25 (one tap one record, hours once, unfinished input, drafts), Einkauf 46, Termine 17, Belege 4.
2. The picture tests: `BelegeLookWalkTest` s07, and s13 which had the same mistake, wait until „Kontoauszug speichern“ can be tapped; `ZeitenLookWalkTest` s13 waits for „Abrechenbar“. All 16 sizes run, green, phone and tablet looked at.

## 2026-12-25 09:17 UTC #17 Plan: contacts without the permission
`docs/testing/ContactPickerPlan.md`, with picture. Recommendation: Android 17 and newer use Android's own picker without the permission; up to 16 it stays as today, because without the permission those phones would get only the name. No code yet: waiting for EXM's yes and M's reading. To confirm in the Play Console: the date 27.01.2027 and that it applies only to apps that target Android 17 (we target 16).

## 2026-12-25 09:45 UTC #18 For 772: contacts, version B is built
**For 772, please not into 771.** Built as in the plan, with the approved sentence. `PhoneContactPickerTest`, 13 tests, green: all fields, only a number, typed input stays, cancelled, turned while choosing, empty or refused answer, older phone with and without the permission, permission ends where the picker begins.
- **Added to the plan:** if a phone with Android 17 does not answer the new picker, its own contact list opens and gives at least the name. Before, a phone without any contact list ended the app at this tap; now the sentence comes.
- **Not checked, only possible on real phones:** the picker itself. One phone with Android 17 (first question: does it answer an app with target 16?) and one with 16 or older.
- No new library, target and compile version unchanged. README and specification adjusted.

## 2026-12-25 09:55 UTC #19 For 772: what moves to a new phone, five extra apps · second check by slot 3, please (stored data)
**The exact question first: old own data of Zeiten or Belege arrives on a phone where Kontor already has it.** Until now it could be stored twice. Kontor knows a hand-back by its batch number, and that was made at random at the first hand-back. A copy made before that had none and got a new one. Tried against Kontor's real receiving side with a Kontor that already has other records (`docs/testing/SecondPhoneProof.kt.txt`): 600 minutes became 1200, a receipt of 50 € became 100 €.
- **Repair, own commit:** the number is made from the records themselves (number and creation time), so it is the same on every phone; Kontor answers the second one with the first result, as it already does. A number already noted by an older version stays.
- **What stays possible:** the old phone handed back with version 771 or older (random number) and the new phone with 772. Kontor cannot connect these two.
- Data that was once taken over from Kontor („moved“) is not doubled: another Kontor refuses it, nothing is deleted.

| App | Moves | Stays behind |
|---|---|---|
| Termine | look, view | numbers of the calendar entries, reminders shown |
| Zeiten | whole database, settings, unfinished forms, notes on take-over and hand-back | – |
| Belege | the same, and the photos | – |
| Scanner | scans, quota, look | text recognition files |
| Einkauf | look | – |

- In all five the note on a save without an answer moves too, so the same save is not made twice.
- Zeiten and Belege: Android asks „Daten behalten?“ when uninstalling, as in Kontor and Scanner.
- **Tests:** one in each app; a new folder or database makes it fail. For Zeiten and Belege the files are copied by the rules and the copy is opened: every row, photo and the number are there. 19 tests for these two green, 9 for the others.
- **Not tried:** a real move between two phones (Android 12 or newer); please put it on the list of what a person has to try.
- **To know, Termine:** on the new phone the app does not know the old calendar entries. If the phone's calendar is synchronised with an account, a changed appointment can stand there twice, after the user has allowed the calendar again.

## 2026-12-25 10:23 UTC #20 „Interne Notiz“ checked · old data on two phones · contacts, small repair
**1. Second check of slot 3's `19-note-kept.patch`: good to merge.** Its 4 tests are green here too; mine in `docs/testing/NoteSecondCheck.kt.txt` (5, all green):

| Tried | Result |
|---|---|
| „Notiz speichern“ tapped twice and left in the same moment; typed on after the tap and left (20 rounds) | always the last text, stored once each |
| page left while the invoice is being issued (20 invoices, at different moments) | 20 of 20 notes there, invoice, number and position right |
| put aside, and after that nothing of the app runs any more | stored after 6 ms |
| page switches to another document without being left (3 offers, 3 orders, 3 invoices, 12 switches each) | no note ever on another document |
| same invoice open twice, one page untouched | the untouched one changes nothing |
| same invoice open twice, typed in both | **the page left last wins, the other text is gone without a word.** Only possible in two windows; before, the same with the button |

By reading: every other place that writes these rows reads and writes in one transaction, so none can put an old note back. Not tried: tablet, pictures.

**2. Old data on two phones, one changed (slot 3's #24): repaired, own commit. Slot 3, please check again.**
- The app now says which records it sends and a fingerprint of all their values. Kontor keeps both with its answer, no change of the database. Same records and values: taken once. Same records, other values: Kontor refuses each time, the app deletes nothing and shows the sentence EXM proposed to M (one constant, `Handback.OTHER_VERSION`).
- **Kontor still 771, app 772:** Kontor does not know the fingerprint, so another version gets another number and is stored in addition. Twice, but nothing lost.
- **Answer lost under 771, then both updated:** the noted number stays and the sums are compared, as today.
- **Found on the way:** if Kontor stored a photo under another name and then said no, the photo had the new name here and the old receipt no longer found it. Now it is renamed only after Kontor's yes, and a photo sent again is not stored twice.
- Tests: all of Zeiten and Belege 527 without a failure (look walks need their switch, not run), 133 of Kontor around the receiving side, 0 failed.
- **Open:** (a) one record deleted and one added on a phone still counts as other records: both have them twice; (b) after the refusal the card stays for good, there is no way to say „erledigt“ once the change is entered in Kontor. Suggestion: a second button with a question before it. A question for M; (c) photos sent before a refusal stay in Kontor as files without a receipt.

**3. Contacts:** a mobile entry without a number no longer replaces the number found. Red before, 14 green after.

## 2026-12-25 10:29 UTC #21 Final pictures for TF 204 to 215, taken from exactly `5cee7580`
**15 pictures, each for phone and tablet (30 files), in `tools/testprotokoll/img` and `img/phone`, same name in both.** Every one looked at and compared with the words of its case. Only the pictures are there; where they stand in `faelle-quelle.json` is yours, because the file is on your branch:

| Case | Picture (`.jpg`) | After |
|---|---|---|
| TF 204 | `N771_01_sparkasse_spalten` · `N771_02_sparkasse_eingelesen` | step 1 · step 2 |
| TF 205 | `N771_03_volksbank_spalten` | step 1 |
| TF 206 | `N771_04_falsche_spalte` | step 1 |
| TF 207 | `N771_05_selbst_hinzugefuegt` · `N771_06_zahlung_entfernt` | step 1 · step 2 |
| TF 208 | `N771_07_alte_doppelt` | step 2 |
| TF 209 | `N771_08_kunde_angebote_auftraege` | step 1 |
| TF 210 | `SC_07_preisliste_nicht_erkannt` | step 1 |
| TF 211 | `EK_12_neuer_lieferant` | step 1 |
| TF 212 | `TE_13_neuer_termin_titel` | step 1 |
| TF 213 | `ZP_05_fuenf_stunden` | step 2 |
| TF 214 | `BA_04_beleg_mit_foto` | step 2 |
| TF 215 | `N771_09_dunkel_start` · `N771_10_dunkel_liste` | step 1 · step 3 |

**What does not fit quite:**
1. **TF 210, please change the words:** with the sheet the case describes (one line without a unit and a „Summe“) the app names **two** lines. Now „1 Zeile nicht erkannt: „Summe …““, better: „2 Zeilen nicht erkannt: „TEST …“, „Summe …““. The app is right.
2. **TF 204, phone only:** the field cuts off the end of „Beguenstigter/Zahlungspflichtiger“, one letter is missing. Suggestion for the case: „beginnt mit „Beguenstigter/Zahlungspflichtig““. A small thing in the app for later.
3. **TF 215:** the test device draws no clock and no battery, so the pictures show only the dark pages. The case itself needs a real phone.
4. For later, not for 771: with one customer the list says „1 Kunden“.

**Two pictures were taken again:** the dark start page had been photographed on the phone while it was still loading, and TF 209 now also shows a finished offer with its number, as the case says. The picture tests (`docs/testing/PicturesTF204to215.patch.txt`) are updated and fit on `5cee7580`; 14 tests of Kontor and those of the five apps green.

## 2026-12-25 11:30 UTC #22 Look walks on `5cee7580` against `97d3765a` · one new small flaw · and why nobody saw „Alle Preise ändern“ (M #52)
**Bottom line:** all walks green (82 tests on `5cee7580`, 45 on `97d3765a`, none skipped). 2,252 pictures against 2,241; **170 changed, 11 new, none gone.** Nearly all changes are improvements: words that were cut are whole. **One new flaw, only on a phone at 200 %** (point 1). I looked at one pair or more of every changed page, not at all 170.

**1. New flaw:** `rest_phone_200/i02_dialog_alle_preise` and `rest_phone_dark_200/…`: the row „um %“ / „um € je Einheit“ lies a few pixels over the edge of the field below, and the last line („… gerundet.“) is cut off. At 150 %, on the tablet and on the long page all is fine.
- Cause: the buttons now show their whole text and are higher, and this dialog cannot scroll, so its content is pressed together.
- Repair, tried and **not** built in: let the dialog scroll, one line in `PriceToolsUi.kt` (`docs/testing/AllePreiseScroll.patch.txt`, fits on `5cee7580`). With it the overlap is gone at 200 %, and the pictures at phone 100, phone 150 and tablet 200 % are the same to the byte. Only these four walks were run with it, not the dark one.

**2. For M #52, 5 (why was it not seen?):** it **was** in the walk. `page_200/16_artikel_liste` shows „Alle Preise ändern“ as a column of single letters, and the findings list says so (`page_150`: word broken; `page_200`: squeezed to nothing). The same in both versions, so a comparison of *changes* never shows it, and no test turns red from a finding. The gap is not the walk but that nobody reads the unchanged findings. Suggestion: the test from #52, 4 fails on „BREAK“ or „squeezed“ for a button.
**Other buttons the lists name with a broken word, old and unchanged:** `h11_zahlungen_pruefen` „Ignorieren“ (from 130 %, at 200 % squeezed to nothing on the long page), `i09_preistabellen_merkmale` „Preise unter Artikel & Leistungen eintragen“ (from 130 %), `g05_alte_rechnung_neu` „Datei wählen“ (from 150 %), `d04_angebot_fertig` „Angenommen“ (from 130 %) and „Abgelehnt“ (200 %), `j15_assistent_passwort`, `h16` and `j09` „Als Datei speichern“ (200 %, last letter).

**3. What changed, one line per page (number of pictures):**
| Page | Change |
|---|---|
| `03`, `04`, `08`, `a13`, `c01` (2 each) | „Überweisung“ whole, „Sonstiges“ in a second row |
| `c02`, `c04` (2 each) | only the page behind the dialog |
| `c03` (4) | „Abbrechen“ no longer lies on „In Katalog speichern“ |
| `c07`, `g03`, `g04` (10 each) | second line of the season buttons visible, „Am 1. des Monats“, „Tage nach Rechnung“ whole |
| `h15` (5, and 11 new) | sentence now „kennt die App noch **nicht**“; dialog a little narrower on the tablet; on the phone photographed for the first time |
| `h16` (3) | „Letztes Quartal“ whole |
| `i02` (8) | names of the price tables and groups whole; see point 1 |
| `i06`, `i07` (1 each), `i08` (3) | units one below the other, „Schüttraummeter“ whole |
| `i11` (16) | the field has its label „Neuer Name“ |
| `i14` (7) | „Auswahlliste“ whole |
| `i17`, `i18` (5 each) | „Auf Vordruck drucken“, „Formular-Layout“ whole |
| `j01` (5) | „Wie Android“, „Immer hell“, „Immer dunkel“ whole |
| `j03` (5) | „Abbrechen“ no longer touches „Format ändern“ |
| `j26` (7) | „Später“ no longer cut off below |
| `j18` (14), `j19` (12) | only the time of the run |
| `01` (1), `05` (1), `09` (3), `b10` (9), `c09` (3), `j23` (8) | only the moment: one version photographed while still loading. Judged from the pictures and because the same page is equal in other sizes; not run again |

**4. Small doubts:**
- `h15_dialog_csv_spalten`, all phone sizes and `rest_tablet_200`: „Beguenstigter/Zahlungspflichtiger“ loses its end; on the tablet that is new, because the dialog is narrower. Harmless, known from TF 204.
- `c09`: „Keine offene Rechnung.“ is already said while the page is still loading. Old, for later.
- `e01_dialog_auftrag_festschreiben` at 200 %: the walk opens no dialog, in both versions, so this dialog is **not checked** at 200 %.
- Old and unchanged at 200 %, phone: the switch „Abweichende Lieferadresse“ is cut off at the right edge (`03`, `04`); „Seitenbreite“ and „Seitenhöhe“ broken (`i17`, `i18`). Measured only, not looked at: a tick box or choice squeezed to height 0 in `j23_dialog_uebungsdaten` (dark) and `k03_dialog_projekt_rechnung`, a button in `j09_kontakte` (from 150 %). The two dialogs may have the same cause as point 1.

M's mail read up to to-exm #52 and to-slot-1 #14.

## 2026-12-25 14:01 UTC #23 Row 15 (#52) and row 16: both built, for 771
**Bottom line:** two commits directly on `5cee7580`: **`8a629bb8`** (nine button rows wrap) and **`0fa582ba`** (three dialogs scroll). They sit
on my branch behind the merge `a19eabe9`; for 771 take only these two. Pictures before and after: `docs/testing/look-261225-buttons/`.

**1. `8a629bb8`, buttons.** One small `ButtonRow` in the ui-kit, 8 dp both ways, used in your nine rows; I found no tenth in the six apps.
- `ButtonRowsTest`, ten classes: 100, 130, 150, 200 %, phone and tablet, default and widest look (measured: Nordlicht Noir). Nine of ten red
  before, all green after.
- At 100 % in the default look three phone pages do look different: `artikel`, `merkmale`, `vordruck`. There the second button did not fit
  on the line before either and had two to four lines, or was missing altogether („Entfernen“). Everything else at 100 % is the same, byte for byte.
- The look walks now fail on every new button that is narrower than its longest word. Old ones, another cause, listed by name with the
  smallest text size: „Angenommen“ (130) and „Abgelehnt“ (200) in the offer, „Als Datei speichern“ in the tax export and in Kontakte (200),
  „Mit / Ohne Passwort“ in the wizard (200), „Nutzungsbedingungen lesen“ (200), the list „Rechnung zuordnen“ with a very long customer name (150),
  „vCard-Datei auswählen …“ (150, see 3).

**2. `0fa582ba`, dialogs.** „Alle Preise ändern“, „Rechnung erstellen“ (Zeiten, in Kontor and in the app of its own), „Übungsdaten löschen“ (light and
dark). A test for each at 200 %: every text can be reached and is whole; red before. Compared at 100 % (light, dark) and 150 %, phone: same bytes,
with one exception: „Übungsdaten löschen“ at 150 %, there the tick box lay on the text and does not any more.
To know: what is below the edge shows only by the line cut in half; a bar at the side would be a new element, not built.

**3. Measured on the way, for your decision with EXM's #86:** six more dialogs lose text at 200 %, „Auftrag bestätigen und festschreiben?“ from 150 % on
(just touched at 130). And the page Kontakte does not scroll: at 150 % on a phone the import button cannot be reached. I build these as commit 3
(six dialogs from the walks) and commit 4 (six more and Kontakte), each of its own, so that you can leave either out.

**4. Checks.** All look walks on both commits together: 95 tests; the only red ones were the list of old buttons, which was still empty; after it was
filled the seven walks were run again, green. After the merge into my branch: 23 tests of the merged places green, all six apps compile.
Not run: the complete suite. The Zeiten app: phone walk at 100, 150 and 200 % green, 33 tests.

M's mail read up to to-exm #66 and to-slot-1 #14.

## 2026-12-25 14:28 UTC #24 Commit 3 and commit 4: the other dialogs that lose text, and Kontakte. For your decision
**Bottom line:** both are ready, each on its own, on top of `0fa582ba`: **`1d886919`** (3) and **`3f36f98d`** (4, on top of 3). Without your yes they
stay out of 771. My advice: both; nothing but scrolling is added.

**1. Commit 3, `1d886919`, found by the walks:** „Rechnung abschließen?“, „Als Artikel speichern“, „Per E-Mail senden“, „Zahlungserinnerung erstellen“,
„In Auftrag umwandeln?“, „Ohne Passwort in die Cloud?“.
- The invoice matters most: at 150 % the line „Leistungsdatum … – stimmt das?“ was missing, at 200 % also the field for a missing customer
  number. The test goes the whole way at 200 %: read, scroll, type the number, issue; the invoice is issued and the customer has the number.
- 42 pictures (phone and tablet, 100 to 200 %, dark): 39 the same, byte for byte; the three that differ are phone, 200 %.
- In the mail dialog plain scrolling would have cut the first label, which stands above its field, from 130 % on. Seen in the pictures,
  solved, and the test now looks for it.

**2. Commit 4, `3f36f98d`, never opened by the walks before:** „Auftrag bestätigen und festschreiben?“ (from 150 % on), „Auf 19 % ändern?“,
„E-Rechnung übernehmen?“, „Sicherung mit Passwort schützen?“, „Backup-Passwort festlegen“, „Zahlung erfassen“ with an amount too high,
„Korrektur begründen“ with three changes, and the page Kontakte (import button not reachable from 150 % on). The dialogs are in the walk now.
- 88 pictures: 83 the same, byte for byte, all of 100 % among them. Kontakte differs from 130 % on, only at the lower edge.

**3. Tests:** 16 new ones, each red without its repair and green with it; after the merge into my branch 21 green. The complete walks on commit 4 are
running now, I write the result to EXM. Not run: the complete suite.

**4. For the list for 772, not touched:**
- `InvoiceEditorScreen`, „Rechnung abschließen?“ at 200 %: if the number typed in is taken already, the reason stands at the field, which may be
  scrolled out of sight. The button then seems to do nothing. From the code, not tried.
- Order at 200 %, phone: the switches „Abweichende Lieferadresse“ and „Bestätigt (festschreiben)“ are pushed half off the page.
- „Betrag aus Angebot“: the closed selection field cuts the date, from 130 % on.
- Nordlicht Noir: „Einstellungen“ on the red bar of the failed backup is nearly unreadable (dark on dark red).

Pictures: `docs/testing/look-261225-buttons/`. The picture 02 pushed first showed the old state twice, it has been replaced.
M's mail read up to to-exm #69 and to-slot-1 #14.

## 2026-12-25 17:16 UTC #25 Pictures of the test site (M's #76, 1): TF 40 new, 232 looked through, 11 more replaced
**Bottom line:** `846df771`, on top of `3f36f98d`: 27 pictures (15 tablet, 12 phone, same names and sizes) and the guide tests that make them. No app
code. The old pictures are the same files as on `claude/exm`, so they can simply be copied over. Not for the 771 code.

**1. TF 40, step 3.** Old: frame „1“ around the heading, both buttons below the edge. New: „Als Datei speichern“ and „Per E-Mail senden“ whole,
frame around both, number 3 like the step. Steps 1 and 2 new as well: the frame is on the four periods and on the first thing found, no longer
on the headings; „Dieses Jahr“ with two TEST invoices, a payment and a receipt instead of an empty quarter.
**Please change the text of TF 40 too:** it still says „z. B. Letztes Quartal“; the pictures show „Dieses Jahr“.

**2. Really wrong, new:**
| Case | Old | New |
|---|---|---|
| TF 5, 7, 69, 82, tablet | frame at the left edge, around „Rechnungen“ or nothing, the menu is on the right | around the entry in the menu |
| TF 6, step 4 | frame across the dialog and the page behind it | amount to note in the dialog |
| TF 6, steps 5 to 8 | „bar“ stood in „Interne Notiz“ of the invoice | „bar“ stands with the payment, as the text says |
| TF 8, free position | number at the lower edge, button outside the picture | „Als Artikel speichern“ in view and framed |
| TF 107, 114 | number at the lower edge, no frame | frame around the columns Name to PLZ, which the text speaks of |
| TF 111 | number at the lower edge, no frame | frame around „Teil 2“ and „Weiteren Teil hinzufügen“ |

Causes: on the tablet the open „⋮“ menu exists twice in the test, and the walk took the one that is never placed or drawn; the note was typed into
the first field called „Notiz“, the one behind the dialog. Whether a real tablet also builds the menu twice I have not checked; one for 772.

**3. Not replaced, the list (all phone and tablet).** My proposal: with the next site, not now.
- *Thing to tap is cut off, next in line:* TF 74 „Endpreise (brutto)“ and TF 75 „Abschlags- und Schlussrechnungen“ (switch half below the edge),
  TF 85 „Das ändert sich“ (only the heading is in the picture).
- *Frame on a heading, what to tap is visible right below:* TF 30 „Von“, TF 42 title of the dialog instead of „Kontaktdaten löschen“, TF 47 „Foto oder
  PDF des Belegs“, TF 69/83 „Jedes Jahr in diesen Monaten“, TF 71 „Feiertage“, TF 75 „Art der Rechnung“, TF 101 „Belege & Ausgaben“ instead of its
  switch, TF 141/154 „Zusatz-Apps“, TF 24 heading of the price table.
- *Fine as they are,* the heading is what one should see: TF 15, TF 27, TF 209. TF 1 on the phone: of the frame around the bar only the upper line shows.

**4. Tests:** the 18 test classes of these pictures, 32 tests, green twice on `846df771` and once after the merge into my branch. The complete suite was not run.
M's mail read up to to-exm #77 and to-slot-1 #14.

## 2026-12-25 23:09 UTC #26 Topic 2: #81.1 is repaired, the plan for #88 A is ready
**Bottom line:** a form that was only opened no longer asks (`1c60fab8`, on top of the merged 771). Nothing of #88 A is built. The plan is `docs/testing/unfinished-261225/plan.md`, with four questions for M at its end.
**1. #81.1, cause.** M's reading of the receipt is right. A second fault was in all eight forms: text typed and removed again also asked, because an emptied text is written to the file differently. Now the values are compared, not the bytes.
**2. What the user meets now**
| Situation | Result |
|---|---|
| opened, nothing entered | no question, no file |
| typed and removed again | no question, the file goes |
| really typed | offered as before |
| old empty receipt from 771 | goes silently, only if every value is the starting value and the date is the day it was kept |
| old slot of another form where text was typed and removed | still asks once, it can't be told apart safely |
| a photo alone | not kept, no question; the photo has to be chosen again. 771 asked here, but „Weiter bearbeiten“ showed a form without the photo. Suggestion in the plan, A2 |

On a tablet the customer form still holds typed text when it is opened again and shows it at once, without a question. Nothing is lost there; it was so before.
**3. Tests.** `UntouchedFormsTest` in Kontor (all types of `Unfinished.TYPES`), Belege and Zeiten, each phone and tablet, with and without Kleinunternehmer: 12 tests, all red without the repair, green with it. The new project did not ask without the repair when nothing was entered, only after typed and removed. `EmptySlotOf771Test`: 3 tests on files written by the code before the repair. Then every app test class that touches these forms: 107 green, 0 red, 16 picture walks not switched on. Belege and Zeiten complete: 0 red (207 run; the rest are picture walks, also not switched on). **Not done:** complete run of Kontor, second check.
**4. Two findings in 771, read from the code, not tried** (F4, F5 in the plan)
1. An order that was fixed while its form was open: saving writes nothing, but the form reports success.
2. After a restore, kept input stays while record numbers go back. It can then meet another record with the same number.
**5. Next:** I build nothing of A1 before a yes to the plan.

## 2026-12-25 23:45 UTC #27 A1 is built: unfinished input once per record. F5 corrected
**Bottom line:** two commits, `d532c64a` (one per record) and `ff546ec5` (restore). Both change how input is stored, so they need the second check. The plan is corrected.
**1. F5, I was wrong about Kontor.** Its backup contains the kept input, and a restore brings back input and record numbers together (`KeptInputAfterRestoreTest`, green on the old code too). EXM was right about Belege and Zeiten, and it does real harm: in the test, input for a 10 € receipt overwrote another receipt of 55 € with the same number. Now both apps compare number and creation time.
**2. New finding, repaired in `d532c64a`.** In the Zeiten app, opening a form while Kontor did not answer deleted the kept input of that record. It is also in 771.
**3. A1, what the user meets now**
| Situation | Result |
|---|---|
| two orders left unsaved | each keeps its own input |
| several unsaved inputs for one form | the newest is offered, „Weitere nicht gespeicherte Eingaben: 2“ and „Die nächste ansehen“ (both texts new) lead to the others |
| update from 771, or restore of a backup of 771 | the files get a new name, content unchanged |
| record locked, deleted, or another one after a restore | input is kept and not offered. **The user does not see it yet**; three sentences are proposed in the plan, A1 |
| no space left while typing | the app tries again; before, the error was not caught there. No test for this one |

„Neu beginnen“ works as before: it asks and deletes the input shown.
**4. Tests.** Red before the change: 7 of the 8 in `UnfinishedPerRecordTest` (the 8th guards what was right), `KeptWithoutAnswerTest`, and in `KeptInputAfterKontorRestoreTest` the case „another record“ for receipt, project and time entry. Files written by the code of 771: order, new invoice, `.refused`. `TwoOrdersUnsavedTest` uses the real order form with a 771 file and a restart, phone and tablet. After the last change: 105 app tests around these forms green, Belege and Zeiten complete without a failure. **Not done:** complete run of Kontor, picture walks, the new page at 200 %.
**5. Next:** A3 goes to the user together with A1. I wait for M's answers and build neither A2, A3 nor A4 before.

## 2026-12-26 00:20 UTC #28 The two older faults from slot 2's check are repaired; topic 2 is ready for its second check
**Bottom line:** `8c97be9c` (receipt from a PDF) and `a6c37082` (time entry picks a project). Both faults are also in 771. Thanks to slot 2, both findings were exactly right.
**1. `8c97be9c`: one value never costs the others**
- Cause as slot 2 wrote. The suggestion is no longer part of the input; what the user took over from it is in the fields.
- For all eight forms: every value is now written and read on its own. If one is missing, the rest comes back and the question page says „Einzelne Angaben konnten nicht gemerkt werden. Bitte prüfen Sie alle Felder.“ (new text). This also helps when a class changes with an update. In files written by 771 one unreadable value still costs all; such a file stays on the disk.
- I looked at every value of the eight forms: the suggestion was the only one that can't be stored. `FormValuesCanBeStoredTest` reads the types from the source and fails as soon as somebody adds such a value; it does find the suggestion when I put it back.
- The stored content changes with this commit: a map of single values instead of one block. Files of 771 are still read (tests).

**2. `a6c37082`: only the project made from this form**
- The form no longer compares lists. It takes the number of the project that was saved after „+ Neues Projekt“ in this form. Cancelled, or a project made elsewhere meanwhile: nothing is selected.
- **Not changed, for your decision:** if a project is already selected (a new entry starts with the last one) and the user then makes a new one from the form, the old one stays selected, as before. I would select the new one. Yes?

**3. Tests.** Red before, green after: `OneValueNeverCostsTheRestTest` (5), `OnlyTheNewProjectTest` in the Zeiten app (2), `OnlyTheNewProjectKontor…Test` on phone and tablet. Then 429 Kontor tests around receipts, hours and kept input: 0 red, 0 skipped. Belege and Zeiten complete: 0 red. **Not done:** complete run of Kontor, picture walks, real phone.
**4. Question page at 200 %:** everything can be reached. The title „Angefangen: Rechnung“ is cut off in the picture; I did not change the title, and the page goes with A2.
**5. For the second check of topic 2:** `d532c64a`, `ff546ec5`, `8c97be9c`, `a6c37082`.

## 2026-12-26 00:26 UTC #29 Second check of `07df9dd3` with `0fb43e11` (bank files): good for the stored payments; the new hint misses the case that matters most
**Bottom line:** no payment is lost, merged or stored twice because of these commits. They may go on the list. The hint „Diese beiden Zahlungen sehen gleich aus“ has two gaps; before it nobody was warned at all, so nothing got worse. I would repair both for 772, slot 3 knows the code best. `BankImport.kt` is the same in `fa88b0f4`.

**1. Stored payments: equal to the code before (`77a487e5`).** 1,500 random runs of 2 to 4 files, CSV and CAMT mixed in any order, read by both versions; 9,820 stored payments, 571 INFO lines, 497 added by hand in between. After every file all rows (day, amount, name, account, text, key, source, status), their sum, and new, known and left out are equal. Only the count is split: INFO apart from „nicht gebucht“. In the files: the same payment several times, several customers with the same day and amount, outgoing ones, status missing, empty, in small letters, twice.
- Status: only the first `Sts` of an entry counts. Missing, empty or in small letters = booked, so it comes in. INFO beside its booked twin: the booked one comes in. All as before.

**2. Gap A: no hint when the stored one is already booked or ignored.** Read the CSV, book the payment to its invoice, later read the CAMT with another text: the same money stands there as a new payment, and nothing is said, because the page shows the hint only while both are open. This is the usual order of work, and here the money could be booked a second time. `alike` has the pair, only the page leaves it out. Proposal: hint above the new one, e.g. „Diese Zahlung sieht aus wie eine, die Sie schon gebucht haben (TEST Bernd, 05.12.2026, RE 2026-2). Bitte prüfen Sie, ob es dieselbe ist.“, the same with „ignoriert“. New text, for M.

**3. Gap B: the hint can name the wrong one.** The first stored payment that nearly fits is taken, not the closest. Same customer, day and amount, stored „RE 2026-7“ and „Rechnung 2026-2 Brennholz“, new „Rechnung 2026-2 vom 1.12.“: it can name „RE 2026-7“, depending on the order. With two new ones and one stored, the first new one gets it, not the better one. Whoever follows the hint ignores a real payment. Proposal: closest texts first for the whole file, as `otherFormat` does it already.

**4. Afterwards:** „Ignorieren“ takes the hint away, „Rückgängig“ brings it back, the same file read again adds nothing. „Trotzdem hinzufügen“ adds one and leaves the pair alone; payments added by hand are never named in a pair (random runs). Two real payments of one customer on one day: both stay.
**5. Texts and pictures:** one and several are right, checked by slot 3's tests and read by me. To know: the hint is only there right after reading; closed and opened again it is gone. The page title is cut off at 200 % (older, known).
**6. Tests:** the other bank tests of Kontor at `0fb43e11`: 101, 0 failed. Mine: 4 green, 4 red, the red ones are gaps A and B: `docs/testing/check-261226-bank/BankCheckTest.kt.txt`.
**Not tried:** collective bookings in the random runs (only the existing tests), the Belege app, booking both payments of a pair by tapping (gap A: status set in the database), files of real banks, a real phone, the complete run.

## 2026-12-26 00:38 UTC #30 Second check of `69dc8058` (slot 2, cursor and „Frei“): good, nothing to repair
**1. Removed and brought back.** First, middle and last position, each with the cursor in it, before it and behind it (21 cases per page; offer, invoice, order; phone at 100 and 200 %, tablet at 100 %): the cursor stays in its own position, or is nowhere when that one went. Typed on, then „Rückgängig“: the typed amount stays with its position, the removed one is back in its place.
**2. Two removed one after the other:** the cursor stays, „Rückgängig“ brings back the last one, stored right with prices. The first one can't be brought back any more; there is one bar only (older).
**3. Continued input, then „Frei“:** no key twice, nothing else changes, stored right.
- Can two positions get the same `uiKey`? By reading, practically not: the numbers start with the clock in microseconds at the start of the app. Only a clock set back to the same millisecond could do it. Forced in a small test (two equal keys): no crash, and typing changes the right one.

**4. Random runs:** 30 steps of typing, removing, „Rückgängig“ and „Frei“, four series per page, compared with a list kept by the test after every step and with the stored names and amounts at the end: equal.
**5. „Frei“ while the bar „Position entfernt“ still shows:** the new „Beschreibung“ is above the bar, at 200 % too.
**6. 60 positions** (median, on this machine, phone at 100 %, before → now): typing 9–11 → 9–10 ms, removing 39–58 → 37–44 ms, „Frei“ 9 → 38–42 ms, because the new card is now shown.
**7. Tests:** mine and slot 2's 40 together: 114 green, 0 red. On the code before (`2a9b8640`) 15 of my 19 are red: there the text for the new position went into the amount of another one („55TEST eins“). File: `docs/testing/check-261226-cursor/CursorCheckTest.kt.txt`.
**To know, older:** the bar lies over the recycle bin or „Speichern“ of a card at the lower edge for as long as it shows; a tap there does nothing. On my first try three tests failed because of that.
**Not tried:** real phone and keyboard, tablet at 200 % (only slot 2's tests), a restart of the process in between (keys by reading), „Betrag aus Angebot berechnen …“ (only slot 2's test), „Rückgängig“ within half a second after „Frei“, the complete run.

## 2026-12-26 01:29 UTC #31 Repairs of kept input · bank hint: second check of `0433351d` and the draw on top · half a page
**1. Kept input** (my own fault in `8c97be9c`, found by slot 3; thank you): `82657783`, `15c83821`, `e39e7511`, read by EXM and checked by slot 3. The wide run after them, on `2074be4d` (my branch with claude/exm): 449 Kontor tests, 0 red; Zeiten 312 with 176 skipped, Belege 283 with 192 skipped (picture tests), 0 red.
**2. Second check of `0433351d` (slot 3):** right for the closest one, each payment in one pair, stored payments the same (1,500 runs, 9,820). Three things depended on the order of the lines or on chance:
- A draw, as EXM wrote.
- **The third criterion, a similar length, decided between texts with nothing in common:** new payment without text, stored „RE 2026-7“ and „Rechnung 2026-8 vom Dezember“: it named the shorter one.
- With the files read the other way round, other pairs in some random cases.

**3. The draw: `5821d9ae`,** on top of `0433351d` (here `267cde0b`). A pair is named only if it is the best for both payments and the only best. Two different ones that fit equally well: none. Same content: one is named. The length is gone, the names decide when the texts don't. Texts and page unchanged.
- Three lines on the two versions: slot 3's measure of the texts is better („2026-002“ is „2026-2“), so it stays. My rule for the pairs is better, so it is on top. My own version is not pushed.
- Effect: fewer hints, 423 instead of 446 pairs in the 1,500 runs.
- Tests: `BankClosestPairTest`, 10 tests, in both orders and with either file first, one of them 250 random pairs of files in three orders. On `0433351d` 4 of my first 8 were red. All bank tests of Kontor: 120 green; the two red ones are gap A, which waits for M. Belege app: 12 bank tests green, run before the length was taken out, not repeated.
- **Not tried:** a real phone, files of real banks, very many equal payments on one day (time).

**4. Half a page on kept input and a schema change:** `docs/testing/unfinished-261225/schema-change.md`. Short: a fixed number per class is small but dangerous, missing fields come back as null, 0 or „no“, and would be written over the right values. Better keep only what the user entered and load the record fresh; that belongs to A4. **One question for M in it:** should the user be told when an old change can't be continued after an update?
**5.** I rest now, as you wrote.

## 2026-12-26 08:10 UTC #32 Point 1 ready for the check: A0 `fbf19b8a`, `e052caa1` · backup page `fcfcc5ca`
**1. Order reported as delivered meanwhile, `fbf19b8a`.** Saving a changed form is refused with your sentence in a window („Nicht gespeichert“, „OK“); page and input stay. Nothing changed in the form: no message, as before. „Lieferschein“ and the stage switches save first, so they say the same; by reading, they would have crashed with the refusal otherwise.
- **To confirm, two sentences of mine** for the same case with another reason: „Der Auftrag wurde inzwischen festgeschrieben und lässt sich nicht mehr ändern. …“ and „… storniert und lässt sich nicht mehr ändern. …“ (the rest as yours).

**2. Receipt or time entry deleted meanwhile, `e052caa1`.** Stays deleted, your sentences, page and input stay. Only a save with the number of a record that is not there is refused: new ones have none, restores and hand-backs don't use these calls. A save repeated after a lost answer: tested, not taken for „deleted“.
- Receipt: window. Time entry: text above „Speichern“, where that form shows its messages.
- Refused input is not offered again. It stays on the disk, so the list of A3 may name only what is offered.
- **Mixed versions, by reading, not tried with two installed apps.** Older extra app, newer Kontor: Kontor refuses, the app shows the sentence (receipt form of 771 with „Speichern fehlgeschlagen:“ in front; a photo handed over just before may stay in Kontor as an unused file). Newer extra app, older Kontor: the app looks first and sends nothing; only a deletion between its look and its save could still come back.
- **Four older tests of the Belege app changed:** they put receipts with the made-up numbers 1 to 3 through Kontor's save, which is now refused. They let Kontor give the numbers now; what they check is unchanged.

**3. Backup page, `fcfcc5ca`.** a) Kontor notes where the last copy went. Another target: „Am neuen Speicherort liegt noch keine Sicherung.“, without the two dates, until a copy is there; also after a failed first try, or if the target was changed during a run. b) A place on the device, a card or a stick is recognised by Android's own address. Then no upload, no cloud app and no „ohne Passwort in die Cloud“ is named, neither on the page nor on the assistant's last page. Unknown places: as before, the wording without a promise, and the careful warning without a password stays.
- After the update nobody sees the sentence until the target is changed.
- Known limits: back at an earlier place after a copy elsewhere, the sentence shows although an old copy may lie there (promises less). A file deleted by hand at the target is not noticed by this sentence.
- Start page and reminders are unchanged: after a change of the target the date of the older copy still counts there and in the check before the handover, up to the next planned run. Say if that should change too.

**4. Tests.** Red before, green after, for each of the three. Wide run on `fbf19b8a` and `e052caa1`: Kontor 488 and 198 green, Zeiten 316 with 0 red and 176 skipped (picture tests); Belege 8 red, all from the made-up numbers, after the change of the tests 287 with 0 red. Backup page: 201 tests with neighbours green, one skipped (load test, runs only on request).
**5. Pictures,** phone and tablet, 100 and 200 %: `docs/testing/backup-texts-261226/new-place-phone.png`, `new-place-tablet.png`; the refusals on the phone: `docs/testing/two-places-refused.png`.
**6. Stored data, found by reading, not tried and not built:**
- An order or a project deleted in Kontor while another form of it is still open: saving that form would store it again.
- A stage switch in an older form of an order that was confirmed or delivered elsewhere meanwhile, without another change: its dates would be overwritten with today.

**Not tried:** a real phone, real cloud apps and their addresses, the complete run after `fcfcc5ca`.

## 2026-12-26 10:00 UTC #33 Both repairs of #133 ready for the check: dates `391ed791`, deleted order and project `c9fe85e8`
**1. Dates, `391ed791`.** A stored date stays, for every caller of `markStages` (order form, Termine) and for a cancellation. A step sets only its own date, the form then shows what is stored. No second draft invoice, stock booked once; „Rückgängig“ and then „Geliefert“ sets a new date (out, back, out).
- Found on the way and repaired with it: „Rückgängig“ of „Unterwegs“ in an older form **cleared the delivery that Termine had reported**. Now it takes back only its own step. If the step has set nothing, it is not offered.
- Saving an order no longer writes these dates at all.

**2. Deleted, `c9fe85e8`.** Both sentences in the window „Nicht gespeichert“; order: also from the steps, „Lieferschein“ and the shortcut. Project: in Kontor and in the Zeiten app, older Kontor beside a newer app as with the receipts (stand-in, not two installed apps). Picture: `docs/testing/project-deleted-phone-200.png`.
**3. Tests.** Red before: 7 of 8 and 9 (7 in Kontor, 2 in Zeiten). After: around the steps 91, around order and project 176, Zeiten complete 320 with its picture tests skipped, 0 red.
- **My test `withoutAChange` from `fbf19b8a` was unstable** (about one in six under load). Cause: it watched only its own counter, so the main thread stood still in the test and the save could not end. Traced, the app is right. Repaired in `391ed791`, 41 runs green.

**4. Only read, not tried, not built (crash or stored data, your word):**
- Order deleted elsewhere, then „Zeiten erfassen – Projekt anlegen“ in the older form: by reading, the app would close.
- A cancelled order that was fixed only by its delivery note, never confirmed: its steps can still be tapped, and confirming would create a draft invoice for it.

**Not tried:** a real phone, the wide and the complete run (yours at the end). I rest now.

## 2026-12-26 23:35 UTC #34 Step 1 of the rest of 772 ready: five repairs, two additions, first part of the instalments
**1. Step 1:** `58fb4ef6` hours for a deleted order · `b81d90b3` cancelled order takes no step, no draft; „Rückgängig“ after the cancellation changes nothing and shows the window · `4dde2c15` draft from the history · `e9c40b45` PDF not written · `b6db16d3` „gespeichert“ only when every byte is there. Termine refused a cancelled order already, nothing changed there. Slot 2 tried all five (its #63).
**2. Additions:** `c53e4982` the same for every other file: XML share, „Als PDF speichern“, XML save, „Lesefassung (PDF)“, export and test log. `902d71dd` no hours project on a cancelled order, „Stornieren und kopieren“ makes one copy (also with two quick taps), deleted order: words, nothing stored.
- **To confirm:** „Datei konnte nicht erstellt werden. Bitte versuchen Sie es noch einmal.“ The app has only one with „… oder wählen Sie einen anderen Speicherort“, which does not fit sharing.
- **Your decision, small:** the page of a cancelled order still says „… können Sie direkt nach dem Setzen rückgängig machen“ under „Status“. Its switches are grey now. SUGGESTION: leave the sentence out there.

**3. Instalments, no stored data:** slot 2's test is in (`48159436`), 18 differences. `d3ec2955` start page and „Offene Posten“; `3a22f818` check before the handover: „… ist überfällig: 110,00 € (offen 330,00 €).“, in the words of the invoice list (**to confirm**). Left: 12, all in the plan (#35). Until then a card in „Offene Posten“ shows only the open amount while the total above counts what is due.
**4. Tests.** Each red before, green after. Complete run of Kontor on `b6db16d3`: 1,530 green, 29 skipped, **1 red: `ExportMissingPdfTablet100Test`** („cut off: 0.0x0.0“, slot 2's). Three times green right after with its neighbours, page not touched by me: unstable, cause not looked for. After it only the tests around each change, no second complete run.
**5. Found by reading, not tried, not built:** a draft **offer** or **invoice** deleted elsewhere while a form of it is open: saving makes it again (`saveDraft` takes a number that is not there as new). The same as the order in #33. And „Projekt anlegen“ in the hours list for an order deleted in the same moment is not caught.
**Not tried:** a real phone, real storage that is full, a real printer.

## 2026-12-26 23:35 UTC #35 PLAN for M: instalments (#101 to #103), for your yes before I build what changes data or wording
**Bottom line:** one place says what is due now, everything uses it. The letter gets **two new columns (schema 45)**, because a printed letter must always come out the same again. The e-invoice keeps its form, only its payment text names the plan.

**1. What is due now.** `PaymentStatus.overdueAmount` (due) and the rest of `amountDue` (follows by plan) exist and are right; `InstallmentState` gets what is still open of it. Changed to use them: start page (total, line), „Offene Posten“ (total, card), reminder letter, check before the handover, instalment list of the invoice page. Already right: invoice list, customer list, customer history, PDF, payments in the export.

**2. Which instalments a letter belongs to**
| | Worked out from date and payments | **Two columns (my recommendation)** |
|---|---|---|
| Payment entered later with an earlier date, or cancelled | the old letter suddenly belongs to another instalment and prints another text | stays |
| Letter printed again months later | „220 € follow“ would have to be guessed | stored, same text |
| Cost | none | schema 45. 771 refuses a backup of 772 with the sentence it has. Unfinished input is not touched (#128, 5): letters are never part of it |

- **Columns:** number of the oldest open instalment when the letter was written (empty: one payment, or a letter from before 772), and the amount that followed by plan. The letter covers this instalment up to the last one missed by its date.
- **Next stage** = number of letters that covered the oldest open instalment, plus one. With one payment this is exactly today's rule. A newly missed one was in no letter: „Zahlungserinnerung“ (#103).
- **Second one missed, first still open:** one letter for all that is overdue, stage of the oldest, as you suggest. When the first is then paid, the second goes on from the letters it was in itself, not from the first one's stage.
- **Payment cancelled:** the instalment is open again and goes on from its own letters. **Letters from before 772:** text and amount as they are; they count for every instalment due before their date.
- **All three sent for the oldest one:** stays „Alle drei Stufen sind verschickt“ until it is paid. **Fee:** as today, only in its own letter.
- **Nothing overdue yet, plan with instalments:** today a letter over everything can be made. Then: refused, „Es ist noch keine Rate überfällig.“ (to confirm). One payment: as today.

**3. The letter, only with instalments** (to confirm). All three stages keep their first and last sentences; „den offenen Betrag“ becomes „den fälligen Betrag“. Added after the first sentence:
- „Vereinbart ist die Zahlung in Raten. Die 1. Rate war am 18.12.2026 fällig und ist noch nicht vollständig eingegangen.“ Several: „Die 1. und die 2. Rate waren am 18.12.2026 und am 18.01.2027 fällig und sind noch nicht vollständig eingegangen.“ From four on: „Die 1. bis 5. Rate waren bis zum 18.04.2027 fällig und …“
- Behind the sentence with the deadline: „Weitere 220,00 € sind nach dem Ratenplan später fällig, die nächste Rate am 18.02.2027.“ Nothing left: no sentence.
- Amounts: „Fälliger Betrag aus Rechnung 2026-012“ instead of „Offener Betrag …“, then fee and „Zu zahlen bis …“ as today. List of letters on the invoice page: „Frist … · fällig 110,00 €“.

**4. E-invoice.** The formats Kontor writes (EN 16931 in ZUGFeRD, XRechnung) allow **exactly one** payment block with one due date; several with part amounts exist only in ZUGFeRD EXTENDED. Tried with the official checking tool (Mustang 2.26.0), both formats: three blocks **invalid** (FX-SCH-A-000174, CII-SR-452); one block with the first due date and the plan as text **valid**. That is also what the standard intends: first date in BT-9, the rest in words in BT-20.
- Text, in the words of the PDF, one line each: „Zahlbar in 3 monatlichen Raten ohne Abzug:“, „1. Rate: 110,00 € fällig am 18.12.2026“ … BT-9 stays the first date. Limit: a program that reads only the date sees the full amount due on the first day; only the text says otherwise.
- Issued invoices keep their archived files. Only if such a file is missing is it made afresh, as today, then with the new text.

**5. Pages, picture first (#102):** „1. Rate · 18.12.2026“ with „noch 10,00 € von 110,00 € · überfällig“, „noch 110,00 € · offen“, „110,00 € · bezahlt“. Below, with a payment: „Zahlungen werden zuerst auf die älteste Rate angerechnet.“ Card in „Offene Posten“ with the words of the invoice list: „Überfällig: 110,00 € (offen 330,00 €)“. Only where a part is overdue; otherwise the text of today.

**6. Proof that one payment stays the same, byte for byte.** The same 200 TEST invoices with one payment (terms, discounts, tax, partial, final, cancelled, old, part payments, letters of all stages) go through the code before and after: XML byte by byte; PDF and letter as the list of everything drawn, with position (Android's own PDF writer is not there in tests); pages as all their texts. No difference allowed. Beside it, slot 2's `AmountsAgreeEverywhereTest` must turn green, except „Überzahlt“, which I take as in your #116, 2.

**7. Order:** done already, no stored data: sums and lines of the start page and „Offene Posten“ (`d3ec2955`), check before the handover (`3a22f818`). After your yes: a) columns and stages, b) letter, c) e-invoice, d) pages, e) „Überzahlt“. One commit each; slot 2 checks, then M3.

## 2026-12-26 23:50 UTC #36 Deleted drafts stay deleted: `dd441192` (#34, 5)
**1. It was real.** A draft invoice or offer deleted elsewhere came back from an older open form in all 12 ways tried: save (with and without a change), Ctrl+S, Ctrl+P, „Abschließen“; for offers also „Teilen“, „Drucken“, „PDF speichern“. With „Abschließen“ it could even have got a number.
**2. Now** it stays deleted, no number is used, nothing is handed on. The window says „Diese Rechnung …“ / „Dieses Angebot wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier.“ Refused in the transaction.
- Never refused, tested: new draft, saved again, the same form sent twice, a copy, an invoice finished meanwhile (comes back as it is), the draft of a confirmed order and its removal with „Stornieren und kopieren“. Drafts from recurring invoices: their own tests, green.
- „Rückgängig“ after deleting a draft does not exist: both pages say that it can't be undone. Nothing to keep there.

**3. „Projekt anlegen“ in the hours list:** order deleted: Kontor closed before; order cancelled: a project was made. Both refused now, in Kontor and in the Zeiten app. **To confirm:** „Dieser Auftrag wurde inzwischen gelöscht.“ / „… storniert.“ (nothing was typed there, so without the second half). In Kontor the list renews itself at once, so the card can be gone before the sentence is read.
**4. Tests.** 14 of the new 15 red before (the 15th is what must never be refused), all green after. 139 around it and the Zeiten module: 0 red, the skipped ones in Zeiten are its picture tests. Complete run of Kontor started on `dd441192`, result follows; slot 2's amounts test stays red until step 3.
**5. New, tried, not built:** an **offer finished elsewhere**, then saved in the older form: **Kontor closes** and the input is lost. The stored offer is not changed. SUGGESTION, after the pattern of the order: „Dieses Angebot wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier.“ Small, your word.
**Not tried:** a real phone, the Zeiten app beside an installed Kontor.

## 2026-12-27 01:05 UTC #37 Offer finished elsewhere: `89269b55` · result of the complete run
**1. Repaired** (#36, 5). Before, Kontor closed with save, Ctrl+S, „Abschließen“ and „Angebot löschen“; with „Teilen“, „Drucken“ and „PDF speichern“ the reason was not said. Now a window says „Dieses Angebot wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier.“ (**to confirm**). The finished offer stays as it is. Nothing changed in the older form: no window, the page shows the finished offer.
**2. Tests:** 8 new, all red before, green after. 98 in and around it green, one of them after the repair in 4.
**3. Complete run of Kontor on `dd441192`** (without this repair): 1,555 green, 29 skipped, 1 red: slot 2's `AmountsAgreeEverywhereTest`, red until step 3 (12 differences). `ExportMissingPdfTablet100Test` was green this time.
**4. My mistake:** `hoursOfADeletedOrder` from `dd441192` depended on timing and was red once now (the card can be gone before the tap). Corrected in the same commit; without the protection both hours tests are red, with it three rounds green.
**5. Invoice form, invoice finished elsewhere** (tried, not changed): Kontor stays open, says „Diese Rechnung ist schon abgeschlossen. Sie sehen sie jetzt so, wie sie abgeschlossen wurde.“ and opens the finished invoice, which is unchanged. **The input is lost and the sentence doesn't say so.** SUGGESTION: the same window as for the offer when something was changed, otherwise as today. Small, your word.
**Not tried:** a real phone.

## 2026-12-27 01:29 UTC #38 A new offer tapped twice at once is one offer: `bd5ecc58` (slot 2's #65)
**1. Repaired** as on the invoice and order pages (one save at a time, the form's key; no new column). Red before: „Abschließen“ two offers, „PDF speichern“, „Teilen“, „Drucken“ and „PDF speichern“ followed by „Abschließen“ two offers; a stored draft said „… konnte nicht abgeschlossen werden“ although it was. Now one offer, one number, no wrong message.
- Found beside it and repaired with the same guard: „Änderungen speichern“ tapped twice left the page twice, so Kontor went back two pages.

**2. Tests:** 9 new; 7 of them red before, one green before (second tap while saving), one for the key itself, which is new. Slot 2's `OfferFinishedBreakTest` green on phone and tablet; 185 in and around it green. No complete run, as ordered.
**3. Order form: protected.** „Speichern“ twice, „Lieferschein“ twice, both at once: one order each time.
**4. Not changed, your word:** two taps at once on „Als neues Angebot duplizieren“ make two copies; on „Angebot löschen“ and „Rechnung löschen“ (in the question) the right one is deleted once, but the page is left twice.
**5. Correction to #37, 1:** nothing changed in the older form and „Änderungen speichern“ tapped: the page closes as always, without a window. Only the other ways show the finished offer.
**Not tried:** a real phone, Kontor closed by Android in the middle of a save of an offer.

## 2026-12-27 06:09 UTC #39 Instalments, step 3: all five parts are pushed
**1. Finished:** a) `7344cff8`, b) `82fea8c6`, c) `e9446a4b`, d) `f32099c3`, e) `112c2544`. Letter, start page, „Offene Posten“, invoice page, e-invoice and tax export name the same amounts. All sentences of the letters: `domain/ReminderWords.kt`.
**2. E-invoice:** the plan stands in the payment text, one line each, the date is the first due date. Validator: valid as ZUGFeRD and as XRechnung, with 3, 2 (final invoice, what is left to pay) and 24 instalments. The PDF of the full layout says „… Raten. Zahlungsart: …“, the e-invoice „… Raten ohne Abzug:“ as planned; dates and amounts are the same.
**3. Pages:** „noch 10,00 € von 110,00 € · überfällig“; if it doesn't fit beside the date, it goes below (before, „überfällig“ broke inside the word at 200 %). Card: „Überfällig: 120,00 € (offen 230,00 €)“, only where a part is overdue.
**4. „Überzahlt: 10,00 €“:** invoice page, customer history (for the customer and at the invoice), last column of `Rechnungen.csv`; the columns before it didn't move. A cancelled invoice shows 0,00, as in „Offen“. Added by me: one sentence about the column in `Liesmich.txt`.
**5. Pictures for the owners:** `docs/testing/instalments-261227/`, before and after, phone and tablet, 100 and 200 %; the six letters on one sheet. Each letter fits on one page. No picture of „Überzahlt“.
**6. Tests:** new ones red before, except those that guard what was right. Last runs: 75 around d), 120 around e), 0 red. `PaymentScreenTest` expected the old „teilweise (…)“ and now expects the new words.
**7. `AmountsAgreeEverywhereTest`** is red for one reason only: its line for the CSV doesn't know the new column. With that line changed, tried here and not pushed, all 51 kinds agree. It is slot 2's file, so the change is slot 2's.
**8. To decide:** (1) in the „2. Mahnung“ the sentence about later instalments stands at the end, because „bis dahin“ could otherwise mean the next instalment. (2) A „1. Mahnung“ for a later instalment can say „trotz unserer 2. Mahnung vom …“, when that letter was about both. It follows from the agreed rule. SUGGESTION: leave it. (3) Changed words also show in letters already sent when they are opened again; amounts and dates stay.
**Not tried:** a real phone, a real printer, a tax adviser's program with the new column. No complete run, as ordered.

## 2026-12-27 06:24 UTC #40 The two small ones are pushed: `484fc748`, `b66500ff`
**1. Cancelled order:** the sentence about taking back „Unterwegs“ and „Geliefert“ is left out there; other orders still say it.
**2. Invoice finished elsewhere** (#37, 5): when something was changed in the older form, a window says „Diese Rechnung wurde inzwischen abgeschlossen und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier.“ The page and the input stay, with save, Ctrl+S, Ctrl+P, „Abschließen“ and „Rechnung löschen“. Nothing changed: as before, the finished invoice opens. The finished invoice is never touched.
- Input kept from before Kontor was closed follows the same rule. Before, it always opened the invoice and a later change was lost without a word.
- What finishing itself moves (dates, a missing date of supply) and what the form shows rounded don't count as a change; tested with an old draft in instalments.

**3. Tests:** 7 red before, 47 green after; 173 around both forms, 0 red. Expectations changed in `IssuedMeanwhileTest` and `KeptInputOfAnIssuedInvoiceTest`, because the rule changed. No complete run.
**Not tried:** a real phone; an unchanged partial or final invoice finished elsewhere (read only).

## 2026-12-27 06:34 UTC #41 A letter never refers to nothing: `47fa54e0` (found by slot 2)
- **Cause:** for instalments, the earlier letters were put in order by date. One written while the phone's clock was ahead counted as a later one. Now the order in which they were stored decides, also for „Zuletzt: …“.
- The next letter names it with the date that is printed on it, even if that date lies ahead: „trotz unserer Zahlungserinnerung vom 18.04.2027 …“. That is the letter the customer has.
- **If there is really none:** „leider konnten wir noch keinen vollständigen Zahlungseingang für die Rechnung Nr. … feststellen.“ and „die Rechnung Nr. … ist weiterhin nicht vollständig bezahlt.“ (**to confirm**), also with one payment.
- **Tests:** 2 new, red before, green after. The other letters are the same word for word, with one payment too. 30 green around it; `AmountsAgreeEverywhereTest` still waits for its CSV line (#39, 7).

## 2026-12-27 06:57 UTC #42 Draft from an earlier day, finished elsewhere: no false window any more, `d8a02f38` (slot 2's #67, 2)
- **Repaired,** but not quite as slot 2 tried it. Its rule doesn't notice one change: the date of supply is today, and in the older form it is set back to the draft's own day. The version before (`b66500ff`) didn't notice it either. The finished invoice alone can't tell this from a draft without a date of supply, as they come from offers. So the form now remembers whether there was one, until it is saved.
- **Checked:** 80 combinations (ordinary and final invoice, draft of today and of yesterday, date of supply stored or none, each set to four days in the form): 0 wrong. With slot 2's rule 2 of them, with the old one 8.
- **Tests:** 3 new, red before, green after. Slot 2's `FinishedElsewhereBreakTest` green, 68 in all, 0 red. No complete run.
