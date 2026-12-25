# Web test protocol ("running protocol")

Hosted by Claas on his own STRATO webspace under a hidden `/testing/` folder (decisions log, 15.12.2026).
General for all testers; testers are identified only by a pre-assigned number in their personal link.

## Files

| Path | What |
|---|---|
| `faelle-quelle.json` | Master list of cases + info pages. **Ids and numbers are permanent.** |
| `nummern.txt` | Append-only ledger of every id/number ever published; `build.py` refuses to drop or renumber one. |
| `img/`, `img/phone/` | Screenshots (tablet / phone). New ones come from the Robolectric guide tests, e.g. `app/src/test/.../guide/Guide735Test.kt` (phone shots are prefixed `phone__`; convert PNG → JPG into these folders). |
| `testing/index.html` | Single-page UI (tester view + admin view). System fonts only, no external requests. |
| `testing/api.php` | PHP 8 storage API. One JSON file per tester in `daten/`; saves **append** to a log, never overwrite. Creates `daten/` + deny-all `.htaccess` itself. |
| `testing/.htaccess` | No listing, `X-Robots-Tag: noindex`, blocks `codes*.php`; `index.html` and `faelle.json` are never served from a stale cache. |
| `build.py` | Assembles the upload folder. `--codes N` only for the first install (writes `codes.php` with SHA-256 hashes and `Tester-Links.txt` next to `testing/`). |
| `hochgeladen.json` | SHA-256 of every file as it is on the server. Update packages contain only files that differ (Claas 17.12.: copy "everything" in FileZilla without risk). Updated by each `build.py` run unless `--dry`. |
| `Anleitung-Hochladen.txt` | German upload guide for Claas (goes into the zip). |

## Workflow for a new build

1. Add new cases to `faelle-quelle.json` with the next free `TF n`, `"since": "<build>"`, `"section"`.
   Set `"app"` for cases of an extra app (`belege`, `zeiten`, `scanner`, `einkauf`; missing = Kontor, `"alle"` = shown
   under every app chip). Extra-app screenshots: `ProtocolShotsTest` in each module → `<module>/build/protocol-shots/{phone,tablet}/`.
2. Outdated case: set `"active": false, "retired": "<build>"` (optional `"retiredNote"`). Never delete, never renumber.
3. Set top-level `"build"` / `"app"`. Update the "Vor dem Start" info page (version number).
4. `python3 tools/testprotokoll/build.py <out>` (changed files only; check `Geaenderte-Dateien.txt`) → zip `<out>/testing` as `CHC-KON-Testprotokoll-Web-Update-<yymmdd>-v<n>.zip`.
5. Commit `faelle-quelle.json`, `nummern.txt`, new images.

**Never commit** `Tester-Links.txt` or a generated `codes.php` that is tied to links you do not keep (the codes are
short: with enough computing power a link can be worked out from its hash, so the hashes must stay private, too). Never put real customer data or tester names in cases.

## Since build 771

- **Saving by itself:** the page saves 2.5 s after typing stops, at once when a result is picked or the case is left, and
  keeps unsent text in the browser (`localStorage`) until the server has it. One visit = one log entry that grows
  (`sid`). A new entry starts when less than half of the old text is left or another device wrote in between. Each save
  carries a rising number (`n`): one that arrives late is ignored. Unsent text is kept per visit, so tabs and builds
  don't mix. In the same browser the time of typing decides which text counts (`br`, `at`). Known limit: text typed
  without a connection on ANOTHER device counts from the moment it arrives, not when it was typed.
- **Attachments:** `a=datei` (raw body, tester code in header `X-Code`), `a=dateiweg`, `a=bild`. Type by content, not by
  name: pictures, PDF, text, ZIP, MP4. Files live in `daten/anhang/<nr>/` (denied from outside); a tester reads only
  their own, the admin all. Photos are shrunk in the browser, which also drops location data; videos, and HEIC
  photos the browser can't read, are kept as they are, location included (the page says so). Limits: 12 MB per file, 400 MB
  per tester, 3 GB together. The page sends the code in a header, so picture addresses never contain a link.
- **`area`** per entry (`app`, `text`, `seite`; optional) and the CSV columns „Betrifft“ and „Anhang“ (last columns).
- **`"site"`** at the top level of `faelle-quelle.json` must equal `SITE` in `index.html`; raise both when `index.html`
  changes. An open old page then offers „Neu laden“.
- **`"vorher"`** per case (`apps`, `einstellungen`, `faelle`, `hinweis`) feeds the box „Vorher“; leave it out if nothing is needed.

Results are stored per build: a tester's latest entry for (case, build) is "the" result; earlier entries stay in the log
and in the CSV export.

**Checks before a change of `testing/` goes out:** `checks/browser-check-1.js` to `-3.js` (Playwright) against local copies on
ports 8771, 8773 and 8774 (`PHP_CLI_SERVER_WORKERS=4 php -S`), with a `codes.php` for TEST links and a copy of real-looking
TEST results in `daten/`. For 2 and 3 the copy of `api.php` waits three seconds when a text ends with „LANGSAM“; 3 also needs
the page as it was before the change as `alt.html`. Never run them against the live server.
