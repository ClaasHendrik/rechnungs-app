# Fact base for investor documents (internal) – CHC-KON-Faktenbasis-Investor-261220-v1

Written by P, 20.12.2026. **Internal: full disclosure.** Every figure that goes into an investor document must come
from this list (or be added here with a source first). Rule (CLAUDE.md, M #60.3): figures for investors and authorities
exact; framing of status may be generous; no „zertifiziert“, no DATEV logo, no unfounded price comparison, pilot customer
never named, TEST data only in screenshots.

## A. Product facts (state: build 765, 20.12.2026)
| # | Fact | Value | Source |
|---|---|---|---|
| A1 | Apps in the suite | 6: Kontor (main app) + Belege & Ausgaben, Scanner, Zeiten & Projekte, Einkauf & Lager, Termine | merge-note-261221 §1 |
| A2 | Kontor version | 0.9.49, versionCode 765 | app/build.gradle.kts |
| A3 | Module versions | Belege 0.1.7 (11), Scanner 0.1.0 (8), Zeiten 0.1.0 (5), Einkauf 0.1.0 (4), Termine 0.1.0 (2) | merge-note §1 |
| A4 | Builds handed over since 01.12. (0.9.0 = 710) | 56 (710 → 765) | versionCode history |
| A5 | Automated tests, Kontor full suite | 585 green (765, 20.12.) – plus separate module suites | mailbox-to-M 20.12. 00:30 |
| A6 | Test growth | 123 (01.12.) → 287 (12.12.) → 585 (20.12.) | Jens deck 261212 v2 p.2; A5 |
| A7 | Code size (Kotlin, 20.12.) | ≈ 46,800 lines app code + ≈ 17,700 lines test code | `find … -name '*.kt' \| wc -l`, P 20.12. |
| A8 | Commits / project start | 862 commits since 03.11.2026 | git log |
| A9 | Database | one local SQLite/Room DB in Kontor, schema 41; extra apps go through a signature-protected local interface | merge-note §1, AppDatabase |
| A10 | Data / network | all data on the device; Kontor has **no INTERNET permission** (aapt check each build) | merge-note §1, Z handovers – **Claas 20.12.: treat as a „soft“ promise**: Play Billing may later need a narrowly limited connection (to be tested); business data is never sent automatically; anonymised data only for support and only after the user confirms |
| A11 | Industry packages | 8 basic packages (P1 Brennholz … P8 Reinigung), free („Kostenlose Startpakete“) | Jens deck p.10; decisions log (packages free) |
| A12 | E-invoice | sends ZUGFeRD / XRechnung, reads ZUGFeRD + XRechnung (CII, UBL); checked with Mustang validator (EN 16931, KoSIT rules) – **say „geprüft mit“, never „zertifiziert“** | Jens deck p.4 |
| A13 | Tax-advisor export | DATEV format (EXTF) on the device, status **Vorschau** until a test import at a firm | Jens deck p.5 |
| A14 | GoBD measures | archive with checksum, DB-level lock of issued invoices, storno instead of delete, protocol; after an external code review 10.12. – **„GoBD-orientiert“, not „GoBD-zertifiziert“** | Jens deck p.6 |
| A15 | Licences | only permissive licences (audit 10.12.) | CLAUDE.md, Jens deck p.13 |
| A16 | Testers | pilot customer (firewood, Kleinunternehmer, tablet) + second tester; target 20+ for the Play closed test | Jens deck p.10; timeline v02 |
| A17 | Supplier-invoice matching (C4.3) | Kontor suggests the matching purchase order for a supplier invoice; the user confirms (never auto-booked) – done 20.12., TF 166 | Z mailbox #2 20.12. |

## B. Business facts
| # | Fact | Value | Source |
|---|---|---|---|
| B1 | Main-app price | **current plan (Claas 20.12.): 8 € / month for end users, 10 % discount for yearly payment**; round prices, no ,99 (17.12.); final figure still open; modules later | decisions log 17.12.; Claas review of the Jens deck texts 20.12. |
| B2 | Free tier | 3 customers × 3 invoices (`domain/Entitlement.kt`) | merge-note §1 |
| B3 | Launch plan | feature freeze 29.01.2027 · closed test from 01.02. · launch Google Play 31.03.2027 (~4 weeks buffer) · **working assumption (Claas 20.12.): Kontor launches alone, the five extra apps follow after launch – may change after the talk with Jens** | timeline v05 |
| B4 | Target group | German/DACH micro businesses (≤ 10 people) still on paper/Word/Excel | CLAUDE.md |
| B5 | Market signal | tax advisor (Jens) independently: the „hemdsärmelige Kleinunternehmer“ have no suitable offer | decisions log 03.12. |
| B6 | Legal driver | receiving e-invoices mandatory for all businesses since 01.01.2025 | Jens deck p.4 |
| B7 | Channels planned | tax advisors as multipliers; IHK, Handwerkskammer, associations; franchise systems | decisions log 29.11.; timeline v02 |
| B8 | Brands / domains | product working name „Kontor“ (D46 formally open, trademark search pending); coors-software.com (product), chc-advisory.com, coors-solutions.com (umbrella) | decisions log 28.11.; timeline v02 |
| B9 | Financing need (as of 06.12.) | under €15,000 in the first 12–18 months; founder starts as Einzelunternehmer – **to re-check with Claas** | quellen/dezember/Businessplan_Bruce-261206.pdf |
| B10 | Jens's role (as of 06.12.) | branch manager (Niederlassungsleiter) of a large Berlin tax firm; sees the niche as unoccupied, wants to take part in the market entry (form open) | Businessplan 06.12.; decisions log 03.12. |

## C. Not known / placeholders (ask Claas – never invent)
- Market size (number of target businesses DACH) – needs a public source (Destatis/IfM) before use.
- Funding need, use of funds, valuation, cap table, company form (Gewerbe registration pending per timeline v02).
- Revenue forecast – only as a clearly labelled scenario calculation from B1 × assumed users, if Claas wants one.
- Team beyond Claas.

## D. Market facts (added 20.12.2026, P – web search; Destatis pages could not be opened from this session)
| # | Fact | Value | Source | Used for |
|---|---|---|---|---|
| D1 | Craft businesses (Handwerksbetriebe) DE | 1,038,126 (2025, projection); 1,038,254 (2024); 1,037,073 (2023) | ZDH time series, zdh.de/daten-fakten/betriebszahlen/handwerk-im-zeitverlauf/ | Jens deck „Der Markt“ |
| D2 | Size distribution | 59.4 % under 5 employees, 20.7 % with 5–9 → ≈ 80 % under 10 (P's sum, 2021 shares applied to 2025 ⇒ ≈ 830,000) | ZDH „Verteilung BKL 2021“ PDF | Jens deck |
| D3 | Largest group | Ausbaugewerbe is by far the largest trade group in construction and in the Handwerk as a whole | Destatis press release PD26_143 (April 2026), Handwerkszählung 2024 | Jens deck |
| D4 | Paper in daily work | 30 % of businesses do their bookkeeping with pen and paper; 42 % site documentation | HERO study via handwerksblatt.de (date not shown) | Jens deck |
| D5 | Persons working in Handwerk 2024 | ≈ 6.0 million | Destatis Strukturdaten 2024 | background |

**Caveats (full disclosure):** ZDH counts *registered* businesses (Handwerksrolle). The Destatis Handwerkszählung counts only
economically active companies (VAT returns or employees) and arrives at a clearly smaller number – exact 2024 figure still
to be pulled (destatis.de is blocked here). The Bau share in figures is open. Market sizing for investors must use the
smaller Destatis base (low case).

**Revenue arithmetic (Jens deck „Was 0,1 %, 1 % und 2 % bedeuten würden“):** base 1,038,126 × share × €8 gross.
Net per subscription ≈ €5.71 (8 / 1.19 VAT, minus 15 % Google Play subscription fee). 0.1 % = 1,038 paying ⇒ €8,300 gross /
≈ €5,900 net per month; 1 % = 10,381 ⇒ €83,000 / ≈ €59,300; 2 % = 20,763 ⇒ €166,100 / ≈ €118,600. No costs deducted.
„Paying businesses“, not users – the free version means users > payers.
