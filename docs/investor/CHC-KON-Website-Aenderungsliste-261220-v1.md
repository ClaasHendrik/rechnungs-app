# Website change list: v22 → state of the investor documents – CHC-KON-Website-Aenderungsliste-261220-v1

Written by P, 20.12.2026. Page by page: where website v22 (`CHC-KON-Website-coors-software-261219-v22`, 12 pages) has
to change so it matches the Jens deck v10, the summary v4, the fact base and timeline v03. **Nothing is changed on the
website yet** – this is the list for Claas's decisions. The reasoning per point is in the consistency check
(`CHC-KON-Konsistenzcheck-Website-261220-v1.md`, codes K/A/V).

**Type:** **Must** = factually wrong or breaks a rule today · **Should** = outdated, a reader gets a wrong picture ·
**Taste** = preference question, Claas decides (option: leave as is).

## 1. Overview: what changes where

| Page | Must | Should | Taste | Main point |
|---|---|---|---|---|
| Startseite (`index`) | 2 | 3 | – | pilot named; „Ausblick“ lists only two modules |
| Module (`module`) | 1 | 5 | 1 | Scanner „Geplant“; Termine and Einkauf & Lager only under „Ideen“ |
| Kunden & Rechnungen | 2 | 3 | – | pilot name and revenue; backup „und verschlüsselt“ |
| Steuerberatung | 2 | 1 | – | DATEV as finished; OCR „geplantes Modul“ |
| E-Rechnung | 1 | – | – | „DATEV-Export … von Anfang an dabei“ |
| Einfach & mobil | – | 2 | – | iPhone „in Entwicklung“ |
| Ihre Daten | – | 1 (D1) | – | soft promise on the Internet permission (watch) |
| Warum Kontor | – | 1 (D1) | 1 | Internet sentence; five promises plus price |
| Über uns, Impressum, Datenschutz (2) | – | – | 1 | brand line only (A9) |

## 2. Page by page

### Startseite (`index.html`)

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| S1 | Quote | „Steven, Brennholz-Händler“ | „Pilotbetrieb, Brennholzhandel“ – no name | Must | K2 |
| S2 | Beta line | „Im Betatest seit Oktober 2026“ | „Im Test seit November 2026“ (unless there was a beta before the repo) | Must | A5 |
| S3 | Ausblick | „… Module als eigene Apps … – als Erstes Belege & Ausgaben sowie Zeiten & Projekte“ | „… – Belege & Ausgaben, Scanner, Zeiten & Projekte, Einkauf & Lager und Termine sind im Test.“ | Should | V1, K3 |
| S4 | Format row | „DATEV-Format · Export für die Steuerberatung · in der App“ | „DATEV-Format · Vorschau, Testimport mit Kanzleien“ | Should | K4 |
| S5 | Branchenpakete teaser | „Branchenpakete richten Kontor für Ihren Beruf ein …“ | add „8 kostenlose Branchenpakete zum Start“ | Should | A8 |

### Module (`module.html`)

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| M1 | Scanner card | status „Geplant“ | „In Testversion“ – text unchanged („… vorgeschlagen, Sie bestätigen“) | Must | K3, K5 |
| M2 | Scanner card | „Einige Scans pro Monat kostenlos, darüber hinaus mit Tarif. Preise noch offen.“ | only „Preise noch offen.“ – nothing decided on a scan quota | Should | V4 |
| M3 | Zeiten & Projekte card | „Geplant“ / „erste Version entsteht“ | „In Testversion“ | Should | K3 |
| M4 | New cards | – | **Einkauf & Lager** (mustard): Lieferanten, Bestellungen, Lieferantenrechnungen, Bestand – „In Testversion (erste Version)“. **Termine & Einsatzplanung** (cherry): Wochen- und Mitarbeiteransicht, „Erledigt“ legt den Rechnungsentwurf an – „In Entwicklung“ | Should | K3, §4 of the check |
| M5 | Weitere Ideen | „Termine & Einsatzplanung, Lager & Einkauf, Team & Abgleich, Archiv, Auswertungen und eine Begleit-App für den PC“ | „Team & Abgleich, Archiv, Auswertungen, Personal und eine Begleit-App für den PC“ | Should | V2 |
| M6 | Kontor card, Umstieg | „Import aus Excel/CSV und geführter Einstieg: in Entwicklung.“ | „Import aus Excel/CSV: in der Testversion.“ | Should | V3 |
| M7 | Module names | „Lager & Einkauf“ | „Einkauf & Lager“ (app name) everywhere | Taste | A1 |

