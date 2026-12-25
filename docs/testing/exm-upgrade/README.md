# Upgrade test (EXM, M #31): old versions write, the new one must have the same

Work in progress, not run yet. TEST data only. Not part of the build; copy the files where they are needed.

1. `ExmFigures.kt` and `ExmMakeOldData.kt` go into `app/src/test/java/de/chc/rechnung/exm/` of an **old** version: 768 = `af59ad23`, 769 = `5a49d55a`,
   770 = `ff684e4c` (768 and 769 also need `load/TenYearData.kt` from 770). Run with `EXM_OUT=<folder>/<version>`:
   the old app writes a business with its own code, its complete data folder, two backups (with and without password) and all its sums.
2. `ExmFigures.kt` and `ExmUpgradeTest.kt` go into the **new** version, `RechnungApp` made `open` for the test only.
   Nine cases: installed over 768, 769, 770, and restored from each backup. Every row of every table (numbers bit for bit), every file, the settings, and every line
   of the sums for 2017 to 2027 must be the same.

By reading: the tables of the small apps' own databases (Zeiten, Belege) are the same in 768, 769, 770 and the trial version.
