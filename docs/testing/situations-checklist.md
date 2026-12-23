# Situations checklist (Claas, 23.12.2026)

What can happen around the apps, not only in them. Reason: „what happens if only Kontor is uninstalled?“ was in none of
our checks. Every row is answered with **handled** (name the test or the device check), **gap** (goes into the suite
map) or **does not apply** (one reason).

**When:** (a) for each new feature: the rows it touches; (b) before every state of the target plan is called reached and
before launch: all rows, for all apps; (c) when a source below has a new version. „Device“ = Robolectric can't show it.

## A. Life of an app
| # | Situation | Question |
|---|---|---|
| A1 | First start, no data, no permission | Does every screen say what to do next? |
| A2 | Update from any handed-over version | Migration, settings and unfinished input kept? |
| A3 | Update interrupted, or an older version installed over it | Data intact, calm message? |
| A4 | Uninstall | What is lost, what stays, was the user told before? |
| A5 | Uninstall and reinstall | Is a restore offered instead of an empty app? |
| A6 | „Daten löschen“ / „Cache leeren“ in Android | As A4; does clearing the cache lose nothing? |
| A7 | New phone (transfer cable/app, or backup) | Everything there, photos and settings too? |
| A8 | Phone lost, stolen or broken | How old can the last backup be, who can read the old device? |
| A9 | The business ends, is sold or changes its legal form | Export, retention, handing over |
| A10 | Subscription ends or can't be checked | Reading and exporting still possible? |

## B. Several apps together
| # | Situation | Question |
|---|---|---|
| B1 | Any one app missing, each combination | Calm notice, nothing pretends to be empty? |
| B2 | Kontor older or newer than the other app | Clear „bitte aktualisieren“ only when needed? |
| B3 | No answer in the middle of a job | Never „empty“, never a second record, no lock skipped? |
| B4 | The same thing sent twice | Stored once? |
| B5 | The same record changed in two apps | Who wins, does the user notice? |
| B6 | Different signing key or source | Refused, with an explanation? |
| B7 | Restore while other apps hold links or data | Still consistent? |

## C. Device and environment
| # | Situation | Question |
|---|---|---|
| C1 | Call, screen off, app switch, rotation, split screen | Input kept? |
| C2 | Android stops the app in the background | Input kept, half-finished saves impossible? |
| C3 | Storage full, SD card or cloud folder gone | Said clearly, old backup kept? |
| C4 | Battery saver, manufacturer limits | Do backups and reminders still run? (Device) |
| C5 | Permission refused, later withdrawn | Still usable, way back explained? |
| C6 | Date, time zone, summer time, year change wrong or changed | Numbers, deadlines, hours right? |
| C7 | Large font, screen reader, dark mode, small phone, tablet | Readable and usable? |
| C8 | No internet, for weeks | Everything works? |
| C9 | A new Android version | Behaviour changes read and tested? |

## D. People and data
| # | Situation | Question |
|---|---|---|
| D1 | Wrong tap, double tap, change of mind | Undo or a clear question first? |
| D2 | Several people on one device | Who sees what? |
| D3 | A strange, broken or huge file is opened | Refused calmly, nothing harmed? |
| D4 | Very many records (ten years) | Still fast? |
| D5 | A customer or employee asks for or deletes their data | Possible, within the retention duties? |
| D6 | Tax audit | Complete, unchanged, readable for years? |
| D7 | A security hole is found | Who learns it, who decides, how fast is the fix out? |

## E. Every dependency (library, tool, service, other app)
What happens if it disappears, changes its rules or price, gets a security hole, changes its licence, or answers wrongly?
What data does it get? Can it be replaced? Licence rules: `docs/working-guidelines.md` §4.

## Sources
| Source | Gives us | Status for us |
|---|---|---|
| [Android core app quality](https://developer.android.com/docs/quality-guidelines/core-app-quality) | Google's own list with tests; backup and transfer included | main list for A and C |
| [Play Console technical requirements](https://support.google.com/googleplay/android-developer/answer/17492799?hl=en) | what the store demands | before launch |
| [OWASP MAS](https://owasp.org/mas) (MASVS requirements, MASTG tests, MASWE weaknesses) | security and privacy of mobile apps | main list for security |
| ISO/IEC 25010:2023 ([ISO page](https://www.iso.org/standard/78176.html)) | nine quality areas, to see whether one was forgotten | cross-check only, standard costs money |
| Kohl, [I SLICED UP FUN](https://www.atomicobject.com/papers-presentations/slicing-up-fun) | memory aid for mobile tests | ideas for C and D |
| EU Cyber Resilience Act ([reporting](https://digital-strategy.ec.europa.eu/en/policies/cra-reporting)) | duties for makers of software; reporting since 11.09.2026, main duties from 11.12.2027 | **lawyer: does it apply to us, from when, what relief for very small firms?** |
| BFSG, accessibility ([IHK](https://www.ihk.de/dresden/hauptnavigation/recht-steuern/barrierefreiheitsstaerkungsgesetz/bfsg-pflichten-fuer-unternehmen-6397872)) | who must be accessible | **lawyer: business-only offer and small-firm exemption** |
| GoBD, GDPR | keeping, unchangeable, personal data | already in our reviews (727, 729) |

Read on 23.12.2026 as search results and page extracts, not in full; the two lawyer rows are open questions, not advice.
None of these lists covers a family of apps with one shared database: part B is our own.
