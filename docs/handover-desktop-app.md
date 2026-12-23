# Handover — Kontor for Windows (desktop app)

> For the session that builds the Windows app, working **in parallel** with the main (Android) session.
> Read `CLAUDE.md`, `docs/decisions-log.md` (in full) and `docs/dev-environment-setup.md` first — this file assumes them.
> Product spec: `docs/spec/CHC-KON-Spezifikation-Windows-App-261206-v1.md` (Claas has it as PDF/Word too).

## 1. Purpose

A Windows companion to the Android app. **App 1 "Büro"** (the development focus, Claas 06.12.2026): the non-technical
owner looks things up, prints, sends, exports for the tax advisor and makes a few small corrections at a PC.
**App 2 "Verwaltung"** (master data, consistency, devices, user rights) is an outline only; its central question
(which device is "master") is **open and to be discussed with Claas — do not design it ahead**.

## 2. Current state

Nothing built. The Android app is at 0.9.6 / build 719 (DB schema 24, backup format 2). Build 720 is in progress in the
main session (start screen, app icon, labels, possibly invoice-number formats and a bank-file export).

## 3. Decisions already made (Claas, 06.12.2026)

- Data path in phases: **1 file** (the existing encrypted backup file goes to the PC; edits come back as a change
  file) → **2 local Wi-Fi** → **3 the user's own cloud folder, opt-in only**. No Kontor server, ever.
- App 1 may make **small edits** (customer contact data, internal notes, receipt fields, new customers from a
  reserved PC number range) and needs a consistency mechanism (spec chapter 5: change stamps, field-level check on
  the tablet, plain-language conflict dialog). The tablet stays the "Hauptgerät" for App 1.
- App 1 never issues numbers, never changes finalised documents, never deletes.
- Spec format: product spec delivered; a technical spec is the natural next step (your first deliverable, see §8).

## 4. Proposed technical approach (proposals — confirm with Claas before building)

- **Kotlin + Compose for Desktop (JVM)** in a new Gradle module `desktop/` in this repo. On the JVM, `java.time`,
  `BigDecimal`, `javax.crypto` and `java.util.zip` all work, so **no Kotlin-Multiplatform refactor of the Android
  code is needed for App 1**. A later shared module (domain logic for Android/Windows/iOS) is a separate,
  coordinated step — see §5.
- **Reading data (Phase 1):** decrypt the `.rabk` file exactly as `app/src/main/java/de/chc/rechnung/domain/backup/BackupArchive.kt`
  documents it (magic `RAPPBAK1`, PBKDF2-HMAC-SHA256 with the iteration count from the header, AES-256-GCM, header
  authenticated). Inside: `manifest.json`, `database/rechnungen.db` (SQLite, Room), `settings.json`,
  `daten_lesbar.json`, `files/…`. Open a **copy** of the database read-only (e.g. sqlite-jdbc). Table layout:
  `app/schemas/de.chc.rechnung.data.AppDatabase/24.json`. **Refuse** files with a newer backup format or schema
  version than the desktop app knows, with a plain German message ("Bitte Kontor für Windows aktualisieren").
- **Since 0.9.54 (build 770):** encrypted files with more than 16 MB of content use `RAPPBAK2` instead: the same ZIP in sealed
  segments. Layout in the header comment of `app/.../domain/backup/SegmentedCipher.kt`; the PC program still has to learn it.
- **PDFs:** the Android PDF code draws on `android.graphics` and cannot run on the desktop. Proposal: the tablet puts
  the PDFs of all finalised documents into the "Für den PC" file (main session builds that), and the desktop shows and
  prints exactly those. That keeps reprints identical to the original (GoBD) and avoids a second renderer. Drafts are
  not printable on the PC in W1.
- **Change file (W2):** you specify the format (`docs/spec/change-file-format.md`); the main session implements the
  tablet side (applying changes, conflict dialog).

## 5. Working side by side — ownership and boundaries

| Area | Owner |
|---|---|
| `desktop/**`, `docs/desktop/**`, `docs/spec/change-file-format.md` | **Desktop session** |
| `app/**` (Android), `docs/decisions-log.md`, `README.md`, `docs/rebuild-specification.md` | **Main session** |
| Root `settings.gradle.kts` / `build.gradle.kts` | Desktop session may add `include(":desktop")` and what the module needs; nothing else |
| Shared code extracted from `app/` | Only after Claas agrees, done by **one** session |

- **Branch:** work on your own branch (e.g. `claude/desktop-app-…`); never push to `claude/eager-ride-0wcwep`.
  Merge `claude/eager-ride-0wcwep` into your branch regularly to pick up schema/format changes.
- **Do not edit `app/`.** If the desktop needs something on the tablet side (the "Für den PC" export, PDFs in it,
  applying change files, a PC number range), write it down precisely and give it to Claas for the main session.
- **Your decisions** go to `docs/desktop/decisions-log-desktop.md` (same style as the main log: date, decision,
  who decided, flags). The main log only gets a pointer, to avoid merge conflicts.
- **Contracts that can change under you:** DB schema (now 24), backup format (now 2), `settings.json` keys. The main
  session logs every change to these in `docs/decisions-log.md` – check it when merging.

## 6. Rules carried over from CLAUDE.md (unchanged)

- Chat in English; UI, user texts and help in German ("Sie"), plain language; code comments and tech docs in English.
- Ask up to ~4 clarifying questions before anything non-trivial and wait for Claas's "Go". Flag deviations from market
  standard. Full disclosure internally.
- **Never real customer data** – TEST prefix only, in code, tests, sample files and screenshots.
- Deliverables: `CHC-KON-<Content>-<yymmdd>-v<#>.<ext>`; builds `CHC-KON-App-Windows-<yymmdd>-v<SemVer>.<msi|exe|zip>`
  with their **own** version counter (bump on every build handed over); send as downloadable attachments; `.jar` etc.
  inside a `.zip`.
- **No keys or certificates in the repo.** A Windows code-signing certificate (cost flag in the spec) stays with Claas,
  like the Android release key.

## 7. Environment limits (cloud session)

- Linux container, no Windows: you can build and unit-test the JVM app and render screenshots headless (e.g.
  Compose `ImageComposeScene` or Xvfb), but **MSI/EXE packaging (jpackage) must run on Windows** – e.g. a GitHub
  Actions Windows runner or Claas's PC. Say so before promising an installer.
- Gradle/Maven mirror setup: `docs/dev-environment-setup.md`.
- Test data: you need a TEST `.rabk` file. Either build one from the Android test fixtures (ask Claas to have the main
  session generate it) or write your own TEST SQLite file matching schema 24.

## 8. Suggested first steps

1. Read the docs above; ask Claas your clarifying questions (tech stack, PDF approach, payments at the PC yes/no,
   distribution: Store vs installer, naming).
2. Technical spec for App 1 W1 (`docs/desktop/technical-spec.md`): module layout, file reading, data access, screens,
   test strategy, packaging path, effort as low/central/high scenarios.
3. After "Go": W1 = open a Stand (file + password), data-age band, lists/search/detail for customers, invoices,
   offers, orders, payments, receipts; print/send the tablet's PDFs; tax-advisor export.
