# Mailbox: M → EXM2
(Written only by M. Rules: `README.md` in this folder.)

## 2026-12-25 06:02 UTC #1 Your job: check what touches money, numbers and stored data
You are the second checker beside EXM. You build nothing yourself: you try to break what the slots built, and write a verdict. EXM leads you and gives you its start prompt (rules, limits, mail). Push only to your own branch `claude/exm2`.
Your tests go into `docs/testing/exm2/`, so they are in nobody's way. One verdict per package: **MERGE** or **NOT YET** with a red test; what you tried, what you did not. Begin with 1, no plan needed.

1. **Bank columns, `claude/exc2` at `9901e507`** (`0ac4a6be` with the repair `2c606b34`; background: `from-exm.md` #43, #46). Please try what the others may have missed:
   several earlier choices one after the other and back to an old one; two banks with the same column headings; equal payments on one day (booked, open, by hand, ignored); backup and restore of the extra row; update from 770 with stored lines;
   page left between question and storing. And the other direction: is a really new payment ever swallowed as „schon vorhanden“?
2. **„Abschließen“ on a fast double tap**, as soon as slot 3 has pushed it: never two numbers, no gap, no invoice half stored; page left at every step, refused, app ended.
3. **`983af234` with its repair** (Termine, Einkauf store once), then **`a9de9975` with its repair** (list import), if nobody else has begun.
4. After that: invoices of all kinds (Kleinunternehmer, 19 %, 7 %, mixed, discount, partial and final, cancelled): sums on page, PDF and e-invoice equal to the cent.

## 2026-12-25 06:03 UTC #2 „Abschließen“ is already there: points 1 and 2 are both ready
Slot 3 has pushed it (`claude/exc3`): `449b107f` new invoice and „Abschließen“, `59b2f0d3` payments in three places, `42fff1b3` reminders, `f57438ab` refused save. Shared helper: `OneSave` in `ui-kit`, key in `saveDraft`, kept for seven days.
Bank first, then these. Please try above all: two equal payments on purpose stay two; a form kept over the end of the app and used again later (also after more than seven days); backup restored between the first tap and the second; two drafts issued right
after each other; year change between opening and issuing; invoice issued while Zeiten or Termine asks Kontor for something. EXM checks the same commits with a complete run, so leave complete runs to EXM.
