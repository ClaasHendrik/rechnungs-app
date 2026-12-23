# Situations check of all apps (C-9, 23.12.2026)

**Executive summary**
- **Most serious, new:** a phone-to-phone transfer would leave behind Kontor's archive of issued invoices, the received
  supplier invoices, the export log and the receipt photos. Only the receipt photos were known. The fix is small.
- **Second, new:** in the extra apps, typed but unsaved input is probably lost when the screen is turned or split.
- Silent or old Kontor and double sending are already being fixed by M (build 770).
- Much of section C and several rows elsewhere have no proof at all: they need a test or a real phone.

**What was done:** code and manifest reading on the M branch of 23.12. (`2a86a0b`). No Gradle run, no device, no app code
changed. Tests are named from their names; their bodies were mostly not read. M was changing some of these files at the
same time, so line numbers and B rows can be out of date soon.

**Marks:** ✔ handled (code and a test or an unmistakable code line) · **G** gap · **?** not proven (no test found, or I
could not tell) · – does not apply · **(D)** only a real device can settle it.
**Apps:** K Kontor, B Belege, S Scanner, Z Zeiten, E Einkauf & Lager, T Termine.

## A. Life of an app

| Row | K | B | S | Z | E | T | Evidence and reasons |
|---|---|---|---|---|---|---|---|
| A1 First start | ✔ | ✔ | ? | ✔ | ✔ | ✔ | K `ErsterStartTest`, `Round769EmptyListTest.everyEmptyListHasAFirstStep`; B `BelegeAppStartTest`; Z `ZeitenAppTest.withoutKontor`; E `EinkaufAppTest.kontorNotAnsweringIsSaidCalmly`; T `TermineAppTest.withoutKontorACalmNotice`; S no first-start test found |
| A2 Update | ✔ | ? | ? | ? | – | – | K `MigrationTest`, `Migration41/42/43Test` (unfinished input across an update: ?). B, Z keep a local database, S keeps files: no upgrade test found. E, T hold no data of their own apart from settings |
| A3 Older version over newer (D) | ? | ? | ? | ? | ? | ? | Android refuses a lower version number; no destructive migration in any app. What happens if the database is newer anyway: not handled, not tested |
| A4 Uninstall | **G** | ? | **G** | ? | – | ? | No warning and no `hasFragileUserData` in any manifest (M is adding hints). K: everything goes. S: scans live only in `filesDir/scans` (`ScanStore.kt:15`). B, Z: data not yet handed back is lost. E: data is Kontor's. T: what happens to entries written into the phone calendar: not checked |
| A5 Reinstall | **G** | – | **G** | – | – | – | K's first start offers to set up a backup, not to restore one (`ErsterStartScreens.kt:293-295`). S has no backup at all. B, Z, E, T get their data from Kontor |
| A6 Clear data or cache (D) | **G** | ? | **G** | ? | ✔ | ? | Clearing data: as A4. Cache holds only copies for sharing (K `file_paths.xml` cache paths); permanent files are in `filesDir` |
| A7 New phone (D) | **G** | ? | ? | ? | ? | ? | K: `data_extraction_rules.xml` transfers only database, preferences, datastore, `imported_invoices/`, `vordruck_backgrounds/`. **Missing: `issued/` (`IssuedArchive.kt:29`), `received/` (`ReceivedInvoices.kt:17`), `protokoll/` (`ExportLog.kt:22`), `belege/` (`Belege.kt:21`)**, `unfinished/`. Android 8–11: `allowBackup=false` transfers nothing. Extra apps have no rules, so Android 12+ should copy everything, scans included. A backup restore does bring Kontor's files (`BackupService.kt` collects `filesDir`) |
| A8 Phone lost | ✔ | ? | **G** | ? | ✔ | ? | K: scheduled backup with overdue warning (`BackupScheduleTest.overdueDaily`), warning for unencrypted cloud target (`CloudWithoutPasswordTest`); access to the old phone depends on its screen lock (no app lock). S: scans exist only on the lost phone |
| A9 Business ends | ✔ | – | – | – | – | – | K `DatevExportTest`, `BelegeExportTest`, `PcExportTest`, `GobdHardeningTest`; the others' data is in K |
| A10 Subscription | ? | ? | ? | ? | ? | ? | No billing yet: everything unlocked (`KontorVerbundProvider.kt:31`). Grace logic only in `VerbundTest.entitlementsBundleAndGrace`. The read-and-export rule waits for the lawyer |

## B. Several apps together

K's column means Kontor's side of the connection. Details are in the suite map, part 3.

