# Merge 3 of 3: final merge, Mon 21.12.2026 ~05:00 Berlin – CHC-KON-Merge-3-Final-0500-261221-v1

**Status when written (Sun ~15:10): planned.** Written by P for a local session.

## Decision and timing
- **Go given by Claas 19.12.:** Z merges to `master` on Monday around **05:00 Berlin** (scheduled), even if Claas is
  offline – **only if none of Claas's findings is still open**; otherwise the reason goes into the merge note.
- S and Z end **Mon 21.12. 06:00**. From Thursday M works through Claas's test results alone. P's access may also end.
- Z prepares on Sunday evening: all branches merged, full suite run. Same rules as merges 1 and 2.

## What goes in
Everything on M's, S's, Z's and P's branches after the 20:00 pre-merge. Reference document for the state of every app,
open work, schema history (current **43**), build/test commands and test cases:
`docs/sprint/merge-note-261221.md` (Z, kept current with every push) and S's parts in `docs/sprint/merge-note-S-parts.md`.

## P's part
- Anything finished after 19:30 (e.g. the rest of the legal research) – pushed to `claude/lucid-brahmagupta-q8xszx`, mail Z.
- After the talk with Jens (11:00, i.e. **after** this merge): changes go to a new branch or directly in the local session
  on top of `master`; no cloud merge is planned after this one.

## After the merge – local session
1. `git fetch origin && git checkout master && git pull`.
2. Read `CHC-KON-Uebergabe-P-an-lokale-Sitzung-261220-v1.md` (this folder) and `docs/sprint/merge-note-261221.md`.
3. Investor/website work continues from `docs/investor/` and `website/coors-software-v25/`.
4. If something from a cloud branch is missing on master: `git log origin/master..origin/<branch>` shows it.