### Kunden & Rechnungen (`kunden-rechnungen.html`)

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| K-1 | Pilot box | „Steven, Brennholz-Händler“ | „Pilotbetrieb, Brennholzhandel“ | Must | K2 |
| K-2 | Pilot box | „ca. 20.000 € im Jahr“ (pilot revenue) | drop – or only with the pilot's consent | Must | K2 |
| K-3 | Datensicherung | „täglich automatisch und verschlüsselt“ | „täglich automatisch – auf Wunsch verschlüsselt“ (as on Ihre Daten / Warum Kontor) | Should | A2 |
| K-4 | Pilot box | „Betatest seit Oktober 2026“ | as S2 | Should | A5 |
| K-5 | Preise | „Die Preise geben wir zum Start bekannt.“ | keep; add „Kostenlos starten: 3 Kunden mit je 3 Rechnungen, alle Funktionen, ohne Zeitlimit.“ | Should | K1, deck p. 14 |

### Steuerberatung (`steuerberatung.html`)

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| T1 | Export / FAQ | „CSV und DATEV-Format zum direkten Import“; „Kontor erzeugt die Daten im DATEV-Format …“ | „DATEV-Format (Vorschau – der Testimport mit Kanzleien läuft)“ until a firm has confirmed an import | Must | K4 |
| T2 | Altbestand | „Texterkennung (OCR) kommt mit dem geplanten Modul Scanner.“ | „Texterkennung übernimmt das Modul Scanner (im Test): Es schlägt die Angaben vor, Ihr Mandant bestätigt.“ | Must | K5 |
| T3 | Export table | „Belege und Ausgaben mit Foto (Modul Belege & Ausgaben)“ | add „(Modul, im Test)“ | Should | A7 |

### E-Rechnung (`e-rechnung.html`)

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| E1 | Box „inklusive“ | „DATEV-Export, ZUGFeRD und XRechnung sind von Anfang an dabei.“ | „ZUGFeRD und XRechnung sind von Anfang an dabei, das DATEV-Format als Vorschau.“ | Must | K4 |

### Einfach & mobil (`einfach-mobil.html`)

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| F1 | FAQ iPhone | „iPhone und iPad sind geplant und in Entwicklung.“ | „iPhone und iPad sind geplant.“ (no code yet) | Should | A3 |
| F2 | Branchenpakete | „zum Beispiel für Malerhandwerk, Elektro oder Reinigung“ | „8 kostenlose Branchenpakete, zum Beispiel …“ | Should | A8 |

### Ihre Daten (`ihre-daten.html`) and Warum Kontor (`warum-kontor.html`)

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| D1 | „Keine Internet-Berechtigung.“ / „… hat gar keinen Zugang zum Internet …“ | true today (build 765) | **keep for now.** If Play Billing needs a narrowly limited connection, change before launch to „Keine Internet-Berechtigung für Ihre Daten – nur Google Play prüft Ihr Abo“ (wording then to be checked against the build) | Should (watch) | decision 20.12. „soft promise“ |
| D2 | Warum Kontor | five reasons in the current order | optional: the deck's „fünf Versprechen plus Preis“ as the structure of this page | Taste | deck p. 10–12 |

### Über uns, Impressum, Datenschutz, Datenschutz App

| # | Section | Today (v22) | Change to (suggestion) | Type | Ref |
|---|---|---|---|---|---|
| U1 | Brand line | „Kontor by Coors Software“ | keep; „ein Unternehmen der CHC Solutions“ only once the company form is settled | Taste | A9 |
| U2 | Navigation „Module“ (every page) | menu item exists | no change – the new module cards (M4) are reached from here | – | – |

## 3. Not a change, but a check before launch
- **Launch date:** website „erstes Halbjahr 2027 (Q1–Q2)“ stays (plan 31.03.2027, timeline v03) – generous and correct.
- **Brand assets:** module cards M4 need the new app icons (S, `CHC-KON-App-Icons-261220-v1`).
- **Source:** the website source in the repo (`website/coors-software/src`, 17.12.) is **older than v22** (missing
  steuerberatung, e-rechnung, ihre-daten, einfach-mobil). For the edits P needs the v22 source – or P rebuilds the
  changes in the v22 HTML files.
- **Timeline:** website adjustment planned 21.12.–10.01., before the „website version chosen“ gate on 11.01. (timeline v03).

## 4. Claas's decisions (20.12.2026) and what v23 does

Website v23: `website/coors-software-v23/` (HTML) and `docs/investor/CHC-KON-Website-coors-software-261220-v23.zip`.
**Rule from Claas:** on the website, apps that are not part of Kontor are „In Entwicklung“, never „im Test“ (investor
documents may say „im Test“). No package count on the website („mehrere Branchenpakete“). No price argument towards
customers (price position is for investors and partners only).

