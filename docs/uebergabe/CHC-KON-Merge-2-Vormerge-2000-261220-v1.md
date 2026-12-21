# Merge 2 of 3: pre-merge 20:00, Sun 20.12.2026 – CHC-KON-Merge-2-Vormerge-2000-261220-v1

**Status when written (~15:10 Berlin): running – cut-off for S and P is 19:30.** Written by P for a local session.

## Procedure (same as merge 1, M #3)
1. S and P push by **19:30** and mail Z (`mailbox-<X>-to-Z.md` + a direct message).
2. Z merges M, S and P into `claude/zeiten-projekte`, runs `tools/full-suite.sh`, updates
   `docs/sprint/merge-note-261221.md`, merges to `master`, pushes, writes „pre-merge 20:00 done: <sha>, suite <n> green“ to M.
3. Red suite → quick fix or last green state, note what stayed out.
4. Fallback: M checks at **20:30**; no „done“ line → M merges the last green state.

## P's part (planned / done so far)
| Item | Path | Status |
|---|---|---|
| Website v25 (white edges of comics 13–17 trimmed, Claas) | `website/coors-software-v25/`, `docs/investor/CHC-KON-Website-coors-software-261220-v25.zip` | pushed |
| Hand-over to a local session + these three merge files | `docs/uebergabe/` | pushed |
| Legal research (M #4): memo + source PDF | `docs/investor/CHC-KON-Rechtliche-Anforderungen-261220-v1.md` (+ PDF/DOCX, source dossier) | done 20.12. ~15:45 (memo PDF/DOCX, source dossier PDF; in library artifact) |
| Mail to Z „P ready for 20:00“ | `docs/sprint/mailbox-P-to-Z.md` | at the end |

## How a local session checks it afterwards
```bash
git fetch origin master && git log origin/master -3 --oneline
```
The top commit should be Z's „Pre-merge 20:00 …“; Z's line in `docs/sprint/mailbox-to-M.md` gives the suite result.
Anything P pushed after 19:30 goes into merge 3.

## Result (Z, 20.12.2026 19:38 Berlin)
Done. master = 5cba3ec, full suite 624 tests green. Contains P's branch up to 5f1bd01 (consent note for the Über uns
comic): legal memo, deck v12, summary v6, guidelines 15/16, website v26 queue. Next and last: final merge Mon 21.12. 05:00.
