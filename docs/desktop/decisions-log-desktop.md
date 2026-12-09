# Decisions log: Kontor for Windows (desktop session)

> Append-only, same style as `docs/decisions-log.md`: date, decision, who decided, flags. The main log only
> carries a pointer to this file. Branch: `claude/desktop-app-windows` (from `claude/eager-ride-0wcwep`).

## 06.12.2026 · Start of the desktop session; four basics for W1 (Claas)

Claas answered four clarifying questions, each with the recommended option:

- **D-W1 · PDFs come from the tablet.** The tablet adds the PDFs of every finalised document to the "Für den
  PC" file. The PC shows, prints, mails and exports exactly those, so reprints stay identical (GoBD) and
  there is no second renderer. Drafts cannot be printed on the PC. Needs tablet work (request R1 in the
  technical spec).
- **D-W2 · Logic reuse by compiling Android-free files from `app/src` as-is** (no move, no edit). Ports for
  anything that depends on Room or `RechnungApp`. A real shared module (Room 2.7 KMP) is a later,
  coordinated step. Flag: a change in `app/` can break the desktop build. That is intended as an early
  warning.
- **D-W3 · Builds on a GitHub Actions Windows runner**: unsigned portable ZIP with a bundled Java runtime.
  Claas signs and distributes. The workflow file lives in `.github/workflows/`, outside `desktop/**`, as an
  agreed exception. Installer and Store come later.
- **D-W4 · "Kopie" stamp on paper reprints of finalised invoices only.** E-mail, save-as and the
  tax-advisor ZIP use the unchanged original, because a stamp would break PDF/A-3 and ZUGFeRD. To be
  confirmed with the tax advisor (§ 14c UStG).

Proposed in the technical spec, not yet confirmed (part of the "Go"):

- **D-W5 · W1 is read-only**; Stände are kept as the original `.rabk` (encrypted with the backup password,
  re-entered on every open); schema 22–24 supported; version counter for Windows builds starts at 0.1.0.

Status: technical spec draft v1 (`docs/desktop/technical-spec.md`) written. **Waiting for "Go". No code yet.**

## 06.12.2026 · "Go" for W1 (Claas); build setup decisions

- **Go** for W1 as specified, incl. D-W5 (read-only, original `.rabk` kept, password on every open, schema 22–24,
  counter from 0.1.0).
- **D-W6 · `desktop/` is a standalone Gradle build** (`./gradlew -p desktop …`, own `settings.gradle.kts`), not
  `include(":desktop")` in the root. Reason: the root build loads the Android Gradle plugin, which needs the Android
  SDK – not available in this container and unnecessary on the Windows CI runner. Effect: the root
  `settings.gradle.kts` / `build.gradle.kts` stay untouched (fewer merge conflicts with the main session). Deviation
  from technical spec §2, flagged.
- **D-W7 · Network:** this session's default environment blocked `dl.google.com` (Google Maven), which Compose for
  Desktop needs for a few `androidx.*` runtime libraries. Claas approved a personal environment "rechnungs-app"
  allowing that host (06.12.).
- **Shared code went further than planned (D-W2):** the Room entity and model classes (`Entities.kt`, `*Models.kt`,
  `BelegeModels.kt`), `Enums.kt`, `Converters.kt`, `BackupArchive.kt` (decryption!), `DatevExport.kt`,
  `TaxCalculator`, `PaymentEvaluator`, `InvoiceListView`, `Validation` and more compile unchanged from `app/`.
  Room annotations are stubbed in `desktop/src/stubs` (annotations only, no behaviour). Rows are mapped onto the
  tablet's own entity classes by reflection (`RowMapper`). **Request R4 (move enums) is not needed** – `Enums.kt` was
  already separate.
- **Ports** (same package/name as the original so shared files compile against them; marked "DESKTOP PORT"):
  `TaxAdvisorExport` (CSV part verbatim, guarded by a drift test), `Belege` pure helpers, attribute/customer
  snapshot decoders, `CustomerNumbers` constants.
- **Flag 5 of the spec reduced:** the whole Stand is loaded into memory on open; the decrypted temp database is
  deleted right after loading (and leftovers on every start), so plaintext stays on disk for a moment only.

## 06.12.2026 · W1 UI, documents, screenshots, CI

- **UI built** (Compose Desktop, Nordlicht II colours, DM Sans from the app, logos from the website): welcome screen,
  password dialog, data-age band (amber after 7 days), rail with the tablet's areas, and master–detail screens for
  Home, Rechnungen, Angebote, Aufträge, Kunden, Artikel & Leistungen, Belege & Ausgaben, empfangene E-Rechnungen and
  the three-step Steuerberater export. Shortcuts Ctrl+O / Ctrl+F / Ctrl+P.
- **Documents:** the tablet's PDF is rendered in the detail pane (PDFBox) with "Drucken" (one dialog, several
  invoices from the list via checkboxes; "Kopie" stamp on finalised invoices only, D-W4), "Per E-Mail senden"
  (Simple MAPI, fallback: save to `Kontor\Versand` and open Explorer) and "Speichern unter…" (unchanged original).
  Drafts are never printed on the PC – the tablet owns numbering.
