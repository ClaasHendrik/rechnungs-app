# DATEV Integration Reference — DATEV-Format (EXTF) & Accounting APIs

> Compiled 2026-12-05 from the DATEV Developer Portal (developer.datev.de) for use by a development session.
> Scope: DATEV-Format file specification (all tabs), API products `accounting:extf-files`, `accounting:documents`, `accounting:dxso-jobs`.
> Verified with a logged-in portal session (2026-12-05): the content of these pages is the same logged in and logged out; logging in only adds Dashboard/organization/subscribe functions. Public mirrors are listed in §6. **Always re-check the live portal before release — DATEV changes formats and requirements.**

## Executive summary

- **DATEV-Format** = semicolon-separated CSV, file name `EXTF_*.csv`, line 1 = 31-field header, line 2 = column titles, lines 3+ = records. Default encoding **Windows-1252**; UTF-8 only with BOM. Decimal comma, text in `"…"`, CR/LF.
- Formats (header field 3 / 5): **Buchungsstapel 21 / v13** (125 fields), Debitoren/Kreditoren 16 / v5 (254), Sachkontenbeschriftungen 20 / v3 (4), Zahlungsbedingungen 46 / v2 (31), Diverse Adressen 48 / v2 (191), Wiederkehrende Buchungen 65 / v4 (101).
- **`accounting:extf-files`** (API v3): `POST /clients/{berater-mandant}/extf-files/import` (raw CSV, `Filename` header) → 202 + `Location` + `Retry-After` → poll job until `result` = success. Only the header is validated server-side.
- **`accounting:documents`** (API v2): upload receipts (multipart, ≤ 20 MB) to Belege online; link them to bookings via **Beleglink (field 20)** = `"BEDI ""<GUID>"""`. Upload documents **before** the CSV.
- **`accounting:dxso-jobs`** (API v2): alternative path with **XML (Belegsatzdatendatei/LEDGER)** instead of CSV — job create → upload files → finalize → status/protocol.
- Auth for all: OAuth2 Authorization Code + OIDC (`login.datev.de/openid/authorize`, `api.datev.de/token`), header `X-DATEV-Client-Id`; sandbox Berater **455148**.
- DATEV approval ("Freigabe") requires following MUST/SHOULD rules listed per product (§2.6, §2.7, §3.4, §4.3).

## Contents

1. DATEV-Format file specification (structure, charset, header, all format descriptions, appendix, tools, changelog)
2. API `accounting:extf-files` (endpoints, schemas, error codes, interface + file requirements)
3. API `accounting:documents`
4. API `accounting:dxso-jobs`
5. Implementation notes & known inconsistencies
6. Links (portal + publicly available resources)

---

## 1. DATEV-Format (EXTF CSV) — file-format specification

Source: https://developer.datev.de/de/file-formats/details/datev-format/getting-started (login may be required; content captured 2026-12-05)

### 1.1 General structure ("Einstieg")

- A CSV file with fixed filename prefix `EXTF_….csv` (e.g. `EXTF_Buchungsstapel.csv`) and a fixed record layout per format.
- **Line 1:** header (metadata needed to process the payload) — see 1.3
- **Line 2:** column-title row for the payload, per the format description
- **Line 3…n:** payload records

Technical rules:

| Rule | Value |
|---|---|
| Field separator | `;` (semicolon) |
| Line end | `CR/LF` on every line |
| Text fields | Always wrapped in `"…"`; embedded `"` are doubled (`""`) |
| Control chars in text | Not allowed (e.g. no line breaks) |
| Decimal separator | `,` (comma), e.g. `99,99` |
| Thousands separator | Normally none (exception: a few master-data fields for Debitoren/Kreditoren) |
| Empty numeric field | nothing between separators (`;;`) |
| Empty text field | `""` |

Sample file `EXTF_Buchungsstapel.csv` (header + column row + first record, abbreviated):

```
"EXTF";700;21;"Buchungsstapel";13;20240130140440439;;"RE";"";"";29098;55003;20240101;4;20240101;20240831;"Buchungsstapel";"WD";1;0;0;"EUR";;"";;;"03";;;"";""
Umsatz (ohne Soll/Haben-Kz);Soll/Haben-Kennzeichen;WKZ Umsatz;Kurs;Basis-Umsatz;WKZ Basis-Umsatz;Konto;Gegenkonto (ohne BU-Schlüssel);BU-Schlüssel;Belegdatum;Belegfeld 1;Belegfeld 2;Skonto;Buchungstext;…(125 columns, see 1.4)…;Abw. Skontokonto
100,18;"S";"";;;"";48400;8401;"";3101;"";"";;"Test Anzahlung";;"";1;;…
```

Exact column-title row for Buchungsstapel (v13, 125 columns):

```
Umsatz (ohne Soll/Haben-Kz);Soll/Haben-Kennzeichen;WKZ Umsatz;Kurs;Basis-Umsatz;WKZ Basis-Umsatz;Konto;Gegenkonto (ohne BU-Schlüssel);BU-Schlüssel;Belegdatum;Belegfeld 1;Belegfeld 2;Skonto;Buchungstext;Postensperre;Diverse Adressnummer;Geschäftspartnerbank;Sachverhalt;Zinssperre;Beleglink;Beleginfo - Art 1;Beleginfo - Inhalt 1;Beleginfo - Art 2;Beleginfo - Inhalt 2;Beleginfo - Art 3;Beleginfo - Inhalt 3;Beleginfo - Art 4;Beleginfo - Inhalt 4;Beleginfo - Art 5;Beleginfo - Inhalt 5;Beleginfo - Art 6;Beleginfo - Inhalt 6;Beleginfo - Art 7;Beleginfo - Inhalt 7;Beleginfo - Art 8;Beleginfo - Inhalt 8;KOST1 - Kostenstelle;KOST2 - Kostenstelle;Kost-Menge;EU-Land u. UStID (Bestimmung);EU-Steuersatz (Bestimmung);Abw. Versteuerungsart;Sachverhalt L+L;Funktionsergänzung L+L;BU 49 Hauptfunktionstyp;BU 49 Hauptfunktionsnummer;BU 49 Funktionsergänzung;Zusatzinformation - Art 1;Zusatzinformation- Inhalt 1;Zusatzinformation - Art 2;Zusatzinformation- Inhalt 2;Zusatzinformation - Art 3;Zusatzinformation- Inhalt 3;Zusatzinformation - Art 4;Zusatzinformation- Inhalt 4;Zusatzinformation - Art 5;Zusatzinformation- Inhalt 5;Zusatzinformation - Art 6;Zusatzinformation- Inhalt 6;Zusatzinformation - Art 7;Zusatzinformation- Inhalt 7;Zusatzinformation - Art 8;Zusatzinformation- Inhalt 8;Zusatzinformation - Art 9;Zusatzinformation- Inhalt 9;Zusatzinformation - Art 10;Zusatzinformation- Inhalt 10;Zusatzinformation - Art 11;Zusatzinformation- Inhalt 11;Zusatzinformation - Art 12;Zusatzinformation- Inhalt 12;Zusatzinformation - Art 13;Zusatzinformation- Inhalt 13;Zusatzinformation - Art 14;Zusatzinformation- Inhalt 14;Zusatzinformation - Art 15;Zusatzinformation- Inhalt 15;Zusatzinformation - Art 16;Zusatzinformation- Inhalt 16;Zusatzinformation - Art 17;Zusatzinformation- Inhalt 17;Zusatzinformation - Art 18;Zusatzinformation- Inhalt 18;Zusatzinformation - Art 19;Zusatzinformation- Inhalt 19;Zusatzinformation - Art 20;Zusatzinformation- Inhalt 20;Stück;Gewicht;Zahlweise;Forderungsart;Veranlagungsjahr;Zugeordnete Fälligkeit;Skontotyp;Auftragsnummer;Buchungstyp;USt-Schlüssel (Anzahlungen);EU-Land (Anzahlungen);Sachverhalt L+L (Anzahlungen);EU-Steuersatz (Anzahlungen);Erlöskonto (Anzahlungen);Herkunft-Kz;Buchungs GUID;KOST-Datum;SEPA-Mandatsreferenz;Skontosperre;Gesellschaftername;Beteiligtennummer;Identifikationsnummer;Zeichnernummer;Postensperre bis;Bezeichnung SoBil-Sachverhalt;Kennzeichen SoBil-Buchung;Festschreibung;Leistungsdatum;Datum Zuord. Steuerperiode;Fälligkeit;Generalumkehr (GU);Steuersatz;Land;Abrechnungsreferenz;BVV-Position;EU-Land u. UStID (Ursprung);EU-Steuersatz (Ursprung);Abw. Skontokonto
```

### 1.2 Character set ("Zeichensatz")

- Default for import into DATEV Rechnungswesen: **ISO-8859-1 / Windows CodePage 1252**.
- Unicode (UTF-8/-16/-32) is accepted **only with a BOM** (also for UTF-8).
- Unicode works only via manual import in DATEV Rechnungswesen **or via the online API `accounting:extf-files`**. The KrStaPv app (automated import, see 1.10) does **not** support Unicode.
- ➜ Recommendation for our generator: emit **CP1252** by default; if UTF-8 is used for the API, always prepend the BOM `EF BB BF`.

### 1.3 Header (line 1) — 31 fields

Same layout for all formats; fields 15–17 and 19–21 are relevant for transaction data (Bewegungsdaten: Buchungsstapel, Wiederkehrende Buchungen) and stay empty for master data.

Valid examples:

```
Buchungsstapel:
"EXTF";700;21;"Buchungsstapel";13;20240130140440439;;"RE";"";"";29098;55003;20240101;4;20240101;20240831;"Buchungsstapel";"WD";1;0;0;"EUR";;"";;;"03";;;"";""
Debitoren / Kreditoren:
"EXTF";700;16;"Debitoren/Kreditoren";5;20240130140659583;;"RE";"";"";29098;55003;20240101;4;;;"";"";;;;"";;"";;;"03";;;"";""
```

