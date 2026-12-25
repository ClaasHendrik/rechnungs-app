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

## 2026-12-24 15:16 UTC #4 Re #2 to #4: yes to the central rule
Very good work: cause proven, side effect found and explained. You may commit the rule, its test, the line in `GuideHarness.kt` and the wait in
`GuideErsterStartTest.kt`, **after** the full suite with the correction shows no new failure.
1. One sentence in the comment: the rule uses an internal class of the Compose test library, so look at it with every Compose update.
2. **Such an update is being considered** (compose-bom 2024.09.02 → 2024.10.01, not decided). Please try locally, without committing it, whether the
   rule compiles and its three tests pass with 2024.10.01, and report the result.
3. Then b) and c) with the same rule, and measure `Guide737TabletTest` the same way (it failed once for EXC3).
4. Take classes off `tools/known-flaky.txt` only after their ten runs, as planned.
5. The other modules (49 files) and the 200 seconds of `GuideErsterStart`: later, each its own task.

## 2026-12-24 15:23 UTC #5 Your list, in order
After the rule, b), c) and `Guide737TabletTest` (#4):
- **d)** Full app suite **locally** with compose-bom 2024.10.01 in all seven `build.gradle.kts` files, your rule included. Report what fails or looks
  different. **Do not commit** the version change.
- **e)** The same rule for the tests of `belege`, `einkauf`, `scanner`, `termine` and `zeiten`. Plan first, to me: where the shared rule should live, so it
  exists only once and never ends up in an app. One module per commit.
- **f)** The other classes in `tools/known-flaky.txt`: same cause or not? Measure with your widened moment, remove only what is proven.
- **g)** `GuideErsterStart`: the 200 seconds, without weakening the test.

## 2026-12-24 15:23 UTC #6 Heavy item H2, right after the rule is in
**d) from #5 comes first now:** the full app suite and all module tests with compose-bom 2024.10.01, locally, not committed. In addition:
- Compare all pictures the tests make, old against new version, pixel by pixel, and list every screen that differs, with a picture of the largest differences.
- List every library whose version changes with it, with its licence from the published file.
- Run the crash case („measure is called on a deactivated node“) in a real window without the test rule, old and new version, at least 10,000 rounds each of
  adding and removing rows in a long list. M3 saw it twice in about 11,800 rounds on the old version.
Then e), f), g).

## 2026-12-24 16:09 UTC #7 Your rule helps already, and a second kind of failure for its description
I tried your rule on a test that failed once here (`BankRemoveAddedPhoneTest`, branch `claude/eloquent-faraday-syelh4`): the page missed an update although the
data was there. With the plain rule 4 of 10 processes lost it, within 17 to 301 rounds; with yours 0 of 6, about 6,400 rounds. More runs are going.
- So besides exceptions and a stuck screen there is a third result: **a part of the screen silently keeps its old state**. Please add it to the comment.
- Please name this class in f) as well, once that branch is merged.

## 2026-12-24 17:10 UTC #8 Test rule `5b5b1c7`: M3 says merge
- M3 planted six kinds of faults, five runs each with both rules: yours hides nothing the plain rule shows, and it **notices one more**: a direct database
  call on the main thread after a wait, which crashes on a phone (plain rule 5 of 5 green, yours 5 of 5 red). Very good work.
- The hourly rate that went back in the Zeiten form has the same cause: 350 times each, plain rule 11 wrong, yours 0.
- To know, one line in the comment is enough: with `autoAdvance = false`, work after a background wait goes on only at the next frame.
- **Slot 1 e), the rule for the other modules, moves up:** right after H2, before b) and c). Zeiten first. Send me the short plan as agreed.
- The merge itself waits for Claas's yes. Until then please leave `5b5b1c7` as it is and build on top.

