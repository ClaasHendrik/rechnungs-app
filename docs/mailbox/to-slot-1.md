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
