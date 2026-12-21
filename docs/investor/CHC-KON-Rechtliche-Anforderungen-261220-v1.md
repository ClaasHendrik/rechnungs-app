# Legal requirements for Kontor users – research memo (internal)

`CHC-KON-Rechtliche-Anforderungen-261220-v1` · P · 20.12.2026 · for Claas, M, Z, S · **not legal advice**

Request: M #4 (legal requirements for our target group). Scope chosen by Claas: **A** working-time recording in depth,
**B** other laws affecting micro businesses as an overview. Sources with original passages: `CHC-KON-Rechtliche-Anforderungen-Quellen-261220-v1.pdf`
(same folder). Every finding below carries its source number [Q#].

**Honesty note (fit for purpose):** the official statute site (gesetze-im-internet.de) was only partly reachable from
this session today. § 147 AO and § 3 ArbSchG were read there in the original; § 17 MiLoG, § 2a SchwarzArbG, § 16 ArbZG
and the MiLoDokV are quoted from IHK fact sheets that reproduce them. EU law (EUDR) is quoted from IHK pages; EUR-Lex
did not deliver. Points marked **(verify)** must be checked against the official text before they go into anything
external or into the app's help texts.

## Executive summary

1. **Recording working time is already mandatory for every employer** (BAG 13.09.2022, from § 3 Abs. 2 Nr. 1 ArbSchG);
   the law does not prescribe a form – paper, Excel or an app are all fine today [Q1][Q2].
2. **Our two core groups are in the strict lane.** Construction (*Baugewerbe*) and forestry (*Forstwirtschaft*) are on
   the § 2a SchwarzArbG list: there, and for **every mini-jobber in every trade**, start, end and duration must be
   recorded **within 7 days** and kept **2 years** (§ 17 MiLoG) [Q2]. Our pilot (firewood) and our main target group
   (Handwerk/Bau) are directly affected.
3. **The announced ArbZG reform is still a draft.** Electronic recording on the same day is planned, but businesses with
   **up to 10 employees may keep paper records** under the draft. No cabinet decision as of December 2026 [Q8].
   → Recording is a **real need** for our users, but **not a legal "must buy software"** argument. Underpromise: we
   sell convenience and calm, not compliance fear.
4. **Kontor's Zeiten already covers most of the content requirements** (date, start, end, break, duration, worker,
   creation timestamp). Gaps: non-project time, a fixed employee list, a 7-day reminder, change history, export per
   employee for Zoll checks (Part A, §4).
5. **Most urgent outside working time: EUDR for firewood.** Firewood (HS 4401) is covered. The extra six months for
   small firms (to 30.06.2027) do **not** apply to wood that was already under the old Timber Regulation (EUTR) –
   for that wood the EUDR applies from **30.12.2026** [Q6][Q7]. For a *trader* buying wood already placed on the EU market
   the duties are much lighter, but sources disagree on details **(verify)**. → Tell Claas's pilot now; no product promise.
6. **E-invoicing:** issuing becomes mandatory 2027 (turnover > 800,000 €) and 2028 (all), receiving since 2025;
   **§ 19 Kleinunternehmer stay exempt from issuing** without an end date [Q4][Q5]. Kontor already issues ZUGFeRD/XRechnung.

## Part A – Working-time recording

### A1. What applies today (December 2026)

| Rule | Who | What exactly | Keep | Source |
|---|---|---|---|---|
| § 3 Abs. 2 Nr. 1 ArbSchG + BAG 13.09.2022 (1 ABR 22/21) | every employer | a system to record working time; form not prescribed | – | [Q1] |
| § 16 Abs. 2 ArbZG | every employer | time **beyond 8 h per working day** must be recorded | 2 years | [Q2] |
| § 17 MiLoG | employers in § 2a SchwarzArbG sectors (incl. **Bau, Forstwirtschaft**, transport/logistics, gastronomy, cleaning …) **and all employers of mini-jobbers** | **start, end and duration** of daily working time, recorded **by the end of the 7th calendar day** after the work | 2 years, in German, available in Germany | [Q2] |
| MiLoDokV (exemption) | as above | no § 17 duty above a steady monthly gross wage threshold (IHK Osnabrück: 4,319 €; other sources give other figures **(verify)**) and for spouse, registered partner, children and parents of the owner | – | [Q2] |
| MiLoAufzV (relief) | purely mobile work without fixed start/end | duration only | – | [Q2] |

Note: the "form is free" point is explicit in the IHK sheet: „Es gibt seitens des Gesetzgebers keine Vorgaben, wie die
Dokumentation der Arbeitszeit zu erfolgen hat … Papierform, elektronisch mit Hilfe von Excel oder auch über
elektronische Zeiterfassungssysteme“ [Q2].

### A2. What is planned (ArbZG reform)

- Draft of the Federal Labour Ministry (BMAS): **electronic** recording of start, end and duration **on the day**;
  weekly instead of daily maximum hours (48 h, tied to collective agreements).