| # | Decision | Done in v23 |
|---|---|---|
| S1 | pilot name stays (consent, see K-1) | name kept |
| S2 | yes | „Im Test seit November 2026“ |
| S3 | yes, with „in Entwicklung“ | Ausblick lists the five apps „in Entwicklung“; icon row shows those five + Kontor |
| S4 | DATEV as in E1 | „Export und Vorschau · in der App“ (index and Kunden & Rechnungen) |
| S5 | yes, without number | „Mehrere kostenlose Branchenpakete …“ |
| M1 | „In Entwicklung“ | Scanner chip „In Entwicklung“; Belege note without „Testversionen“ |
| M2 | keep | unchanged |
| M3 | as M1 | Zeiten stays „In Entwicklung“ |
| M4 | yes | cards Einkauf & Lager and Termine & Einsatzplanung, „In Entwicklung“, with app icons |
| M5 | suggestion | „Team & Abgleich, Archiv, Auswertungen, Personal und eine Begleit-App für den PC“ |
| M6 | keep as is | unchanged |
| M7 | suggestion | „Einkauf & Lager“ everywhere |
| K-1/K-2 | keep (consent given) | unchanged |
| K-3 | yes | „täglich automatisch – auf Wunsch verschlüsselt –“ |
| K-4 | yes | „Im Test seit November 2026“ |
| K-5 | suggestion; more after the talk with Jens | free-start sentence added |
| T1 | keep („we won't ship without it“) | unchanged |
| T2 | „in Entwicklung“ | „Die Texterkennung übernimmt künftig das Modul Scanner (in Entwicklung) …“ |
| T3 | „in Entwicklung“ | „(Modul Belege & Ausgaben, in Entwicklung)“ |
| E1 | „das DATEV-Format ebenfalls (als Export und Vorschau)“; format boxes: rows of equal total width | text changed; format boxes now fill both rows (4 + 3 on desktop) |
| F1 | yes | „iPhone und iPad sind geplant.“ |
| F2 | no number anywhere | „Mehrere kostenlose Branchenpakete …“ |
| D1 | asterisk wording as in the Jens texts | asterisk on the Internet claims on Ihre Daten and Warum Kontor, footnote below; app privacy notice (legal text, true today) unchanged |
| D2 | no price argument; „Preisbewusst“ card stays (Claas, 20.12.) | page structure unchanged, no price comparison added |
| U1 | question to P | brand line unchanged („Kontor by Coors Software“) |

## 5. Queued for the next website version (v26)
| # | Page | Change | Decided |
|---|---|---|---|
| Q1 | module.html (heading + aria-label of comic 13) | „… und Kontor in der Mitte.“ → „… und Kontor im Zentrum.“ | Claas 20.12., bundle with the next changes |
| Q2 | ihre-daten.html (hero + compare table), index.html (data card) | positive peace-of-mind message, no mention of breaches: „Bei Kontor gibt es keinen Hersteller-Server und keinen zentralen Datenbestand – Ihre Daten bleiben bei Ihnen, verschlüsselt auf Ihrem Gerät. Ein Passwort für die Sicherung, und Sie können ruhig schlafen.“ Wording for Claas to review | Claas 20.12., guideline #15 |
| Q3 | all pages | write out numbers below twelve (guideline #16), e.g. „3 Kunden mit je 3 Rechnungen“ → „drei Kunden mit je drei Rechnungen“, „unter 10 Beschäftigten“ → „unter zehn …“ | Claas 20.12. |
| Q4 | module.html hero | app icon row showed Bank and Fahrer-App (leftover from before M4) → now Einkauf &amp; Lager and Termine; the „Später“/„Idee“ cards for Bank and Fahrer-App unchanged | P 20.12., under M4 |

**Done in v26 (20.12.2026 evening):** Q1, Q2, Q3, Q4; comics 13–17 replaced by round-2 versions, comics 18/19 added
(module page), key images H1/H2/H3 as an image band below the hero of index, module and steuerberatung.
Preference question for Claas: key images as a band below the hero (now) or as hero background with the headline over
the free left third (would need a light hero variant).

**v27 (Claas 20.12. evening):** key images about 60 % wide on the right with a heading and two sentences on the left
(stacked on phones): start „Erledigt, wo die Arbeit ist.“, module „Eine Haupt-App, dazu passende Module.“,
Steuerberatung „Weniger Rückfragen, mehr Ruhe.“ – texts for Claas to review. Red comic labels („Comic · …“) removed on all pages; headings stay.