| # | Field | Regex | Description |
|---|---|---|---|
| 1 | Kennzeichen | `^["](EXTF\|DTVF)["]$` | EXTF = export from 3rd-party app; DTVF = export from DATEV app. **We always write `EXTF`.** |
| 2 | Versionsnummer | `^(700)$` | Header version (700) |
| 3 | Formatkategorie | `^(16\|20\|21\|46\|48\|65)$` | 16 Debitoren/Kreditoren · 20 Sachkontenbeschriftungen · 21 Buchungsstapel · 46 Zahlungsbedingungen · 48 Diverse Adressen · 65 Wiederkehrende Buchungen |
| 4 | Formatname | `^["](Buchungsstapel\|Wiederkehrende Buchungen\|Debitoren/Kreditoren\|Kontenbeschriftungen\|Zahlungsbedingungen\|Diverse Adressen)["]$` | |
| 5 | Formatversion | `^(2\|4\|5\|13)$` | 13 Buchungsstapel · 5 Debitoren/Kreditoren · 3 Sachkontenbeschriftungen (sic: regex omits 3) · 2 Zahlungsbedingungen · 4 Wiederkehrende Buchungen · 2 Diverse Adressen |
| 6 | Erzeugt am | `YYYYMMDDHHMMSSFFF` (17 digits, year 20xx) | Timestamp incl. milliseconds |
| 7 | Importiert | empty | |
| 8 | Herkunft | `^["]\w{0,2}["]$` | e.g. `"RE"` |
| 9 | Exportiert von | `^["]\w{0,25}["]$` | e.g. user name |
| 10 | Importiert von | `^["]\w{0,25}["]$` | |
| 11 | Beraternummer | `^(\d{4,6}\|\d{7})$` | 1001–9999999 (tax advisor no.) |
| 12 | Mandantennummer | `^\d{1,5}$` | 1–99999 (client no.) |
| 13 | WJ-Beginn | `YYYYMMDD` | Start of fiscal year. **Year for Belegdatum (TTMM) is taken from here.** |
| 14 | Sachkontenlänge | `^[4-8]$` | GL account length; must match client config in DATEV |
| 15 | Datum von | `YYYYMMDD` | Batch period start (Bewegungsdaten) |
| 16 | Datum bis | `YYYYMMDD` | Batch period end (Bewegungsdaten) |
| 17 | Bezeichnung | `^["][\w.-/ ]{0,30}["]$` | Batch label, e.g. "Rechnungsausgang 02/2024" |
| 18 | Diktatkürzel | `^["]([A-Z]{2}){0,2}["]$` | Uppercase initials |
| 19 | Buchungstyp | `^[1-2]$` | 1 = Finanzbuchführung (default) · 2 = Jahresabschluss |
| 20 | Rechnungslegungszweck | `^(0\|30\|40\|50\|64)$` | 0 unabhängig (default) · 30 Steuerrecht · 40 Kalkulatorik · 50 Handelsrecht · 64 IFRS |
| 21 | Festschreibung | `^(0\|1)$` | 0 = none · 1 = locked (default) |
| 22 | WKZ | `^["]([A-Z]{3})["]$` | ISO currency, default "EUR" |
| 23 | Reserviert | empty | |
| 24 | Derivatskennzeichen | `""` | |
| 25 | Reserviert | empty | |
| 26 | Reserviert | empty | |
| 27 | Sachkontenrahmen | `^["](\d{2}){0,2}["]$` | Chart of accounts used, e.g. "03" (SKR03), "04" (SKR04) |
| 28 | ID der Branchenlösung | `^\d{0,4}$` | Only for DATEV industry solutions |
| 29 | Reserviert | empty | |
| 30 | Reserviert | `""` | |
| 31 | Anwendungsinformation | `^["].{0,16}["]$` | Processing tag of sending app, e.g. "02/2024" |

### 1.4 Buchungsstapel (Formatkategorie 21, Version 13) — 125 fields

Recommendation: **one file per booking period** so each can be processed separately.

| # | Field | Regex | Description |
|---|---|---|---|
| 1 | Umsatz | `^(?!0{1,10}\,00)\d{1,10}\,\d{2}$` | Amount, positive, ≠ 0,00. e.g. `1234567890,12` |
| 2 | Soll-/Haben-Kennzeichen | `^["](S\|H)["]$` | Refers to #7 Konto. S = debit (default), H = credit |
| 3 | WKZ Umsatz | `^["]([A-Z]{3})["]$` | ISO currency; default = header #22 |
| 4 | Kurs | `^([1-9]\d{0,3}[,]\d{2,6})$` | FX rate (WKZ Umsatz : WKZ Basisumsatz). If foreign currency in #1, provide #4, #5, #6. 0 not allowed |
| 5 | Basisumsatz | `^(?!0{1,10}\,00)\d{1,10}\,\d{2}$` | Requires #6 |
| 6 | WKZ Basisumsatz | ISO code | Requires #5 |
| 7 | Konto | `^(?!0{1,9}$)(\d{1,9})$` | GL or personal account (max 8/9 digits; personal accounts = GL length + 1) |
| 8 | Gegenkonto (ohne BU-Schlüssel) | `^(?!0{1,9}$)(\d{1,9})$` | Contra account |
| 9 | BU-Schlüssel | `^(["]\d{4}["])$` | Tax/posting key (4-digit, quoted) |
| 10 | Belegdatum | `^(\d{4})$` | **TTMM** (day+month); year from header #13 |
| 11 | Belegfeld 1 | `^(["][\w$&%*+\-\/]{0,36}["])$` | Invoice/document no.; **key for OPOS matching**. Allowed specials only `$ & % * + - /` (no spaces, umlauts, `.` `,` `;` `:`) |
| 12 | Belegfeld 2 | `^(["][\w$&%*+\-\/]{0,36}["])$` | Doc no. or OPOS info such as due date `TTMMJJ` (Dok.-Nr. 9211385) |
| 13 | Skonto | `^([1-9]\d{0,7}[,]\d{2})$` | Cash discount amount; payments only; 0 not allowed |
| 14 | Buchungstext | `^(["].{0,60}["])$` | 0–60 chars |
| 15 | Postensperre | `^(0\|1)$` | Dunning/payment block |
| 16 | Diverse Adressnummer | `^(["]\w{0,9}["])$` | OPOS only |
| 17 | Geschäftspartnerbank | `^(\d{3})$` | OPOS; requires #105 SEPA-Mandatsreferenz |
| 18 | Sachverhalt | `^(\d{2})$` | OPOS: 31 = Mahnzins, 40 = Mahngebühr |
| 19 | Zinssperre | `^(0\|1)$` | OPOS: block dunning interest |
| 20 | Beleglink | `^(["].{0,210}["])$`; DATEV link: `"BEDI ""<GUID>"""` | Link to document in DMS. Prefixes BEDI (Unternehmen online), DDMS, DORG. Inner quotes doubled. e.g. `"BEDI ""E0A08953-FBAA-4054-AF36-993D5D68F040"""` |
| 21–36 | Beleginfo – Art n / Inhalt n (n = 1…8) | Art: `^(["].{0,20}["])$`; Inhalt: `^(["].{0,210}["])$` | Always fill Art and Inhalt as a pair |
| 37 | KOST1 – Kostenstelle | `^(["][\w ]{0,36}["])$` | Cost centre 1 (length configured in KOST master data) |
| 38 | KOST2 – Kostenstelle | `^(["][\w ]{0,36}["])$` | Cost centre 2 |
| 39 | KOST-Menge | `^\d{12}[,]\d{4}$` | Quantity for cost accounting, e.g. 123123123,1234 |
| 40 | EU-Mitgliedstaat u. UStID (Bestimmung) | `^(["].{0,15}["])$` | 2-letter country (EL = Greece, XI = N. Ireland) + max 13 chars VAT ID, e.g. "DE133546770" |
| 41 | EU-Steuersatz (Bestimmung) | `^\d{2}[,]\d{2}$` | VAT rate in destination country |
| 42 | Abw. Versteuerungsart | `^(["](I\|K\|P\|S)["])$` | I Ist · K none · P Pauschalierung · S Soll |
| 43 | Sachverhalt L+L | `^(\d{1,3})$` | §13b UStG cases; 0 not allowed; with #119 if needed |
| 44 | Funktionsergänzung L+L | `^\d{0,3}$` | SKR07 Austria only, e.g. 130 = 13 % |
| 45 | BU 49 Hauptfunktionstyp | `^\d$` | Required with BU key 49 ("other tax rates") |
| 46 | BU 49 Hauptfunktionsnummer | `^\d{0,2}$` | |
| 47 | BU 49 Funktionsergänzung | `^\d{0,3}$` | |
| 48–87 | Zusatzinformation – Art n / Inhalt n (n = 1…20) | Art: `^(["].{0,20}["])$`; Inhalt: `^(["].{0,210}["])$` | Free notes; always fill as pair |
| 88 | Stück | `^\d{0,8}$` | Only SKR14 (agriculture) |
| 89 | Gewicht | `^(\d{1,8}[,]\d{2})$` | Only SKR14 |
| 90 | Zahlweise | `^\d{0,2}$` | OPOS municipal: 1 Lastschrift · 2 Mahnung · 3 Zahlung |
| 91 | Forderungsart | `^(["]\w{0,10}["])$` | OPOS municipal |
| 92 | Veranlagungsjahr | `JJJJ` | OPOS municipal |
| 93 | Zugeordnete Fälligkeit | `TTMMJJJJ` | OPOS municipal |
| 94 | Skontotyp | `^\d$` | 1 Wareneinkauf · 2 Roh-/Hilfs-/Betriebsstoffe |
| 95 | Auftragsnummer | `^(["].{0,30}["])$` | Order/project; with down payments #96 required; PayPal: order/transaction ID |
| 96 | Buchungstyp | `^(["][A-Z]{2}["])$` | AA angeforderte Anzahlung/Abschlagsrechnung · AG erhaltene Anzahlung (Geldeingang) · AV erhaltene Anzahlung (Verbindlichkeit) · SR Schlussrechnung · SU Schlussrechnung (Umbuchung) · SG Schlussrechnung (Geldeingang) · SO Sonstige |
| 97 | USt-Schlüssel (Anzahlungen) | `^\d{0,4}$` | Of the later final invoice |
| 98 | EU-Mitgliedstaat (Anzahlungen) | `^(["][A-Z]{2}["])$` | |
| 99 | Sachverhalt L+L (Anzahlungen) | `^\d{0,3}$` | 0 not allowed |
| 100 | EU-Steuersatz (Anzahlungen) | `^(\d{1,2}[,]\d{2})$` | |
| 101 | Erlöskonto (Anzahlungen) | `^(\d{4,8})$` | Revenue account of final invoice |
| 102 | Herkunft-Kz | `^(["][A-Z]{2}["])$` | Replaced by "SV" on import |
| 103 | Leerfeld (Buchungs GUID) | `^(["].{0,36}["])$` | Used by DATEV |
| 104 | KOST-Datum | `TTMMJJJJ` | |
| 105 | SEPA-Mandatsreferenz | `^(["].{0,35}["])$` | Requires #17 |
| 106 | Skontosperre | `^[0\|1]$` | 1 = no cash discount allowed for this item |
| 107 | Gesellschaftername | `^(["].{0,76}["])$` | Must match partner in master data |
| 108 | Beteiligtennummer | `^(\d{4})$` | Official number; #107–110 only in agreement with tax office/advisor |
| 109 | Identifikationsnummer | `^(["].{0,11}["])$` | |
| 110 | Zeichnernummer | `^(["].{0,20}["])$` | |
| 111 | Postensperre bis | `TTMMJJJJ` | |
| 112 | Bezeichnung SoBil-Sachverhalt | `^(["].{0,30}["])$` | |
| 113 | Kennzeichen SoBil-Buchung | `^(\d{1,2})$` | 1 = created · 0 = not (default) |
| 114 | Festschreibung | `^(0\|1)$` | empty = auto-lock; **a single `1` locks the whole batch** |
| 115 | Leistungsdatum | `TTMMJJJJ` | Requires #116; agree with tax advisor |
| 116 | Datum Zuord. Steuerperiode | `TTMMJJJJ` | |
| 117 | Fälligkeit | `TTMMJJJJ` | OPOS; then Belegfeld 2 OPOS info not usable |
| 118 | Generalumkehr | `^(["](0\|1)["])$` | G or 1 = reversal |
| 119 | Steuersatz | `^(\d{1,2}[,]\d{2})$` | Only for tax keys with rate selection (e.g. 100, 400); with #120 |
| 120 | Land | `^(["][A-Z]{2}["])$` | ISO country |
| 121 | Abrechnungsreferenz | `^(["].{0,50}["])$` | Payment-provider settlement reference |
| 122 | BVV-Position | `^([1\|2\|3\|4\|5])$` | 1 Kapitalanpassung · 2 Entnahme/Ausschüttung · 3 Einlage · 4 Übertragung §6b · 5 Umbuchung |
| 123 | EU-Mitgliedstaat u. UStID (Ursprung) | `^(["].{0,15}["])$` | |
| 124 | EU-Steuersatz (Ursprung) | `^\d{2}[,]\d{2}$` | |
| 125 | Abw. Skontokonto | `^(\d{1,9})$` | Expense account for discount (Dok.-Nr. 1036387) |

