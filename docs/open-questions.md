# Open questions — running list

Kept by the main-app session (Claas, 12.12.2026: "keep a list of questions to clarify and include your point of
view"). One row per question; when one is decided, move it to `decisions-log.md` and delete it here.
Status as found in `decisions-log.md` on 12.12.2026 — items marked *(check)* may have moved on elsewhere.

**Who:** C = Claas · J = Jens (tax advisor) · L = lawyer · X = industry experts · P = package session

## A. Tax / accounting (starting point: Jens, next week)

| # | Question | Who | My view |
|---|---|---|---|
| A1 | **DATEV export:** account plan (SKR03/04), posting format (EXTF CSV vs. DATEV XML online), what Jens actually imports. | J | Ask Jens what he uses today; build exactly that first. Brief deferred by Claas (12.12.) until more questions are collected. |
| A2 | **Final invoice layout B** (full job + full VAT, partials deducted below the totals) — confirm it is what Jens expects; also how he wants it booked (full revenue vs. remainder). | J | B, because it reads like § 14 Abs. 5 S. 2 UStG. Option "einzeln / zusammengefasst" per final invoice (Claas 12.12.). UStAE 14.8 only partly verified (Abs. 1–4 verbatim). Built in 733; DB/DATEV still book the remainder (deduction lines), XML shows full job + prepaid — ask Jens if DATEV should see the full revenue instead. |
| A3 | **Deduct issued or only paid partial invoices?** The law says "vereinnahmte" (received). | J | Deduct issued ones (common in software), show unpaid ones as still open in the payment status. Needs Jens's yes. |
| A4 | **F14: 7 % for firewood and for the delivery fee** (Anlage 2 Nr. 48; delivery as ancillary service). | J, X | I believe 7 % is right for both; safety card exists since 723. Jens confirms → card can stay as is. |
| A5 | **Kleinunternehmer → regular VAT in the middle of a job** (partial invoice without VAT, final with VAT). | J | Rare; leave as issued and show a hint. Jens to say how it must look. |
| A6 | **Pricing model** for the app. | C, J | Claas works it out with Jens (decided 03.12.). |
| A7 | **Export format tiers** (DATEV CSV, DATEV XML, GoBD index.xml, …) — which are the release minimum. *(check)* | C, J | Tier 1 as proposed on 30.11.; confirm after A1. |
| A8 | **Ausgaben-Kategorien → Aufwandskonten** (Belege & Ausgaben, S 18.12.). Defaults SKR03/SKR04: Kraftstoff 4530/6530 · Kfz-Kosten 4500/6500 · Werkzeug & Kleingeräte 4985/6845 · Material & Wareneinkauf 3200/5200 · Reparatur (ohne Kfz) 4805/6470 · Bürobedarf 4930/6815 · Porto 4910/6800 · Telefon & Internet 4920/6805 · Reisekosten 4670/6670 · Werbung 4600/6600 · Versicherungen 4360/6400 · Miete & Pacht 4210/6310 · Bankgebühren 4970/6855 · Sonstiges 4900/6300. Unsure: (1) Wareneinkauf 3200/5200 (no automatic VAT; the app sets BU key 9/8 itself) vs. 3400/5400; (2) Reisekosten as one account vs. split Fahrt/Übernachtung/Verpflegung (4673/4676/4674); (3) Kfz-Kosten as one account vs. Versicherung/Steuer/Reparatur separately (4520/4510/4540); (4) Sonstiges 4900 vs. 4980. Each account can be changed in the DATEV settings. | J | Defaults are the usual ones for small trades; Jens confirms or names his. |

## B. Legal texts and wording (lawyer)

| # | Question | Who | My view |
|---|---|---|---|
| B1 | **Final legal texts** (privacy, terms, imprint in the app; `IS_DRAFT` still true). | L | Blocking for the closed test / public release. |
| B2 | **X1: exemption note** on invoices with 0 % (rate ZERO prints no § 4 note). Wording = legal text. | L, J, P | Parked until the exemption packages (P4, P6 V5, P7); then one note per exemption case, chosen by the user. |
| B3 | **GDPR Art. 33/34** — was the public repo with real customer data a reportable breach; what to tell Steven. | L, C | Lawyer's call. Repo private + history purge are Claas's to-dos. |
| B4 | ~~**Product name "Kontor"** — trademark check~~ **Done (Claas 17.12.): no blocker for now.** (D46 formally still open). *(check)* | L, C | Check before marketing spend. |
| B5 | **Partial invoice wording** — "voraussichtlicher Leistungszeitraum" label on Abschlagsrechnungen (UStAE 14.8 Abs. 4). | J | Build it in 733 (label only); Jens to confirm. |

## C. Product decisions (Claas)

| # | Question | Who | My view |
|---|---|---|---|
| C1 | **Package mechanism** (big 4, #2): how a package gets onto the phone. | C | Built into the app, chosen at setup, changeable in Optionen; a package file later if needed. |
| C2 | **Verfahrensdokumentation** (GoBD) — provide a template the user fills in? | C, J | Yes, generated from the app's settings (backup, numbering, archive); Jens to say what he expects. |
| C3 | **M7:** DATEV documentation files in the repo and its history. | C | Remove if the licence doesn't allow redistribution; part of the history purge. |
| C4 | **Timing (Claas 17.12.): closed test starts at the latest early February 2027** (depends on Claas being accepted as a new Play developer) → FLAG_SECURE + allowBackup go into the last tester build before it, not into 741. **M10:** `FLAG_SECURE` (before closed test) still open; ~~Google backup on Android 8–11~~ done in 744 (`allowBackup=false`, Claas 17.12. after the external review). | C | FLAG_SECURE on for release builds, off for testers; `allowBackup=false` for old Android. |
| C5 | **M11:** deleting data within the retention period — block, or keep an archive copy. | C, J | Block deletes of tax-relevant data within 10 years; offer "archive". |
| C6 | **L2:** encrypt the database itself. *(check)* | C | Later; Android device encryption covers the basic case. |
| C7 | **Delivery-address check:** block at finalize/confirm, or stay a hint (722). *(check)* | C | Stay a hint. |
| C8 | **First-start guide** presenting the app (07.12.). *(check)* | C | Backlog; after the packages decide what a new user sees. |
| C9 | **Street directory** (OpenPLZ streets). *(check)* | C | Later; PLZ check is enough for now. |
| C10 | **More than 36 devices / other numbering scheme** for a larger prospect. | C | Only when such a prospect appears. |
| C11 | ~~**Invoice list subline** for partial/final invoices.~~ **Done in 733.** | C | — |
| C12 | ~~**Recurring invoices: month choice.**~~ **Decided (Claas 12.12.): option C — built in 734.** of the mock-up https://claude.ai/artifact/2SZCx9nzbRaM4gNUgzekGs — „Jedes Jahr in diesen Monaten“, presets Ganzjährig / Winter / Sommer / Eigene, grid starts at the season's first month, preview line „Nächste Entwürfe“ with years. No limit on the number of invoices; the end stays an optional last month with month + year (as today). For the next build. | C | — |
| C13 | **Built in 734.** **Recurring invoices: due day in the month** (Claas 12.12.). Default, not shown in the UI: first working day (Mon–Fri) of the month. Option „Genauer Tag“ reveals the day field only when chosen: fixed day (e.g. the 12th; weekend → next Monday), or a weekday rule. | C | Agree; slightly unusual (lexoffice/sevDesk: due = invoice date + payment term in days), so keep "Zahlungsziel in Tagen" as the third choice. To settle first: (1) due 1st working day of the *service* month (paid in advance, like rent) or of the *next* month (in arrears)? Today the draft is created on the period's last day and is due after the payment term, so "in advance" also means creating the draft earlier. (2) "every second Thursday" = every other week (a new 14-day frequency) or the 2nd Thursday of the month? (3) Working day = Mon–Fri only, or also skip public holidays (needs the Bundesland; offline table)? **Claas 12.12. answers:** (1) default = 1st of the month, freely changeable; a first due date before today is allowed after a confirm dialog (wording proposed in chat; count past due dates). (2) Both rules wanted: „alle 2 Wochen am Donnerstag“ and „jeden 2. Donnerstag im Monat“. (3) Skip public holidays too. Open: whose Bundesland (company vs customer). My view: company's Bundesland as default (one setting; our PLZ list has no state, so customer state isn't derivable), customer's state as optional setting; holidays computed offline (Easter rule + own per-state table, no external calendar, no licence issue). Legal nuance (§ 193 BGB, place of performance for money debts § 269/270 BGB) → question for Jens/lawyer. Local holidays **decided (Claas 12.12., provisional):** per-state table; only for BY/SN/TH a checkbox appears – BY „Mariä Himmelfahrt ist bei uns Feiertag“ (default on) + „Augsburg (Friedensfest)“; SN/TH „Fronleichnam ist bei uns Feiertag“ (default off). Rosenmontag/Heiligabend/Silvester not holidays. Verify town rules against the state laws before building. Gap: AT/CH holidays. Note: 14-day rhythm is a billing frequency, not a due day → conflicts with month grid (C12). |
| C14 | ~~**Market scope for 1.0:**~~ **Decided 12.12.: by country, 1.0 = Germany.** Germany only, or DACH? Affects holidays (AT/CH), packages (German VAT law), legal texts, e-invoice. | C | Germany first; AT/CH later as own packages. PLZ data for AT/CH already ships. |
| C15 | **Built in 758 (Z).** „Alle 2 Wochen“ as a billing rhythm: 14-day periods from any day, due on the next chosen weekday (default Thursday) or by payment term. See decisions log 18.12. | C | Done. |
| C16 | ~~**Packages free or paid?**~~ **Decided 12.12.: free.** Deck v2 slide 11 says „Kostenlose Startpakete“ — ties to pricing (A6). | C, J | Decide before Jens sees the deck, or drop the word „Kostenlose“. |
| C17 | ~~**Big 4 cross-cutting**~~ **Decided 12.12.** (one package per business after preview): rule A (package proposes, user confirms, experts verify); package = one-time copy or stays linked; built in vs file; one or several packages per business. | C | A: yes · linked with suggestions (after copy) · built in · one main package, a second addable later. |
| C18 | ~~**„Package out of date“~~ **Decided 12.12.: both triggers.** warning without internet:** trigger = (a) app update brings a newer package version, and/or (b) package Stand older than a cut-off (e.g. after 1 January, when tax rules change). Warning stays until updated. | C | Both; (b) as a fixed rule "new calendar year" since most tax changes start 1.1. Show on Startseite and package screen only, not on every screen. |
| C19 | **App walkthrough after first-install setup** (Claas 12.12.): skippable; ≤ 7 main screens × ≤ 3 highlighted points (≤ 21 total). | C | Agreed. Proposal: Startseite, Rechnungen, Rechnung schreiben, Kunden, Produkte, Zahlungen, Einstellungen/Sicherung. Re-openable from Hilfe; „Überspringen“ on every step; shown once. Build with the package engine, not before (texts depend on the package). |
| C20 | **Wording on the package's third setup screen** (Claas 12.12.): drop „von Fachleuten geprüft“ / „noch nicht geprüft“; use e.g. „Üblich“ (standard practice) vs. „In Ausnahmefällen möglich“. | C | Agreed — it also avoids implying a review we can't guarantee (rule A stays internal: experts verify before release, the UI doesn't advertise it). Labels: „Üblich in Ihrer Branche“ / „Nur in Ausnahmefällen“. |
| C21 | ~~**Changing the industry later**~~ **Decided 12.12.: yes, as proposed.** | C | Yes, allow (businesses pivot, first choice may be wrong). Proposal: Einstellungen → „Branche wechseln“; existing customers, invoices, products stay untouched (GoBD); only templates, texts, suggestions and training material switch; products the old package added are kept but offered for archiving; a confirm screen lists what changes. No limit on how often, but a short warning.  |
| C22 | **Free-text entry at the very start** („Was machen Sie?“) → suggest matching package(s). | C | Good idea, offline-feasible: keyword/synonym list per package (e.g. „Kaminholz, Brennholz, Holzhandel“ → P1), fuzzy match, show top 1–3 with „Passt nicht? Alle Pakete ansehen“ + „Ohne Paket starten“. No AI/internet (D-8). Typed text stays on the device and isn't kept after the choice. Package session adds a synonym list per package. |
| C23 | ~~**Menu structure: top two levels**~~ **Built in 743 (17.12.). Decided 15.12.: option B. Build it (Claas 17.12.: "create facts", readjust later if needed) – planned for 743, after Sprint 2.** (Claas 13.12.): Level-0 groups following standard workflows; planned modules and unknown tie-ins („Module & Verbindungen“) need a fixed slot; Start combines shortcuts and overview. Options page: https://claude.ai/artifact/Dgzqkjjt5QXQw5knvCzcmg | C | Option B: Start · Verkauf · Kunden · Geld · Betrieb (no „Mehr“; Belege and Steuerberater export move to Geld; articles/price tables/Vordrucke under Betrieb › „Was ich verkaufe“; Module & Verbindungen under Betrieb). Level 0 fixed for all industries, packages only hide/reorder level 1. Check with Steven/Florian via a 10-question „where would you look?“ test. Level 2+ in a later round. |
| C24 | **Umstieg auf Kontor, levels B–D** (Claas 17.12.: "Go as proposed"). Level A built in 745 (numbers, turnover before Kontor, series import). | C | 746: B = CSV/Excel import of customers, articles and an invoice list (template, column mapping, preview, undo). 747: C = digital-PDF text suggestions via PDFBox, no OCR. D = OCR only if ever needed (Tesseract would fit the licence rule, ML Kit does not). Open: should fresh installs start with „Belege & Ausgaben“ off (745 default) – a taste question, switchable under Betrieb › Zusatzbereiche. |
| C25 | **Was option C the best for area taps?** (Claas 17.12.: "keep the question in mind … clarify through a short visual test case"). Built in 745/746: an area always opens its start page + „Zurück zu: <Seite>“ bar. | C | Check with testers via test case TF 105 (does the bar help, or clutter / get overlooked?). Alternatives if not: A (no bar), D (user setting). Decide after Florian's/Steven's answers. |
| C26 | **„Betrieb“ → „Einstellungen“?** (Claas 17.12.: users look for „Einstellungen“; „Einstellungen“ containing company settings is clearer than the reverse). Options: A rename + ⚙ icon only; B rename + move „Artikel & Leistungen“/„Preistabellen“ to Verkauf (recommended); C keep „Betrieb“, ⚙ icon. Claas verifies with testers first. | C | Asked in the test protocol, „Allgemeine Fragen“ → Frage 2 (with C23 as Frage 3, C25 as Frage 1). Not built yet. 17.12. Claas also likes **„Mehr“** + stylised icon → option C in Frage 2. My view: „Mehr“ + ☰ is market standard for a mixed bucket; weaker for finding company settings → then open the page with an „Einstellungen“ section (⚙). ☰ over ⋯ (reads as overflow menu) or grid (app launcher). |

## D. Industry packages (with the package session)

| # | Question | Who | My view |
|---|---|---|---|
| D1 | Which Berufsgruppen get **Abschlags-/Schlussrechnungen** switched on by their package. | C, P | Handwerk/Bau, Garten- und Landschaftsbau; others off (user can switch on). |
| D2 | Which features each group **hides** (presets + hiding, decided 12.12.). | C, P | One table per package: feature → on/off; „Alle Funktionen zeigen“ always available. |
| D4 | ~~Apply the P4/P7~~ **Done 12.12. (48ac589).** Apply the P4/P7 handover patch (zip of 11.12.) to the package branch. | C | Yes, as on 10.12. |
| D3 | `{Datum}` placeholder is manual — packages should use `{Leistungsdatum}`. | P | Pass on with the next handover. |
| D5 | **Guard built in 734** (start-of-period billing and proration still open). **U1a + double-billing guard** (P4/P7 handover): bill at the *start* of the period; prorate a shortened last period; never create a second draft for a period that already has one (backup restore, second device). | C | Guard is a must before 734's catch-up (past drafts at once). Start-of-period ties to C13 (due 1st of month). |
| D6 | **K4: gross prices off by 1 cent** (45,00 € brutto prints 45,01 €). Mode „Endpreise (brutto)“. | C, J | **Built in 734** (setting, off by default; Mustang-valid). Jens still to confirm. Real bug for private-customer trades; fix soon, Jens confirms it is allowed. |
| D7 | **K1: is the app a cash register** (§ 146a AO, KassenSichV, TSE) because it records cash payments? | J, L | Expert answer first; a "yes" would affect the whole app. Put on the Jens list. |
| D8 | K2 walk-in customer, K3 card payment, K5 vouchers, K6 multi-visit cards, units „Behandlung“/„Einheit“, H2 note per invoice. | C | Batch for P4/P7 after the package engine. |

## Parking lot (bring up when module development resumes)

- **Bank module (separate app):** fetch statements via FinTS, automatic payment matching. Needs DK product registration
  (Claas), own FinTS client (common libraries are LGPL), real-account tests, security review. Features decided later.
- **Module extraction design:** ContentProvider contract, data ownership per module, cross-app subscription, backup/export.
- **Price experiments (intended, Claas 17.12.):** after launch, Play Console price experiments to test acceptance of
  price level and round prices; set up with the billing work (Z's `Entitlement` base first).
- **Module entry points in the main app (proposal M, 17.12.):** „Beleg erfassen“ on Start (and the Geld entry) show only
  while the Belege app is installed and open it directly in capture mode – same behaviour as today's switch (745).
  Not installed → nothing on Start; one calm entry under „Mehr“ lists the available modules (no ads, no nagging).
  Technically offline: the main app sees installed sibling apps via a `<queries>` entry in its manifest.
- **HR module (Personal) – idea, Claas 17.12.:** working-time recording (legally required since BAG 13.09.2022),
  staff records, holiday/absence planning, mini-job basics, hand-over of hours to the tax advisor's payroll (DATEV Lohn
  export). Full **payroll** (Lohnabrechnung) is a different league: certified reporting (ITSG/GKV for social insurance,
  ELStAM/ELSTER for wage tax) = online + certification + legal liability → only via a partner/hand-over, decide later.
  Overlap to design: Zeiten & Projekte (billable project time) vs. working time (labour law) – one entry, two uses.