| Row | K | B | S | Z | E | T | Evidence and reasons |
|---|---|---|---|---|---|---|---|
| B1 App missing | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | `ModuleAppsTest`, `BelegeAppStartTest.withoutKontorReadOnlyWithInstallHint`, `HandoverTest.noTrustedKontorInTests`, `ZeitenAppTest.withoutKontor`, `CrossAppEinkaufTest.kontorMissing`, `TermineAppTest.noKontorButtonWhileKontorIsMissing`. Not every combination of several apps is tested (?) |
| B2 Older or newer | **G** | **G** | ✔ | **G** | **G** | **G** | Only `contract >= 1` is checked (`KontorStatus.kt:26`). S falls back to „Teilen“ (`Handover.kt`, `VerbundTest.newerOrForeignPayloadIsRefusedCalmly`). M, 770 |
| B3 No answer mid-job | ? | ✔ | ? | **G** | ✔ | ? | Z shows empty lists (`KontorData.kt` `json()`). `BelegeKontorBankTest`, `EinkaufAppTest.kontorNotAnsweringIsSaidCalmly`. M, 770 |
| B4 Sent twice | **G** | **G** | **G** | **G** | **G** | **G** | Hand-back is once only (`HandbackTest.sameBatchImportsOnce`); bank booking fixed by M today (not re-read by me); new records are still created twice. M, 770 |
| B5 Changed in two apps | **G** | **G** | – | **G** | **G** | **G** | Writes from extra apps overwrite without comparing a revision (e.g. `KontorEinkaufHandlers.kt` `saveOrder`, `KontorTermineHandlers.kt:133`): the last save wins silently. S only adds through a preview |
| B6 Other key or source (D) | ✔ | ✔ | ? | ✔ | ✔ | ✔ | Signature permission on the providers; `CrossAppEinkaufTest.kontorWithAnotherKeyAnswersNothing`, state `OTHER_KEY` / `OTHER_VERSION`. S: whether it says why it only shares: not checked |
| B7 Restore with links | ? | ? | – | ? | ✔ | ? | `CrossAppBelegeTest`, `CrossAppZeitenTest`, `CrossAppEinkaufTest`. New phone and Termine after a restore: untested |

## C. Device and environment

| Row | K | B | S | Z | E | T | Evidence and reasons |
|---|---|---|---|---|---|---|---|
| C1 Rotation, split screen (D) | ✔ | **G** | ? | **G** | **G** | **G** | K: `configChanges` plus kept drafts (`ui-kit/.../DraftRetention.kt`, `GuideZeitenUnfertigTest`, `Guide744Test`). S has `configChanges`. B, Z, E, T have none, so Android rebuilds the screen, and form fields are plain `remember` (e.g. `TerminForm.kt:47`, `ArticleScreens.kt:179`). Not run |
| C2 Stopped in background (D) | ✔ | **G** | ? | **G** | **G** | **G** | K keeps unfinished forms in `files/unfinished/`. No equivalent found in the extra apps. Half-finished saves: the bank booking and hand-back use one transaction |
| C3 Storage full (D) | **G** | ? | ? | ? | ? | ? | No check for free space anywhere; a failure shows a general message at best. K keeps older backups (`BackupService.kt` prunes by count); issued PDFs are written to a temporary file first (`IssuedArchive.kt:86`) |
| C4 Battery saver (D) | ? | – | – | – | – | ? | K's backup runs through WorkManager; T uses inexact alarms on purpose (`Reminders.kt:99`). Manufacturer limits only show on devices |
| C5 Permission refused | ? | – | ✔ | – | – | ? | S says what still works (`MainActivity.kt:62`). K contacts: works with name only (`PhoneContactPicker.kt`). T notifications and calendar: `PhoneCalendarTest`, refusal path not read in full |
| C6 Clock, time zone, year | ? | ? | – | ? | ? | **G** | K uses the phone's date for numbers and deadlines (`InvoiceRepository.kt:83`); a wrong clock is taken as true (`Round734Test.dueDayAndPastWarning` covers past dates only). T: reminders are re-set after restart and update, not after a clock or time zone change (`Reminders.kt:138`, manifest) |
| C7 Large font, reader, dark, tablet (D) | ? | ? | ? | ? | ? | ? | K has some large-font and dark tests; the extra apps have none (E has `EinkaufTabletTest`). Screen reader never tried; K has 39 icons without a description, most probably next to text (not checked) |
| C8 No internet | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | No app asks for the INTERNET permission (all six manifests). A cloud folder as backup target depends on the cloud app |
| C9 New Android version (D) | ? | ? | ? | ? | ? | ? | `targetSdk 36` everywhere. No written list of behaviour changes read or tested |

## D. People and data

