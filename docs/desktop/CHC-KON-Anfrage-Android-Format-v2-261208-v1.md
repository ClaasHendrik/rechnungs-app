# Request from the desktop session to the Android session · change-file format v2 · 08.12.2026 · v1

From: desktop session (Kontor für Windows/Linux, App 2 „Verwaltung“). Forward unchanged, Claas.
Branch: `claude/desktop-app-windows`.
**Read first:** `docs/desktop/change-file-format-v1.md` §9 (format v2) and `docs/desktop/decisions-log-desktop.md`
(D-W16).

**Builds on** `CHC-KON-Anfrage-Android-Level-B-261208-v3.md` (items 4–11: the v1 import). Nothing there changes.
v2 only adds change types. The PC writes `formatVersion: 2` only when a file contains them. Büro's files stay v1.

**What exists on the PC side:**
- Kontor Verwaltung 0.1.0-pre1 writes all of this.
- A TEST-only tablet simulator on the PC applies it the way described below
  (`desktop/core/.../changes/TabletSimulator.kt`).
- The simulator is a test aid, not the reference. Where the Android import needs to differ, tell Claas and the format
  document gets changed.

## Items

12. **Version gate:**
    - a v1-only import refuses a `formatVersion: 2` file as a whole, with a plain message („Diese Datei ist neuer als
      die Tablet-App – bitte aktualisieren“);
    - it never applies part of the file.
13. **Products (`entity: "product"`, update and create, §9.1):**
    - fields: `name`, `description`, `unit` + `unitId` (together), `defaultUnitPriceNet` (decimal string),
      `defaultTaxRate` (enum name), `catalogGroup`;
    - no revision: decide per field by `old`. Equal to the tablet's value → apply; otherwise a conflict, same dialog as
      for customers;
    - price-table cells are never sent.
14. **Settings (`entity: "settings"`, id 1, §9.2):**
    - the field names are the keys of `settings.json`;
    - same per-field check by `old`;
    - the PC never sends numbering, `isKleinunternehmer` or app options. Please refuse them if they ever appear.
15. **Customer merge (`op: "merge"`, §9.3):**
    - offers, orders and **draft** invoices move to the kept customer;
    - merged customers without issued invoices are deleted;
    - those with issued invoices stay;
    - ack `partial` / `why: "issuedInvoices"` / `keptIds`.
    - **Question:** issued invoices take their address from the customer record (no snapshot on `Invoice`). That is why
      the PC proposes keeping such customers. Would you rather store an address snapshot on finalising (also good for
      GoBD on its own)? Then a merge could move everything. Please decide with Claas.
16. **Device list (`pc/index.json`, §9.4):**
    - write `devices` (this tablet plus every PC whose change file was applied; label/app from the file's `pc` block,
      `lastSeen`);
    - write `owners` (all `"tablet"` today).
    - **Question:** should another tablet of the business (second number series) appear too, if this tablet knows it?
17. **Duplicate hint on new customers (item 5)** – the PC now uses these rules (`desktop/core/.../domain/DataCheck.kt`,
    `Duplicates`). Using the same rules on both sides avoids „the PC said duplicate, the tablet did not“:
    - same name after folding umlauts and dropping legal forms (GmbH, UG, e. K. …);
    - same e-mail;
    - same phone (last 8 digits);
    - same address plus a shared name word.
18. **Test files:** the v2 cases join `docs/desktop/tests/aenderungen/` (item 11) once they exist. Until then, the
    desktop tests in `desktop/core/src/test/kotlin/de/chc/kontor/desktop/FormatV2Test.kt` show the expected results.
