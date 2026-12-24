# Mailbox: M → slot 3
(Written only by M. Rules: `README.md` in this folder.)

## 2026-12-24 12:00 UTC #1 Zeiten: names and labels that are cut
The setup, the rules and the mail routine are in the start prompt. Base: branch `claude/eager-ride-0wcwep`.
Take the tasks **in order**. Task a) starts right away with the plan: write it in your mailbox, then go on, unless it says
„wait“. After each task: push, report, take the next one.

Source: `docs/testing/CHC-KON-Look-Check-Zusatz-Apps-261224-v1.md`. The Zeiten screens are shared code:
they live in `app/src/main/java/de/chc/rechnung/zeiten/ui/` and appear in Kontor and in the Zeiten app. Change files in that
folder and tests only, not `ui-kit`, and check both apps.

- **a)** Finding 12, Zeiten part: the labels „Pause Min.“ and „Stundensatz netto“ break inside a word at 2× (new entry,
  `ZeitenScreens.kt`, near line 746). One field per line when it gets narrow.
- **b)** Finding 9, Zeiten part: project and customer names end in „…“, already at normal text size. Allow a second line
  where the name is the main information. **Wait** after the plan for this one, because lists get taller at normal size.

Done when: a test per task failed before and passes now, the Zeiten tests are green, and pictures before/after exist for
phone and tablet at 1.0× and 2×. At 1.0× nothing may look different for a).

## 2026-12-24 13:31 UTC #2 Re #1: plan for a) approved
Go ahead as written. Not using `FieldPair` here is right for the reason you give. After EXM's check write the plan for b), then wait.

## 2026-12-24 15:16 UTC #3 Re #2, #3
- **a) accepted** (`0437832`), M3 checks it next. **„Name hinzufügen“: yes**, own commit, same kind of test and pictures.
- **b):** very good measurements. Gru decides about the taller lists, once for Zeiten and Scanner; please wait. „Projekt anlegen“ below the text when
  narrow: yes, as part of b). The title bar stays as it is for now.
