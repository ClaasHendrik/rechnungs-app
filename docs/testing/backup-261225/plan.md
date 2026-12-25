# Backup, plan for 772

Read in `fb6ce78`. „Measured“ = run with the real code in a throwaway test, the rest is read. No code yet. **M decides** D1 to D6 at the end.

**Bottom line:** three things are wrong today, all old: backups by hand push out the older days; „nur wenn sich etwas geändert hat“ is never true; and with a wrong clock the backup just written can be deleted at once.

## 1. Which copies stay on the phone
**Rule:** stay = the copy just written + the newest five + the newest of each of the last five days on which there is a backup. At most nine. The three safety copies made before a restore keep their own rule.

- **Newest** goes by day and time in the file name. A copy dated later than the one just written counts as older than all others: its clock was wrong.
- **500 MB limit stays.** Over it, further copies of a day go first, then the oldest days. The newest copy and the newest of one other day always stay (D1).
- **A file is only deleted when** its name is exactly ours with a valid date, the new copy has been read back and lies there, and the rule does not keep it. Every other name is left alone. If the folder cannot be listed, nothing is deleted.

| Case | On the phone | Today | Planned |
|---|---|---|---|
| Several a day | 22., 23., 24. at 21:00, then five by hand on the 25. | only the five of the 25. (measured) | all eight |
| A week's gap | 11., 12., 15., 16., then the 25. | all five | all five: only days with a backup count |
| Clock was ahead, now right | five copies „January“, new one of 25.12. | **the new one is deleted at once, Kontor says „Gesichert“** (measured) | new one stays, „January“ goes first |
| Clock set back too far | good copies of December, new one „2020“ | the new one is deleted | new one stays, the good ones only go as in the normal rule |
| Copy cannot be read (0 bytes, no end of file) | one of the five | takes a good one's place | takes no place; deleted only when older than all that stay |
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
| Three evenings, then five by hand: the evenings are still there | yes, measured |
| Clock ahead: the new file is there after `run()`: phone, folder, one file | done with `8c8803ce` |
| Writing to the one file at the target breaks off half way: the good backup must not be lost | yes, read |
| Two in the same minute: two files | yes, measured |
| Week's gap, nine at most, 500 MB, clock back: exact list of names | new rule |
| Foreign names and `.part` stay; a 0-byte copy takes no place | 0-byte: yes |
| Second run without a change: `Unchanged`, no new file | yes, measured |
| The same after opening the database again, and after refreshing receipts and hours | yes, bytes measured |
| **One change in each table, one setting, one file, each by itself: a new backup.** Tables read from the database, so a new one is tested by itself | no, protects |
| Copy or target file gone, or permission lost: not `Unchanged` | no, protects |
| The backup holds the log, restore keeps ours | no, protects |
| Quiet week without a warning; copies as 770 and 771 leave them; ten years of data (time, memory) | no, protects |

**Order, one commit each:** clock and same minute · which copies stay · comparison with the check that the copy is there · texts. The first two and the third get EXC3's check.

## Decisions for M
| | Question | My advice |
|---|---|---|
| D1 | Over 500 MB: newest two of any kind (today), or newest + newest of another day? | the second |
| D2 | Same rule for the folder: ten newest + newest of the last five days, new file always stays? | yes; otherwise at least „new file always stays“ |
| D3 | Leave out the whole log (as ordered), or only the lines about backups? | only those lines: a day with only an export is then saved too, and the log is there after losing the phone |
| D4 | New line „Zuletzt geprüft …“? Without it „Letzte Sicherung“ looks old after quiet days | yes |
| D5 | A new backup after 30 days even without a change? | yes, a fresh, checked copy; the text then needs „spätestens alle 30 Tage“ |
| D6 | Wrong clock: decided, goes into 771 (`8c8803ce`, M #74). Same minute: 772? | yes, first commit |