- **Received e-invoices:** list + key data + "Original speichern unter…". The readable view (tablet's
  `EInvoiceReader` depends on pdfbox-android) moves to the backlog – flagged in the status report.
- **Screenshots** are rendered headless (`ImageComposeScene`) by `ScreenshotTest` with the TEST Stand at
  1366×768 (2×) and 1920×1080 (125 %), into `desktop/build/shots` (since D-W8: `desktop/buero/build/shots`). They double as a compose smoke test of every
  screen. Fixture PDFs/receipt now look like documents (TEST text only).
- **CI (D-W3):** `.github/workflows/desktop-windows.yml` – windows-latest, runs the tests, `createDistributable`,
  uploads `CHC-KON-App-Windows-<yymmdd>-v<version>.zip` (unsigned, own Java runtime) plus the screenshots. Triggers:
  push to `claude/desktop-app-windows` touching `desktop/**`, and manual dispatch (dispatch needs the file on the
  default branch, so push is the working trigger for now).
- **jlink modules** set explicitly (`java.sql`, `java.naming`, `jdk.crypto.ec`, `java.desktop`, `jdk.unsupported`);
  the Linux distributable was launched under Xvfb and renders – the Windows one still needs a first manual run.
- **Not testable in this container** (manual check on Windows needed): MAPI e-mail with classic Outlook /
  Thunderbird, real printing, Windows file dialogs, the ZIP from CI starting on a clean PC.

## 06.12.2026 · Working rule for the desktop chat (Claas)

- **No limit on clarifying questions in this desktop chat from now on.** The "up to ~4 questions" rule in CLAUDE.md
  is lifted here: ask as many as are needed to complete the next dev run well (still: questions first, wait for
  "Go"). Applies to the desktop session only; CLAUDE.md itself is not changed by this session.

## 06.12.2026 · Road to "on par": Level A first, then Level B (Claas: Go for Level A)

Levels (see chat 06.12.): **A** = everything the tablet has can be seen/used on the PC (read parity); **B** = W2 small
edits with change file and conflict check on the tablet; **C** = PC does everything (not planned; needs W3 + the
"master" decision). Claas: **A now, B later.** A never writes into the Stand, so nothing in A blocks B.

Decisions for the Level A run (Claas, multiple choice):

- **A7 draft PDFs on the PC: postponed** (not in Level A).
- **Request file for the Android session:** Claude writes it (R1 PDFs, R2 TEST file + its tax-advisor ZIP, R3 contract
  log, heads-up on change stamps for B); Claas forwards it unchanged.
- **A2 "Zahlungen": own entry in the navigation.**
- **A6 Excel lists (CSV):** Kunden, Rechnungen, Zahlungen, Belege – **always the whole list** (filters ignored).
- **A8 font:** take the tablet's "Besonders gut lesbar" setting from the Stand **plus** a switch on the PC.
- **A8 help texts:** tablet wording, adapted to mouse/keyboard ("klicken", shortcuts).
- **A3 received e-invoices:** full readable view as on the tablet.
- **A5 e-invoice XML:** only via "Speichern unter…", never as an extra e-mail attachment.
- **A9 export log:** the PC keeps its own log now; merged with the tablet's in Level B.
- **Windows test:** Claas, at the end of Level A (not now). **0.1.0 ZIP is not handed over.**
- **First user's mail program: Thunderbird** → Simple MAPI works if Thunderbird is the default mail program
  (Thunderbird: Einstellungen → Allgemein → "Als Standard festlegen" / Windows default apps). To be covered in help.
- **Signing:** unsigned ZIP is fine for the internal test; certificate/Store decided before the first user gets it.
- **Versions:** Level A finishes as **0.2.0**; intermediate builds 0.1.1, 0.1.2 …

## 06.12.2026 · Level A built on the PC side → 0.2.0

- **A2 Zahlungen** (own area): open / overdue / received, totals, click opens the invoice, Excel list.
- **A3 received e-invoices:** full readable view; `EInvoiceReader` ported (only pdfbox-android → Apache PDFBox 3
  changed), guarded by a drift test. Fixture uses the tablet's own TEST XRechnung sample (read-only).
- **A4 price tables:** grid per table (rows × columns, blocks for a third characteristic), "fehlt" for cells
  without price; products outside every table under "Weitere Artikel".
- **A5 e-invoice XML:** "E-Rechnung (XML) speichern…" next to the invoice/Storno PDF (embedded `factur-x.xml` etc.).
- **A6 Excel lists:** Kunden, Rechnungen, Zahlungen, Belege – whole list, export format (BOM, `;`, CRLF).
  Invoices/payments reuse the export's CSV code, receipts the tablet's Belege CSV. **Drafts are not in the
  invoice list** (no number, not issued) – flagged.
