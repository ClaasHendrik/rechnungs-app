# Backup, plan for 772

Read in `fb6ce78`. „Measured“ = run with the real code in a throwaway test, the rest is read. No code yet. Decisions at the end.

**Bottom line:** three things are wrong today, all old: backups by hand push out the older days; „nur wenn sich etwas geändert hat“ is never true; and with a wrong clock the backup just written can be deleted at once.

## 1. Which copies stay on the phone
**Rule:** stay = the copy just written + the newest five + the newest of each of the last five days on which there is a backup. At most nine. Of the safety copies made before a restore the newest three stay, in the same order.

- **Newest** goes by day and time in the file name. A copy dated **more than a day** after the one just written counts as older than all others: its clock was wrong. The day is for two phones with one cloud folder, for travelling and for the repeated hour in autumn.
- **500 MB limit stays.** Over it, further copies of a day go first, then the oldest days. The newest copy and the newest of one other day always stay (D1); with no other day, the newest two.
- **A file is only deleted when** its name is exactly ours with a valid date (also with `_2` or „ (1)“ from the storage), the new copy has been read back and lies there, and the rule does not keep it. Every other name is left alone. If the folder cannot be listed, nothing is deleted.

| Case | On the phone | Today | Planned |
|---|---|---|---|
| Several a day | 22., 23., 24. at 21:00, then five by hand on the 25. | only the five of the 25. (measured) | all eight |
| A week's gap | 11., 12., 15., 16., then the 25. | all five | all five: only days with a backup count |
| Clock was ahead, now right | five copies „January“, new one of 25.12. | **the new one is deleted at once, Kontor says „Gesichert“** (measured) | new one stays, „January“ goes first |
| Clock set back too far | good copies of December, new one „2020“ | the new one is deleted | new one stays, the good ones only go as in the normal rule |
| Empty copy (0 bytes; a storage that names no size is not meant) | one of the five | takes a good one's place | takes no place from the others; goes only when it would also go as a normal copy (some storages always say 0) |
| Storage full | | error, nothing deleted | same |
| Two by hand in the same minute | same file name | **the second replaces the first** (same name measured) | the second gets `_2` |

The clock and the same minute matter most for „Übungsdaten löschen“: the backup made just before it can be gone.

**Folder as target (last ten):** the same weak points; with a wrong clock it gets no new file at all (read, not measured). See D2. **One file as target:** if writing breaks off half way, the good backup there is gone and half a file is left; Kontor reports the error. Open: how to protect it, many clouds cannot rename.

## 2. Only when something has changed
**The log is only half of it.** What changes by itself (the start jobs do not, measured):

| What | Changes when | In the comparison |
|---|---|---|
| Export log, its own backup lines | every backup (measured) | no, see D3 |
| Bytes of the database file | **every opening of the database**, so every app start: triggers are made anew (measured) | no, compare the rows |
| Bytes after refreshing receipts and hours from the extra apps | every backup when they were moved; same rows, other bytes (measured for receipts) | no, compare the rows |
| `android_metadata` | phone language | no |
| Sorting of lists, `request_keys`, crash report, test log | a tap, a save, a crash, a test | yes, one backup too many does no harm |

**New comparison:** every row of every table, in any order, with type and length, + schema version + all settings + every file by path and content. **Exceptions are a closed list** (log lines, `android_metadata`). Everything else is in, also a table or folder added later: **never left out** are all records, the number counter, settings, receipts, invoices and templates. The backup itself stays complete, log included.

**New danger once the comparison works:** today a missing copy is replaced the next evening, because every evening writes. So „unchanged“ may only be the answer when the last backup is still there: the copy on the phone and the file at the target, size above 0. If the target cannot be asked, write anew; then a lost permission is noticed the same evening, as today.

**From the check (EXC3), to be built with it:** look at the password first, so that „can no longer be read“ is said every time and never hidden by „unchanged“ · forget the comparison value after every failed run, by hand or planned · if the target names a size and it is not the one written, write anew, also for 0; only no size at all is no proof against it, and that only in a folder with the same address; at a single file the size must be named and right · password or target changed while a run is going: its copy does not count as up to date.

**Dates:** the export check warns „älter als 7 Tage“ from the last *written* backup. After a quiet week that would be a false alarm; it must use the last *successful run*.

