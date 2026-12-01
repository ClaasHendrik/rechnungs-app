# Kontor: app and suite status, source for a promotional presentation

*CHC-KON-Praesentation-Status-261201-v1 · 01.12.2026 · internal brief (Claas). The source for deck and website text.*
*Status as of app 0.9.1 (versionCode 711). The module status file `CHC-KON-Modulstatus-261201-v1.md` has the detailed status.*

## Executive summary

- **What it is:** Kontor (working name; the public name is still open, D46) is an offline Android app for
  German micro businesses (up to 10 people) that still run on paper, Word or Excel. There is no account
  and no cloud, and the data stays on the device.
- **What already works:** the full cycle from offer and order through delivery note, invoice, payment and
  reminder letters, and on to the hand-over to the tax advisor. It also sends and receives e-invoices
  (ZUGFeRD and XRechnung).
- **Why now:** the e-invoice obligation. Every business must be able to *receive* e-invoices since
  01.01.2025, and the obligation to *send* them follows in 2027 and 2028. Our target group is not ready,
  and this app solves it on one tablet without IT knowledge.
- **The suite:** "Kunden & Rechnungen" is the core. Angebote, Aufträge & Lieferungen and Mahnwesen are
  already in the app. Time tracking, scheduling, stock, receipts and team sync are planned.
- **Before going public:** confirm the product name, the pricing model, the pilot customer's consent to
  be named, and one e-invoice validated from a real device (see section 7).

---

## 1 · The problem, for the target group

- Micro businesses such as trades, firewood dealers, gardeners and small service providers write
  invoices in Word, Excel or on carbon-copy pads.
- The **e-invoice obligation** (Wachstumschancengesetz, § 14 UStG) makes that harder:
  - Since **01.01.2025**, **every** business must be able to receive B2B e-invoices, Kleinunternehmer included.
  - From **01.01.2027**, businesses with more than €800,000 turnover in the prior year must send e-invoices.
  - From **01.01.2028**, all businesses must send them (Kleinunternehmer under § 19 are exempt from *sending*).
- The established tools (cloud accounting software) need an account, a subscription and online access.
  They are built for people who are comfortable with software, and many owners in the target group are not.

## 2 · The promise (positioning)

- **The difficulty is the product.** It is so simple that someone with no software experience can write a
  correct invoice.
- **All data stays on the device.** There is no account and no cloud requirement, and the app has no internet permission at all
  (checked in the Android package).
- **Fair price, below the competition.** This is the intent; the pricing model is still open, so do not
  put a figure on a slide yet.
- **The tone is "the spirit of Bruce":** honest, humble, reliable, with a working-man attitude. That means
  no hype and no false promises.

## 3 · What is in the app today (0.9.1)

| Area | What the user can do | Status |
|---|---|---|
| **Home** | Today at a glance: overdue invoices, drafts, open deliveries, year-to-date turnover, Kleinunternehmer limit | In the app |
| **Kunden** | Customer database, import and export of phone contacts (vCard), customer history | In the app |
| **Artikel & Leistungen** | Catalogue of goods and services (delivery is entered like a product), price tables, prices with or without VAT | In the app |
| **Rechnungen** | Correct invoices: Kleinunternehmer § 19, 19 %/7 % VAT, reverse charge § 13b, tax-exempt. Numbers in the format year-number. Discount. Payment terms (immediately, cash, on receipt, X days). Cancellation (Storno). Duplicate. PDF, print, e-mail. | In the app |
| **Paper templates (Vordrucke)** | Print onto the user's existing pre-printed paper, or use a clean layout | In the app |
| **Zahlungen** | Record part and full payments; open, overdue and paid status | In the app |
| **Mahnwesen** | Payment reminder plus 1st and 2nd reminder letter, with deadline and optional fee | In the app (basic version) |
| **Angebote** | Write an offer and turn it into an invoice with one tap | In the app |
| **Aufträge & Lieferungen** | Orders with stages, a draft invoice created automatically, delivery note (Lieferschein) as PDF | In the app (largely) |
| **E-Rechnung senden** | Every issued invoice goes out as a ZUGFeRD PDF (EN 16931). For public authorities it is an XRechnung with Leitweg-ID, also as pure XML. The app shows what is missing. | In the app |
| **E-Rechnung empfangen** | Open supplier e-invoices (XRechnung XML or ZUGFeRD PDF), read them in plain German, keep the original | In the app |
| **Steuerberater** | One ZIP for the tax advisor: invoice list, payments and totals as CSV, all PDFs, received e-invoices | In the app |
| **Datensicherung** | Daily automatic backup, encrypted, to a storage location of the user's choice. Restore. | In the app |
| **Old invoices** | Record invoices written before the app, including a scan, so the year is complete | In the app |
| **Accessibility** | Dark mode follows the device. Optional extra-legible font (Atkinson Hyperlegible). Large system text supported. | In the app |
| **Devices** | Tablet (with Bluetooth keyboard shortcuts) and phone | In the app |