- **A8:** "Ansicht" menu in the top band: font as on the tablet (`ui_font`) / Standard / Besonders gut lesbar
  (Atkinson, tablet's letter/line spacing); one help line per screen (PC wording), switchable; ↑/↓ move the
  selection in the lists. PC preferences in `%LOCALAPPDATA%\Kontor\einstellungen.txt`.
- **A9 PC export log:** same line format and chain hash as the tablet's `ExportLog`; records print, mail, save-as,
  Excel lists and the tax-advisor ZIP; viewable on the Steuerberater screen with an integrity check.
- **Thunderbird** hint in the mail fallback message (set Thunderbird as default mail program).
- **Still open for "Level A done":** A1/R1 on the tablet (Android session), R2 parity check of the tax-advisor ZIP,
  Claas's Windows test. A7 postponed. Version 0.2.0 = PC side of Level A; fixes after R1/R2/test → 0.2.x.

## 06.12.2026 · Level B decisions (Claas, multiple choice + comments)

Start **after Level A is closed** (R1/R2 in, Windows test fixed); version **0.3.0**. The Android side works in parallel.

- **PC edits in B:** customer contact data (incl. completing draft customers), **new customers**, **internal notes**
  on invoices/offers/orders (never printed, never in PDF/e-invoice; visible on PC **and** tablet), **receipts**
  (fields + new receipts). Receipt changes are only valid once the tablet has taken them over (Claas: they need the
  tablet's process to be valid for tax purposes). **Payments on the PC: no.**
- **Invoices vs. receipts clarified:** finalised invoices are already immutable on the tablet and untouched by B.
  Receipts (Belege & Ausgaben) are freely editable on the tablet today. **Decision for the tablet: receipt booking
  fields lock after the tax-advisor export;** later changes become documented corrections (old/new/when/reason).
  To confirm with the tax advisor.
- **Customer numbers:** assigned by the **main device for customers on sync** (Level B: the tablet). Until then the
  PC shows the customer as „neu – Nummer folgt“; PC-created customers are **deletable on the PC until synced**.
- **Main device per area** (Claas: proficient users may pick the main device per area – invoices, customer DB,
  supplier DB …): **prepared now, switch later** (since D-W8: the switch lives in **App 2 Verwaltung only**). Every change in the change file carries the owning device of its
  area; B ships with the tablet as main for everything; the per-area switch (under „Erweitert“, with a safe
  handover) comes with Wi-Fi sync (W3) / App 2. Flag: switching the main device is a handover – the old main must
  stop assigning numbers before the new one starts.
- **Conflicts:** asked per conflict on the tablet in plain words; non-conflicting changes applied automatically.
- **Change file:** own small file, encrypted with the backup password, same transport as the Stand.
- **Unsent changes + newer Stand opened:** ask „senden / behalten / verwerfen“; „behalten“ re-applies on top.
- **One PC** may send changes per tablet in B (others can still view).
- **New receipts on the PC:** all four ways – pick PDF/JPG, drag & drop, scan directly, watch a folder.
  Flag: direct scanning goes through the Windows scanner interface (WIA) and depends on the scanner driver;
  it can only be tested on a real PC with a scanner (Claas).

## 06.12.2026 · D-W8 · Two separate Windows apps; shared core split (Claas, multiple choice)

Claas: "two separate and distinct apps – used by different users, and separate offerings".

- **App 1 „Büro“** (owner/office: look up, print, send, Level B small edits) and **App 2 „Verwaltung“**
  (proficient/admin user: master data, consistency, devices, rights – Windows spec ch. 9) are **two programs**,
  sold separately. Everything built so far (Level A, planned Level B) is App 1.
- **„Main device per area“ switch: App 2 only.** App 1 never shows it and simply follows whichever device is main.
  The Level B change file still carries the owning device per area (prepared, as decided).
- **Code split now, before Level B:** `desktop/core` (Stand file, tablet code reuse incl. `sharedFromApp` sync and
  Room stubs, logic, documents/print/mail, PC export log, ports; **no UI**; `java-test-fixtures` with the TEST
  Stand) and `desktop/buero` (Compose UI, `Main`, screenshots). App 2 becomes a sibling module `desktop/verwaltung`.
  Still one standalone Gradle build (D-W6): `./gradlew -p desktop test`, `./gradlew -p desktop :buero:createDistributable`.
  Packages unchanged (`de.chc.kontor.desktop.*`), so no code was rewritten – only moved; all 37 tests green.
- **Builds and versions:** `CHC-KON-App-Windows-Buero-<yymmdd>-v<ver>.zip` (counter continues: 0.2.0 → 0.2.x);
  App 2 later `CHC-KON-App-Windows-Verwaltung-…` with **its own counter from 0.1.0**. Each app has its own version
  in its module's `build.gradle.kts` (`bueroVersion`).
- **Program identity:** exe/folder `Kontor-Buero`, window title „Kontor Büro <version>“, own installer upgrade id
  (App 2 gets a different one, so the two never replace each other).
- **Flags / open:**
  - Both apps currently would share the data folder `%LOCALAPPDATA%\Kontor` (cached Stände, PC export log,
    preferences). Sharing the cached Stand is probably useful on a PC running both; separate preferences and logs
    may be cleaner. Decide when App 2 starts.
  - The welcome text and footer now say „Kontor Büro“; „Kontor“ itself is still a working name (D46).
  - The 0.2.0 ZIP Claas has is still named `CHC-KON-App-Windows-261206-v0.2.0.zip` (folder `Kontor`); the next
    App 1 build is the first with the new name. Not a new build now – the code split changes no behaviour.


## 06.12.2026 · Tablet build 720 delivered R1–R3 – checked against the PC

The Android session answered on its branch (commit 58d0866, `docs/decisions-log.md` + `app/src/test/resources/pc-fixture/`),
not in chat: „Für den PC bereitstellen“ (pcExportVersion 1), PDF cache, plain `.zip` when no backup password is set,
R3 signature note, fixture step 1 (placeholder PDFs; step 2 with real PDFs after Claas installs 720).

- **Found and fixed on the PC:** the tablet writes the index `file` as a bare name (`invoice-1.pdf`), R1 asked for the
  full entry path (`pc/pdf/invoice-1.pdf`). The PC found no PDF at all. The PC now accepts both; the TEST fixture uses
  the tablet's form. Reminder `number` = invoice number (+ `level`) as the tablet does it – the PC does not display it.
- **R2 parity: passed** on the fixture. The PC's tax-advisor ZIP from the tablet's PC file has the same entries as the
  tablet's own ZIP, identical bytes for every PDF, receipt, statement and XML, and identical CSVs except the creation
  timestamps. Permanent test `TabletFixtureTest` with a copy of the tablet files in `core/src/test/resources/tablet-720`.
- **Still open for Level A:** fixture step 2 (real PDFs, real ZUGFeRD) and Claas's Windows test with a real 720 Stand.
- **Handed over: `CHC-KON-App-Windows-Buero-261206-v0.2.1.zip`** (CI run 47667743085, commit ac0c708; embedded
  BuildInfo 0.2.1 verified; PE32+ exe `Kontor-Buero.exe`) plus `CHC-KON-TestStand-Windows-261206-v2.zip` (tablet 720
  fixture, placeholder PDFs). Artifact host varies per run (sa1, sa19 so far) – each new one needs Claas's approval.

## 06.12.2026 · Final tablet build 720 checked (commit 51da135)

- The Android session changed the index `file` to the full entry path (`pc/pdf/…`), as R1 asked, and regenerated the
  fixture. The PC accepts both forms (0.2.1), so the PC needs no change and works with either 720 variant.
- All 39 desktop tests green against the final 720 app sources (shared files compile, ports have not drifted) and
  the regenerated fixture; R2 parity still holds. Fixture copy in `core/src/test/resources/tablet-720` updated.
- **Flag for Claas:** the tablet code changed after the first 720 commit but `versionCode` stayed 720. If the earlier
  720 already reached a device, two different builds now share one number (CLAUDE.md rule) – worth checking with the
  Android session. For the PC it does not matter.

## 08.12.2026 · D-W9 · Linux build of App 1 Büro (Claas, multiple choice + comments)

- **Why:** Claas runs Linux (Manjaro KDE/Plasma) and wants to test UI and workflow there first – "mostly for my own
  purpose and fun"; Windows stays the product and still needs its own test (print, mail via MAPI, scaling).
- **No port needed:** Windows and Linux are built from the **same code**; every feature lands in both builds at once.
  Only the OS layer differs: `core/platform/Os.kt` (data folder, opening a folder, e-mail).
- **Scope:** Büro now; App 2 Verwaltung on Linux decided later.
- **Systems:** Manjaro KDE (Claas), Ubuntu and Linux Mint equally; Fedora lowest priority (untested). 64-bit x86.
- **Packages:** `.tar.gz` (app folder with own Java runtime, every distro – the one for Manjaro) **and** `.deb`
  (Ubuntu/Mint, installs to /opt/kontor-buero with menu entry). The .deb is built on **Ubuntu 22.04** in CI so it also
  installs on 22.04/Mint 21 (a .deb built on 24.04 needs the new `t64` package names). The .tar.gz brings
  `kontor-einrichten.sh`: start-menu entry for the current user, no admin rights, `--entfernen` removes it.
- **Versioning:** one counter for both systems (same code = same number): `CHC-KON-App-Linux-Buero-<yymmdd>-v<ver>`.
  First Linux build 0.2.2.
- **E-mail on Linux:** Thunderbird (or Betterbird) `-compose` with the PDF attached; else the desktop default via
  `xdg-email` (KMail, Evolution …); else save + open folder (`xdg-open`), as on Windows.
- **Data folder:** `$XDG_DATA_HOME/Kontor`, normally `~/.local/share/Kontor` (Windows unchanged: `%LOCALAPPDATA%\Kontor`).
- **Texts:** footer says „für Linux“/„für Windows“; the „Stand zu neu“ message no longer names Windows.
- **Checked here:** 43 tests green (incl. fake Thunderbird/xdg-email); the packaged program starts on a virtual
  Linux screen (software rendering) and shows the start screen; the menu script writes a correct entry.
- **Flags:** printing uses Java's own print dialog on Linux (not the KDE one) – works via CUPS, looks plainer.
  Screen scaling on KDE: if text looks too small, start with `GDK_SCALE=2`; to be checked on Claas's PC. Wayland
  sessions run the app through XWayland (normal for Java). No .deb maintainer address set (none invented).

## 08.12.2026 · D-W10 · Linux installers: Arch package + install script (Claas: "both")

Claas expected an installer with start-menu entry; the .tar.gz (unpack-and-run) only had a separate menu script,
and the .deb (a real installer) does not fit Manjaro (pacman/Pamac; `dpkg`/`apt` on Arch bypass pacman and cannot
resolve Ubuntu dependency names). Decision: both of
- **Arch/Manjaro package** `CHC-KON-App-Linux-Buero-<yymmdd>-v<ver>.pkg.tar.zst`: double-click opens Pamac; installs to
  /opt/kontor-buero with menu entry „Kontor Büro“ (Büro) and icon; uninstall/update via Pamac. Built in CI with
  makepkg inside `archlinux:base-devel` (`packaging/linux/arch/PKGBUILD`), then test-installed, started on a virtual
  screen, and removed again.
- **Install script in the .tar.gz** `kontor-installieren.sh` (replaces `kontor-einrichten.sh`): copies the program to
  `~/.local/share/kontor-buero`, menu entry + icon for the current user, no admin rights; run again from a newer
  folder to update; `--entfernen` removes program + entry; data in `~/.local/share/Kontor` is never touched.
  Refuses while the app is running; warns if a system package is also installed (two menu entries).
- **.deb:** menu name fixed to „Kontor Büro“ (jpackage wrote „Kontor-Buero“) by `packaging/linux/fix-deb.sh`; CI now
  test-installs it on Ubuntu 22.04, starts it, removes it.
- **Taskbar icon:** all menu entries carry `StartupWMClass=de-chc-kontor-desktop-MainKt` (measured on the running app),
  so KDE/GNOME match the window to the Kontor icon.
- Found while testing: the install script aborted silently before its final message on systems without KDE's
  `kbuildsycoca` – fixed before any hand-over.
- Version **0.2.3** (packaging changes only; app code as 0.2.2).
- **CI test install caught a .deb problem:** jpackage's postinst calls `xdg-desktop-menu`, which aborts the whole
  installation where no writable menu directory exists. `fix-deb.sh` now ships the menu entry (shared
  `packaging/linux/kontor-buero.desktop`, same as Arch) and icon as normal package files under /usr/share and replaces
  postinst/prerm by cache refreshes that never fail. Nothing from the failed run was handed over; 0.2.3 stays.
- **Handed over 08.12.: 0.2.3 for Linux** (CI run 48017369995, commit 8d0c123, all three jobs green incl. test
  installs on Ubuntu 22.04 and Arch): `CHC-KON-App-Linux-Buero-261208-v0.2.3.pkg.tar.zst` (Manjaro/Pamac),
  `….tar.gz` (any distro, `kontor-installieren.sh`), `….zip` (contains the `.deb`). Embedded BuildInfo 0.2.3 verified
  in all three. Windows 0.2.3 built in the same run, not handed over. Artifact hosts approved so far: sa1, sa19,
  sa30, sa10.

## 08.12.2026 · D-W11 · Test cases, test page with stored results, „Erste Schritte“ (Claas, multiple choice)

- **Test cases** for all of App 1 Büro: `docs/desktop/tests/testfaelle-buero.json` (49 cases, 11 areas, stable IDs
  like `RE-05`, steps, expected result, screenshot, what a case needs). Source of truth; checked against the code
  (labels, sort options, help texts). Installation cases were not chosen for now.
- **Test page = Claude artifact** „Testprotokoll Kontor Büro“ (private to Claas; slug
  `5b495852-d4d0-4b84-8395-cb11efb7a254`): per case Bestanden/Fehler/Blockiert, note, optional screenshot upload; the
  tester picks the system (Windows, Manjaro/Arch, Ubuntu/Mint, Fedora, other). Results are stored with the page
  (`db` collection `ergebnisse`, one document per version × case × system; read view, write interact) – no file to
  send back. The page shows each case's result from the previous build (red dot on the progress grid = failed last
  time) and has a „Zusammenfassung kopieren“ fallback. Without storage it falls back to the browser only and says so.
- **Every build:** `./gradlew -p desktop :buero:test` (screenshots) → `python3 desktop/tools/testseite/erzeugen.py`
  → republish the page folder `desktop/buero/build/testseite` to the same slug (version + date + screenshots update,
  results stay). Before building, read the stored results (`db_query` on `ergebnisse`, current version) and fix
  Fehler/Blockiert first; record the summary in `docs/desktop/tests/ergebnisse-<version>.md`.
- New screenshot states for the page: 18–24 (cancelled invoice, Stornorechnung, help off, customer list, offers
  list, receipts list, welcome screen with recent Stände).
- **„Erste Schritte“** (Claas: now, short): `docs/desktop/handbuch/erste-schritte-buero.html`, rendered with
  `node desktop/tools/handbuch/pdf.js <out.pdf>` (embeds DM Sans from the app's fonts, current screenshots, version).
  3 pages: installing per system, getting a Stand, areas, print/mail/save, keys, data, troubleshooting. Marked as
  test version. To be revised when Level A is closed.
- Noticed while writing (nit, not fixed yet): at 1366×768 the „E-Rechnung (XML) speichern…“ link in the invoice
  detail wraps into three lines next to the buttons.

## D-W12 — Windows installer (.msi), Büro 0.2.4 (08.12.2026)

Claas: "go" for Level A items 1, 4, 6.

- **Installer:** per-user MSI from Compose/jpackage (WiX fetched by the Gradle plugin in CI).
  - No admin rights. Start-menu group „Kontor“ and a desktop shortcut.
  - Own upgrade UUID, so a newer MSI replaces the older one. Uninstall via Einstellungen → Apps.
  - The data folder `%LOCALAPPDATA%\Kontor` stays on uninstall (on purpose).
  - The portable ZIP stays as an alternative.
  - CI installs the MSI quietly, checks the exe and the start-menu link, uninstalls, and checks that the files are gone.
- **MSI version mapping:** MSI requires MAJOR > 0, and an MSI upgrade only works if the version rises.
  - Rule: MSI version = our version with MAJOR + 1 (0.2.4 → 1.2.4; a later 1.0.0 → 2.0.0). This is monotonic forever.
  - **Flag:** Windows „Apps“ shows 1.2.4 while the app itself shows 0.2.4. This is acceptable for test builds; to revisit before release (e.g. move to 1.x then).
  - The old hack (all 0.x → 1.0.0) would have blocked upgrades.
- **Flag:** the start-menu/app name is the jpackage package name „Kontor-Buero“ (no umlaut/space, which is safer for paths).
  - Decide before release whether „Kontor Büro“ is worth the packaging risk.
- **Unsigned:** SmartScreen still warns („Weitere Informationen → Trotzdem ausführen“).
  - Smart App Control (new Windows 11 installs) may block unsigned apps entirely; only code signing fixes that (item 2, open).
- **Icon:** a multi-size `.ico` (16–256 px), rendered from the website logo SVG (`packaging/windows/kontor-buero.ico`).
- **Item 4:** document buttons now in a FlowRow.
  - At 1366×768 the „E-Rechnung (XML) speichern…“ link moves whole onto its own line instead of wrapping into 3 lines.
  - New screenshot 25 (1366 wide, tall) shows it.
- **Item 6:** „Erste Schritte“ v2 describes the MSI install, update and uninstall. New test cases INST-01..03.

## D-W13 — Büro 0.2.5: parity with tablet 723 (08.12.2026)

Found while preparing Level B: Büro 0.2.4 only accepted DB schema ≤ 24. The tablet is at **schema 27** (721: change stamps
and internal notes, 722: postalConfirmed, 723: catalogGroup). So a Stand from today's tablet would have been refused
(„Dieser Stand ist neuer …“). Level A fix → **0.2.5 for Windows and Linux**.

- **Merged `claude/eager-ride-0wcwep` into `claude/desktop-app-windows`** (40 commits) so the shared code compiles
  against the current tablet sources. Nothing was edited in `app/**`, and nothing was pushed to the tablet branch.
- `MAX_DB_VERSION` = 27. The TEST Stand is now built from the tablet's real schema-27 JSON.
- **Tablet 722 parity:**
  - The e-invoice plausibility check is **shared code**. `EInvoicePlausibility.kt` is compiled with one mechanical
    import rewrite (`BusinessSettings` → `DesktopSettings as BusinessSettings`, done by `syncShared`).
  - `PostalDirectory.kt` is shared too: `android.content.Context` is stubbed, and the PLZ data comes from the tablet's
    `assets/plz` as classpath resources.
  - The „Lesefassung“ is ported to PDFBox (`ReceivedPrintView`, DM Sans). It keeps the same content, wording, file name
    and geometry. A drift test checks every text literal of the tablet renderer.
  - In the e-invoice view: plausibility card and „Lesefassung drucken“.
  - In the tax-advisor ZIP: `…_Lesefassung.pdf` next to each XML-only e-invoice, plus the tablet's README sentence.
- **Tablet 721/723 parity:**
  - „Interne Notiz“ card on invoices, offers and orders (read-only, tablet wording).
  - Product list grouped by Warengruppe (`CatalogGroups.kt` shared).
- **R2 fixture:** the tablet's `pc-fixture` is still from 720, so its ZIP has no Lesefassung. The parity test allows
  exactly that addition (1 PDF + 1 README sentence).
  - **Request for the Android session:** regenerate `app/src/test/resources/pc-fixture` with build 723+.
- **Flags:**
  - The PC's tax-advisor export does **not** set `exportedAt` on the tablet's receipts, because the PC never writes into
    the Stand. Receipts exported from the PC are therefore not locked on the tablet. This will go into the Level B
    change file as an „exported on PC“ event.
  - Shot 26 / test cases START-11, RE-10, BE-04, ST-04, AR-03 added.

## 08.12.2026 · Level B and App 2: Claas's decisions (multiple choice)

- **Order:** Büro Level B first (0.3.0-preN, **Linux only** until the workflow is tested; no Windows builds handed
  over in between; Windows stays on 0.2.x for Level A fixes). Then **App 2 Verwaltung** (`desktop/verwaltung`, own
  counter 0.1.0-preN, Linux first).
- **Master question (spec ch. 9): option B, the main tablet stays master.** The PC is a more comfortable editor of
  the tablet's data; every PC change goes back as a change file and is checked on the tablet. The per-area
  main-device switch (prepared in B) lives in App 2.
- **App 2 first build covers all four areas:** master data, consistency checks, devices + main device per area,
  settings centre.
- **Receipts on the PC (Level B):** all four ways in the first Linux builds: pick a file, drag & drop, watch a folder,
  scan directly (Linux: SANE/`scanimage`; Windows later: WIA).
- **Tablet side:** a **TEST-only tablet simulator** on the PC applies a change file to a TEST Stand, conflicts
  included, so the round trip can be tested before the Android import exists.
- **Flag:** "settings centre … pushed to all devices" and "main device per area" under option B mean App 2 *proposes*
  changes that the tablet applies. Under B, App 2 never owns data. This keeps App 2 inside the same change-file
  mechanism.

## 08.12.2026 · D-W14 Büro 0.3.0-pre1: Level B, Linux only

- **Scope (all in one step, Claas: „go“):** PC edits of customer contact data and new customers (tablet form rules:
  name, PLZ format, PLZ↔Ort check with „Meine Eingabe ist richtig“, draft only for new/draft customers), internal
  notes on invoices/offers/orders, receipt fields and new receipts; change file `.kaen` (format v1 + `cid`); area
  „Änderungen“ with discard; decision „senden / behalten / verwerfen“ when a newer Stand meets unsent changes;
  TEST-only tablet simulator incl. simulated conflicts with per-field choice.
- **Receipts, all four ways:** file dialog (multi), drag & drop anywhere on the window (a dropped `.rabk` opens as
  Stand), watched folder (poll every 3 s, files older than 2 s, remembered in `Aenderungen/ordner-uebernommen.txt`
  once captured or rejected), direct scan via SANE `scanimage` (PNG, 200 dpi, colour; clear message when missing).
  All four end in the same receipt form; „Später“ keeps the file in „Noch nicht erfasst“ (memory only).
- **Storage:** `<home>/Aenderungen/<tablet device id>/offen.json` + `dateien/`; `<home>/geraet.txt` holds the PC id.
  The Stand's password stays in memory only (encrypts the change file, feeds the simulator).
- **Exported receipts:** booking-field changes need a reason (tablet rule); the PC's own tax-advisor export queues an
  `exported` change for the receipts in the period; the PC's export-log lines travel as `logLines`. Saving the change
  file itself is logged on the PC only (otherwise every save would create a new pending line).
- **Reconcile:** by `cid`; the „tablet kept its value“ message is computed per field against the new Stand, because
  the acknowledgement is per record.
- **Versions:** `0.3.0-pre1`; deb `0.3.0~pre1`, Arch `0.3.0pre1` (both sort before 0.3.0), MSI `1.3.0` (Windows
  built by CI but not handed over).
- **Fixture:** TEST receipt 1 now has `exportedAt` (exported-receipt cases).
- **Flags / gaps:**
  - The Android import does not exist yet; the TEST simulator is the only counterpart. Shared test files (format §8)
    are not created yet.
  - Simulator does not merge log lines into the tablet's log (it only reports them).
  - The receipt inbox („Später“) is not persisted; watched-folder files come back after a restart, picked/dropped/scanned
    ones do not.
  - Watched folder: polling, not a file-system watcher (simple and reliable on network shares; up to ~5 s delay).
  - Scan settings (dpi, colour) fixed; taste-level → candidate for a setting later.
  - Windows: no scanning (WIA) yet; Level B is not handed over for Windows until Claas has tested on Linux.

## 08.12.2026 · D-W15 Büro 0.3.0-pre2: open changes encrypted at rest

- **Gap closed:** pre1 kept the PC's open changes (`offen.json`) and new receipt files in plain text, unlike the
  encrypted Stände (spec §7 "data at rest").
- **How:** a random 256-bit data key per tablet folder (`Aenderungen/<tablet>/schluessel.bin`), wrapped with the
  Stand's backup password in the RAPPBAK1 format (PBKDF2 once per session). `offen.kpen` and every file in `dateien/`
  are AES-GCM sealed with that key (`KPEN1` + 12-byte IV). pre1 plain files are sealed on the first load.
- **Password changed on the tablet:** the next Stand opens with the new password; the PC asks once for the previous
  one and re-wraps the key („Passwort unbekannt – verwerfen…“ as the way out).
- **Unencrypted TEST Stände:** stay plain (`offen.json`); they never overwrite sealed changes of the same tablet.
- **Still plain (flag):** the PC export log (`protokoll/export-protokoll.txt`, file names and e-mail recipients) and
  the watched-folder list (paths only). Same as the tablet's own log; candidate for sealing later.
- Version 0.3.0-pre2 (deb 0.3.0~pre2, Arch 0.3.0pre2).

## 08.12.2026 · D-W16 App 2 „Verwaltung" 0.1.0-pre1 + change-file format v2; Büro 0.3.0-pre3

- **Brief (Claas):** „build app 2 as far as possible and simulate the missing tablet information / inputs / data".
  Everything the tablet cannot do yet is played by the TEST tablet simulator, under option B (tablet stays master).
- **New module** `desktop/verwaltung` (own counter 0.1.0-preN, Linux first; own MSI upgrade id for later Windows
  builds). Shared code moved out of Büro: `:ui` (theme, components, form fields, brand resources), customer form rules
  (`CustomerForm`, core), the simulator's preparation incl. conflict staging (`TabletSimulator.prepare`, core).
- **Screens:** Prüfen (data check), Kunden (table, multi-select, bulk edit, merge, CSV import with preview, duplicate
  hints), Artikel, Einstellungen, Geräte, Änderungen (+ TEST simulator). No documents/printing – that stays Büro.
- **One PC = one sender:** Büro and Verwaltung share the Stand store, the PC id and the pending changes (one file per
  tablet). Every change re-reads the store first (`ChangeSession.reload`), so two open apps do not overwrite each
  other. The pending file carries `storeVersion` 2; an app that finds a newer or unreadable one refuses it
  (`PendingStore.Unreadable`) instead of treating it as empty.
- **Format v2** (spec §9 in change-file-format-v1.md): `product` update/create (name, description, unit + unitId,
  price, tax rate, group – no revision, so the tablet compares old values), `settings` update (one virtual record,
  keys of settings.json; not numbering, not Kleinunternehmer, not app options), `merge` of customers,
  `devices` + `owners` in `pc/index.json`. A file without v2 content is still written as `formatVersion` 1, so Büro's
  files stay readable by a v1 tablet import.
- **Merge rule (proposal, GoBD):** offers, orders and draft invoices move to the kept customer; issued invoices stay
  with the customer they were written to, because the tablet renders an invoice's address from the customer record
  (no address snapshot on `Invoice`). A dropped customer with issued invoices therefore stays; ack `partial`,
  `why: issuedInvoices`. **Flag:** the cleaner fix is an address snapshot on issued invoices on the tablet – asked in
  the Android request.
- **Checks (Prüfen):** customer drafts/incomplete/PLZ↔Ort/e-mail/phone/no number/duplicate numbers, likely duplicates
  (same name after folding legal forms and umlauts, same e-mail, same phone, same address + shared name word),
  invoice-number gaps per year and series (all years), drafts older than 30 days, orphaned rows, receipts without file,
  months without bank statement (last 12 finished months), Stand older than 7 days, unsent changes older than 3 days.
- **CSV import:** UTF-8 (BOM or not) or Windows-1252, separator `;` `,` or tab, loose German headers; one-column
  street „Waldweg 3" is split. Rows breaking hard rules cannot be taken; missing address parts → draft; likely
  duplicates start unticked. Old customer numbers are never taken over (the tablet numbers); optional „Alte
  Kundennummer: …" line in the notes (default on – taste-level, could become a setting).
- **Büro 0.3.0-pre3:** same features as pre2 plus the shared store/v2 awareness. **pre2 is not handed over**: it
  cannot read Verwaltung's changes and would overwrite them. **Büro pre1 (delivered) has the same problem – Claas must
  update Büro to pre3 before using Verwaltung.**
- **Flags / gaps:**
  - The tablet import for v2 does not exist; the simulator is the only counterpart (Android request
    `CHC-KON-Anfrage-Android-Format-v2-261208-v1.md`).
  - Main device per area is shown, not switchable: under option B the tablet decides; whether a PC may ever own an
    area is an open question to the tablet side.
  - Price-table cells (products with attribute values) are listed as a count only; editing them stays on the tablet.
  - Bulk edit covers country, city, PLZ, Leitweg-ID and „append to notes" only.
  - Verwaltung reuses Büro's icon for now (own icon still to design).

## 08.12.2026 · D-W17 Windows builds of Büro 0.3.0-pre3 and Verwaltung 0.1.0-pre1 (Claas: „go")

- **Same code as the Linux builds handed over today**, so the version numbers stay (a version is a code state; only
  the CI file changed). MSI versions: Büro 1.3.0, Verwaltung 1.1.0 (D-W12 mapping).
- **CI:** new job `windows-verwaltung` (ZIP + per-user MSI, own upgrade id). Both Windows jobs now also start the
  installed app and check it is still running after 20 s (before: install/uninstall only).
- **Windows gaps (flag):**
  - No direct scanning (WIA) – the scan button explains the other three ways (file, drag & drop, watched folder).
  - Verwaltung uses Büro's icon (no own icon yet), so the two start-menu entries look the same apart from the name.
  - **MSI pre-release versions:** every `0.3.0-preN` maps to MSI 1.3.0. The first install is fine (1.2.x → 1.3.0),
    but a later pre4 with the same MSI version may not replace pre3 in place. Fix with the next pre bump: MSI build
    field = patch × 100 + preN (release = patch × 100 + 99), e.g. 0.3.0-pre4 → 1.3.4, 0.3.0 → 1.3.99,
    0.3.1 → 1.3.199 – monotonic. Until then: uninstall the old pre version before installing a new one.
  - „Erste Schritte – Verwaltung" describes the Linux install only; the Windows install is the same as Büro's
    (Büro guide, MSI section).
  - Still unsigned (SmartScreen warning, Smart App Control may block).
- **Handed over:** `CHC-KON-App-Windows-Buero-261208-v0.3.0-pre3` and `CHC-KON-App-Windows-Verwaltung-261208-v0.1.0-pre1`
  (.msi + .zip each; CI run 48164131443, commit 5a3c123, all 6 jobs green incl. install → start 20 s → uninstall;
  embedded BuildInfo 0.3.0-pre3 / 0.1.0-pre1 verified; PE32+ exes). Artifact host sa4 added to the allowlist.
