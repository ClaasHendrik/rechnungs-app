# Upgrade test (EXM, M #31): old versions write, the new one must have the same

Run on 25.12.2026 for `5cee7580`: nine cases, 0 differences; the control case found its two falsified cents. TEST data only. Not part of the build; copy the files where they are needed.

Run on 25.12.2026 for `fa88b0f4` (first package for 772): twelve cases, now also from 771 = `a999791a` with unfinished input in it, 0 differences; the control case found its two cents.

Run on 26.12.2026 for `af0f59c4` (topics 1 to 3 of 772): the same twelve cases, 0 differences; the unfinished input of 771 is there and is offered by its form; the control case found its two cents.

1. `ExmFigures.kt` and `ExmMakeOldData.kt` go into `app/src/test/java/de/chc/rechnung/exm/` of an **old** version: 768 = `af59ad23`, 769 = `5a49d55a`,
   770 = `ff684e4c` (768 and 769 also need `load/TenYearData.kt` from 770). Run with `EXM_OUT=<folder>/<version>`:
   the old app writes a business with its own code, its complete data folder, two backups (with and without password) and all its sums.
2. `ExmFigures.kt` and `ExmUpgradeTest.kt` go into the **new** version, `RechnungApp` made `open` for the test only.
   Nine cases: installed over 768, 769, 770, and restored from each backup. Every row of every table (numbers bit for bit), every file, the settings, and every line
   of the sums for 2017 to 2027 must be the same.

By reading: the tables of the small apps' own databases (Zeiten, Belege) are the same in 768, 769, 770 and the trial version.

From 771 on: `EXM_UNFINISHED=<folder>` puts files with unfinished input (written by the app of 771, on `claude/exc1` in `app/src/test/resources/unfinished771/`)
into the old data as `expense.bin`, `invoice.bin`, `order.bin`. Since each record has its own file (`d532c64a`) they get a new name: the test compares their
content, not the name, and each of them must still be offered by its form.

Control: `770x` is a copy of the folder `770` in which one row of `rows/payments.txt` and one line of `figures/2024-summary.txt` were changed by one cent
(the bits after `#` too). `ExmBackupControlTest` is green only if exactly these two are found. Left out of the comparison: the time in „Erstellt am“, and after a
restore `device_info`, because every installation has its own number.

27.12.2026 on the second package (`aafc5bb8`, schema 45): 13 tests, 0 failed. `Rechnungen.csv` has a new last column „Überzahlt“ since then: the test takes it
off before comparing with the old version and calculates each value itself from „Brutto“ and „Bezahlt“.
