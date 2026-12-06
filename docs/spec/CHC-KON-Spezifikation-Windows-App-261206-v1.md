**Kontor for Windows – Product Specification**

*Working titles: "App 1 – Büro" (simple) and "App 2 – Verwaltung"
(advanced) · CHC-KON-Spezifikation-Windows-App-261206-v1 · Stand
06.12.2026 · internal, draft for discussion*

# 0 · Executive summary

- **Two Windows apps, one data world.** App 1 ("Büro") lets the
  non-technical owner look things up, print, send and do small
  corrections at a PC. App 2 ("Verwaltung") is for an employee whose job
  is the system itself: clean master data, consistency, devices and user
  rights. **This spec details App 1; App 2 is an outline** (Claas,
  06.12.: App 1 is the development focus; App 2 needs a separate
  discussion).

- **No vendor cloud, phased data path:** Phase 1 by file (the existing
  encrypted backup file carries everything to the PC; small edits go
  back as a "change file"), Phase 2 direct over the local Wi-Fi, Phase 3
  optionally via the user's own cloud folder, end-to-end encrypted,
  opt-in only.

- **Consistency rule for App 1:** the tablet stays the main device
  ("Hauptgerät"). The PC never issues invoice numbers and never changes
  finalised documents. Its edits are limited to a defined list of
  fields, travel as a change file and are checked field by field on the
  tablet; real conflicts are shown in plain words for the user to
  decide.

- **Main deviation from market standard (flagged):** comparable products
  sync PC and phone through the vendor's cloud automatically. Our
  file-based Phase 1 keeps the "data stays with you" promise but is less
  convenient; Phase 2 closes most of that gap.

# 1 · Purpose, scope and terms

Kontor runs on Android tablets/phones and keeps all data on the device.
Many small businesses still do their office work at a Windows PC – often
a family member in the evening, with a proper printer and screen. The
Windows apps bring Kontor data to that PC without giving up the offline
promise.

|                    | **App 1 – Büro**                                                                  | **App 2 – Verwaltung**                                                                                        |
|--------------------|-----------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| Who                | Owner or family member; not technically inclined (target user of the whole suite) | Dedicated employee in a growing business (often leaving § 19 behind), responsible for the system and its data |
| Core job           | Look up, print, send, export, small corrections                                   | Manage master data, keep data consistent, manage devices and user rights                                      |
| Depth in this spec | **Full** (chapters 2–8)                                                           | **Outline** (chapter 9), master-device question open                                                          |
| Business size      | 1–3 people, 1–2 devices                                                           | Several devices / employees (needs module "Team & Abgleich")                                                  |

**Terms:** "device" = Android tablet/phone with Kontor; "Hauptgerät" =
the device that owns the data (today's meaning in the numbering
settings); "Stand" = the data state a PC copy is based on; "change file"
(Änderungsdatei) = the PC's edits packed for the return trip.

# 2 · Target user of App 1 and design principles

Persona: the owner of a firewood business (Kleinunternehmer), or their
partner doing the paperwork at the kitchen-table PC. Uses Outlook or
webmail, prints a lot, avoids settings, has no IT support. Expects it to
"just open".

- **Looks and speaks like the tablet:** same names, same order,
  Nordlicht II, "Sie" form, plain German. What someone learnt on the
  tablet works on the PC.

- **The data age is always visible:** a band at the top: "Stand vom
  05.12.2026, 18:40 – vom Tablet „Hauptgerät“". Older than 7 days →
  amber hint "Neuen Stand vom Tablet holen".

- **Nothing can break:** no function can delete data, finalise documents
  or touch numbering. Every edit is reversible until it is sent back.

- **No account, no licence server, no internet needed** for any core
  function (updates excepted, see 7).

- **Big and keyboard-friendly:** follows Windows display scaling and
  text size; full keyboard use (Tab, Enter, Ctrl+P, Ctrl+F) like on the
  tablet with a keyboard.

# 3 · Data path – three phases

