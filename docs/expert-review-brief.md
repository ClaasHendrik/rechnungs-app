# Expert review brief — Kontor (internal name "Bruce")

*For the reviewer and their Claude. Written 10.12.2026, app state 0.9.12 (build 726).*

## In one paragraph

Kontor is an **offline Android app** for German micro businesses (≤ 10 people) that still invoice on paper,
Word or Excel. All data stays on the device: no account, no cloud, and **no INTERNET permission at all**.
The first real user is a firewood dealer who is a small business under § 19 UStG (Kleinunternehmer).
Invoicing is finished. Offers (Angebote) and orders/deliveries (Aufträge & Lieferungen) are in progress.
**The ask:** an expert look for legal, tax and other issues *before* the paid launch. We want
problems found now, not praise.

## Where things are

| What | Where |
|---|---|
| Repository | `https://github.com/ClaasHendrik/rechnungs-app` |
| **Branch to review** | **`claude/eager-ride-0wcwep`** (current; `main` is older) |
| Start here | `CLAUDE.md` (project primer), then `docs/decisions-log.md` (why things are as they are; newest at the bottom) |
| Full app description (for an AI) | `docs/rebuild-specification.md` |
| User-facing changelog | `README.md` |
| Functional spec | `docs/spec/CHC-KON-Functional-Specification-261202-v3.md` |
| In-app legal texts (terms of use, notes, warnings) | `app/src/main/java/de/chc/rechnung/ui/legal/LegalTexts.kt`, shown by `ui/screens/LegalScreens.kt` |
| Website Impressum / Datenschutz (site + app) | `website/coors-software/src/pages/impressum.html`, `datenschutz.html`, `datenschutz-app.html` |
| Invoice mandatory fields | `domain/InvoiceMandatory.kt`, `domain/Validation.kt` |
| Invoice numbering | `domain/InvoiceNumbers.kt`, `domain/NumberFormats.kt` |
| Tax logic (§ 19, firewood 7 %/19 %) | `domain/TaxCalculator.kt`, `domain/FirewoodVat.kt`, `domain/KleinunternehmerLimit.kt` |
| E-invoice (ZUGFeRD/XRechnung) create and read | `einvoice/` (`ZugferdXml.kt`, `ZugferdPdf.kt`, `EInvoiceReader.kt`, `EInvoiceCheck.kt`, `EInvoicePlausibility.kt`) |
| PDFs (invoice, offer, delivery note, reminders) | `print/` |
| Reminders and dunning (Zahlungserinnerung, 1./2. Mahnung) | `domain/Reminders.kt`, `print/ReminderPdfRenderer.kt` |
| Tax-advisor and DATEV export | `domain/TaxAdvisorExport.kt`, `domain/DatevExport.kt`, `docs/datev/` |
| Backup (unencrypted and encrypted) | `domain/BackupManager.kt`, `domain/backup/` |
| Customer data and privacy (erasure, retention) | `domain/CustomerPrivacy.kt` |
| Received invoices, receipts and expenses | `domain/ReceivedInvoices.kt`, `belege/` |

Source paths are relative to `app/src/main/java/de/chc/rechnung/` unless they start with `docs/` or `website/`.

## The 726 build

The installable app is **not in the repository**: built APKs are kept out of git on purpose. Two ways to get it:

1. **From Claas:** he sends the APK `CHC-KON-App-General-261210-v0.9.12-726-…apk` directly. It must be the version
   **he has signed**; an unsigned APK will not install on a phone.
2. **Build it yourself from the branch.** Android SDK, JDK 17, then:
   `./gradlew assembleGeneralDebug`. The debug build is signed automatically with a debug key. It cannot be installed over a signed build from Claas: uninstall that one first.
   `docs/dev-environment-setup.md` has the details for a cloud session.

The app opens with a welcome flow and the terms-of-use consent. Sample data with a `TEST` prefix can be loaded
from there or later under Optionen.

## What we would like checked (priority order)

1. **Invoices under German tax law.** Are the § 14 (4) UStG mandatory details complete and correct, including
   § 14 (4) Nr. 6 (delivery date or period)? Also:
   - the § 19 UStG wording on invoices, offers and reminders;
   - the 7 % / 19 % split for firewood (Brennholz);
   - cancellation invoices (Storno) and corrections;
   - gap-free numbering.
2. **GoBD.** Do finalised invoices become unchangeable? Check the change stamps, the internal notes, the receipt
   lock after the tax-advisor export, and the retention periods (10 years / 8 years for receipts since
   01.01.2025?). Is the "backup is the user's responsibility" approach acceptable, given everything is on one
   device?
3. **E-invoicing (Wachstumschancengesetz).** Does the ZUGFeRD / XRechnung output meet EN 16931 for B2B? Is
   receiving and archiving e-invoices sufficient? What about the transition periods in 2025–2028, including the
   Kleinunternehmer exemptions?
4. **Terms of use, warranty and liability** (`LegalTexts.kt`, marked DRAFT). Check AGB control under §§ 305 ff.
   BGB, the limitation of liability (§ 7), the warranty for the paid version, and the B2B-only positioning: is
   the "I am a business" confirmation enough?
5. **Privacy (DSGVO).** The app is offline, but the user stores customers' personal data on the device. Check:
   - roles: is the app provider a processor at all if they never see the data?
   - erasure versus retention duty (customer erasure is blocked while invoices must be kept);
   - the website's and the app's privacy policies;
   - the crash report, which leaves the device only when the user shares it manually.
6. **Dunning texts.** Reminder fees, default interest wording (§ 288 BGB, B2B/B2C), and deadlines.
7. **Marketing and website.** Impressum completeness (§ 5 DDG), and claims we must not make. Our own rules
   already: never "zertifiziert", no DATEV logos, no unfounded price comparisons.
8. **Anything else** a lawyer, tax advisor or security person would flag: security of backups, the
   "unencrypted backup" warning, export formats, and accessibility.

## Known open points (no need to report these again)

- The legal texts are an explicit draft (`IS_DRAFT = true`) and are meant for exactly this review.
- Not certified, and no plan to claim it. DATEV export is CSV-based without an official DATEV partnership.
- Bank reconciliation, the desktop app, and the Zeiten & Projekte module are not built yet.
- Real-device testing is limited (two Android phones and one tablet so far).

## How to report

One list, each item with:
- **where** (file and line, or screen);
- **what** is wrong;
- **why** (the provision, a ruling, or market practice);
- **severity**: must-fix before sale / should-fix / nice-to-have;
- a **suggested fix**, ideally with the German wording for any text change.

A Markdown file or GitHub issues on the repository both work; ask Claas which he prefers.

## Ground rules

- **Real data:** never put real customer or business data into code, tests or screenshots. Use the `TEST` prefix
  only.
- **Pilot users:** the decisions log mentions them by first name. Please keep that internal.
- **Branches:** do not push to `main` or merge branches. Put proposals in a separate branch or in issues.
