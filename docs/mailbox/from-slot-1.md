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