Date formats used: header = `YYYYMMDD`; Belegdatum = `TTMM`; other record dates = `TTMMJJJJ`; Belegfeld 2 due date = `TTMMJJ`.

### 1.5 Wiederkehrende Buchungen (Formatkategorie 65, Version 4) — 101 fields

Currently **only EUR** allowed.

| # | Field | Regex / values |
|---|---|---|
| 1 | B1 | `^[\d]$` — Belegfeld-1 handling: 1 = fixed (max 36) · 2 = max 34 + 2 auto digits appended · 3 = auto-incremented from start number |
| 2 | WKZ Umsatz | `"EUR"` |
| 3 | Umsatz | `^(?!0{1,10}\,00)\d{1,10}\,\d{2}$` positive |
| 4 | Soll-/Haben-Kennzeichen | `"S"`/`"H"` (default S, refers to #13 Konto) |
| 5 | Kurs | `^([1-9]\d{0,3}[,]\d{2,6})$` |
| 6 | Basisumsatz | as #3 |
| 7 | WKZ Basisumsatz | `"EUR"` |
| 8 | BU-Schlüssel | `^(["][\d]{4}["])$` (overview Dok.-Nr. 0907054) |
| 9 | Gegenkonto | `^(?!0{1,9}$)(\d{1,9})$` |
| 10 | Belegfeld 1 | `^(["][\w$%-/]{0,36}["])$` OPOS key |
| 11 | Belegfeld 2 | `^(["][\w$%-/]{0,12}["])$` |
| 12 | Beginndatum | `"TTMMJJJJ"` (quoted!) — start of series |
| 13 | Konto | `^(?!0{1,9}$)(\d{1,9})$` |
| 14 | Stück | `^[\d]{0,8}$` (SKR14) |
| 15 | Gewicht | `^([\d]{1,8}[,][\d]{2})$` |
| 16 | KOST1 | `^(["](.){0,36}["])$` |
| 17 | KOST2 | `^(["](.){0,36}["])$` |
| 18 | KOST-Menge | `^[\d]{12}[,][\d]{4}$` |
| 19 | Skonto | `^([1-9][\d]{0,7}[,][\d]{2})$` |
| 20 | Buchungstext | `^(["](.){0,60}["])$` |
| 21 | Postensperre | `0\|1` |
| 22 | Diverse Adressnummer | `^(["][\w]{0,9}["])$` |
| 23 | Geschäftspartnerbank | `^([\d]{3})$` |
| 24 | Sachverhalt | 31 Mahnzins · 40 Mahngebühr |
| 25 | Zinssperre | `0\|1` |
| 26 | Beleglink | as Buchungsstapel #20 |
| 27 | EU-Land u. UStID (Bestimmung) | `^(["](.){0,15}["])$` |
| 28 | EU-Steuersatz (Bestimmung) | `^[\d]{2}[,][\d]{2}$` |
| 29 | Leerfeld | used by DATEV |
| 30 | Sachverhalt L+L | `^([\d]{1,3})$`, 0 not allowed |
| 31–33 | BU 49 Hauptfunktionstyp / -nummer / Funktionsergänzung | `\d` / `\d{0,2}` / `\d{0,3}` |
| 34–73 | Zusatzinformation – Art n / Inhalt n (n = 1…20) | Art ≤ 20, Inhalt ≤ 210 chars |
| 74 | Zahlungsweise | `^[\d]{0,2}$` (9 = Postensperre 1); priority over Belegfeld 2 |
| 75 | Forderungsart | `^(["](.){0,10}["])$` |
| 76 | Veranlagungsjahr | JJJJ |
| 77 | Zugeordnete Fälligkeit | TTMMJJJJ |
| 78 | Zuletzt per | TTMMJJJJ |
| 79 | Nächste Fälligkeit | TTMMJJJJ |
| 80 | Enddatum | TTMMJJJJ (after Beginndatum) |
| 81 | Zeitintervallart | `"TAG"` daily · `"MON"` monthly |
| 82 | Zeitabstand | TAG 1–999 · MON 1–99 |
| 83 | Wochentag | bitmask (MON): 1 Mo · 2 Di · 4 Mi · 8 Do · 16 Fr · 32 Sa · 64 So |
| 84 | Monat | empty (unused) |
| 85 | Ordnungszahl: Tag im Monat | 1–31 (MON) |
| 86 | Ordnungszahl: Wochentag | 1 first … 4 fourth · 5 last (MON) |
| 87 | Endetyp | 1 no end · 2 after n occurrences · 3 ends on date |
| 88–91 | Gesellschaftername / Beteiligtennummer / Identifikationsnummer / Zeichnernummer | as Buchungsstapel #107–110 |
| 92 | SEPA-Mandatsreferenz | ≤ 35 |
| 93 | Postensperre bis | TTMMJJJJ |
| 94 | KOST-Datum | TTMMJJJJ |
| 95 | Bezeichnung SoBil-Sachverhalt | ≤ 30 |
| 96 | Kennzeichen SoBil-Buchung | 0/1 |
| 97 | Generalumkehr | `"0"`/`"1"` |
| 98 | Steuersatz | `^(["][\d]{1,2}[,][\d]{2}["])$` (quoted here!) |
| 99 | Land | `"DE"` etc. |
| 100 | EU-Land u. UStID (Ursprung) | ≤ 15 |
| 101 | EU-Steuersatz (Ursprung) | `^[\d]{2}[,][\d]{2}$` |

### 1.6 Zahlungsbedingungen (Formatkategorie 46, Version 2) — 31 fields

⚠ No decimal separator in this format: max length = digits + decimals (e.g. Skonto % `200` = 2,00 %).

| # | Field | Regex / values |
|---|---|---|
| 1 | Nummer | `^([\d]{2,3})$` 10–999 |
| 2 | Bezeichnung | `^(["](.){0,40}["])$` |
| 3 | Fälligkeitstyp | 1 = due in days · 2 = due as calendar date |
| 4 | Skonto1 % | `^[\d]{1,4}$` |
| 5 | Skonto1 Tage | `^[\d]{0,3}$` |
| 6 | Skonto2 % | `^[\d]{1,4}$` |
| 7 | Skonto2 Tage | `^[\d]{0,3}$` |
| 8 | Fällig Tage | `^[\d]{0,3}$` |
| 9–15 | Zeitraum 1: Rechnung bis · Skonto1 Datum · Skonto1 Monat · Skonto2 Datum · Skonto2 Monat · Fällig Datum · Fällig Monat | Day fields 1–31; Monat fields 0 current · 1 next · 2 month after next |
| 16–22 | Zeitraum 2: same 7 fields | |
| 23–29 | Zeitraum 3: same 7 fields | |
| 30 | Leerfeld | `^(["](.){0,30}["])$` used by DATEV |
| 31 | Verwendung | `^[\d]$` used by DATEV |

### 1.7 Sachkontenbeschriftung (Formatkategorie 20, "Kontenbeschriftungen", Version 3) — 4 fields

Only include individually labelled accounts; standard labels come from the DATEV chart and should not be overwritten.

| # | Field | Regex |
|---|---|---|
| 1 | Konto | `^(?!0{1,9}$)(\d{1,9})$` (length per header #14) |
| 2 | Kontenbeschriftung | `^("(.){0,40}")$` |
| 3 | Sprach-ID | `"de-DE"` or `"en-GB"` (regex on page shows en-EN — inconsistency) |
| 4 | Kontenbeschriftung lang | `^("(.){0,300}")$` |

### 1.8 Debitoren/Kreditoren (Formatkategorie 16, Version 5) — 254 fields

Data-model notes:
- Per customer/vendor: multiple addresses, communication data and bank accounts. Correspondence address **and** invoice address can be imported in the same record.
- Only **one** number per communication medium is imported (exception: phone → also one "Geschäftsleitung" number). It creates the medium as standard or updates the standard one.
- Up to **10 bank accounts**; created/updated by their bank index (1–10).
- `Bankleitzahl = 0` deletes the whole bank connection — only if the batch-processing option "Bankleitzahl 0 löscht die Bankverbindung" is enabled.
- Personal account length = GL account length (header #14) + 1 (e.g. SKR03 with 4-digit GL → debtors 10000–69999, creditors 70000–99999).
- Thousands separator `.` is used in a few amount fields (#108, #127) — exception to the general rule.

Date fields `TTMMJJJJ` regex: `^((0[1-9]|[1-2][\d]|3[0-1])(0[1-9]|1[0-2])([2])([0])([\d]{2}))$`. Text fields are quoted: `^("(.){0,N}")$` (N = max length below).

**Core / correspondence address**

| # | Field | Type / max | Notes |
|---|---|---|---|
| 1 | Konto | `^(?!0{1,9}$)(\d{1,9})$` | Personal account number |
| 2 | Name (Adressatentyp Unternehmen) | text 50 | Only send fields matching #7 |
| 3 | Unternehmensgegenstand | text 50 | |
| 4 | Name (natürl. Person) | text 30 | |
| 5 | Vorname (natürl. Person) | text 30 | |
| 6 | Name (Adressatentyp keine Angabe) | text 50 | |
| 7 | Adressatentyp | `^("[\d]")$` | 0 keine Angabe · 1 natürliche Person · 2 Unternehmen (default) |
| 8 | Kurzbezeichnung | text 15 | |
| 9 | EU-Land | `^("[\w]{0,2}")$` | VAT ID = #9 + #10 (EL Greece, XI N. Ireland) |
| 10 | EU-UStID | text 13 | without country prefix |
| 11 | Anrede | text 30 | |
| 12 | Titel / Akad. Grad | text 25 | natural persons only |
| 13 | Adelstitel | text 15 | natural persons only |
| 14 | Namensvorsatz | text 14 | natural persons only |
| 15 | Adressart | `^("[\w]{0,3}")$` | STR Straße · PF Postfach · GK Großkunde (auto if empty) |
| 16 | Straße | text 36 | If street and PO box both given, PO box shown |
| 17 | Postfach | text 10 | |
| 18 | Postleitzahl | `^("[\d]{0,10}")$` | |
| 19 | Ort | text 30 | |
| 20 | Land | `^("[A-Z]{2}")$` | ISO; **mandatory outside Germany** |
| 21 | Versandzusatz | text 50 | |
| 22 | Adresszusatz | text 36 | e.g. "z. Hd. Herrn Mustermann" |
| 23 | Abweichende Anrede | text 30 | |
| 24 | Abw. Zustellbezeichnung 1 | text 50 | |
| 25 | Abw. Zustellbezeichnung 2 | text 36 | |
| 26 | Kennz. Korrespondenzadresse | `^[\d]$` | 1 = correspondence address |
| 27 | Adresse Gültig von | TTMMJJJJ | |
| 28 | Adresse Gültig bis | TTMMJJJJ | |
| 29 | Telefon | text 60 | standard phone |
| 30 | Bemerkung (Telefon) | text 40 | |
| 31 | Telefon Geschäftsleitung | text 60 | |
| 32 | Bemerkung (Telefon GL) | text 40 | |
| 33 | E-Mail | text 60 | |
| 34 | Bemerkung (E-Mail) | text 40 | |
| 35 | Internet | text 60 | |
| 36 | Bemerkung (Internet) | text 40 | |
| 37 | Fax | text 60 | |
| 38 | Bemerkung (Fax) | text 40 | |
| 39 | Sonstige | text 60 | |
| 40 | Bemerkung (Sonstige) | text 40 | |

**Bank connections 1–5 (#41–95)** — repeating block of 11 fields; block start = 41 + 11·(n−1):

| Offset | Field | Type / max |
|---|---|---|
| +0 | Bankleitzahl n | `^("[\d]{0,8}")$` |
| +1 | Bankbezeichnung n | text 30 |
| +2 | Bankkonto-Nummer n | `^("[\d]{0,10}")$` (German lengths; may differ abroad) |
| +3 | Länderkennzeichen n | `^("[\w]{0,2}")$` ISO |
| +4 | IBAN-Nr. n | text 34 |
| +5 | Leerfeld | `""` |
| +6 | SWIFT-Code n | text 11 |
| +7 | Abw. Kontoinhaber n | text 70 |
| +8 | Kennz. Hauptbankverb. n | `^("[\d]")$` 1 = main account (only one per partner) / 0 |
| +9 | Bankverb. n Gültig von | TTMMJJJJ |
| +10 | Bankverb. n Gültig bis | TTMMJJJJ |

(Bank 1 = #41–51, 2 = #52–62, 3 = #63–73, 4 = #74–84, 5 = #85–95.)

**Correspondence, payment & dunning settings**

| # | Field | Type / values |
|---|---|---|
| 96 | Leerfeld | text 3 |
| 97 | Briefanrede | text 100 |
| 98 | Grußformel | text 50 |
| 99 | Kundennummer | text 15 (not changeable with centralised business partners) |
| 100 | Steuernummer | text 20 |
| 101 | Sprache | 1 de · 4 fr · 5 en · 10 es · 19 it |
| 102 | Ansprechpartner | text 40 |
| 103 | Vertreter | text 40 |
| 104 | Sachbearbeiter | text 40 |
| 105 | Diverse-Konto | 0/1 |
| 106 | Ausgabeziel | 1 Druck · 2 Telefax · 3 E-Mail |
| 107 | Währungssteuerung | 0 payments in input currency · 2 output in EUR |
| 108 | Kreditlimit (Debitor) | `^[\d.]{0,13}$` e.g. 1.123.123.123 (debtors only) |
| 109 | Zahlungsbedingung | `^[\d]{0,3}$` — number of a stored payment term (see 1.6) |
| 110 | Fälligkeit in Tagen (Debitor) | `^[\d]{0,3}$` |
| 111 | Skonto in Prozent (Debitor) | `^([1-9][\d]{0,1}[,][\d]{2})$` e.g. 12,12 |
| 112 | Kreditoren-Ziel 1 (Tage) | `^[\d]{0,2}$` (creditors only, #112–120) |
| 113 | Kreditoren-Skonto 1 (%) | `NN,NN` |
| 114 | Kreditoren-Ziel 2 (Tage) | |
| 115 | Kreditoren-Skonto 2 (%) | |
| 116 | Kreditoren-Ziel 3 Brutto (Tage) | `^[\d]{0,3}$` |
| 117 | Kreditoren-Ziel 4 (Tage) | |
| 118 | Kreditoren-Skonto 4 (%) | |
| 119 | Kreditoren-Ziel 5 (Tage) | |
| 120 | Kreditoren-Skonto 5 (%) | |
| 121 | Mahnung | 0 none · 1 1st · 2 2nd · 3 1st+2nd · 4 3rd · 6 2nd+3rd · 7 1st+2nd+3rd · 9 no dunning |
| 122 | Kontoauszug | 1 all items · 2 only if an item is dunnable · 3 all dunnable items · 9 none |
| 123–125 | Mahntext 1–3 | empty or text group 1–9 |
| 126 | Kontoauszugstext | empty, 1–8, 9 = none |
| 127 | Mahnlimit Betrag | `^([1-9][\d.]{0,5}[,][\d]{2})$` e.g. 12.123,12 |
| 128 | Mahnlimit % | `NN,NN` |
| 129 | Zinsberechnung | 0 MPD key applies · 1 fixed rate · 2 graduated · 9 none |
| 130–132 | Mahnzinssatz 1–3 | `NN,NN` |
| 133 | Lastschrift | `"0"`/empty default · `"7"` SEPA debit single invoice · `"8"` SEPA debit multiple invoices · `"9"` none |
| 134 | Leerfeld | |
| 135 | Mandantenbank | `^[\d]{0,4}$` client bank used for direct debit |
| 136 | Zahlungsträger | `"5"` Einzelscheck · `"6"` Sammelscheck · `"7"` SEPA/foreign transfer single · `"8"` multiple · `"9"` none |
| 137–151 | Indiv. Feld 1–15 | text 40 (fields 11–15 currently not imported) |

**Invoice address (#152–164)**

| # | Field | Type |
|---|---|---|
| 152 | Abweichende Anrede (Rechnungsadresse) | text 30 |
| 153 | Adressart (Rechnungsadresse) | STR/PF/GK |
| 154 | Straße (Rechnungsadresse) | text 36 |
| 155 | Postfach (Rechnungsadresse) | text 10 |
| 156 | Postleitzahl (Rechnungsadresse) | digits 10 |
| 157 | Ort (Rechnungsadresse) | text 30 |
| 158 | Land (Rechnungsadresse) | ISO 2 |
| 159 | Versandzusatz (Rechnungsadresse) | text 50 |
| 160 | Adresszusatz (Rechnungsadresse) | text 36 |
| 161 | Abw. Zustellbezeichnung 1 (Rechnungsadresse) | text 50 |
| 162 | Abw. Zustellbezeichnung 2 (Rechnungsadresse) | text 36 |
| 163 | Adresse Gültig von (Rechnungsadresse) | TTMMJJJJ |
| 164 | Adresse Gültig bis (Rechnungsadresse) | TTMMJJJJ |

**Bank connections 6–10 (#165–219)** — same 11-field block as above (Bank 6 = #165–175, 7 = #176–186, 8 = #187–197, 9 = #198–208, 10 = #209–219). Note: BLZ/Konto here are `(.)` text, not digits-only.

**Further fields**

| # | Field | Type / values |
|---|---|---|
| 220 | Nummer Fremdsystem | text 15 — your external ID (⚠ overwritten by DATEV when centralised business partners are used) |
| 221 | Insolvent | 0/1 |
| 222–231 | SEPA-Mandatsreferenz 1–10 | text 35 — one per bank connection; mandate must exist in SEPA mandate management |
| 232 | Verknüpftes OPOS-Konto | `^[\d]{0,9}$` corresponding creditor/debtor account |
| 233 | Mahnsperre bis | TTMMJJJJ |
| 234 | Lastschriftsperre bis | TTMMJJJJ |
| 235 | Zahlungssperre bis | TTMMJJJJ |
| 236 | Gebührenberechnung | 0/1 |
| 237–239 | Mahngebühr 1–3 | `^([1-9][\d]{0,1}[,][\d]{2})$` EUR, e.g. 5,10 |
| 240 | Pauschalenberechnung | 0/1 |
| 241–243 | Verzugspauschale 1–3 | `^([1-9][\d]{0,2}[,][\d]{2})$` EUR, e.g. 10,50 |
| 244 | Alternativer Suchname | text 50 |
| 245 | Status | 0 aktiv · 1 inaktiv |
| 246 | Anschrift manuell geändert (Korrespondenzadresse) | 0/1 |
| 247 | Anschrift individuell (Korrespondenzadresse) | text 306 |
| 248 | Anschrift manuell geändert (Rechnungsadresse) | 0/1 |
| 249 | Anschrift individuell (Rechnungsadresse) | text 306 |
| 250 | Fristberechnung bei Debitor | 0/1 |
| 251–253 | Mahnfrist 1–3 | `^[\d]{0,3}$` days |
| 254 | Letzte Frist | `^[\d]{0,3}$` days |

### 1.9 Diverse Adressen (Formatkategorie 48, Version 2) — 191 fields

Same conditions as Debitoren/Kreditoren. "Diverse Adressen" = one-off customers/vendors managed under a shared OPOS account flagged as "Diverses" (e.g. 20000 = diverse debtors A–K). Referenced from Buchungsstapel #16 (`Diverse Adressnummer`).

| # | Field | Type / max |
|---|---|---|
| 1 | Adressnummer | `^["](.){0,9}["]$` alphanumeric |
| 2 | Konto | `^[\d]{1,9}$` personal account the address belongs to |
| 3 | Anrede | text 30 |
| 4 | Name (Unternehmen) | text 50 |
| 5 | Unternehmensgegenstand | text 50 |
| 6 | Kurzbezeichnung | text 15 |
| 7 | Name (natürl. Person) | text 30 |
| 8 | Vorname (natürl. Person) | text 30 |
| 9 | Name (keine Angabe) | text 50 (page labels it "natürl. Person") |
| 10 | Adressatentyp | `"0"` keine Angabe · `"1"` natürliche Person · `"2"` Unternehmen (default) |
| 11 | Titel/Akad. Grad | text 25 |
| 12 | Adelstitel | text 15 |
| 13 | Namensvorsatz | text 14 |
| 14 | Abweichende Anrede | text 30 |
| 15 | Adressart | STR/PF/GK |
| 16 | Straße | text 36 |
| 17 | Postfach | text 10 |
| 18 | Postleitzahl | digits 10 |
| 19 | Ort | text 30 |
| 20 | Land | ISO 2 |
| 21 | Versandzusatz | text 50 |
| 22 | Adresszusatz | text 36 |
| 23 | Abw. Zustellbezeichnung 1 | text 50 |
| 24 | Abw. Zustellbezeichnung 2 | text 36 |
| 25 | Kennz. Korrespondenzadresse | 1 |
| 26 | Adresse Gültig von | TTMMJJJJ |
| 27 | Adresse Gültig bis | TTMMJJJJ |
| 28–40 | Rechnungsadresse: Abw. Anrede · Adressart · Straße · Postfach · PLZ · Ort · Land · Versandzusatz · Adresszusatz · Abw. Zustellbez. 1 · Abw. Zustellbez. 2 · Gültig von · Gültig bis | same types as #14–27 |
| 41–52 | Telefon · Bem. · Telefon GL · Bem. · E-Mail · Bem. · Internet · Bem. · Fax · Bem. · Sonstige · Bem. | value text 60, remark text 40 |
| 53–162 | Bank connections 1–10 | 11-field block per bank (BLZ 8 · Bankbezeichnung 30 · Kontonummer 10 · Länderkennzeichen 2 · IBAN 34 · Leerfeld · SWIFT 11 · Abw. Kontoinhaber 70 · Kennz. Hauptbankverb. `"0"/"1"` · Gültig von · Gültig bis); bank n starts at 53 + 11·(n−1) |
| 163 | Kundennummer | text 15 |
| 164 | Ansprechpartner | text 40 |
| 165 | Vertreter | text 40 |
| 166 | Sachbearbeiter | text 40 |
| 167 | Briefanrede | text 100 |
| 168 | Grußformel | text 50 |
| 169 | Sprache | 1 de · 4 fr · 5 en · 10 es · 19 it |
| 170 | Ausgabeziel | 1 Druck · 3 E-Mail |
| 171–180 | Indiv. Feld 1–10 | text 40 |
| 181–190 | SEPA-Mandatsreferenz 1–10 | text 35 |
| 191 | Nummer Fremdsystem | text 15 |

### 1.10 Import/Export channels

| Direction | Channel |
|---|---|
| Import | Manual: DATEV Rechnungswesen › Stapelverarbeitung |
| Import | Automated local: console app `KrStaPv.exe` (**no Unicode**) |
| Import | Via DATEV data center: **Online API `accounting:extf-files`** ← our path |
| Export | Manual: DATEV Rechnungswesen › Export › DATEV-Format |
| Export | Automated local: console app `KRExport.exe` |

### 1.11 Appendix — format category / name / version matrix

| Kategorie | Formatname | Formatversion | DATEV DVD / Rechnungswesen |
|---|---|---|---|
| 16 | Debitoren/Kreditoren | 5 | ab 14.0 / 9.1 |
| 20 | Kontenbeschriftungen | 3 | ab 14.1 / 9.29 |
| 21 | Buchungsstapel | **13** / 12 / 11 / 10 | 13: (Feb 2024) · 12: ab 17.0/12.2 · 11: ab 15.0/10.1 · 10: ab 14.0/9.1 |
| 44 | Textschlüssel | 2 | ab 14.0 / 9.1 |
| 46 | Zahlungsbedingungen | 2 | ab 14.0 / 9.1 |
| 48 | Diverse Adressen | 2 | ab 14.0 / 9.1 |
| 65 | Wiederkehrende Buchungen | 4 / 3 | 4: (Jun 2021) · 3: ab 15.0/10.1 |
| 66 | Natural-Stapel | 2 | ab 14.0 / 9.1 |

(The portal's version column is slightly mis-aligned for 21/65; mapping above is the most plausible reading — verify.)

### 1.12 Appendix — regex notation used by DATEV

`[]` one character (e.g. `[1-5]`, `[^1-5]`, `[a-zA-Z+-]`) · `{m,n}` repetition (`{0,n}` = optional, `{1,n}` = mandatory) · `(x|y)` alternatives · `\d` = `[0-9]` · `\w` = `[a-zA-Z0-9_]` · `.` any char. Note: the length limit in `["].{0,N}["]` counts characters **inside** the quotes. ⚠ DATEV's own regexes are not always strictly valid (e.g. `[0|1]`, `[TAG|MON]`, missing `^`) — implement the *intent*, not the literal pattern.

### 1.13 Appendix — Naturalstapel (category 66, agriculture SKR14 only) — 15 fields

1 Textschlüssel `\d{1,9}` · 2 Art (2 Erzeugung · 21 Versetzung · 24 Verfüttert an · 25 Verbraucht für · 26 Aussaat/Saatgut · 27 Verendet · 28 Schwund · 29 Entnahme) · 3 Stück `\d{1,8}` (animals) · 4 Gewicht `\d{1,8}` · 5 Beleg text 36 · 6 Datum TTMM · 7 An/Für Textschlüssel `\d{0,4}` (mandatory for Versetzung/Verbraucht für/Verfüttert an) · 8 Text 60 · 9 Entnahmekonto `\d{0,9}` · 10 Gesellschaftername 76 · 11 Beteiligtennummer `\d{0,4}` · 12 Identifikationsnummer 11 · 13 Zeichnernummer 20 · 14 Herkunft-Kz 2 · 15 Abschlussnummer `\d{0,2}` (= "0"). Not relevant for our use case.

### 1.14 Tools & sample data

- **Prüfprogramm DATEV-Format** (validator tool) — download on the "Tools" tab: https://developer.datev.de/de/file-formats/details/datev-format/tools (Windows tool). **MUST** be used to validate files before the DATEV approval review.
- **Musterdaten** (sample files) — download on https://developer.datev.de/de/file-formats/details/datev-format/sample-data
- (Both are buttons on the portal, not direct links. The SPA sub-pages only load reliably when navigated inside the portal — start at the "getting-started" URL.)

### 1.15 Changelog (header version 700)

| Date | Format | Change |
|---|---|---|
| Mar 2025 | all | Improved some regular expressions |
| Feb 2024 | Buchungsstapel | Version 12 → **13**; field 125 "Abw. Skontokonto" added |
| Jun 2021 | Buchungsstapel | 11 → 12; fields 123 "EU-Land u. UStID (Ursprung)", 124 "EU-Steuersatz (Ursprung)" added; 40/41 adjusted |
| Jun 2021 | Wiederkehrende Buchungen | 3 → 4; fields 100/101 (Ursprung) added; 27/28 adjusted |
| Jan 2021 | Buchungsstapel | 10 → 11; fields 121 "Abrechnungsreferenz", 122 "BVV-Position" added |
| Jan 2021 | Wiederkehrende Buchungen | 2 → 3; fields 98/99 added |
| Oct 2018 | all | New main version 700 |

---

## 2. API product `accounting:extf-files` (v2.0 product, API path **v3**)

Portal: https://developer.datev.de/de/product-detail/accounting-extf-files/2.0/overview · Docs: …/2.0/documentation · Reference: …/2.0/reference

Purpose: upload transaction data (Bewegungsdaten) and master data (Stammdaten) in DATEV-Format (`EXTF` only) to the DATEV data center, from where DATEV Rechnungswesen fetches them. Part of use case **"DATEV Buchungsdatenservice"** (bookings + document images between ERP/invoicing apps and DATEV). Service quality: PLATIN. Auth: OAuth 2.0 + OpenID Connect.

### 2.1 Servers

| Env | Base URL |
|---|---|
| Production | `https://accounting-extf-files.api.datev.de/platform/v3` |
| Sandbox | `https://accounting-extf-files.api.datev.de/platform-sandbox/v3` |

### 2.2 Security

- OAuth2 Authorization Code (OIDC) — Authorize: `https://login.datev.de/openid/authorize` · Token: `https://api.datev.de/token`
- Scope: **`datev:accounting:extf-files-import`** (upload + status check)
- Header API key: **`X-DATEV-Client-Id`** (app client ID). Request examples also send `X-DATEV-Client-Secret`.
- `Authorization: Bearer <access_token>`

### 2.3 Endpoints

**POST `/clients/{client-id}/extf-files/import`** — transfer one DATEV-Format file

| Parameter | In | Req | Notes |
|---|---|---|---|
| `client-id` | path | ✔ | `<Beraternummer>-<Mandantennummer>`, e.g. `29098-100` (must match header fields 11/12, else error 1008834) |
| `Accept` | header | | `application/json;charset=utf-8` |
| `Content-Type` | header | | `application/octet-stream` (raw CSV bytes as body) |
| `Filename` | header | ✔ | pattern `EXTF_.{0,51}\.csv`, e.g. `EXTF_BS_20200101_1.csv`; disallowed chars → `_` (see DATEV Hilfe-Dok. 1023095) |
| `Reference-Id` | header | | your unique transfer reference (support), pattern `[-0-9A-Za-z_äöüÄÖÜß_. +?;]{0,254}`, e.g. `Buchungsstapel_Verkäufe_2020_01_Nr_001` |
| `Client-Application-Version` | header | | your app version (support), same pattern, e.g. `2.0c` |

Response **202 Accepted** — file received, processing async (also returned for virus-infected files → they're deleted; check job!). Headers:
- `Retry-After` (int, seconds) — minimum wait before polling the job (e.g. 5)
- `Location` — job URL relative to server URL, e.g. `/clients/717488-20206/extf-files/jobs/8a772151-6c21-40fe-96ae-4d42cbeeda5a`

```bash
curl --request POST \
  --url https://accounting-extf-files.api.datev.de/platform/v3/clients/{client-id}/extf-files/import \
  --header 'authorization: Bearer <TOKEN>' \
  --header 'x-datev-client-id: <CLIENT_ID>' \
  --header 'x-datev-client-secret: <CLIENT_SECRET>' \
  --header 'accept: application/json;charset=utf-8' \
  --header 'content-type: application/octet-stream' \
  --header 'filename: EXTF_BS_20200101_1.csv' \
  --header 'reference-id: Buchungsstapel_Verkaeufe_2020_01_Nr_001' \
  --header 'client-application-version: 2.0c' \
  --data-binary @EXTF_BS_20200101_1.csv
```

**GET `/clients/{client-id}/extf-files/jobs`** — states of all known jobs. Query: `skip` (int), `top` (int; max 100 — larger/no value → 100).

**GET `/clients/{client-id}/extf-files/jobs/{job-id}`** — state of one job → **200** with `Job` object.

⚠ Path discrepancy: the reference shows `/extf-files/jobs/{job-id}`; the interface-requirements guide writes `/extf-files/import/jobs/{jobid}`. **Use the `Location` header returned by the POST** — don't hard-code.

### 2.4 Schemas (Definitions)

`Job`:

| Property | Type | Description / example |
|---|---|---|
| `id` | string | job ID |
| `filename` | string | `EXTF_AusgangsrechnungenMaerz.CSV` |
| `fiscal_year_begin` | date | first day of FY |
| `client_application_display_name` | string | name of uploading system |
| `client_application_vendor` | string | vendor |
| `client_application_version` | string | |
| `data_category_id` | int | e.g. 21 = Buchungsstapel |
| `date_from` / `date_to` | date | batch period |
| `label` | string | batch label (truncated at 250) |
| `number_of_accounting_records` | int | e.g. 127 |
| `reference_id` | string | your Reference-Id |
| `result` | string enum | job status, e.g. `failed`; success value per guide = `success` (enum list not rendered on the portal — verify against OpenAPI doc; treat any value other than success as not-yet-successful) |
| `timestamp` | date-time | receipt time, e.g. `2020-04-13T17:55:42Z` |
| `validation_details` | `ValidationDetails` | see below |

`ValidationDetails`: `type` (URL to DATEV help doc, e.g. `https://wissensplattform.apps.datev.de/help/document/1008834`), `title` (e.g. "Invalid EXTF-header"), `detail`, `affected_elements[]` of `AffectedElement` { `name` (e.g. "DATEV Format Identifier"), `reason` (e.g. "must be 'EXTF'") }.

### 2.5 Job validation error codes

| Code | Category | Reason |
|---|---|---|
| 1008833 | Invalid file | No payload · more than **99 999 postings** · encoding not one of **Windows-1252, UTF-8, UTF-16LE, UTF-16BE** |
| 1008834 | EXTF-header | Missing header columns · header > **1000 chars** · invalid combination category/name/version · DateFrom > DateTo · Beraternummer or Mandantennummer ≠ upload `client-id` · invalid field (1) Kennzeichen must be EXTF, (2) Version, (3) Datenkategorie, (4) Formatname, (5) Formatversion, (6) Erzeugt am, (7) Importiert, (11) Berater, (12) Mandant, (13) WJ-Beginn, (14) Sachkontenlänge, (15) Datum von, (16) Datum bis · reserved fields (23–26, 29, 30) must be empty |
| 1008836 | Virus found | file contains a virus |
| 1008837 | Try again | internal error, retry |
| 1008838 | Missing permission | permission for this client-id missing/expired → customer must contact tax advisor |

Note: the service only validates the **header**. Full content validation happens later in DATEV Rechnungswesen — so pre-validate with the Prüfprogramm.

### 2.6 Interface requirements (Schnittstellenvorgaben, for DATEV approval) — v1.2, 11.11.2026

API workflow: (1) check permissions → (2) upload documents (`accounting:documents`) → (3) upload DATEV-Format file → (4) verify via job status.

Sandbox: base `https://<api-name>.api.datev.de/platform-sandbox/` — only coarse validation, no real processing/storage; real results only visible in production approval.

1. **Permission check** — `GET https://accounting-clients.api.datev.de/platform[-sandbox]/v2/clients` (all) or `…/v2/clients/{client-id}` (single). Only clients whose services include **"Buchungsdatenservice"** may receive data.
   - MUST use one of the two. If list endpoint: paged UI showing company name + Berater-/Mandantennummer. If single: show where the user enters Berater-/Mandantennummer. **With long-term (offline) tokens only the single endpoint is allowed.**
   - Getting a token ≠ having permission: call GET clients right after token issue; only then show "connected".
   - Also `GET https://accounting-documents.api.datev.de/platform[-sandbox]/v2/clients/{client-id}` → 200 ok / 403 no permission / 404 client doesn't exist; check `"is_document_management_available": true`. **MUST** check directly after obtaining the token.
   - Sandbox test cases: Berater **455148** Mandant **3** = no Buchungsdatenservice permission; invalid Berater/Mandant numbers.
2. **Documents** — prefer `PUT …/v2/clients/{client-id}/documents/{guid}` (own RFC 4122 GUID, 8-4-4-4-12, prevents duplicates); `POST …/documents` if you can't create GUIDs. One document per call. **MUST** send `metadata` JSON incl. `category` (= your app), `folder` (doc type), `register` (YYYY-MM), e.g. (SuperERP, Belege, 2023-05); optional `document_type` (offer user a toggle), `note`. Production MUST: ≥ 2 documents in different months, readable but small files. Challenges: too-large file, wrong file extension.
3. **DATEV-Format upload** — `POST https://accounting-extf-files.api.datev.de/platform[-sandbox]/v3/clients/{client-id}/extf-files/import`. Upload linked documents **first**, then the CSV; link via **Beleglink (column 20)**. App must prevent re-sending the same transaction data by default, but allow a deliberate re-send for support cases.
4. **Job status** — poll job URL from `Location`, **after `Retry-After` seconds** (SHOULD). Only `result = success` may be shown as successful; otherwise display the error messages. Sandbox: Berater **455148** Mandant **2** always returns an error (test error handling).
   - Production MUST: transaction data for **two different months**; data imports error-free into Rechnungswesen; linked document visible in Rechnungswesen. SHOULD: also send Debitoren/Kreditoren master data. Challenges: client with deviating fiscal year, invoice corrections, re-sending.
- MUST: keep a healthy ratio of PUT/POST to GET (not 30 GETs per document).
- Production approval requires a real DATEV Rechnungswesen + Unternehmen online test client with Buchungsdatenservice registration. Also follow the general Cloud Integration requirements: https://developer.datev.de/de/guides/interface-requirements

### 2.7 File requirements (Schnittstellenvorgaben Datei)

- **MUST:** header version 700, minimum format versions **Buchungsstapel 12** and **Debitoren/Kreditoren 5** (current: 13 / 5).
- **MUST:** generate per spec and validate with the Prüfprogramm before submitting samples (charset, field lengths, special characters!). SHOULD: test-import into a production test client.
- Split transaction files by **month and business-transaction type**; don't send single records per file either.
- Use header field 17 "Bezeichnung" to name the use case in sample files.
- Approval: book an appointment, email sample files; DATEV consultant reviews.

Required base fields — **Buchungsstapel**: 1 Umsatz, 2 S/H, 3–6 currency fields (FX only), 7 Konto, 8 Gegenkonto, 10 Belegdatum, 11 Belegfeld 1, 12 Belegfeld 2, 13 Skonto (payments), 14 Buchungstext, 20 Beleglink, 40/41 EU destination (OSS), 95 Auftragsnummer (down payments, ePayment), 96 Buchungstyp (down payments), 115/116 Leistungsdatum + Steuerperiode, 118 Generalumkehr, EU origin (OSS) — the guide says fields 122/123 but in format v13 these are **123/124** (122 = BVV-Position) → use 123/124.

Sample files required per supported use case: outgoing/incoming invoices, credit notes/corrections/Generalumkehr (from DATEV sample PDFs); cash data & payments (≥ 3 records each, own data); special cases ePayment, Leistungsdatum, foreign currency, down-payment/final invoices, OSS (≥ 3 records each).

**Debitoren/Kreditoren** base fields: 1 Konto, 2 Name Unternehmen / 4+5 Name+Vorname natürl. Person, 7 Adressatentyp, 8 Kurzbezeichnung, 9+10 EU-Land + UStID (companies), 11 Anrede, 15 Adressart, 16 Straße, 17 Postfach, 18 PLZ, 19 Ort, 20 Land, 26 Kennz. Korrespondenzadresse = 1.

**Sachkontenbeschriftungen** base fields: 1 Konto, 2 Kontenbeschriftung, 3 Sprach-ID.

### 2.8 Product changelog (API)

| Version | Change |
|---|---|
| 3.0.0 (breaking) | The uploaded file is **deleted immediately after import** (successful or failed); **job status stays queryable for up to 24 months**. Route changed from `https://api.datev.de/accounting/v2/clients/{client-id}/extf-files` to the new platform host + `/platform/v3/clients/{client-id}/extf-files` (changelog writes host `accounting-clients.api.datev.de` — the reference and guides use `accounting-extf-files.api.datev.de`; use the latter). |
| 2.0.0 | Completion of version 1.0 |

Known issues: none listed.

### 2.9 Developer onboarding (Erste Schritte — same for all products)

1. Register/log in with a DATEV account. 2. Join or create an organization (creating requires being a DATEV business partner; link via Beraternummer, otherwise one is created). 3. Create an app in the org dashboard → Client ID + Client Secret. 4. Subscribe the app to products → sandbox access. 5. Production upgrade only after DATEV technical approval (book a "Freigabetermin").

---

## 3. API product `accounting:documents` (v2.0, API path v2)

Portal: https://developer.datev.de/de/product-detail/accounting-documents/2.0/overview · Docs: …/2.0/documentation · Reference: …/2.0/reference

Purpose: upload scanned/digital receipts (Belegbilder) into the inbox of **Belege online** in **DATEV Unternehmen online (DUO)**, for the tax advisor's bookkeeping. Metadata "Dokumenttyp" (document type) and "Notes" can be attached. **Multi-page documents must be merged into one file before upload** (or use the stapled endpoint). Limits: **max 20 MB per file**, max 500 MB per data package. Used by use cases **DATEV Belegbilderservice Rechnungswesen** and **DATEV Buchungsdatenservice**. Service quality: PLATIN. Prerequisites: DATEV Hilfe-Dok. 1000731 "DATEVconnect online: Belegbilder übergeben" — https://www.datev.de/hilfe/1000731

### 3.1 Servers & security

| Env | Base URL |
|---|---|
| Production | `https://accounting-documents.api.datev.de/platform/v2` |
| Sandbox | `https://accounting-documents.api.datev.de/platform-sandbox/v2` |

OAuth2 Authorization Code (OIDC): authorize `https://login.datev.de/openid/authorize`, token `https://api.datev.de/token`. Scopes: **`accounting:clients:read`** (client data per user permissions), **`accounting:documents`** (transfer documents). Header `X-DATEV-Client-Id`. Security scheme names in the spec: `datev_openid`, `datev_idp_next` (adds `openid`), `datev_openid_sandbox`. Responses: JSON only; null values omitted; property order not guaranteed.

### 3.2 Endpoints

| Method | Path | Purpose | Success |
|---|---|---|---|
| GET | `/clients` | Clients the user can access | 200 `Client[]` |
| GET | `/clients/{client-id}` | Basic data of one client (incl. Belege online availability, fiscal years) | 200 `Client` |
| GET | `/clients/{client-id}/document-types` | Document types (Belegtypen) of the client | 200 `DocumentType[]` |
| POST | `/clients/{client-id}/documents` | Upload one document (DATEV generates ID) | 201 `Document` |
| PUT | `/clients/{client-id}/documents/{document-id}` | Upload one document with **your own GUID** (not an update! existing ID → error) | 201 `Document` |
| GET | `/clients/{client-id}/duo-version` | Allowed file extensions (depends on DUO status: DuoNext vs. classic) | 200 `DuoVersion` |
| PUT | `/clients/{client-id}/documents/stapled` | Upload several files shown as **one logically stapled document** | 201 `Document` |

`client-id` = `<Beraternummer>-<Mandantennummer>`, e.g. `455148-1`.

**POST/PUT documents — request:** `Content-Type: multipart/form-data`, `Accept: application/json`. Parts:
- `file` (binary) — exactly one file; part content-type must match the file. **ZIP not supported.** Accepted types/sizes are set by Belege online (query `duo-version`).
- `metadata` (JSON object, optional) — see schema.
- `custom_metadata` (JSON object, optional) — `{ "sequence_first_guid": "<guid>", "sequence_position": 3 }` (position relative to first GUID, ±).

Stapled: `files` = array of files + one optional `metadata` for all.

File names: UTF-8, **precomposed** Unicode only (NFC — e.g. `ä` as one code point; decomposed not supported, applies to metadata too). Allowed characters: space `&()+-._` `0-9A-Za-z` and Latin-1 letters `ÀÁÂÃÄÅÆÇÈÉÊËÌÍÎÏÐÑÒÓÔÕÖØÙÚÛÜÝÞßàáâãäåæçèéêëìíîïðñòóôõöøùúûüýþÿ`; others → `_`. Recommend warning the user when a file exceeds **500 kB**.

`document_type` must exist for the client (else **400**); empty → ignored and shown as "ohne Belegtyp". Users should be able to choose "no document type".

```bash
curl --request POST \
  --url https://accounting-documents.api.datev.de/platform/v2/clients/{client-id}/documents \
  --header 'authorization: Bearer <TOKEN>' \
  --header 'x-datev-client-id: <CLIENT_ID>' \
  --header 'accept: application/json' \
  -F 'file=@Testrechnung-Eingang.pdf;type=application/pdf' \
  -F 'metadata={"document_type":"Rechnungseingang","note":"This is an example note."};type=application/json'
```

### 3.3 Schemas

| Schema | Properties |
|---|---|
| `Client` | `client_number` int32 · `consultant_number` int32 · `id` string (`455148-1`) · `name` · `is_document_management_available` bool (Belege online exists) · `basic_accounting_information[]` (last 3 fiscal years) |
| `BasicAccountingInformation` | `fiscal_year_start` date · `fiscal_year_end` date · `account_length` int (4–8, GL account length) · `datev_chart_of_accounts` int (**deprecated**) · `ledgers` |
| `Ledgers` | `is_accounts_payable_ledger_available` · `is_accounts_receivable_ledger_available` · `is_cash_ledger_available` (bool) |
| `DocumentType` | `name` (e.g. "Rechnungseingang") · `category` enum (e.g. `invoices_received`; others presumably `invoices_issued`, `other_documents` — verify) · `debit_credit_identifier` enum (e.g. `debit`/`credit`) |
| `metadata` | `document_type` (name of document type) · `note` (max 255) · `category` / `folder` / `register` (levels 1–3 of the Belege online repository, e.g. "MySoftwareCompany" / "Invoices" / "2019/05"; created on the fly) |
| `custom_metadata` | `sequence_first_guid` (GUID) · `sequence_position` (int) |
| `Document` (response) | `id` · `files[]` (`FileInfo`: `id`, `name`, `size`, `upload_date` date-time, `media_type`) · `document_type` · `note` |
| `DuoVersion` | `allowed_file_extensions[]` · `allowed_staple_file_extensions[]` · `staple_logic` (e.g. `logically`) |
| `ErrorMessage` | `error` (DATEV code, e.g. `#DCO01004`) · `request_id` · `error_description` (e.g. `restapi.MultipartUploadFault`) · `error_uri` (help search link) |

The client-detail endpoint also tells whether import is possible for a fiscal year; if the matching FY is missing, DATEV may auto-create it when a previous FY meets certain requirements (see examples on the reference page).

### 3.4 Product changelog (API)

| Version | Change |
|---|---|
| 2.0.0 | no listed changes |
| 1.2.0 | `POST /documents`, `PUT /documents/{guid}`, `PUT /documents/stapled`: added `category`, `folder`, `register` to the `metadata` object |

Known issues: none listed.

### 3.5 Interface requirements — Belegbilderservice Rechnungswesen (v1.0, 03.04.2023)

Workflow: check permissions → fetch metadata (document types) → transfer documents (manual click or rule-based) → re-check permissions & metadata before transfers.

- **MUST** use `GET /clients` (paged UI with company name + Berater/Mandant no.) or `GET /clients/{client-id}` (with input field). Token ≠ permission — verify with GET clients before showing "connected".
- **MUST** use `GET …/document-types`, show them transparently, and re-check **once per transfer day** (DON'T check before every single document). Show in the review how your app's doc types map to Belege online. Renamed/deleted types → 400.
- **MUST**: ≥ 2 documents with different document types; `document_type` sent for every document; readable quality (OCR must recognise all values) but small files — explain your compression.
- SHOULD: use `note`. **DON'T** hard-code document types. **DON'T** use `category`/`folder`/`register` in this use case.
- ⚠ Contradiction: the *Buchungsdatenservice* requirements (extf-files, §2.6) say `category`/`folder`/`register` are **MUST**. → Choose per use case you're certified for.
- Stapled PUT: lets the user un-staple/re-staple in Belege online (helpful after scan-split errors) and allows splitting > 20 MB documents.
- MUST: healthy ratio of uploads to GETs.

---

## 4. API product `accounting:dxso-jobs` (v2.0, API path v2)

Portal: https://developer.datev.de/de/product-detail/accounting-dxso-jobs/2.0/overview · Docs: …/2.0/documentation · Reference: …/2.0/reference

Purpose: transfer **structured invoice and cash data (+ document images)** in the format **"DATEV XML-Schnittstelle online" (v4.0+)** to DATEV Unternehmen online. Generates document records for **Belege online** (editing mode "Erweitert"), **Rechnungseingangsbuch / Rechnungsausgangsbuch online** or **Kassenbuch online**; documents are stored in Belege online and auto-linked; posting suggestions are then generated for DATEV Rechnungswesen. Use case: **DATEV Rechnungsdatenservice 1.0**. Service quality: PLATIN.

Related docs:
- DATEV Hilfe 1071255 "DATEVconnect online: Daten übernehmen" (customer prerequisites) — https://www.datev.de/hilfe/1071255
- DATEV Hilfe 1070393 — validator tool (Prüftool) for DMS, invoice and cash XML files — https://www.datev.de/hilfe/1070393
- XML format "Belegsatzdatendatei" (LEDGER): https://developer.datev.de/de/file-format/details/datev-xml-interface-online/format-specification-/record-data-file-
- Customer setup of Rechnungsdatenservice 1.0: https://www.datev.de/web/de/mydatev/datev-cloud-services/rechnungsdatenservice-1-0-einrichten/

> ⚠ This product does **not** use the CSV DATEV-Format — it needs the XML interface (separate spec, not captured in this document).

### 4.1 Servers & security

| Env | Base URL |
|---|---|
| Production | `https://accounting-dxso-jobs.api.datev.de/platform/v2` |
| Sandbox | `https://accounting-dxso-jobs.api.datev.de/platform-sandbox/v2` (technical mock — returns predefined values unrelated to your data) |

OAuth2 Authorization Code (OIDC) as above. Scopes: **`accounting:clients:read`**, **`accounting:dxso-jobs`**. Header `X-DATEV-Client-Id`. Sandbox: Beraternummer **455148**, Mandanten 1–6; only **`455148-1`** has all permissions for this service.

### 4.2 Endpoints & flow

| # | Method | Path | Notes | Success |
|---|---|---|---|---|
| 1 | GET | `/clients` · `/clients/{client-id}` | permissions + config (same `Client` / `BasicAccountingInformation` / `Ledgers` schema as accounting:documents) | 200 |
| 2 | POST | `/clients/{client-id}/dxso-jobs` | create job (= the "ZIP envelope" of the XML interface). `Content-Type: application/json` | 201 |
| 3 | POST | `/clients/{client-id}/dxso-jobs/{job-id}/files` | attach **one file per request** (`multipart/form-data`, part name `files`, binary) — **not** a ZIP | 201 `{}` |
| 4 | PUT | `/clients/{client-id}/dxso-jobs/{job-id}` | finalize → processing starts. `Content-Type: application/merge-patch+json`, body `{"ready": true}` | 204 |
| 5 | GET | `/clients/{client-id}/dxso-jobs/{job-id}` | job status | 200 |
| 6 | GET | `/clients/{client-id}/dxso-jobs/{job-id}/protocol-entries` | detailed import protocol (as in Belege online) | 200 |
| – | DELETE | `/clients/{client-id}/dxso-jobs/{job-id}` | cancel a **non-finalized** job (status 0); deletes all its data/protocol | |

**Create job body** (`DXSoJobCreationInfo`):

```json
{ "import_type": "accountsReceivableLedgerImport", "accounting_month": "2017-01" }
```

- `import_type` enum: `accountsPayableLedgerImport` (incoming invoices) · `accountsReceivableLedgerImport` (outgoing invoices) · `cashLedgerImport` (cash).
- `accounting_month`: `YYYY-MM` — should be used. One job **per data type and per accounting month**.
- Response `201`: `id` (job GUID, e.g. `27347365-EE83-71F8-66BD-C7176F769BB8`), `account_length` (int, GL length for that ledger/FY), `ledger_folder_names[]` (names of existing invoice folders / cash ledgers for the FY, e.g. "Ausgangsrechnungen"). **The correct ledger folder name must be written into `document.xml`** (≈ 5 % of customers rename DATEV defaults). For a plain invoice package the ledger folder name is not part of document.xml.
- Cash (Kassenbuch online): send in correct order to avoid negative balance; cash jobs **cannot run in parallel** — start the next only after the previous has completed.

**File upload:** UTF-8 file names, precomposed Unicode (NFC), allowed chars as in accounting:documents (others → `_`). Example part: `Content-Type: text/xml; charset=Cp1252; name=AR-2015-0001.xml`, `Content-Disposition: form-data; name="files"; filename="AR-2015-0001.xml"`. Requirements doc additionally says **ASCII only** for all file names in a job (MUST) → use ASCII. Limits: **≤ 150 MB per job, ≤ 20 MB per file.**

**Job status** (`status` int32):

| Value | Meaning |
|---|---|
| 0 | open, not yet finalized |
| 1 | processing started / in progress |
| 2 | processed successfully |
| 3 | not processed — critical errors, check |
| 4 | processed partially — errors to check (sandbox always returns 4) |
| 5 | successfully cancelled in Belege online |
| 6 | not cancelled — requirements not fulfilled |

Status is part of the DUO protocol, **kept only ~2 months** → store it yourself.

**Protocol entry:** `time` (ISO 8601 `YYYY-MM-DDThh:mm:ss±hh:mm`), `text` (e.g. "wurde empfangen!"), `context` (e.g. "Beleg-ID Nr. A7C3…"), `type` (`information` / `warning` / `error`), `filename`. Texts are user-facing and may change.

### 4.3 Product changelog (API)

2.0.0: no listed changes · 1.0.0: initial release. Known issues: none listed.

### 4.4 Interface requirements — Rechnungsdatenservice 1.0 (v1.1, 19.10.2023)

- **MUST**: structured invoice/cash data only via the **Belegsatzdatendatei (LEDGER)** XML format — not the old INVOICE format.
- **MUST** permissions check (list or single) before each transfer (once per day suffices); show company name + Berater/Mandant number; meaningful error if permissions change. Token ≠ permission → confirm via `GET /clients/{client-id}`.
- **MUST** validate client config via `GET /clients/{client-id}` before transfers (once per day): `basic_accounting_information != null` (editing mode "Erweitert"); matching FY exists (invoices: that FY or at least the previous one; cash: that FY); `account_length` matches the XML (`accountNo`; `bpAccountNo` = account_length + 1); required ledger enabled (`is_accounts_payable_ledger_available` / `is_accounts_receivable_ledger_available` / `is_cash_ledger_available`). React to config changes (error message or auto-adapt).
- **MUST** check `ledger_folder_names` and adapt XML.
- SHOULD bundle all invoices/cash data of one ledger + month in one job (rate limit). (Was MUST until v1.1.)
- **MUST** use both status GETs, show the result to the user right after transfer, and **store status + protocol for ≥ 1 year**.
- MUST: healthy ratio POST : GET.
- Production needs a real DATEV auth medium and a Belege online client in mode "Erweitert".

File requirements (Schnittstellenvorgaben Datei): **MUST** implement **automated XSD validation** when generating XML (no API validation in sandbox/production; errors only via `/protocol-entries`). SHOULD test-import via DATEV Belegtransfer or the service. Base data — invoices: `customerName`/`supplierName`, `customerCity`/`supplierCity`, `date`, `invoiceId`, `amount`, `tax`, `currencyCode`, `bookingText`. Cash: `accountNo`, `date`, `amount`, `tax`, `currencyCode`, `invoiceId` (≥ 1 entry), `bookingText`. Sample ZIPs per use case (incoming/outgoing invoices, invoice correction, Tagesprotokoll for 2 days with multiple tax rates, Einzeltransaktionen over ≥ 2 months), named e.g. `Ausgangsrechnungen_1.zip`.

---

## 5. Implementation notes & known inconsistencies

**Recommended flow (Buchungsdatenservice: CSV + receipts)**

1. OAuth2 login → token. Immediately `GET accounting-clients …/v2/clients/{client-id}` (or list) → confirm "Buchungsdatenservice" right; `GET accounting-documents …/v2/clients/{client-id}` → `is_document_management_available`.
2. Read `basic_accounting_information` (FY start, `account_length`) → derive header fields 13 (WJ-Beginn) and 14 (Sachkontenlänge); personal accounts = length + 1.
3. Upload each receipt with `PUT …/documents/{own-GUID}` → keep GUID.
4. Build `EXTF_…csv`: one file per **month × transaction type**; Beleglink = `"BEDI ""<GUID>"""`; Belegdatum `TTMM` (year from header 13 — a batch must not cross fiscal years); header 15/16 = period; 11/12 = Berater/Mandant (must match `client-id`).
5. Encode CP1252 (or UTF-8 **with BOM**), CR/LF, max 99 999 postings, header ≤ 1000 chars.
6. `POST …/v3/clients/{id}/extf-files/import` → wait `Retry-After` → `GET Location` → success / show `validation_details`.
7. Persist "already transferred" state per batch; allow explicit re-send for support.

**Generator rules worth unit-testing**
- Amounts: `^\d{1,10},\d{2}$`, positive, ≠ 0,00; sign via S/H field.
- Text fields: quote, double inner quotes, strip CR/LF/control chars, enforce max length (inside quotes).
- Belegfeld 1: only `[A-Za-z0-9_$&%*+\-/]`, ≤ 36 — sanitize invoice numbers (no spaces, dots, umlauts).
- Empty numeric = nothing; empty text = `""`. Keep exact column count (Buchungsstapel 125).
- `Festschreibung` (header 21 / field 114): a `1` locks the whole batch — make configurable (typically 0 for drafts).

**Inconsistencies found in DATEV's docs (verify before relying on them)**

| Topic | Issue |
|---|---|
| Header #5 regex | `^(2\|4\|5\|13)$` excludes 3, but Sachkontenbeschriftungen = version 3 |
| Sachkontenbeschriftung Sprach-ID | Regex `"en-EN"`, description `en-GB` |
| OSS origin fields | Requirements page says fields 122/123; spec v13 has them at **123/124** (122 = BVV-Position) |
| extf-files job path | Reference `/extf-files/jobs/{id}`, guide `/extf-files/import/jobs/{id}` → follow `Location` header |
| extf-files host in changelog | Changelog 3.0.0 names `accounting-clients.api.datev.de` for the extf-files route; reference/guides use `accounting-extf-files.api.datev.de` |
| extf-files `result` values | Guide says `success`; enum list not rendered on portal — check the OpenAPI doc ("OpenAPI-Dokument herunterladen" on the Referenz tab) |
| documents metadata | Belegbilderservice: DON'T use category/folder/register; Buchungsdatenservice: MUST use them |
| dxso file names | Reference allows Latin-1 letters; requirements say ASCII only (MUST) |
| Format matrix | Version/DVD columns in the Anhang table are mis-aligned for Buchungsstapel and Wiederkehrende Buchungen |
| Several regexes | `[0\|1]`, `[S\|H]`, `[TAG\|MON]`, `[1\|2\|3\|4\|5]` are character classes, not alternations — implement the intent |

Not captured here: full OpenAPI JSON documents (download on each product's "Referenz" tab), complete list of non-2xx responses per endpoint (see general error codes guide), the DATEV XML-Schnittstelle online spec (needed for dxso-jobs), BU-Schlüssel (tax key) lists (DATEV Hilfe 0907054 / SKR documentation).

---

## 6. Links

**DATEV Developer Portal (may need login)**

| What | URL |
|---|---|
| DATEV-Format — Einstieg | https://developer.datev.de/de/file-formats/details/datev-format/getting-started |
| Zeichensatz | https://developer.datev.de/de/file-formats/details/datev-format/character-set |
| Header | https://developer.datev.de/de/file-formats/details/datev-format/format-description/header |
| Buchungsstapel | https://developer.datev.de/de/file-formats/details/datev-format/format-description/booking-batch |
| Wiederkehrende Buchungen | https://developer.datev.de/de/file-formats/details/datev-format/format-description/recurring-bookings |
| Debitoren/Kreditoren | https://developer.datev.de/de/file-formats/details/datev-format/format-description/debitorskreditors |
| Zahlungsbedingungen | https://developer.datev.de/de/file-formats/details/datev-format/format-description/terms-of-payment |
| Sachkontenbeschriftung | https://developer.datev.de/de/file-formats/details/datev-format/format-description/gl-account-description |
| Diverse Adressen | https://developer.datev.de/de/file-formats/details/datev-format/format-description/various-addresses |
| Musterdaten | https://developer.datev.de/de/file-formats/details/datev-format/sample-data |
| Tools (Prüfprogramm) | https://developer.datev.de/de/file-formats/details/datev-format/tools |
| Import/Export | https://developer.datev.de/de/file-formats/details/datev-format/importexport |
| Anhang: Kategorie/Name/Version | https://developer.datev.de/de/file-formats/details/datev-format/appendix/format-categorynameversion |
| Anhang: Regex-Notation | https://developer.datev.de/de/file-formats/details/datev-format/appendix/notation-for-expressions |
| Anhang: Naturalstapel | https://developer.datev.de/de/file-formats/details/datev-format/appendix/natural-stack |
| Changelog | https://developer.datev.de/de/file-formats/details/datev-format/changelog |
| accounting:extf-files | https://developer.datev.de/de/product-detail/accounting-extf-files/2.0/overview |
| extf-files requirements | https://developer.datev.de/de/product-detail/accounting-extf-files/2.0/documentation/interface-requirements |
| extf-files file requirements | https://developer.datev.de/de/product-detail/accounting-extf-files/2.0/documentation/interface-requirements-file |
| extf-files reference | https://developer.datev.de/de/product-detail/accounting-extf-files/2.0/reference |
| accounting:documents | https://developer.datev.de/de/product-detail/accounting-documents/2.0/overview |
| documents requirements | https://developer.datev.de/de/product-detail/accounting-documents/2.0/documentation/interface-requirements |
| documents reference | https://developer.datev.de/de/product-detail/accounting-documents/2.0/reference |
| accounting:dxso-jobs | https://developer.datev.de/de/product-detail/accounting-dxso-jobs/2.0/overview |
| dxso-jobs requirements | https://developer.datev.de/de/product-detail/accounting-dxso-jobs/2.0/documentation/interface-requirements |
| dxso-jobs file requirements | https://developer.datev.de/de/product-detail/accounting-dxso-jobs/2.0/documentation/interface-requirements-file |
| dxso-jobs reference | https://developer.datev.de/de/product-detail/accounting-dxso-jobs/2.0/reference |
| XML Belegsatzdatendatei | https://developer.datev.de/de/file-format/details/datev-xml-interface-online/format-specification-/record-data-file- |
| All API products | https://developer.datev.de/de/products |
| Guide: Authentication | https://developer.datev.de/de/guides/authentication |
| Guide: Cloud integration workflow | https://developer.datev.de/de/guides/cloud-integration-workflow |
| Guide: General interface requirements | https://developer.datev.de/de/guides/interface-requirements |
| Guide: General error codes | https://developer.datev.de/de/guides/generalerrors |
| Guide: New redirect-URL rules | https://developer.datev.de/de/guides/new-guidelines-redirect-urls |
| Guide: Help/docs requirements for data services | https://developer.datev.de/de/guides/requirements-customer-onboarding |

**Publicly available (no login)**

| What | URL |
|---|---|
| Public English mirror — DATEV-Format | https://developer.datev.de/datev/platform/en/dtvf |
| Public English mirror — Getting started | https://developer.datev.de/datev/platform/en/dtvf/einstieg |
| Public English mirror — Import/Export | https://developer.datev.de/datev/platform/en/dtvf/io |
| Public English — Interface requirements DATEV-Format | https://developer.datev.de/datev/platform/en/schnittstellenvorgaben/dtvf |
| Public English — File interfaces overview | https://developer.datev.de/datev/platform/en/file-interfaces |
| Public old product page accounting:extf-files (marked DEPRECATED — older version) | https://developer.datev.de/datev/platform/en/product/30729 |
| DATEV Hilfe 1000731 — Belegbilder übergeben | https://www.datev.de/hilfe/1000731 |
| DATEV Hilfe 1071255 — DATEVconnect online: Daten übernehmen | https://www.datev.de/hilfe/1071255 |
| DATEV Hilfe 1070393 — XML Prüftool | https://www.datev.de/hilfe/1070393 |
| DATEV Hilfe 1023095 — allowed file-name characters | https://wissensplattform.apps.datev.de/help/document/1023095 |
| DATEV Hilfe 1008834 — EXTF header error (example of validation_details link) | https://wissensplattform.apps.datev.de/help/document/1008834 |
| Customer setup Rechnungsdatenservice 1.0 | https://www.datev.de/web/de/mydatev/datev-cloud-services/rechnungsdatenservice-1-0-einrichten/ |
| ISO 4217 currency codes (header 22 / WKZ fields) | https://www.iso.org/iso-4217-currency-codes.html |

Other DATEV help documents referenced in the spec (look up via `https://www.datev.de/hilfe/<Dok.-Nr.>`): 1080169 (country codes), 1080170 (currency codes), 0907054 (tax keys/BU-Schlüssel), 9211385 (Belegfeld 2 OPOS info), 9211462 (EU info in bookings), 9211426 (Leistungsdatum), 9231348 (tax keys with rate selection), 1034915 & 1003613 (§13b L+L), 1018649 (BVV-Position), 1036387 (abw. Skontokonto), 1002651 (PayPal).

**Community libraries (unofficial, not DATEV-certified — for reference only)**

| Lang | Project |
|---|---|
| PHP | https://packagist.org/packages/ameax/datev-extf |
| Ruby | https://github.com/ledermann/datev |
| Python | https://github.com/Fjanks/pydatev |
| C# | https://github.com/IInvocation/DatevSharp |
| Rust | https://docs.rs/crate/datev-types/0.2.0 |
| Node/MCP validator | https://mcpservers.org/servers/seamless-engineering/datev-extf-mcp |
