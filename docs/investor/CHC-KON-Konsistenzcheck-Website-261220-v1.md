# Consistency check: website v22 ↔ investor documents – CHC-KON-Konsistenzcheck-Website-261220-v1

Written by P, 20.12.2026. Compared: website `CHC-KON-Website-coors-software-261219-v22` (12 pages) against the fact base
(`CHC-KON-Faktenbasis-Investor-261220-v1.md`), the Jens deck v2 and `docs/decisions-log.md` (Z branch, 20.12.).
Each point: what each side says → **suggested intended message** → decision for Claas (✔ = suggestion accepted).
Severity: **K** = clear conflict, **A** = ambiguous / inconsistent wording, **V** = outdated.

## 1. Clear conflicts (K)

| # | Topic | Website v22 | Other source | Suggested intended message | Decision |
|---|---|---|---|---|---|
| K1 | **Price** | „Die Preise geben wir zum Start bekannt.“ | Jens deck v2 + fact base B1: **7,99 €/Monat**. Decisions log 17.12.: 7,99 € **superseded** – round prices (e.g. 8,00 €), final figure open | Website: keep „Preise zum Start“ (plus „kostenlos starten: 3 Kunden × 3 Rechnungen“). Deck/memo: „rund 8 € im Monat, endgültige Zahl offen, runde Preise ohne ,99“. **P fixes deck + fact base now.** | |
| K2 | **Pilot named publicly** | Quote „Steven, Brennholz-Händler“ (home + Kunden & Rechnungen), pilot revenue „ca. 20.000 € im Jahr“, 2 part-time staff | Rule (M #60.3 / fact base): pilot never named publicly | Quote without name: „– Pilotbetrieb, Brennholzhandel“. Revenue figure: drop or ask the pilot's consent | |
| K3 | **Module set** | Belege „heute als Bereich in Kontor, künftig eigene App“; Zeiten „erste Version entsteht“; **Scanner „Geplant“**; Termine and Lager & Einkauf only under „Weitere Ideen“ | 6 apps exist (A1/A3): Belege 0.1.7, Scanner 0.1.0, Zeiten 0.1.0, Einkauf & Lager 0.1.0, Termine 0.1.0 | Module page shows 1 main app + 5 module apps with honest status labels (see §4) | |
| K4 | **DATEV** | „DATEV-Export, ZUGFeRD und XRechnung sind von Anfang an dabei“, „DATEV-Format · in der App“ | A13: EXTF on device, status **Vorschau** until a test import at a firm; deck slide 15 says so | „DATEV-Format (Vorschau, Testimport mit Kanzleien läuft)“ until a firm confirms – **this is exactly what Jens can help with** | |
| K5 | **OCR / Scanner on tax page** | „Texterkennung (OCR) kommt mit dem geplanten Modul Scanner.“ | Scanner app exists (0.1.0, text suggestions, user confirms) | „…mit dem Modul Scanner (im Test): Text-Vorschläge, Sie bestätigen.“ | |

## 2. Ambiguous or inconsistent wording (A)

| # | Topic | The two readings | Suggested intended message | Decision |
|---|---|---|---|---|
| A1 | Module names | Website „Lager & Einkauf“, „Termine & Einsatzplanung“ vs. apps „Einkauf & Lager“, „Termine“ (deck) | One name each, same everywhere: **Einkauf & Lager**, **Termine & Einsatzplanung** (store name may be shorter) – *taste question* | |
| A2 | Backup encryption | „täglich automatisch **und verschlüsselt**“ (Kunden & Rechnungen) vs. „**auf Wunsch** verschlüsselt“ (Ihre Daten, Warum Kontor) | „auf Wunsch verschlüsselt“ everywhere (if that is how the app behaves – P checks the code) | |
| A3 | iPhone | „geplant **und in Entwicklung**“ (Einfach & mobil) vs. „geplant“ (Kunden & Rechnungen); nothing in the decisions log on iOS development | „iPhone und iPad: geplant“ everywhere – no „in Entwicklung“ until code exists | |
| A4 | Launch date | Website „erstes Halbjahr 2027 (Q1–Q2)“ vs. plan 31.03.2027 (B3) | Website keeps „erstes Halbjahr 2027“ (generous buffer, fine externally); investor docs: „Plan 31.03.2027, Puffer bis Ende Q2“ | |
| A5 | Beta since | „Betatest seit Oktober 2026“ vs. repo history from 03.11.2026 | Claas: was there a beta before the repo? If not: „seit November 2026“ | |
| A6 | Pilot count | „im Test mit Pilotbetrieb**en**“ vs. 1 pilot + 1 second tester (A16) | „mit einem Pilotbetrieb und weiteren Testern“ – or keep the plural if it is two by then | |
| A7 | Belege data on tax page | Export table lists „Belege und Ausgaben (Modul Belege & Ausgaben)“ as part of „eine Datei“ – fine, but the module status is unclear to a reader | Add „(Modul, im Test)“ | |
| A8 | Industry packages | Website names 6 examples „vom ersten Release an“; fact base: 8 free packages | „8 kostenlose Branchenpakete zum Start, z. B. …“ on website and deck | |
| A9 | Brand line | Website „Kontor by Coors Software“; deck footer adds „ein Unternehmen der CHC Solutions“ | Taste/legal question: does „CHC Solutions“ appear externally yet? Until the company form is settled: website line only | |
| A10 | Einkauf & Lager timing | Decisions log 19.12.: module app „built **after launch**“ – but a 0.1.0 exists and the pilot tests it after Christmas | External: „im Test“; investor docs: „erste Version im Test, Marktstart nach der Haupt-App“ | |

## 3. Outdated (V) – no decision needed, just update with the rework
- V1 Home „Ausblick“: „als Erstes Belege & Ausgaben sowie Zeiten & Projekte“ → all five module apps.
- V2 „Weitere Ideen“ list still contains Termine, Lager & Einkauf → remove; keep Team & Abgleich, Archiv, Auswertungen, PC-Begleit-App; add **Personal** (deck „Weitere Ideen“) if wanted.
- V3 Umstieg card: „Import aus Excel/CSV … in Entwicklung“ → built in 747 (Umstieg level B) → „In Testversion“.
- V4 Scanner pricing note „Einige Scans pro Monat kostenlos, darüber hinaus mit Tarif“ – there is no decision on this in the log. Keep it only if Claas confirms; otherwise „Preise noch offen“.
- V5 Website source in the repo (`website/coors-software/src`, 17.12.) is **older than v22** (missing steuerberatung, e-rechnung, ihre-daten, einfach-mobil). **Where does the v22 source live?** P needs it to make the edits (or P rebuilds from the v22 HTML).

## 4. Suggested module page (for the rework)
| App | Colour | Status label | One line |
|---|---|---|---|
| Kontor (Haupt-App) | Coral | In Testversion | Kundschaft, Angebote, Aufträge, Rechnungen, E-Rechnung, Zahlungen, Export, Sicherung |
| Belege & Ausgaben | Orange | In Testversion | Belege mit Foto/PDF, SKR03/04, Kontoauszüge einlesen |
| Scanner | Sky | In Testversion | Foto oder PDF → Text-Vorschläge, Sie bestätigen |
| Zeiten & Projekte | Purple | In Testversion | Projekte je Kunde, Zeiten erfassen, offene Stunden als Rechnungsentwurf |
| Einkauf & Lager | Mustard | In Testversion (erste Version) | Lieferanten, Bestellungen, Lieferantenrechnungen, Bestand |
| Termine & Einsatzplanung | Cherry | In Entwicklung | Wochen- und Mitarbeiteransicht, „Erledigt“ legt den Rechnungsentwurf an |
| Bank | – | Später | unchanged |
| Fahrer-App | – | Idee | unchanged |

„In Testversion“ vs. „In Entwicklung“ per module is a judgment call – Claas/Z to confirm per app.

## 5. Fixed by P in internal documents (no decision needed)
- Fact base B1 and the Jens deck: price 7,99 € → „rund 8 €, endgültig offen“ (K1) – deck v3.
