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
| `testing/.htaccess` | No listing, `X-Robots-Tag: noindex`, blocks `codes*.php`. |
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

**Never commit** `Tester-Links.txt` or a generated `codes.php` that is tied to links you do not keep (the hashes alone are
harmless, but there is no reason to keep them in git). Never put real customer data or tester names in cases.

Results are stored per build: a tester's latest entry for (case, build) is "the" result; earlier entries stay in the log
and in the CSV export.