- **Businesses with up to 10 employees may keep paper records** under the draft.
- Status: no cabinet decision found; the Arbeitsrechtspaket adopted on 18.11.2026 reportedly does not contain it
  (secondary sources, **verify**) [Q8].

### A3. What this means for our users

| User | Today | If the draft becomes law |
|---|---|---|
| Solo self-employed, no staff | no duty for own time | no duty |
| 1–10 staff, general Handwerk, no mini-jobbers | record overtime > 8 h/day; a system per BAG | electronic or paper (≤10 exemption) |
| Any size with **mini-jobbers** | start/end/duration within 7 days | same, possibly same-day |
| **Bau / Forst / transport** | start/end/duration within 7 days for all below the wage threshold | same, possibly same-day |

→ For our target group the honest message is: „Sie müssen Arbeitszeiten ohnehin aufschreiben – mit Kontor geht das
nebenbei, und die Stunden landen gleich auf der Rechnung.“ No fear marketing, no „gesetzeskonform“ claim.

### A4. Kontor Zeiten – fit and gaps (code state branch `claude/zeiten-projekte`, 20.12.)

`TimeEntry` has: date, startMinute and endMinute (optional), breakMinutes, minutes, worker (free text), activity,
createdAt timestamp, project link.

| Requirement | Status | Suggestion (for Z / Claas to decide) |
|---|---|---|
| start, end, duration per day | ✔ (start/end optional) | for § 17 users: setting „Beginn und Ende immer erfassen“ |
| recorded within 7 days | partly – createdAt shows when | gentle reminder if a worked day has no entry after 5 days (no alarms – Claas's leniency rule) |
| per employee | partly – free-text worker | small employee list (first name only) to avoid typos and allow per-person export |
| all working time, not only project time | ✘ – entries need a project | an „intern / Werkstatt / Fahrt“ project template, or entries without project |
| overtime > 8 h visible | ✘ | show daily total per person; mark > 8 h quietly |
| proof for Zoll / Steuerberater | ✘ | PDF/CSV export „Arbeitszeitnachweis“ per person and month, German, kept 2 years |
| change history | ✘ | keep a simple edit log (who/when changed) – strengthens trust in records |
| family members exempt | – | no special handling needed; the user simply doesn't record them |

None of this is needed for the 31.03.2027 launch of Kontor alone; it is input for the Zeiten roadmap.

## Part B – Other laws affecting micro businesses (overview)

Status 20.12.2026. „Relevance“ = for Handwerk/Bau/Forst micro businesses (≤10 people). „Kontor“ = what the suite does or could do.

| # | Law / rule | What | Who | From | Relevance | Kontor | Source |
|---|---|---|---|---|---|---|---|
| B1 | **EUDR** (EU 2023/1115 as amended by 2025/2650) | deforestation-free products; due diligence, geolocation, reference numbers | wood incl. **firewood HS 4401**; first placer on EU market carries the main duty | 30.12.2026 large/medium; 30.06.2027 micro/small – **but not for wood already under EUTR** | **high for firewood pilot** | none today; later maybe a field for the supplier's reference number on purchases **(only after verify)** | [Q6][Q7] |
| B2 | **E-invoice** (Wachstumschancengesetz, § 14 UStG) | receive since 2025; issue structured e-invoices for B2B | issue: >800k € turnover 2027, all 2028; **§ 19 Kleinunternehmer exempt** (§ 34a UStDV); invoices ≤250 € exempt | 2025/2027/2028 | high | ✔ ZUGFeRD/XRechnung, receiving/preview | [Q4][Q5] |
| B3 | BMF letter 15.10.2026 (3rd on e-invoice) | relief for construction services, deposit and final invoices | B2B issuers | now | medium | check our partial/final invoices against it **(Z)** | [Q5] |
| B4 | **GoBD / § 147 AO** retention | invoices and booking vouchers **8 years** (since BEG IV), books 10, business letters 6 | all | in force | high | backup + export; say „8 Jahre“ in help texts | [Q3] |
| B5 | **Cash register reporting** (§ 146a AO) | electronic tills with TSE must be reported to the Finanzamt within one month | users of electronic tills incl. app tills | since 2025 | low–medium (market stalls, firewood yard sales) | Kontor is **not** a till – keep it that way and say so | [Q9] |
| B6 | **Mindestlohn** | 13.90 €/h (2026) → **14.60 €/h from 01.01.2027** | all employers | 2027 | high | Zeiten: optional warning if rate < minimum wage (quiet) | [Q10] |
| B7 | **Minijob limit** | 603 € (2026) → 633 € (2027), coupled to the minimum wage | employers of mini-jobbers | 2027 | medium | none | [Q10] |
| B8 | § 19 UStG Kleinunternehmer | limits 25,000 € (prior year) / 100,000 € (current year) since 2025 | small firms | in force | high (first user is § 19) | ✔ supported | (known, **verify** text) |
| B9 | NachwG § 2 | written terms of employment; text form/electronic allowed since 2025 – **but not for staff in § 2a SchwarzArbG sectors (Bau, Forst …): signed paper** | employers | in force | medium for Bau/Forst | none (no contracts in Kontor) | [Q11] |
| B10 | DSGVO | customer data; Kontor keeps data on the device | all | in force | medium – our USP | ✔ local data, no cloud | (known) |
| B11 | Hinweisgeberschutzgesetz | internal reporting channel | **≥ 50 staff only** | in force | none for target group | – | (known) |
| B12 | Pay transparency directive (EU 2023/970) | pay information rights; German law overdue | most duties ≥ 100/150 staff; small firms largely exempt | expected 2027 | low | – | (verify) |
| B13 | Barrierefreiheitsstärkungsgesetz | accessible products/services to consumers | micro service providers exempt | since 06/2025 | low for users; **relevant for our app/website** | keep accessible UI | (verify) |
| B14 | Wirtschafts-ID | new business ID number on invoices (optional) | all | issued since 11/2024 | low | could add field | (verify) |

### B-detail: EUDR and firewood (why it is flagged)

- IHK Karlsruhe: „Kleine Unternehmen erhalten – mit Ausnahme des Holzhandels, für den bereits die
  EU-Holzhandelsverordnung gilt – eine weitere Fristverlängerung bis zum 30. Juni 2027.“ [Q6]
- IHK Bodensee-Oberschwaben: „Diese halbjährige Verlängerung gilt jedoch nicht für Holz und Holzerzeugnissen, die
  unter die EU-Holzhandelsverordnung fallen.“ [Q7]
- Firewood is HS 4401 (forestry portal NRW, secondary) and, from memory, was in the EUTR annex **(verify)**.
- After the 2025 amendment, the main duty sits with whoever first places the wood on the EU market (forest owner or
  importer); downstream traders no longer collect reference numbers. Secondary sources disagree on what a firewood
  dealer still has to do, especially when selling straight to households **(verify with BLE)**.
- **Action:** Claas tells the pilot business informally to ask its supplier/forest office now. This is a **note**, not
  a Kontor feature and not a sales argument.

## What we say externally (proposal)

- Website/deck: no new legal claims. At most: „Arbeitszeiten müssen Betriebe ohnehin aufschreiben – mit Kontor Zeiten
  geht das nebenbei.“ (Zeiten is „In Entwicklung“ on the website.)
- Never „gesetzeskonform“, „rechtssicher“, „zertifiziert“.
- For Jens (tax advisor): B2/B3/B4 are his daily business; A3 and B1 are good conversation openers.

## Open – after the talk with Jens

- Verify the **(verify)** points against official texts (once gesetze-im-internet.de is reachable; EUR-Lex; BLE).
- Ask Jens: which records do tax advisors get asked for in Zoll/Finanzamt checks of small Handwerk clients?
- Ask Jens (B3): Kontor's final invoice puts the full job in the lines and VAT breakdown, the paid partial invoices
  (gross) in TotalPrepaidAmount (BT-113), plus a note listing each partial invoice with net, VAT and gross. Is that
  what tax advisors expect under the 3rd BMF letter (15.10.2026) and the simplification reported to run to 30.06.2030? (Z, 20.12.)
- Decide with Z which A4 gaps go into the Zeiten roadmap.

## Sources (details and original passages in the source PDF)

- [Q1] § 3 ArbSchG – gesetze-im-internet.de (read 20.12.2026); BAG 13.09.2022 – 1 ABR 22/21 (known; cited via IHK)
- [Q2] IHK Osnabrück-Emsland-Grafschaft Bentheim: „Aufzeichnungspflichten nach dem Mindestlohngesetz“ – ihk.de
- [Q3] § 147 AO – gesetze-im-internet.de (read 20.12.2026)
- [Q4] IHK Region Stuttgart: „Ende der Übergangsfrist für Unternehmen mit mehr als 800.000 Euro Umsatz“ – ihk.de
- [Q5] IHK Ostthüringen zu Gera: „Nächste Stufe der E-Rechnung“ (Stand 28.10.2026) – ihk.de
- [Q6] IHK Karlsruhe: „EUDR: Wie ist der aktuelle Stand?“ – ihk.de
- [Q7] IHK Bodensee-Oberschwaben: „Leitfaden zur EU-Verordnung für entwaldungsfreie Produkte“ (07.12.2026) – ihk.de
- [Q8] Web search 20.12.2026 on the ArbZG reform – secondary sources (Handwerksblatt and others), no official text reachable
- [Q9] IHK Darmstadt: „Meldepflicht für Kassensysteme“ – ihk.de
- [Q11] § 2 NachwG – gesetze-im-internet.de (read 20.12.2026)
- [Q10] Bundesregierung: „Mindestlohn jetzt bei 13,90 Euro / So hoch liegt der Mindestlohn 2027“ – bundesregierung.de
