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

## B. Legal texts and wording (lawyer)

| # | Question | Who | My view |
|---|---|---|---|
| B1 | **Final legal texts** (privacy, terms, imprint in the app; `IS_DRAFT` still true). | L | Blocking for the closed test / public release. |
| B2 | **X1: exemption note** on invoices with 0 % (rate ZERO prints no § 4 note). Wording = legal text. | L, J, P | Parked until the exemption packages (P4, P6 V5, P7); then one note per exemption case, chosen by the user. |
| B3 | **GDPR Art. 33/34** — was the public repo with real customer data a reportable breach; what to tell Steven. | L, C | Lawyer's call. Repo private + history purge are Claas's to-dos. |
| B4 | **Product name "Kontor"** — trademark check (D46 formally still open). *(check)* | L, C | Check before marketing spend. |
| B5 | **Partial invoice wording** — "voraussichtlicher Leistungszeitraum" label on Abschlagsrechnungen (UStAE 14.8 Abs. 4). | J | Build it in 733 (label only); Jens to confirm. |

## C. Product decisions (Claas)

| # | Question | Who | My view |
|---|---|---|---|
| C1 | **Package mechanism** (big 4, #2): how a package gets onto the phone. | C | Built into the app, chosen at setup, changeable in Optionen; a package file later if needed. |
| C2 | **Verfahrensdokumentation** (GoBD) — provide a template the user fills in? | C, J | Yes, generated from the app's settings (backup, numbering, archive); Jens to say what he expects. |
| C3 | **M7:** DATEV documentation files in the repo and its history. | C | Remove if the licence doesn't allow redistribution; part of the history purge. |
| C4 | **M10:** `FLAG_SECURE` (before closed test) and Google backup on Android 8–11. | C | FLAG_SECURE on for release builds, off for testers; `allowBackup=false` for old Android. |
| C5 | **M11:** deleting data within the retention period — block, or keep an archive copy. | C, J | Block deletes of tax-relevant data within 10 years; offer "archive". |
| C6 | **L2:** encrypt the database itself. *(check)* | C | Later; Android device encryption covers the basic case. |
| C7 | **Delivery-address check:** block at finalize/confirm, or stay a hint (722). *(check)* | C | Stay a hint. |
| C8 | **First-start guide** presenting the app (07.12.). *(check)* | C | Backlog; after the packages decide what a new user sees. |
| C9 | **Street directory** (OpenPLZ streets). *(check)* | C | Later; PLZ check is enough for now. |
| C10 | **More than 36 devices / other numbering scheme** for a larger prospect. | C | Only when such a prospect appears. |
| C11 | ~~**Invoice list subline** for partial/final invoices.~~ **Done in 733.** | C | — |
| C12 | **Recurring invoices: the month choice is ambiguous** (Claas 12.12., decide before the next build, may move later). The 12 chips are a *yearly pattern* ("every year in these months", until an end date), but "Okt–März" reads like one season with an unclear year. Claas's options: (a) first month + year, then up to 12 chips labelled with their year ("Okt 26 … Sep 27"); (b) a calendar of 12 months per year with ‹ 2026 › to page. | C | **(c) keep the yearly pattern, make it readable:** start the chip grid at the start month (Okt … Sep), label the question „Jedes Jahr in diesen Monaten“, add presets (Ganzjährig / Winter Okt–März / Sommer Apr–Sep / Eigene), and below it a line „Nächste Entwürfe: Dez 2026 · Jan 2027 · Feb 2027 · Mär 2027 · Okt 2027 …“. Plus „Endet nach … Rechnungen“ next to the end month, which covers (a)'s finite case. (a) loses the repeat every year; (b) suggests a one-off choice per year. |
| C13 | **Recurring invoices: due day in the month** (Claas 12.12.). Default, not shown in the UI: first working day (Mon–Fri) of the month. Option „Genauer Tag“ reveals the day field only when chosen: fixed day (e.g. the 12th; weekend → next Monday), or a weekday rule. | C | Agree; slightly unusual (lexoffice/sevDesk: due = invoice date + payment term in days), so keep "Zahlungsziel in Tagen" as the third choice. To settle first: (1) due 1st working day of the *service* month (paid in advance, like rent) or of the *next* month (in arrears)? Today the draft is created on the period's last day and is due after the payment term, so "in advance" also means creating the draft earlier. (2) "every second Thursday" = every other week (a new 14-day frequency) or the 2nd Thursday of the month? (3) Working day = Mon–Fri only, or also skip public holidays (needs the Bundesland; offline table)? |

## D. Industry packages (with the package session)

| # | Question | Who | My view |
|---|---|---|---|
| D1 | Which Berufsgruppen get **Abschlags-/Schlussrechnungen** switched on by their package. | C, P | Handwerk/Bau, Garten- und Landschaftsbau; others off (user can switch on). |
| D2 | Which features each group **hides** (presets + hiding, decided 12.12.). | C, P | One table per package: feature → on/off; „Alle Funktionen zeigen“ always available. |
| D3 | `{Datum}` placeholder is manual — packages should use `{Leistungsdatum}`. | P | Pass on with the next handover. |
