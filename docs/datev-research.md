# DATEV research — file export for Kontor

> Research of 05.12.2026, no code yet. Purpose: decide what Kontor's DATEV export does first.
> **How it was gathered:** Claude in Chrome was **not reachable** from the cloud session (no Chrome tools, no attached computer), so
> nothing was read in Claas's logged-in DATEV account. Instead, the public pages of the DATEV Developer Portal were rendered with
> a headless browser (the portal is a JavaScript app, so plain fetches return empty pages), and DATEV's public sample files and XSDs
> were downloaded and inspected. Everything below is from public sources unless marked **[unverified]** (my own knowledge or a
> third-party source, still to be confirmed).
> Note: the portal moved. Old links (`developer.datev.de/datev/platform/en/dtvf/...`) now land on the home page; current paths
> are under `developer.datev.de/en/file-formats/...`.

## Summary

- **Two file formats fit an offline app**: the **DATEV-Format** (CSV `EXTF_*.csv`, imported by the tax office into
  DATEV Rechnungswesen) and the **DATEV XML-Schnittstelle online** (ZIP of XML + PDFs, brought into DATEV Unternehmen online by
  the free app *DATEV Belegtransfer*). Both are documented publicly and need **no contract, no certification and no fee**.
- **Online APIs** (accounting:extf-files, accounting:dxso-jobs, accounting:documents) need cloud access, a DATEV login (OAuth 2.0 /
  OpenID Connect), a **paid onboarding (€1,500 + VAT)**, a DATEV test system and a technical review before production. They go
  against the no-cloud promise → optional future add-on only.
- **Marketing:** "Export im DATEV-Format" as a plain statement of fact is fine. Not allowed for a non-partner: the
  "DATEV-Datenservice" label (DATEV says it is not for file interfaces anyway), partner labels, "von DATEV technisch geprüft",
  anything implying DATEV developed or certified it. DATEV must not be the first word of a product name or appear in a domain.
- **Recommendation:** build the **DATEV-Format booking batch (Buchungsstapel) + customer master data (Debitoren)** first, as extra
  files in the existing tax-advisor ZIP. Build the XML-Schnittstelle online package second, once Steven's office says how they
  want to receive documents. Details in §6.

## 1. DATEV-Format (CSV, for DATEV Rechnungswesen)

