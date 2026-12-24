# Kontor load test: ten years of data (C7, 23.12.2026)

## Executive summary

1. **Backup was the urgent problem and is fixed (M, same day).** Before, it crashed once receipt photos and invoice PDFs
   reached about 50 MB (200 MB free app memory) or 100–140 MB (450 MB). After the fix, backup and restore worked at every
   size tested, up to 800 MB, with and without a password.
2. **Several answers from Kontor to the extra apps were larger than Android allows** (1 MB); the first to break were
   bank lines and recorded hours, after about one to two years. **Paging is built (section 5):** with the same ten years
   of data the largest page is now 197 KB instead of up to 11 MB. It helps only once Kontor **and** the module app are
   both updated.
3. **Kontor's own lists, search and exports are fine** with ten years of data (database work only, see section 4).
4. **Still open:** handing data back from an extra app to Kontor has the same limit and is not solved by paging.

No data was lost or changed in any failure observed here.

## 1. What was tested

Generated TEST business (`app/src/test/java/de/chc/rechnung/load/TenYearData.kt`, fixed seed):

| From the work package | | Assumed by C7 | |
|---|---|---|---|
| invoices | 5,000 | suppliers / products | 120 / 300 |
| customers | 1,500 | orders / offers | 3,000 / 1,500 |
| bank lines | 20,000 | projects | 600 |
| time entries | 10,000 | incoming e-invoices / purchase orders | 1,000 / 800 |
| receipts | 3,000 | appointments | 5,000 |

The database file is 11 MB (+1 MB write-ahead log).

Measured on the code of 23.12.2026 and repeated after merging the main branch (schema 44): same sizes and same backup
limits.

**Limits of the method, please read before quoting numbers:**