| **Phase**                         | **How it works for the user**                                                                                                                                                                                                                                                       | **Offline promise**                                                                                                                                | **Effort / risk**                                                                                                                                              |
|-----------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **1 · File** (first release)      | Tablet: Optionen → „Für den PC bereitstellen“ → the encrypted backup file goes to USB stick, SD card, cable or a folder the user already syncs. PC: „Stand öffnen“, enter the backup password. Edits go back as a change file the same way; tablet: „Änderungen vom PC übernehmen“. | Fully kept                                                                                                                                         | Lowest. Reuses the backup format (encrypted ZIP with database, settings, files). Risk: users forget the return trip → data age band, reminder on both sides.   |
| **2 · Local Wi-Fi**               | Pair once with a QR code shown on the PC. After that, „Abgleichen“ on either side syncs directly within the home/office network – no internet.                                                                                                                                      | Kept (data never leaves the local network)                                                                                                         | Medium–high: pairing, encryption in transit, partial sync, both apps online at the same time. Same technology is needed later for "Team & Abgleich" and App 2. |
| **3 · Own cloud folder** (opt-in) | User picks a folder of their own OneDrive/Google Drive/Nextcloud on both sides; Kontor drops encrypted state and change files there automatically.                                                                                                                                  | Weakened – data leaves the device, but end-to-end encrypted; Kontor has no server and no key. Must be explained honestly and never be the default. | Medium. Depends on third-party sync behaviour (delays, duplicates) – needs robust file naming and conflict detection.                                          |

| **Recommendation:** release Phase 1 first and learn from Steven how often PC work really happens. Phase 2 is the "comfort" step and shares its technology with "Team & Abgleich" – plan them together. Phase 3 only on explicit demand, with a separate privacy text. |
|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|

# 4 · App 1 – functions

## 4.1 Look up and search

| **Area**                                      | **What the PC shows**                                                                                                              | **Notes**                                                                                 |
|-----------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------|
| Home                                          | Same "Zu erledigen" list as the tablet (overdue, drafts, incomplete customers, open deliveries) and "Dieses Jahr" incl. § 19 limit | Read-only; based on the opened Stand                                                      |
| Kunden                                        | List with search (name, number, place, phone), detail with all invoices, offers, orders and payments of the customer               | Most-used PC function according to the test feedback – the customer database is the heart |
| Rechnungen, Angebote, Aufträge, Lieferscheine | Lists with the same filters and sorting as the tablet; document view as PDF                                                        | Storno chains and payments visible                                                        |
| Zahlungen                                     | All payments, open amounts, overdue list                                                                                           |                                                                                           |
| Belege & Kontoauszüge                         | Receipt photos/PDFs large, with fields; statements by month                                                                        | Big screen makes checking receipts much easier                                            |
| Empfangene E-Rechnungen                       | Readable view of supplier e-invoices (as on the tablet)                                                                            |                                                                                           |
| Artikel & Leistungen                          | Products and price tables                                                                                                          | Read-only in App 1                                                                        |

## 4.2 Print, send, export

- **Print** any document with the Windows printer dialog (Ctrl+P),
  several at once (e.g. all invoices of November).

- **Copies of finalised invoices** are marked „Kopie“ by default.
  Reason: a second "original" of the same invoice can create double-tax
  risks for VAT-registered businesses (§ 14c UStG) – market practice is
  to mark reprints. To confirm with the lawyer/tax advisor.

- **Send by e-mail:** „Per E-Mail senden“ opens a new message in the
  default mail program with the PDF (and e-invoice XML) attached; with
  webmail only: save the file and show where it is.

- **Tax-advisor export** exactly as on the tablet (period, completeness
  check, ZIP incl. DATEV, receipts, statements) – on the PC it is easier
  to save it directly where the advisor wants it.

- **Lists to Excel** (CSV as in the export) for own evaluations.

## 4.3 Small edits (Claas, 06.12.: included)

Allowed in App 1 – limited on purpose so that consistency stays
manageable:

| **Allowed on the PC**                                                                                                                                                                                 | **Not allowed on the PC (only on the Hauptgerät)**                                             |
|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------|
| Customer contact data: address, phone, e-mail, notes, contact person; completing draft customers                                                                                                      | Creating or finalising invoices, offers, orders, delivery notes; anything that issues a number |
| Creating new customers (number reserved per device, see 5)                                                                                                                                            | Changing finalised documents, cancellations (Storno)                                           |
| Internal notes on documents (not printed)                                                                                                                                                             | Settings: company data, tax status, numbering, prices, DATEV                                   |
| Receipt fields (category, supplier, note); new receipts from a scanner/PDF                                                                                                                            | Deleting anything (privacy deletion included)                                                  |
| **Candidate – Claas to decide:** recording payments (e.g. from the bank statement at the PC). Very useful, but payments change the open amount and the dunning state → needs the full conflict check. |                                                                                                |

