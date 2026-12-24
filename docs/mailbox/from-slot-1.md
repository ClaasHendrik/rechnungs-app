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
