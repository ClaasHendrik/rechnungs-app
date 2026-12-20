# Merge 1 of 3: pre-merge 15:00, Sun 20.12.2026 – CHC-KON-Merge-1-Vormerge-1500-261220-v1

**Status: done** (Z, 13:43 UTC = 14:43 Berlin). Written by P for a local session.

## Why
Claas (20.12., via M #3): access to the cloud sessions S, Z and P may end as early as Sunday evening, so two
pre-merges to `master` were added before the planned final merge on Monday 05:00.

## How (agreed procedure, M #3)
1. S and P push everything by **14:30** and mail Z.
2. Z merges S's, P's and M's branches into `claude/zeiten-projekte`, runs `tools/full-suite.sh`, then
   fast-forwards/merges to `master` and pushes; the merge note (`docs/sprint/merge-note-261221.md`) is updated in the same
   commit; one line to M in `docs/sprint/mailbox-to-M.md`.
3. Red suite → fix if quick, else merge the last green state and note what stayed out.
4. Fallback: M checks at 15:30; if no „done“ line from Z, M merges the last green state itself.

## Result
- `master` = **a371ecb** („Pre-merge 15:00: merge note and mailbox“) on top of 3934fbf (merge of P's branch into Z's).
- Before that, `master` was only the initial commit e57ede6, so this was a fast-forward – no conflicts possible.
- Full suite on 773ce89: **624 green** (two load timeouts passed when run alone). Only P's website v24 and docs came after
  the suite run (no app code).
- Apps in it: build **767** (Kontor 0.9.51) plus S's IBAN grouping (Scanner vc 10, Einkauf vc 7), customer search by further
  address and the duplicate hint – these three are **not** in the 767 APKs handed to Claas.

## P's part in it
- Pushed by 14:30: investor package for Jens (deck v10, summary v4, timeline v5, texts v6), fact base, guidelines,
  document plan, consistency check, website change list with Claas's decisions, competitor profiles, source dossiers,
  icon colour reserve, image brief round 1 + 2 with results, **website v24** (comics as delivered), decisions-log taken
  from Z as is.
- Mails: `mailbox-P-to-Z.md` #8–#10 plus direct messages to Z.

## Lessons
- `docs/decisions-log.md` is the only file that conflicts; **Z owns it** – other branches take Z's version unchanged.
- Large binaries: the website zips are ~5.6 MB each (accepted as Claas's source material).