## 4.4 Other

- **The PC copy is an extra backup.** Each opened Stand is kept (last
  5); the PC can show „Letzte Sicherung vom Tablet“ and warn if it is
  old. Restoring a tablet from the PC copy uses the normal restore.

- **Help in plain words** on every screen, same texts as on the tablet.

# 5 · Data consistency (App 1)

Goal: the owner never has to think about versions – and nothing is ever
lost silently. Rules for Phase 1 (they carry over to Phase 2):

- **One owner of the data:** the tablet ("Hauptgerät") remains the
  source of truth. The PC works on a copy ("Stand") and proposes
  changes.

- **Every record carries a change stamp** (device, time, revision). The
  PC records each edit as "field X of record Y, old value, new value,
  based on revision N".

- **Return trip:** the change file is checked on the tablet field by
  field. If the field is unchanged on the tablet since revision N →
  applied automatically. If it was changed on both sides → **conflict**,
  shown in plain words: „Die Telefonnummer von TEST Maria wurde am
  Tablet (04.12.) und am PC (05.12.) geändert. Welche gilt?“ – with both
  values to pick from.

- **New customers from the PC** get numbers from a reserved PC range
  (like the device letters for invoice numbers), so they never collide
  with tablet numbers. Duplicates (same name + address) are flagged for
  merging – merging itself is an App 2 job.

- **Order of operations is enforced:** while unsent PC changes exist,
  the PC refuses to open a newer Stand without first saying „Sie haben 3
  Änderungen noch nicht ans Tablet geschickt“ (send first / discard /
  keep both).

- **Everything logged:** both sides keep a readable log of applied
  changes and conflict decisions (who, what, when) – also useful for
  GoBD traceability.

- **Finalised documents are never part of a change file** – GoBD
  immutability stays with the tablet exactly as today.

| **Note:** this deliberately settles only App 1. Who is "master" once App 2 and several devices edit base data is the open question in chapter 9 – the change-stamp design above is chosen so that any of the three options there can build on it. |
|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|

# 6 · Screens (outline)

| **Screen**         | **Content**                                                                                                                                                                                                                              |
|--------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Start without data | „Willkommen“ + one big button „Stand vom Tablet öffnen“ + 3-step picture guide (tablet: provide file → move it → open here)                                                                                                              |
| Main window        | Left: the same navigation as the tablet (Home, Rechnungen, Angebote, Aufträge, Kunden, Artikel, Belege). Top: data-age band and „Änderungen: 2 – ans Tablet senden“. Centre: list \| detail side by side (like the tablet in landscape). |
| Document view      | PDF preview, buttons „Drucken“, „Per E-Mail senden“, „Speichern unter…“                                                                                                                                                                  |
| Änderungen         | List of pending edits with „Rückgängig“ per line; „Änderungsdatei erstellen“                                                                                                                                                             |
| Tablet side (new)  | Optionen → „PC“: „Für den PC bereitstellen“, „Änderungen vom PC übernehmen“ with conflict dialog, list of PCs that received data                                                                                                         |

# 7 · Platform, distribution, security

- **Windows 10 and 11**, 64-bit; usable from 1366×768; touch screens
  work but are not required.

- **Installation without admin rights preferred** (per-user install).
  Distribution via Microsoft Store and/or a signed installer from the
  website. **Cost flag:** a code-signing certificate (yearly fee) is
  needed, otherwise Windows SmartScreen warns – bad for the target user.

- **Updates:** offered by the Store or checked against the website; the
  app works fully without them. No telemetry.

- **Data at rest:** the opened Stand is stored encrypted with the backup
  password (or a separate PC password); Windows account protection on
  top. Advice in the help text to use BitLocker where available.

- **Licensing:** must not need a server check (offline promise) – to be
  designed with the price model (open item with Jens).

- **Technical assumption (not a decision):** building with the same
  language and UI toolkit as the Android app (Kotlin + Compose for
  Desktop, shared data layer) would reuse much of the existing code and
  keep both apps identical in behaviour. To be confirmed in a technical
  spec.