Sources: [Getting started](https://developer.datev.de/en/file-formats/details/datev-format/getting-started),
[Character set](https://developer.datev.de/en/file-formats/details/datev-format/character-set),
[Format description](https://developer.datev.de/en/file-formats/details/datev-format/format-description),
[Import/Export](https://developer.datev.de/en/file-formats/details/datev-format/importexport),
[Changelog](https://developer.datev.de/en/file-formats/details/datev-format/changelog),
[Sample data ZIP](https://developer.datev.de/assets/Musterdaten_DATEV_Format_0_7f9322b9cc.zip),
[Check program 2.2.3.0 ZIP](https://developer.datev.de/assets/Datev_Format_Pruefprogramm_2_2_3_0_76439824cb.zip) (all public, no login).

**File structure (DATEV, verbatim rules):**
- File name prefix fixed: `EXTF_….csv` (e.g. `EXTF_Buchungsstapel.csv`). `EXTF` = written by third-party software, `DTVF` = by DATEV.
- Line 1 = header (metadata), line 2 = column headings, line 3+ = data.
- Separator `;`, every line ends with **CR/LF**. Text fields in double quotes, quotes inside doubled. **No control characters
  (no line breaks) inside text fields.**
- Decimal separator comma (`99,99`), **no thousands separator** (except in some master-data fields).

**Encoding:** default **ISO-8859-1 / Windows-1252**. UTF-8/16/32 is accepted **only with a BOM**, and Unicode works **only for
manual import in DATEV Rechnungswesen or via the online API accounting:extf-files** — the automated console import (KrStaPv) does
not support Unicode. → Kontor should write **Windows-1252** (safe everywhere) and replace characters outside it. (DATEV's own
sample files are mixed: the booking batch is UTF-8, the debtor file Windows-1252.)

**Formats in scope:** movement data = *Buchungsstapel* (booking batch), *Wiederkehrende Buchungen*; master data =
*Debitoren/Kreditoren*, *Zahlungsbedingungen*, *Sachkontenbeschriftungen*, *Diverse Adressen*.

**Versions (changelog):** header main version **700** since Oct 2018. Booking batch **format version 13** since Feb 2024 (field 125
"Abw. Skontokonto" added, 125 columns in total); March 2025: "improved a few regular expressions" (all formats). Debtors/creditors:
category 16, format version **5** (from the sample; 254 columns). An older version of DATEV's interface requirements asked for "at
least main version 700, format version 12 for posting batches and 5 for customers/vendors" (seen in a search snippet of the now-moved
page `…/schnittstellenvorgaben/dtvf`; **[unverified]** whether the current requirement is 13). Writing the current versions (13 / 5)
is the safe choice. Format versions grow by appending columns, so a file must carry the exact column count of its version.

**Header line — DATEV sample (booking batch):**
```
"EXTF";700;21;"Buchungsstapel";13;20240130140440439;;"RE";"";"";29098;55003;20240101;4;20240101;20240831;"Buchungsstapel";"WD";1;0;0;"EUR";;"";;;"03";;;"";""
```
Field meaning by position — **[unverified] names from the widely used DATEV header layout; the values line up with the sample:**

| # | Field | Sample | Note for Kontor |
|---|---|---|---|
| 1 | Kennzeichen | `"EXTF"` | always EXTF |
| 2 | Versionsnummer (header) | `700` | |
| 3 | Formatkategorie | `21` | 21 = Buchungsstapel, 16 = Debitoren/Kreditoren |
| 4 | Formatname | `"Buchungsstapel"` | `"Debitoren/Kreditoren"` for cat. 16 |
| 5 | Formatversion | `13` | 5 for cat. 16 |
| 6 | Erzeugt am | `20240130140440439` | `yyyyMMddHHmmssSSS` |
| 7 | Importiert | empty | leave empty |
| 8 | Herkunft | `"RE"` | 2-character origin code |
| 9–10 | Exportiert von / Importiert von | `""` | user name optional |
| 11 | Beraternummer | `29098` | **from the tax office** |
| 12 | Mandantennummer | `55003` | **from the tax office** |
| 13 | WJ-Beginn | `20240101` | fiscal-year start `yyyyMMdd` |
| 14 | Sachkontenlänge | `4` | **from the tax office** (usually 4) |
| 15–16 | Datum vom / bis | `20240101` / `20240831` | period of the batch; empty in master data |
| 17 | Bezeichnung | `"Buchungsstapel"` | e.g. "Kontor Rechnungsausgang 01/2027" |
| 18 | Diktatkürzel | `"WD"` | initials, optional |
| 19 | Buchungstyp | `1` | 1 = Finanzbuchführung |
| 20 | Rechnungslegungszweck | `0` | |
| 21 | Festschreibung | `0` | **0 = not locked** (advisor checks before locking) |
| 22 | WKZ | `"EUR"` | |
| 23–26 | reserved / Derivatskennzeichen | empty | |
| 27 | Sachkontenrahmen | `"03"` | `"03"` = SKR03, `"04"` = SKR04 — **from the tax office** |
| 28–31 | Branchenlösungs-ID, reserved, Anwendungsinformation | empty | |

**Booking batch columns:** the full 125-column heading line is in the sample file and on the
[Getting started](https://developer.datev.de/en/file-formats/details/datev-format/getting-started) page. The field-by-field
description (type, length, mandatory flag) is **not on the public pages** any more ("Format description" only lists the formats;
"Appendix" points to an old `…/portal/de/dtvf/anhang` URL; the help-center PDF 1003221 returns 404). What Kontor needs, with
**[unverified]** rules from general DATEV practice — to be checked with the check program before release:
- 1 **Umsatz** (positive amount, max. 2 decimals, no sign) and 2 **Soll/Haben-Kennzeichen** `"S"`/`"H"` — mandatory.
- 7 **Konto** and 8 **Gegenkonto** — mandatory. Length = Sachkontenlänge for G/L accounts, one digit more for personal accounts
  (with length 4: debtors 10000–69999, creditors 70000–99999).
- 9 **BU-Schlüssel** — tax key; empty when the revenue account is an automatic account or no VAT applies.
- 10 **Belegdatum** — mandatory, format `TTMM` (day+month only, the year comes from header fields 15/16, so **one batch must not
  span two fiscal years**).
- 11 **Belegfeld 1** — invoice number (used for open-item matching); [unverified] max. 36 characters.
- 14 **Buchungstext** — [unverified] max. 60 characters.
- 20 **Beleglink** — links to a document in DATEV (Unternehmen online); not usable from a local file → leave empty.
- 115 **Leistungsdatum**, 117 **Fälligkeit** (`TTMMJJJJ`) — optional, useful.

**Debitoren/Kreditoren (cat. 16):** sample has 254 columns; the first ones are Konto, Name (company), Unternehmensgegenstand,
Name/Vorname (natural person), Adressattyp, Kurzbezeichnung, EU-Land, EU-UStID, Anrede, …, Straße, Postfach, Postleitzahl, Ort,
Land, …, Telefon, E-Mail, …, bank details 1–5. Kontor would fill Konto (debtor number), name, address, e-mail, phone, VAT ID.

**Import channels into DATEV Rechnungswesen:** manually (Rechnungswesen › Stapelverarbeitung — this is the tax-office route for a
file from Kontor), automated via `KrStaPv.exe`, or via the online API accounting:extf-files.

**Check tool:** "DATEV-Format check program" 2.2.3.0 (Windows, public download, link above). Not run in this session (Windows tool,
downloaded files are not executed here). DATEV warns elsewhere that a passed header check does not prove the whole file is correct.

### SKR03/SKR04 and Kleinunternehmer

- The chart of accounts is only **named** in header field 27; the account numbers in the rows must match it. Kontor cannot guess
  the advisor's accounts → **settings fields filled with the tax office:** SKR (03/04), Berater-/Mandantennummer, Sachkontenlänge,
  fiscal-year start, revenue account per tax rate, debtor numbering (one debtor per customer vs. one collective debtor).
- **Kleinunternehmer (§ 19 UStG, Steven):** no VAT, so no BU-Schlüssel; booking = Debitor (Soll) to the Kleinunternehmer revenue
  account, gross amount. **[unverified — Lexware help, not DATEV]:** from 2026 the standard charts use new accounts for § 19 revenue,
  **SKR03 8192 / SKR04 4184**; the old 8195 / 4185 are marked "a.F." (until 2025).
  Source: [Lexware – Änderungen des Kontenrahmens 2026](https://help.lexware.de/de-form/articles/590365-anderungen-des-kontenrahmens-2026).
  → Confirm with Steven's office; offer these as defaults only.
- Regular VAT businesses (later customers): SKR03 8400 (19 %) / 8300 (7 %), SKR04 4400 / 4300 are the usual automatic revenue
  accounts **[unverified]**, again only defaults.
- **Payments:** a booking for each payment (Kasse/Bank to Debitor) is possible, but many offices book payments from the bank statement
  themselves — exporting them too risks **double booking**. → payments off by default, switchable after asking the office.

## 2. DATEV XML-Schnittstelle online (XML, for DATEV Unternehmen online)

Sources: [Getting started](https://developer.datev.de/en/file-formats/details/datev-xml-interface-online/getting-started-),
[Charset](https://developer.datev.de/en/file-formats/details/datev-xml-interface-online/charset-),
[Format specification](https://developer.datev.de/en/file-formats/details/datev-xml-interface-online/format-specification-),
[XSD files ZIP](https://developer.datev.de/assets/XSD_3c866dbe96.zip),
[Sample files](https://developer.datev.de/en/file-formats/details/datev-xml-interface-online/sample-files)
([outgoing invoices ZIP](https://developer.datev.de/assets/accounts_Receivable_Ledger_Ausgangsrechnungen_2_2061bc8391.zip),
[cash ZIP](https://developer.datev.de/assets/cash_Ledger_067be9d707.zip)),
[Tools](https://developer.datev.de/en/file-formats/details/datev-xml-interface-online/tools),
[Import/Export](https://developer.datev.de/en/file-formats/details/datev-xml-interface-online/importminusexport),
[Changelog](https://developer.datev.de/en/file-formats/details/datev-xml-interface-online/changelog).

**What it is:** a file interface to bring **invoice and cash-register data plus document images** into DATEV Unternehmen online,
where they become document records (*Belegsätze*) for "Belege online" or "Kassenbuch online". Import only — DATEV never exports it.

**Package ("Belegpaket")** = one ZIP, **no nested folders/ZIPs**, technical limit 465 MB (recommended ~100 MB), each file ≤ 20 MB:
- `document.xml` — administrative file, exactly one per package (schema `Document_v060.xsd`, namespace
  `http://xml.datev.de/bedi/tps/document/v06.0`, `version="6.0"`). One `<document>` per invoice, with an
  `<extension xsi:type="accountsReceivableLedger" datafile="…xml">` (properties: key 1 = period `2023-01`, key 3 = folder name
  "Ausgangsrechnungen"), an `<extension xsi:type="File" name="…pdf"/>` for the invoice PDF, optional `<repository>` levels.
- One **ledger** file per invoice (`Belegverwaltung_online_ledger_import_v060.xsd`, namespace
  `http://xml.datev.de/bedi/tps/ledger/v060`): `<LedgerImport version="6.0" generator_info=… xml_data=…>` →
  `<consolidate consolidatedAmount consolidatedDate consolidatedCurrencyCode [consolidatedInvoiceId] [consolidatedDeliveryDate]>` →
  one `<accountsReceivableLedger>` per tax rate/line group.
  - Mandatory per XSD: `date`, `amount`, `currencyCode`, `invoiceId`; on `consolidate`: amount, date, currency code; on the root:
    `version`, `generator_info`, `xml_data`.
  - Optional and useful: `accountNo` (revenue account), `buCode`, `tax` (rate), `bookingText`, `partyId` (customer number),
    `bpAccountNo` (debtor account), `customerName`, `customerCity`, `vatId`, `ownVatId`, `dueDate`, `deliveryDate`, `paidAt`, `iban`.
  - The older "invoice" format (`Belegverwaltung_online_invoice_v060.xsd`) still works but is no longer documented; DATEV recommends ledger.
- Element order must follow the XSD exactly; **empty elements/attributes are rejected**.
- **Charset UTF-8 only**, restricted by a whitelist regex (Latin-1 range, € and common punctuation); **file names ASCII only**
  (DATEV suggests GUIDs).
- Versions: 5.0 (2018, OSS fields 2021), **6.0 (March 2023, current)**. A community post says Belegtransfer v5+ only accepts XML 4 and 5
  ([DATEV-Community](https://www.datev-community.de/t5/Unternehmen-online/Upload-XML-Dateien-mit-Belegen-mit-SmartLogin/m-p/169023))
  — **conflicts** with DATEV's own 6.0 samples; treat as outdated, but verify.

**How the ZIP gets into Unternehmen online without an API:** only via **DATEV Belegtransfer** (free Windows app), which needs a
**DATEV SmartCard with the right authorisations and at least the "DATEV compact security package"**. In practice the tax office runs
it; a Kleinunternehmer with only a tablet will not. The other route is the online API accounting:dxso-jobs. **[open]** whether Steven
himself could upload via SmartLogin (the community thread above suggests not, or only with restrictions).

**Fit for Kontor:** the format suits an offline app (Kontor writes the ZIP, the user hands it to the office), but it depends on the
office running Belegtransfer. For Steven, whose office uses Unternehmen online, it is the "structured" route; the simpler route already
works (ZUGFeRD PDFs → DATEV Upload mobil, see decisions log 01.12.2026). Check tool: free XSD checker (syntax only); DATEV recommends
validating against the XSDs in the app itself — easy to do in Kontor's unit tests with the published XSDs.

## 3. Rules for software vendors

Sources: [DATEV-Marktplatz FAQ für Softwarehersteller](https://www.datev.de/web/de/berufsgruppenuebergreifend/ueber-datev/portfolio/oekosystem/partnering/datev-marktplatz/faq-fuer-softwarehersteller),
[Kommunikationshinweise](https://www.datev.de/web/de/berufsgruppenuebergreifend/ueber-datev/portfolio/oekosystem/partnering/datev-marktplatz/kommunikationshinweise),
[Erste Schritte zum Partnerstatus](https://www.datev.de/web/de/berufsgruppenuebergreifend/ueber-datev/portfolio/oekosystem/partnering/datev-marktplatz/erste-schritte-zum-partnerstatus),
[Label DATEV Data Service](https://developer.datev.de/en/resources/logo-datev-datenservice),
[Developer Portal FAQ](https://developer.datev.de/en/help).

- **No approval needed for a file export.** "DATEV-Schnittstellen können auch ohne eine Partnerschaft mit DATEV umgesetzt werden."
  The file-format documentation, samples, XSDs and check tools are public. No fee, no certification, no contract for file formats.
- **Non-partners ("DATEV Schnittstellen Anbieter")** get no partner benefits; DATEV consulting is paid for them
  ([booking](https://www.terminland.de/datev_schnittstellenberatung/); e-mail `schnittstellenberatung@datev.de` for simple questions).
- **Partnership (Marktplatz Schnittstellen Partner)** requires an implemented **DATEV data service (= online API)** already used by
  customers, three reference customers, a contract and a technical review. So a file-only Kontor **cannot** become a partner now —
  and does not need to.
- **Label "DATEV-Datenservice"**: only for data services (APIs), "**not for file interfaces**", and for advertising only after DATEV's
  technical test. → Kontor must not use it.
- **Wording / brand (DATEV, quoted):**
  - Communication "darf nicht den Eindruck erwecken, dass DATEV die umgesetzten Schnittstellen entwickelt, zertifiziert oder über die
    technische Prüfung hinaus abgenommen hat."
  - Partner labels and "von DATEV technisch geprüft" are reserved for partners.
  - The word mark DATEV must not be in domains/e-mail addresses and must not be the first word of a product name.
  - DATEV prices may only be quoted if listed publicly on datev.de.
- **For Kontor's texts:** "Export im DATEV-Format (Buchungsstapel und Debitoren) für Ihre Steuerkanzlei" — fine.
  No "zertifiziert", "DATEV-geprüft", "offizielle DATEV-Schnittstelle", no DATEV logo. **[my suggestion]** add a trademark note
  ("DATEV ist eine Marke der DATEV eG") where the name is used. Matches the guard rails of 30.11.2026.

## 4. Use cases relevant for a Kleinunternehmer selling goods

| Need | DATEV product | Offline file route (fits Kontor) | Online route (cloud — future add-on only) |
|---|---|---|---|
| Outgoing invoices as bookings for the advisor | DATEV Rechnungswesen | **DATEV-Format** `EXTF_Buchungsstapel.csv` + `EXTF_DebKred_Stamm.csv`, imported by the office | accounting:extf-files (upload EXTF to the data center) |
| Invoices + PDFs as document records | DATEV Unternehmen online | **XML-Schnittstelle online** ZIP, uploaded by the office with Belegtransfer | accounting:dxso-jobs ("Rechnungsdatenservice 1.0") |
| Invoice PDFs only (no structured data) | Unternehmen online | ZUGFeRD PDF via DATEV Upload mobil / Upload Mail (already possible) | accounting:documents ("Belegbilderservice") |
| Cash sales (Kassenbuch) | Unternehmen online | XML `cashLedger` — not needed now (Kontor is no till, decision 05.11.) | dxso-jobs |
| Read accounting data back | Rechnungswesen | — | accounting:dataexchange (special terms) |

Sources: [API products](https://developer.datev.de/en/products), [use cases Rechnungswesen](https://developer.datev.de/en/use-cases?tag=DATEV%20Rechnungswesen),
[use cases Unternehmen online](https://developer.datev.de/en/use-cases?tag=DATEV%20Unternehmen%20online).

**Online APIs — what it would take (optional future add-on):**
- Auth via OAuth 2.0 / OpenID Connect with the user's DATEV login; developer needs an organisation + app in the portal, subscribes to the
  API (sandbox), then books a **technical review** for production (no way back to sandbox).
- **Costs:** one-off onboarding **€1,500 + VAT** (incl. 4 h support), extra support **€210 + VAT/hour**; a **DATEV test system** is
  required (own, via a DATEV customer, or hosted by partners such as Kuhn IT "PARTNERasp for Developer"). Running costs per DATEV price
  list, "usually incurred by the DATEV end user". No simplified procedure for in-house use.
- Would need the INTERNET permission and a login flow — contradicts the current "no internet permission" design; a separate decision.

## 5. What is still missing / uncertain

1. **Logged-in portal content not read** (Claude in Chrome unavailable in this session). From the public pages, the file-format material
   appears fully public; whether the logged-in area holds more (e.g. the field-level format description or interface requirements for
   file formats) is **unknown**. Next step: Claas opens the portal in a session with Claude in Chrome, or shares a PDF/screenshot.
2. **Field-level spec of the booking batch** (type, length, mandatory per column, regexes) — not on the public pages any more;
   rules in §1 marked [unverified]. Likely inside the check program or the DATEV Help Center.
3. **Check program not run** (Windows). Needs Claas (Windows PC/VM) or the tax office to validate a real Kontor file before release.
4. **Current minimum format version** in DATEV's interface requirements (12 or 13) — page moved; writing 13 is safe either way.
5. **§ 19 revenue account from 2026** (8192/4184 vs. 8195/4185) — third-party source; confirm with Steven's office.
6. **Belegtransfer / SmartLogin upload** of an XML package by the business itself — unclear; community post also conflicts on XML version.
7. **Questions for Steven's office** (add to the existing list): SKR03 or SKR04? Berater-/Mandantennummer, Sachkontenlänge? One debtor
   per customer or a collective debtor (and number range)? Revenue account for § 19? Do they want payments in the file? Do they prefer
   the EXTF CSV, the XML package for Unternehmen online, or just the ZUGFeRD PDFs via Upload mobil?

## 6. Recommendation — what Kontor implements first

1. **DATEV-Format export (step 1):** in the existing tax-advisor export (`TaxAdvisorExport.kt`), an option "Zusätzlich DATEV-Format"
   that adds `EXTF_Buchungsstapel.csv` (cat. 21, v13; one booking per invoice and tax rate, Storno as reversed booking, period = export
   period, never across fiscal years) and `EXTF_DebKred_Stamm.csv` (cat. 16, v5; the customers in the period). Windows-1252, CR/LF,
   `Festschreibung = 0`, payments off by default. Settings "DATEV" (SKR, Berater-/Mandantennummer, Sachkontenlänge, WJ-Beginn, accounts per
   tax rate, debtor numbering) with defaults, and a clear warning while they are unset. Unit tests against DATEV's sample structure
   (column counts, header pattern); before release, one real file through the DATEV check program or Steven's office.
   Why first: universal (every DATEV office imports it, and many non-DATEV tools read EXTF too), small, fully offline, no dependency on
   the office's Unternehmen online set-up.
2. **XML-Schnittstelle online package (step 2):** `document.xml` + one ledger XML + PDF per invoice, validated against DATEV's v6.0 XSDs in
   unit tests. Only after Steven's office confirms they want it (needs Belegtransfer on their side).
3. **Online APIs:** not now. Record as an optional paid add-on for a later, separate decision (cloud, €1,500 onboarding, review).