## 3. Texts
| Place | Today | New |
|---|---|---|
| List of copies, `BackupScreen.kt:488` | „0,1 MB“ | below 1 MB „84 kB“, at least „1 kB“; from 1 MB as today |
| `README.md:1255` | „die letzten 5“ | „die neuesten 5, dazu die neueste von jedem der letzten 5 Tage mit Sicherung“ |
| `README.md:1267` | „3 Tage keine erfolgreiche Sicherung“ | „oder ist die geplante Sicherung ausgefallen“ (the code warns 12 hours after the planned time) |
| Comment `BackupWizardScreen.kt:56` | five | ten (all other texts say ten, right; with D2 „mindestens“) |
| Wizard 251, 253, target is a folder | „beginnt mit „Kontor““ | „beginnt mit „RechnungsApp_Backup““; for one file „Kontor_Backup“ |
| Wizard 326 | „Meine Ablage“ for all | only for Google Drive; else „Einen Ordner öffnen, z. B. einen neuen Ordner „Kontor“.“ |
| After „Jetzt sichern“ (85, 598), cloud only | „Gesichert: … → …“ | „Gesichert und an Ihre Cloud-App übergeben. Sie lädt die Datei hoch, sobald Internet da ist, oft nur im WLAN.“ |
| Below „Letzte Sicherung“ (202), cloud only | – | „Ob die Datei schon hochgeladen ist, zeigt Ihre Cloud-App.“ |
| Wizard, last step, cloud only | – | „Noch nicht da? Manche Cloud-Apps laden nur über WLAN hoch. Dann kommt die Sicherung an, sobald Ihr Handy im WLAN ist.“ |
| Below „Letzte Sicherung“, after a run without a change | – | „Zuletzt geprüft: 25.12.2026, 21:04. Seitdem hat sich nichts geändert.“ (D4) |

kB does not show every change: a few letters more can give the same size. The wizard stores which cloud was chosen, the page „Datensicherung“ does not: a target picked there keeps the wizard's old choice. So the page has to clear it, and without a known cloud the old text stays.

## 4. First start after the update from 770 or 771
- Nothing is deleted or renamed at the start. The rule runs for the first time after the first new backup that was read back.
- The old comparison value fits nothing any more, so the first evening always writes a backup. Wanted.
- File names stay, so all old copies count. Equal copies from quiet days go out one by one.

## 5. Tests first
| Test | Red today |
|---|---|
| Three evenings, then five by hand: the evenings are still there | done with the rule |
| Clock ahead: the new file is there after `run()`: phone, folder, one file | done with `8c8803ce` |
| Writing to the one file at the target breaks off half way: the good backup must not be lost | yes, read |
| Two in the same minute: two files | done with `118aea53` |
| Week's gap, nine and fourteen at most, 500 MB, clock back, two phones, unknown size, „ (1)“: exact list of names | done with the rule |
| Foreign names and `.part` stay; a 0-byte copy takes no place | done with the rule |
| Second run without a change: `Unchanged`, no new file | done with the comparison |
| The same after opening the database again, and after refreshing receipts and hours | done with the comparison |
| **One change in each table, one setting, one file, each by itself: a new backup.** Tables read from the database, so a new one is tested by itself | no, protects |
| Copy or target file gone, or permission lost: not `Unchanged` | no, protects |
| Password unreadable, or a run by hand that broke off: not `Unchanged`, the message stays | no, protects |
| Password set or target changed: not `Unchanged` | no, protects |
| Two equal rows and then one of them deleted: a change | no, protects |
| The backup holds the log, restore keeps ours | no, protects |
| Quiet week without a warning; copies as 770 and 771 leave them; ten years of data (time, memory) | no, protects |

**Order, one commit each:** clock and same minute · which copies stay · comparison with the check that the copy is there · texts. The first two and the third get EXC3's check.

## Decided (M #91)
| | Decision |
|---|---|
| D1 | over 500 MB: the newest and the newest of another day stay |
| D2 | same rule for the folder; texts say „mindestens zehn“. **Usually not more than 14 files** (ten newest + the newest of four more days), today 10; in one run at most three go |
| D3 | leave out only the log lines about backups |
| D4 | line „Zuletzt geprüft …“, picture for the owner first |
| D5 | a new backup after 30 days, „spätestens alle 30 Tage“ in the text |
| D6 | same minute: `_2`, first commit |

„Unchanged“ only when the last copy is still there, on the phone and at the target. If in doubt, a new copy.

## Open: half a file at a single-file target
**It concerns** Google Drive, Dropbox and „Andere Cloud-App“ (`BackupWizardScreen.kt:58-63`). Kontor gets the right to this one file only: it cannot see the folder, make a second file or rename. The whole copy on the phone stays in every case. The half file stays until the next run: a day, **with weekly backups up to a week**.

| | What is possible | Helps when | Costs |
|---|---|---|---|
| 1 | Tell the cloud app that writing failed (`closeWithError`) instead of closing as if all was well. It *can* then keep its old version | the cloud app listens to it: **unknown, needs a real phone** | small, nothing visible |
| 2 | Try once more at once, with the same whole copy | the fault was short | small |
| 3 | After a failure try again after an hour, then every few hours, instead of only at the next planned time | storage or connection comes back | small, scheduling |
| 4 | Read the file at the target again and compare it | finds half a file nobody reported | the cloud may load it again over the mobile network; so size only |
| 5 | Two files in turn: one is always whole | **always** | the user chooses two files; wizard and page change |

**My advice:** 1, 2 and 3 in 772, one commit after „comparison“, two checks. 5 is the only full protection; decide after a test with a real cloud whether it is worth the second file. Not 4, except for the size.