**Safety built in (useful for slides on trust):**
- Issued invoices cannot be changed, only cancelled with a cancellation invoice (Storno).
- The tax-law mandatory fields (§ 14 (4) UStG) are checked before an invoice is issued.
- Invoices keep their content even if customer or product data changes later.
- Deleting is guarded during the retention period.
- The Kleinunternehmer limit counter warns before the turnover limit is reached.

## 4 · The suite (modules)

| Module | Status |
|---|---|
| Kunden & Rechnungen (core) | In the app |
| E-Rechnung (send + receive) | In the app |
| Angebote | In the app |
| Aufträge & Lieferungen | In the app (open: internal driver list, signature on the tablet) |
| Mahnwesen | Basic version in the app (payment matching planned) |
| Hand-over to the tax advisor (completeness check, assistant, DATEV format) | In development |
| Zeiten & Projekte | Planned |
| Termine & Einsatzplanung | Planned |
| Lager & Einkauf | Planned |
| Belege & Ausgaben | Planned |
| Team & Abgleich (several devices) | Planned |
| Auswertungen | Planned (Home already shows the current state) |

**Architecture message (for a "built to grow" slide):**
- All modules share one database on the device.
- Each module is built so it could later become its own app, for example a driver app for deliveries.

> Open strategy decision (module status file, section 4): the deck, website and dev log still use
> different module names and cuts. Decide on **one** list before the deck is made.

## 5 · Proof points (verifiable, safe to use)

- **E-invoice checked with the official tools:**
  - In automated tests, the generated e-invoices pass the same checks public authorities and software vendors use:
    - veraPDF for PDF/A-3
    - the EN 16931 rules
    - the KoSIT rules for XRechnung
  - Result: 0 errors and 0 warnings across 6 scenarios.
- **131 automated tests** (a code count, not a test-run result).
- **Real pilot:**
  - A firewood business (Kleinunternehmer) has been testing since the first beta session (31.10.2026).
  - Each round of feedback has turned into a new test version within days.
  - Name the pilot customer only with his consent.
- **No internet permission:** checked in every release build.
- **Open-source libraries only, with permissive licences** (Apache 2.0, SIL OFL for the fonts); the licences are shown in the app.

## 6 · Wording guard rails (marketing)

- **Allowed:**
  - "E-Rechnung nach ZUGFeRD / XRechnung"
  - "Export im DATEV-Format" (once it is built)
  - "mit den offiziellen Prüfregeln getestet"
  - "Daten bleiben auf Ihrem Gerät"
- **Not allowed:**
  - "zertifiziert" (certified)
  - DATEV, ZUGFeRD or KoSIT logos
  - "GoBD-zertifiziert"
  - "rechtssicher" without qualification
  - any comparative price claim without verifiable figures (UWG § 6)
- **Not yet available:** iPhone/iOS, Windows, multi-device sync, cloud. Mark these "geplant" or leave them out.
- **Status words:**
  - "in der App" only for what is in section 3.
  - "in Entwicklung" only for the hand-over assistant and DATEV.
  - Everything else is "geplant".

## 7 · Before the presentation goes public (gaps, full disclosure)

1. **Product name:** "Kontor" is the working name in the deck; the public name is still open (D46).
2. **Pricing model:** open. That covers a one-off or subscription, a free tier, and modules.
3. **Pilot reference:** get Steven's consent before naming him, showing his business or quoting him.
4. **E-invoice from a real device:** validated so far only in tests on a reference PDF. One real invoice
   PDF from the tablet still has to be validated (TF 29) before saying "geprüft" in public without the
   qualifier "in Tests".
5. **Availability:**
   - Not in the Play Store yet.
   - The release signing key is due before 15.12.2026.
   - The final legal texts are still to come.
   - Use "Pilotphase" or "bald verfügbar", not "jetzt herunterladen".
6. **Screenshots:** use only TEST data (marketing screenshot set from 01.12., Nordlicht II look).

## 8 · Suggested slide outline (10–12 slides)

1. **Title:** name, claim, for example "Rechnungen schreiben – so einfach wie ein Zettel, aber richtig."
2. **The problem:** paper, Word and Excel on one side, and the e-invoice obligation 2025/2027/2028 on the other.
3. **Who it is for:** micro businesses with up to 10 people, not comfortable with software, Android tablet or phone.
4. **The promise:** simple, offline, the data stays with the user.
5. **A day with Kontor:** offer → order → delivery note → invoice → payment → reminder letter (screenshots).
6. **E-Rechnung solved:** send (ZUGFeRD/XRechnung) and receive and read, checked against the official rules.
7. **Hand-over to the tax advisor:** one ZIP, DATEV format coming next.
8. **Trust:** data on the device, encrypted backup, issued invoices cannot be changed, no internet permission.
9. **Accessible:** large text, extra-legible font, dark mode, tablet with keyboard.
10. **The suite:** what is in the app and what is planned (module chart).
11. **The pilot:** a real business, real feedback, a new version within days (only with consent).
12. **Status and next steps:** pilot phase, launch path, contact.

**Adapt per audience:**
- **End customers:** slides 2–9.
- **Tax advisors as multipliers:** slides 6–7 and 8, plus "your clients deliver complete, readable data".
- **Investors or authorities:** add market size and pricing, but **only with figures that have a source**.
