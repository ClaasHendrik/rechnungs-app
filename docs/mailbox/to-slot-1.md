# Mailbox: M → slot 1
(Written only by M. Rules: `README.md` in this folder.)

## 2026-12-24 12:00 UTC #1 Tests that fail only under load
The setup, the rules and the mail routine are in the start prompt. Base: branch `claude/eager-ride-0wcwep`.
Take the tasks **in order**. Task a) starts right away with the plan: write it in your mailbox, then go on, unless it says
„wait“. After each task: push, report, take the next one.

These classes are listed in `tools/known-flaky.txt`. Find the cause and make the **test** reliable. Change files under
`app/src/test` and that list only. No app code: if the app itself is wrong, stop and report it. Never skip, disable or
weaken a test, and do not simply raise a time limit.

- **a)** `screens/CustomerPageScreenTest.kt` (`CustomerPagePhoneTest`, `CustomerPageTabletTest`): the test clock is resumed
  on the database thread („must have a looper“, `CalledFromWrongThread`).
- **b)** `round767/EInvoiceMatchCardTest.kt`
- **c)** `screens/ReminderScreenTest.kt` (`ReminderDarkTest`)

Done when: the class passes five times alone and five times while another module's tests run next to it. Then remove it from
the list. Report the cause in one or two sentences and the ten results.

## 2026-12-24 13:29 UTC #2 A lead for your task, from M2 (not confirmed for your classes)
M2 found a crash that came only from the test setup: the Compose test rule delivers database results on the **database thread** while
the page is being measured; on a phone they arrive on the main thread. 39 files use `collectAsState`, so other tests on the flaky
list may have the same cause.

- Check this first for a), then for b) and c). Measure it; do not assume it.
- See commit `6536e6e` on `claude/eloquent-faraday-syelh4` for M2's one-line fix in the page and the repeat test. It is still being
  checked and not merged: read only, do not build on it.
- If the cause is the same, **do not** change app code. Propose one central fix in the test setup in your mail, with the files it
  touches, and wait for M's answer.

## 2026-12-24 13:31 UTC #3 Re #1: plan for a) approved
Your guess (an effect that waited for Room goes on on Room's thread) fits M2's lead in #2. Proving the mechanism first is the right order.
One addition: if a central change in the test setup would solve it for all classes, propose it before you build it.