# 8 · Out of scope for App 1

- Creating/finalising any numbered document

- Settings, tax status, numbering, prices

- Deleting data, privacy deletion

- Merging duplicates, user rights, device management (→ App 2)

- macOS/Linux versions (possible later with the same toolkit)

- Any Kontor-operated server or cloud

# 9 · App 2 – Verwaltung (outline, for discussion)

For a business that grows beyond the "one owner, one tablet" setup:
several devices, employees with different tasks, a person who looks
after the data.

| **Area**         | **Functions (first idea)**                                                                                                                                       |
|------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Master data      | Contacts (customers and suppliers, ideally one list with roles), products and price tables, employees: bulk edit, import (CSV/Excel), duplicate search and merge |
| Consistency      | Checks with fix suggestions: incomplete records, numbering gaps per device, orphaned records, conflicting edits, overdue syncs per device                        |
| Devices          | Which devices exist, their number series letter, last sync, data age; retiring a lost device                                                                     |
| Users and rights | Roles (e.g. Inhaber, Büro, Fahrer), what each role may see/do per module; needs a login per device                                                               |
| Audit            | Change log across devices (GoBD traceability), export for the tax audit (GDPdU/IDEA format – later)                                                              |
| Settings centre  | Company data, numbering, DATEV, templates – maintained once, pushed to all devices                                                                               |

## Open question: who is "master"? (Claas: discuss in detail)

| **Option**                   | **Idea**                                                                                 | **For**                                                                | **Against**                                                                              |
|------------------------------|------------------------------------------------------------------------------------------|------------------------------------------------------------------------|------------------------------------------------------------------------------------------|
| A · PC = head office         | PC owns base data and rights, pushes them out; devices create documents and send them in | Clear roles; market standard for branch setups; App 2 has real control | PC must be reachable for changes to spread; owner may not want "the office PC" as centre |
| B · Main tablet stays master | PC is a more comfortable editor of the tablet's data                                     | Simplest; continues App 1 logic                                        | Tablet must be present; does not scale to many devices                                   |
| C · All devices equal        | Every device may change everything; automatic merge, admin resolves the rest             | Most flexible, no single point of failure                              | Most complex; most room for silent errors; hardest to explain                            |

Prerequisite for App 2 in any option: module "Team & Abgleich" (sync
between devices) and the device/user model. The change stamps from
chapter 5 are the common base.

# 10 · Market view and deviations (flagged)

- **Cloud-first competitors** (web apps for small businesses): PC and
  phone always in sync via the vendor's servers; no file handling. Our
  Phase 1 is less convenient – the trade-off for "data stays with you".

- **Desktop products with a mobile companion** usually also sync via the
  vendor's cloud. A product whose phone and PC sync **without any vendor
  server** is unusual – a differentiator if Phase 2 works smoothly. (To
  verify against current product information before using it in
  marketing.)

- **Read-mostly PC app + mobile as main device** is the reverse of the
  usual "PC first, phone as add-on". Fits our target users (work happens
  outside), but must be explained.

# 11 · Phases and open questions

| **Step** | **Content**                                                                                      |
|----------|--------------------------------------------------------------------------------------------------|
| W1       | App 1, Phase 1: open Stand, look/search, print, send, export; tablet: „Für den PC bereitstellen“ |
| W2       | App 1 small edits + change file + conflict dialog on the tablet                                  |
| W3       | Phase 2 local Wi-Fi sync (together with "Team & Abgleich" groundwork)                            |
| W4       | App 2 – after the master decision                                                                |
| W5       | Phase 3 own cloud folder – only on demand                                                        |

**Open questions for Claas:**

1.  Payments at the PC: in App 1 (with full conflict check) or not?

2.  Reprints of finalised invoices: always marked „Kopie“?

3.  Distribution: Microsoft Store, own installer, or both (code-signing
    cost)?

4.  Price: part of the base subscription, or an add-on (App 1) /
    separate product (App 2)?

5.  Working names "Büro" / "Verwaltung" – or names following the label
    scheme (one short word)?

6.  App 2: master option A/B/C – separate discussion.

*Internal draft – full disclosure: nothing in this document is built
yet; effort is not estimated here (needs the technical spec).*