| Row | K | B | S | Z | E | T | Evidence and reasons |
|---|---|---|---|---|---|---|---|
| D1 Wrong or double tap | ✔ | ? | ✔ | ? | ? | ✔ | K `Round769*UndoTest`, `Round769ProductDeleteTest`; S `PageRemovalTest`; T `TermineAppTest.deleteAsksLoudly`; E disables save while saving, confirm not checked everywhere; B, Z not checked |
| D2 Several people | – | – | – | – | – | – | Made for one person on their own phone; there are no user accounts. Whether an app lock is wanted is a decision (the screenshot block is commented out, `MainActivity.kt:66`) |
| D3 Broken or huge file | ✔ | ? | ? | – | ? | – | K caps 20 MB and 200 MB (`MainActivity.kt:1056-1065`), `BackupArchiveSecurityTest`, `SafeRestoreTest`. S, B: huge or broken pictures and PDFs not tested. E hands files to K |
| D4 Ten years of records (D) | ? | ? | ? | ? | ? | ? | No paging; lists load everything. No test with large amounts. Across apps the whole list travels in one call, and Android limits that to about 1 MB: **worth a test** |
| D5 Data request, deletion | ✔ | ? | **G** | **G** | ? | **G** | K `CustomerPrivacyTest.anonymise`, `privacyRequestAlsoRemovesIbanFurtherAddressesAndLog`. Scans keep their content; staff names are free text in Z and T and have no deletion path |
| D6 Tax audit | ✔ | ? | – | ? | ? | – | K `GobdHardeningTest`, `ExportLogTest`, `ReceiptLockTest`. B's own app: locks not checked. A7 above would break this after a phone change |
| D7 Security hole | **G** | **G** | **G** | **G** | **G** | **G** | No written process found (who reports, who decides, how the fix gets out). No automatic update check for libraries |

## E. Dependencies

B-4 produces the full list with versions and licences; this is the „what if“ view per group. I did not check versions,
release dates or known security holes.

| Group | If it disappears or changes | Data it gets | Replaceable? |
|---|---|---|---|
| AndroidX, Compose, Room, CameraX, WorkManager, Kotlin | Very unlikely to vanish; updates can change behaviour | stays on the device | hardly, and no need |
| Tesseract (`tesseract4android` .aar) | A local file, so it keeps building; a security fix needs a new build from its author | scanned images, on the device | yes, with effort |
| PdfBox-Android | Keeps building; a hole in PDF reading would matter, as foreign PDFs are opened | received PDFs, on the device | yes, with effort |
| PLZ list (ODbL), fonts (OFL) | Old data gives wrong town hints, never blocks | none | yes |
| Build tools (Gradle, Android SDK, Robolectric) | Builds or tests stop until updated | source code | partly |
| Google Play (later) | Rules or fees change; without it no sale or billing | purchase data, at Google | only with much work |
| Website host, Ablage, GitHub, Drive, Claude | Development and hand-over stall; the apps keep running | code and documents, **no customer data** | yes |
| Other apps on the phone (viewer, mail, cloud folder, contacts, calendar) | Sharing or a backup target fails; needs a calm message | what the user shares | yes |

## Compared with Android core app quality and OWASP MASVS

Android page read through a fetch tool (summarised beyond the first two thirds). **MASVS could not be opened from here**
(blocked host); the group names below come from a web search of secondary pages, so check them against the original.

Rows our list lacks:

| Proposed row | Source |
|---|---|
| Back button or gesture: does it ever throw input away without asking? | Android (state preservation) |
| Permissions: only the minimum, asked at the moment of use, with a reason | Android, MASVS-PRIVACY |
| Notifications: right channel, not too many, lock-screen content (customer names?) | Android |
| Personal data in logs, crash reports and notifications | Android, MASVS-STORAGE |
| Exported screens and providers: protected? | Android, MASVS-PLATFORM |
| Encryption: platform only, where the key lives, what is stored in clear | Android, MASVS-CRYPTO |
| App lock and screenshot protection | MASVS-AUTH, MASVS-STORAGE |
| Touch targets at least 48 dp, line length on tablets | Android |
| The app crashes: what does the user see, how do we learn of it? (our own) | – |
| Very large answers between apps (about 1 MB limit) (our own) | – |

## Gaps, ranked

Effort is an estimate from reading: S up to a day, M a few days.

| # | Gap | Rows | Effort |
|---|---|---|---|
| 1 | Phone transfer leaves out issued invoices, received invoices, export log and receipts (confirm on a device) | A7, D6 | S |
| 2 | Extra apps probably lose typed input on rotation, split screen or background stop (confirm with a test) | C1, C2 | M |
| 3 | No warning before uninstall, no restore offer after reinstall | A4, A5, A6 | S–M |
| 4 | Silent or old Kontor, double records (M, build 770) | B2–B4 | M |
| 5 | Scans exist only on the phone, and nobody says so | A4, A8 | S (hint) |
| 6 | The same record changed in two places: last save wins silently | B5 | M |
| 7 | Possibly too large answers between apps after years of use (test first) | D4 | S test |
| 8 | Reminders stay at the old time after a clock or time zone change | C6 | S |
| 9 | Full storage is not recognised or explained | C3 | S–M |
| 10 | No written process for a security hole | D7 | S |
| 11 | Staff names in Zeiten and Termine have no deletion path (comes with the staff list) | D5 | M |

**For real devices:** A3, A6, A7, B6, C1–C4, C7, C9, D4.