- Everything ran on a server JVM with Robolectric, **not on a phone**. No emulator is available in this environment.
- Answer sizes are real Parcel sizes of the real provider answers. That they fail above 1 MB is Android's documented
  limit ([TransactionTooLargeException](https://developer.android.com/reference/android/os/TransactionTooLargeException):
  1 MB, shared by all calls a process has in progress); the failure itself was not reproduced on a device.
- The backup limits are real `OutOfMemoryError`s from the real `BackupService`, with the free memory restricted
  artificially. ART differs from the JVM, so read them as approximate. Near the edge, runs differed by one step.
- Record sizes depend on how long names and notes are; the TEST data uses medium-length German texts.
- Times vary by up to a factor of two between runs. A phone will usually be slower.

## 2. Backup and restore

**After M's streaming backup:** backup, restore over existing data and restore onto a new phone all worked at every size
tested: up to 800 MB at 200 MB free memory (almost no records, ten years, ten years with password), and also at 450 MB
free. A restore counted as working only if customer and invoice counts and the number and total size of the receipt
files matched. Server JVM, not a phone.

*The rest of this section was measured before that fix.*

`BackupService.collect()` reads the database and **every file** (receipt photos, archived invoice PDFs and XML) into byte
arrays; writing the ZIP, encrypting and verifying each copy them again. An `OutOfMemoryError` is not caught
(`run()` catches `Exception`), so expect a crash instead of a message.

Unencrypted backup, files of 400 KB each:

| Free memory | Records | Backup works up to | Fails at | Restore over existing data fails at |
|---|---|---|---|---|
| 200 MB | almost none | 40 MB | 50 MB | (backup fails first) |
| 200 MB | ten years | 40 MB | not reached (tested to 40) | 30 MB |
| 450 MB | almost none | 120 MB | 140 MB | 100 MB |
| 450 MB | ten years | 80–100 MB | 100–120 MB | 80 MB |

- **Restore onto a new, empty phone** worked at every size where the backup worked.
- **Restore over existing data** fails earlier because it first builds a safety copy of the current state. It failed
  before anything was changed (checked: record and file counts identical).
- By reading the code, not run: `BackupArchive.read` refuses more than 500 MB unpacked, and `verify()` uses it, so larger
  backups would be rejected on any phone. Encrypted backups need one more full copy and will fail earlier.
- The app does not set `largeHeap`; a phone app's memory limit is device-specific, typically 256–512 MB.
- Five local copies are kept, so backup storage is five times the data.

### When would a real business hit this?

Files per year = receipt photos + archived invoice PDFs. Sizes are **assumptions** (a PDF cannot be produced in
Robolectric). The likelihoods are C7's judgement, not data.

| Scenario | Per year | Files per year | 200 MB free | 450 MB free | Likelihood |
|---|---|---|---|---|---|
| Low | 150 receipts × 200 KB, 250 invoices × 30 KB | ~38 MB | ~1.3 years | ~3.5 years | 30 % |
| Central | 300 receipts × 400 KB, 500 invoices × 60 KB | ~150 MB | ~4 months | ~11 months | 50 % |
| High | 600 receipts × 800 KB, 1,000 invoices × 100 KB | ~580 MB | ~1 month | ~3 months | 20 % |

A business that only writes invoices (no receipt photos) still collects the PDFs: about 30 MB a year in the central
case, so one and a half to five years.

## 3. Answers of Kontor's provider as one answer (before paging; older module apps still get these)

Limit used: 1,040,384 bytes (1,016 KB). „At risk“ = more than half of it (can fail when other calls run at the same
time).

| Answer (app) | Records in the test | Size | Verdict | Breaks at about | Central year of breaking |
|---|---|---|---|---|---|
| all bank lines (Belege) | 20,000 | 11,339 KB | **breaks** | 1,800 lines | year 1 |
| all time entries (Zeiten) | 10,000 | 6,299 KB | **breaks** | 1,600 entries | year 2 |
| all receipts (Belege) | 3,000 | 2,089 KB | **breaks** | 1,450 receipts | year 5 |
| orders (Zeiten) | 3,000 | 2,074 KB | **breaks** | 1,450 orders | year 5 |
| incoming invoices (Einkauf) | 1,000 | 1,807 KB | **breaks** | 560 invoices | year 6 |
| purchase orders (Einkauf) | 800 | 1,246 KB | **breaks** | 650 orders | year 9 |
| offers (Zeiten) | 1,500 | 998 KB | at risk, just under | 1,500 offers | year 11 |
| customers (Einkauf) | 1,500 | 966 KB | at risk | 1,580 customers | year 11 |
| invoices (Zeiten) | 5,000 | 887 KB | at risk | 5,700 invoices | year 12 |
| appointments, one year (Termine) | 520 | 633 KB | at risk | 830 appointments | only long ranges |
| customers (Zeiten) | 1,500 | 504 KB | fits | 3,000 customers | |
| customers (Termine) | 1,500 | 351 KB | fits | 4,300 customers | |
| all projects (Zeiten) | 600 | 332 KB | fits | 1,800 projects | |

All other answers (open invoices, open bank lines, receipts of one year, articles, suppliers, stock, one week or month of
appointments, entries of one project, contact matching) stay below 210 KB.

„Central year“ assumes the ten-year volume spread evenly. With half that volume the years double; with twice the volume
they halve. Likelihood as above: about 30 % half, 50 % central, 20 % double.

**What the user sees:** `Verbund.call` swallows the error and returns null. Lists stay empty with a note that Kontor did
not answer; saves that need such a read say „Kontor ist nicht erreichbar. Bitte installieren oder
aktualisieren Sie Kontor.“, which is misleading. Einkauf opens a single incoming invoice or order by loading the whole
list, so the detail screens fail too.

**The other direction** (an extra app hands its own data back to Kontor in one call) has the same limit: Zeiten breaks at
about 1,600 projects and hours, Belege at about 1,700 receipts and bank lines. Nothing is deleted in the app, but the
hand-back can never succeed.

## 4. Kontor's own speed with ten years (server JVM)

| Step | Time |
|---|---|
| invoice list: load and build the rows / sort | 0.15–0.5 s / under 30 ms |
| start page summary | 0.6–0.95 s |
| open invoices, customer list | about 0.2 s or less |
| customer search, one typed word (filtered in memory) | under 5 ms |
| tax advisor export, one year, without PDFs | 2–3 s (1.4–1.7 s of it loads all invoices one by one) |
| readable JSON copy inside every backup | 2.3–3 s, 11 million characters |
| Einkauf: incoming invoices (every call reads all XML files again) | 2.6–3.9 s |
| Lager: any call (re-books stock from all documents first) | 0.25–0.65 s |

None of these is a failure, but a phone will be slower: worth watching there are the start page summary, incoming
invoices and the tax export. Screen drawing was not measured.

## 5. Proposed fixes

### Backup (`domain/backup/`) – done by M the same day

1. Write the ZIP straight into a file and copy every file through a small buffer; no map of all files in memory. Write the
   readable JSON with a streaming writer.
2. Verify by reading that file back as a stream. Unpack a restore into a staging folder (the database is already staged).
3. Raise or replace the 500 MB cap (check free storage instead, which still stops a zip bomb).
4. **Decision needed:** encrypted backups. AES-GCM releases data only after checking the whole input, so streaming needs
   separately sealed blocks, which is a new file format (the old one must stay readable).

`largeHeap` or catching the error would only move or soften the crash.

### Paging – built the same day (C7)

**How it works** (`verbund/VerbundPaging.kt`; no schema change, no new dependency, contracts unchanged)

- The module app puts `page.after` (last row id it has) and `page.limit` into the call's **extras**. Kontor answers the
  rows with a larger id, ordered by id, and adds `page.next` to the Bundle when more follow.
- 200 rows per page, 100 for lists with lines; a page also ends after 100,000 characters, because notes have no length
  limit. The app puts the list back into the order it had before.
- **Old and new together:** an older module app sends no extras and gets the whole list as before. An older Kontor
  ignores them and sends everything without `page.next`, so a newer app stops after one call.
- **Between two pages:** ids are never reused (AUTOINCREMENT), so a row added or deleted meanwhile neither doubles nor
  hides another one; a new row comes with a later page.
- **A failed page fails the whole read.** The app shows its normal „no answer“ state, never a part of a list; a read
  that guards a save stops the save.

**Measured with the same ten years** (server JVM)

| List | Rows | Pages | Largest page | Before, one answer | Time, all pages |
|---|---|---|---|---|---|
| Belege: all bank lines | 20,000 | 100 | 114 KB | 11,339 KB | 350 ms |
| Zeiten: all time entries | 10,000 | 50 | 126 KB | 6,299 KB | 177 ms |
| Belege: all receipts | 3,000 | 15 | 139 KB | 2,089 KB | 47 ms |
| Zeiten: orders | 3,000 | 15 | 138 KB | 2,074 KB | 60 ms |
| Einkauf: received invoices | 1,000 | 11 | 197 KB | 1,807 KB | 1.4 s (before 2.3 s) |
| Einkauf: purchase orders | 800 | 8 | 160 KB | 1,246 KB | 146 ms |
| Zeiten: offers | 1,500 | 8 | 133 KB | 998 KB | 34 ms |
| Einkauf: customers | 1,506 | 8 | 129 KB | 966 KB | 42 ms |
| Zeiten: invoices | 5,000 | 25 | 35 KB | 887 KB | 85 ms |
| Termine: two years around today | 528 | 6 | 122 KB | 633 KB (one year) | 162 ms |

Also paged: open bank lines, entries of one project, projects, Zeiten customers, Einkauf suppliers. Receipt parts are
asked for in batches of 200 receipts.

**Gaps**

- **Hand-back** (extra app → Kontor) still breaks at about 1,600 projects and hours or 1,700 receipts and bank lines.
  It must stay one all-or-nothing import, so it should pass a file (`ParcelFileDescriptor` in the extras).
- **A row changed between two pages** can arrive in its old state, or stay out of a filtered list (open bank lines).
  Belege, Zeiten and Termine reload on Kontor's change notice; Einkauf shows it on the next load.
- **Added 24.12.:** Termine customers, Einkauf articles, Lager stock, movements and reorder suggestion, receipt
  corrections and bank statements are paged too. Tested with more than one page, an older partner and a failed second
  page; sizes not re-measured with the ten-year data.
- **Not paged** (bounded by one record's size): the hours of one invoice, one customer's projects and links, one
  receipt's corrections and parts.
- **Einkauf and Termine have no „Kontor did not answer“ notice for a failed read** (Belege and Zeiten do); some of their
  screens show an empty picker or list instead. Screen work, not part of paging.
- A module app that is not updated, with that much data, fails as before.
- **Not measured on a phone:** how long reading 100 pages of bank lines takes there after each change.

## 6. Running the tests again

The paging tests (`Paging*Test`, `*PagingTest`) run with the normal suite. The two load test classes are `@Ignore`d so
it stays fast. Remove that line, then:

```bash
./gradlew :app:testGeneralDebugUnitTest --tests 'de.chc.rechnung.load.*'
```

Tables are written to `app/build/load/results.md` and `backup.md`.

## 7. Not tested

A real phone; screen drawing and scrolling; encrypted backup; automatic backup in the background; writing to a cloud or
folder target; PDF creation; the providers of the extra apps (the Belege and Zeiten hand-over already uses files).
