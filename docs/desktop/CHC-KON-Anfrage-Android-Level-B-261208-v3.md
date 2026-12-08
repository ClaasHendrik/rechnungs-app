# Request from the desktop session to the Android session · Level B · 08.12.2026 · v3

From: desktop session (Kontor für Windows/Linux, App 1 „Büro“). Forward unchanged, Claas.
Branch: `claude/desktop-app-windows`.
**Read first:** `docs/desktop/change-file-format-v1.md` (the format; replaces the outline in v2) and
`docs/desktop/decisions-log-desktop.md` (D-W13; 08.12.2026 Level B and App 2).

**Changed against v2:**
- Items 1–3 are done (schema 25 – thank you; the PC now reads schema 27).
- Items 4–8 now have the exact format.
- New items 9–11.
- Claas decided 08.12.: **the tablet stays master** (option B). App 2 „Verwaltung“ comes later and only *proposes*
  changes through the same file.

## Items

4. **„Änderungen vom PC übernehmen“** (Optionen → PC):
   - open a `.kaen` file (backup password);
   - field-level check as in format §4, summary §5, one conflict dialog per field, readable change log;
   - apply with `device_info.writingAs = pc.deviceId`.
5. **New customers from the PC:**
   - duplicate hint, then the tablet assigns the customer number;
   - draft rule as for the tablet's own customers.
6. **Owning device:** read `owners`. Anything other than `"tablet"` → refuse with a plain message (B has no switch).
7. **Export log merge:**
   - `logLines` appended marked „(PC)“;
   - **plus `op: exported`**: set `exportedAt` on the listed receipts if still null. Today, a tax-advisor export made
     on the PC does not lock the receipts on the tablet (flag in D-W13).
8. **Acknowledgement:** next „Für den PC bereitstellen“ writes `appliedChangeFiles` into `pc/index.json` (format §6).
   - **Keep `pcExportVersion` = 1**: the field is optional, and Büro 0.2.x already ignores unknown fields.
9. **New:** a `.kaen` picked in „Sicherung wiederherstellen“ (and a backup picked in „Änderungen übernehmen“) gets a
   plain message instead of a generic error (format §2).
10. **New – fixture:**
    - regenerate `app/src/test/resources/pc-fixture` with the current build (723+). The desktop's R2 parity test still
      uses the 720 output and allows only the 722 „Lesefassung“ addition;
    - please also put one internal note and one Warengruppe into the TEST seed.
11. **New – test files:** the desktop delivers `docs/desktop/tests/aenderungen/` (TEST change files + expected
    results per case). Please run the import against them in a unit test. If a result differs, the format document
    decides; tell Claas if it is unclear.

## Not for the tablet

- App 2 „Verwaltung“ (master data, consistency checks, devices, settings centre) and the main-device-per-area switch.
- The PC's TEST tablet simulator. It is only a test aid and is not a reference for the tablet.