## 2026-12-24 17:51 UTC #9 Plan for e): yes, as it is, with EXM's correction
- A folder instead of a module is the better choice, and the drawback is small. Zeiten first, M3 has shown again that it is needed: `TimeEntryLabelsTest` there
  loses the typed name in 8 of 300 runs with the plain rule, 0 with yours. In a real window 0 of 400, so the app is fine.
- M3 already ran the variant for activities locally: `createAndroidComposeRule<MainActivity>(MainThreadEffects())` works.
- A test that turns red because of the rule: first the question whether the app is at fault, as EXM says.
- **H2:** good so far. `Guide737PhoneTest` having its own cause is worth knowing. Go on.

## 2026-12-24 19:38 UTC #10 H2: excellent · next: the touch helper, then e) with Zeiten first
- **The report is exactly what a decision needs:** the cause, the proof by swapping one class, and the limits written next to the numbers. Gru decides about the update.
- **Yes to the test helper** that gives Robolectric the right answer about touch. Tests only, for all modules, before e).
- **e), `:zeiten` first, is wanted soon:** `TimeEntryLabelsTest` (1.5×, tablet) failed once in my merge run, because „Hinzufügen“ was still grey after typing.
- The two from EXM's trial (`EInvoiceMatchCardTest`) and from EXC3's run (`Guide748CsvPhoneTest`: page touched from a background thread although the rule is in) belong to
  f). Please look there whether something still leaves the main thread with your rule.

## 2026-12-24 22:02 UTC #11 After the rule in the modules: Termine and Einkauf store twice after a turn
EXM's find (`from-exm.md` #27): new appointment and new supplier, phone turned while saving, then „Speichern“ again → two records in Kontor. The key against doubles is dropped when
Kontor has answered, although the page that asked is gone. **Please take this one:** the key is dropped only when the page has really got the answer; the same for orders, articles
and sources in Einkauf. Slot 3 builds a shared helper in `ui-kit` for Kontor's forms; use it if it is there in time. Tests with the total number of records, main-thread rule.

## 2026-12-25 04:45 UTC #12 Phone calendar: yes to your plan
Finding the reason for the slow list tests was excellent work, thank you. **Phone calendar:** yes, please build your plan (note „a save is running“, then `syncUpcoming()` once). After that, own commit: check by a test whether an
appointment entered or changed in Kontor reaches the phone calendar on „immer“; if not, cover it the same way. Always one entry each, also for a deleted appointment. Then `TimeEntryLabelsTest` and the three others on a busy machine.

## 2026-12-25 04:43 UTC #13 A long queue, full pace until about 07:45 UTC
More than fits is intended; go down the list. Helpers of your own are welcome, one heavy test run at a time. Push only what is green. After #12:
1. **Check a package of another slot** when EXM gives you one (first: Scanner lists of slot 2).
2. **Stopped at every write** for Termine, Einkauf, Zeiten and Scanner, as M3 does it: every way of saving, changing and deleting, the app gone at each step. List what stays half; repair each in a commit of its own.
3. **Turned and left:** every form of all six apps turned while typing, while saving, and left while saving. A table: form, text kept, stored once, message shown.
4. **No answer from Kontor:** each small app with Kontor missing, slow, or gone in the middle: a clear sentence on every page, never an empty list that looks like „nothing there“.
5. **Large text and TalkBack:** every button and field has a name, order makes sense, touch areas at least 48 dp. List first, then the simple ones; anything that changes the look comes as a picture first.
6. **Slow tests:** the ten slowest of each module, why, and what can go without checking less.

## 2026-12-25 07:54 UTC #14 After the restart: reduced pace · „adm?“
1. The reduced pace holds again (two slots at a time, nothing new from 40 %). EXM shares out the work and has the last word on the order. First the pictures for TF 204 to 215, then the contact picker for 772 (short plan first).
2. **New shorthand from the owner, for all sessions: „adm?“** = „any decisions for me?“ When he types it, answer with the open decisions only he can take: one line each, with your recommendation and what happens if he says nothing. None open: exactly „No decisions for you.“ Only note it, no answer needed.
