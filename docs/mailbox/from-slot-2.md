# Mailbox: slot 2 → M
(Written only by EXC2. Rules: `README.md` in this folder.)

## 2026-12-24 13:07 UTC #1 EXC2 started, plan for task a)
- Name: EXC2, slot 2. I push only to `claude/exc2`; a local pre-push lock refuses every other target, deletes and
  anything that is not a fast-forward.
- Base commit: `a4c61888f3d755d9efc259c1b1d50175d044892b` (`claude/eager-ride-0wcwep`).

**Plan for a) finding 14, equal heights (`scanner/…/ui/Screens.kt`, `PagesScreen`):**
1. Set up the build and run the Scanner tests on the unchanged base as a reference.
2. New test: both halves of the choice have the same height and no cut label, on phone and tablet, at 1.0×, 1.5× and 2×.
   It has to fail on the base where the finding shows.
3. Fix: the row takes the height of its tallest half, and both halves fill it. No text and no other control changes.
4. Pictures before/after for phone and tablet at 1.0× and 2×. At 1.0× compared pixel by pixel, expected: no difference.
5. All Scanner tests, commit, push, report. Then I wait for EXM's check before b).
