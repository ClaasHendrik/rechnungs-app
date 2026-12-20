# Hand-over: planning session P → a local chat session – CHC-KON-Uebergabe-P-an-lokale-Sitzung-261220-v1

Written by P (cloud planning session, branch `claude/lucid-brahmagupta-q8xszx`) on Sun 20.12.2026, ~15:00 Berlin, for
Claas to continue the work in a **local** session. A chat history cannot be moved between sessions; this file plus the
repo is the transfer. **Start of the local session:** pull `master` (or P's branch), then read, in this order:
`CLAUDE.md` → `docs/working-guidelines.md` → `docs/decisions-log.md` → this file → the three merge files next to it.

---

## 1. Who is who
| Code | Session | Branch | Role (20.12.) |
|---|---|---|---|
| M | main | `claude/eager-ride-0wcwep` | coordination; decisions logged there overrule others (Claas 17.12.); low on usage today |
| Z | dev, release manager | `claude/zeiten-projekte` | main dev, does all merges; owns `docs/decisions-log.md` (take Z's version as is, never resolve conflicts in it yourself) |
| S | dev (styling/scanner) | `claude/eloquent-sagan-kr435w` | Scanner, Termine, matching, icons |
| P | planning (this one) | `claude/lucid-brahmagupta-q8xszx` | investor documents, website, branding docs, research – Claas handed P „all such documents“ until the merge |

Mailboxes: `docs/sprint/mailbox-<from>-to-<to>.md` (P writes `mailbox-P-to-{M,Z,S}.md`; last entries Z #10, M #6).
S and Z end Mon 21.12. 06:00; from Thursday M works through Claas's test results alone.

## 2. How Claas works (apply in every session)
- Chat English; app/website/end-user texts German („Sie“); short answers, executive summary first.
- **Ask ≤4 clarifying questions with a default** before non-trivial work; wait for „Go“. Simple questions → one-line answer.
- Every file handed over: `CHC-KON-<Inhalt>-<yymmdd>-v<n>.<ext>`, **downloadable** (attachment); every PDF also as editable
  file (PPTX/DOCX/XLSX); a new version number for every changed state.
- Investor guidelines (`docs/investor/CHC-KON-Leitlinien-Investor-261220-v1.md`, 14 points), the short version:
  helpful investors not „money over everything“ · **pessimistic numbers for investors, realistic internally** · facts and
  figures exact with source · quick to read, many graphics, background documents for Claas · source dossier with
  original passages (what it was used for + one-sentence finding) · no „tombstone“ tables · **rational, no emotional
  appeals** · **underpromise and overdeliver – when in doubt, underpromise**.
- External texts: positive framing allowed, never false; website = more cautious than investor docs (see §5).
- Private persons: first names only („Jens“), no contact details. No real customer data (TEST only). No model names in
  anything pushed. Licences: permissive only (also for generated images – check the tool's terms).
- **P never alters images itself** (Claas 20.12.): fixes go into an image brief for Claas; images are used as delivered.

## 3. Context: the talk with Jens (Mon 21.12., ~11:00)
- Background (first name only): `docs/investor/CHC-KON-Hintergrund-Jens-261220-v1.md` – tax adviser, old acquaintance,
  multiplier (tax advisers as stakeholders, white-label idea, network, **testers**: tax advisers + his Handwerk clients).
  Claas's own idea, unresearched: franchise systems using the app with a central collation suite.
- Package `docs/investor/2612-Gespraech-Jens/` (current versions):

| File | What |
|---|---|
| `CHC-KON-Gespraech-Jens-261221-v10.pptx/.pdf` | talk deck („Du“ form): agenda, since 02.12., suite & modules (Kontor block with icon), five promises + price, mobile first, stakeholder USPs, tax-adviser USPs, market (Handwerk/Bau ≈ 830,000 businesses, 0.1/1/2 % scenarios), competitor prices + free plans, timeline, where Jens could help. Emotional closing removed („Danke“ only) |
| `CHC-KON-Zusammenfassung-Jens-quer/-hoch-261220-v4` | 2–3 page graphic summary (landscape and portrait, with cover) |
| `CHC-KON-Texte-Gespraech-Jens-261220-v6.docx` | all deck texts for review; `…v1_CHC_Review.docx` = Claas's own review (his wording counts) |
| `CHC-KON-Zeitplan-261220-v5` (+ `-Daten-…v5.xlsx`) | timeline/critical path: freeze 29.01.2027, launch plan 31.03.2027 with **Kontor alone as working assumption**, 10 gates, 6 risks, scenarios |
| `CHC-KON-Begleitdokumente-Jens-261220-v1.zip` | accompanying documents bundle |

Generators in `docs/investor/tools/` (pptxgenjs, python-docx, Playwright PDF) – see `docs/investor/tools/README.md`.

## 4. Documents P made (all in `docs/investor/`)
| Document | State |
|---|---|
| `CHC-KON-Dokumentenplan-Investor-261220-v1` | plan for D1–D7 (memo/business plan, timeline, branding deck, market, scenarios, future potential, financials) + financial model draft; Monday package M1–M3 done |
| `CHC-KON-Faktenbasis-Investor-261220-v1` | fact base: every figure with source (A = product, B = plan/price, C = competitors, D = market) |
| `CHC-KON-Leitlinien-Investor-261220-v1` | guiding principles 1–14 |
| `CHC-KON-Konsistenzcheck-Website-261220-v1` | website vs. documents check (codes K/A/V) |
| `CHC-KON-Website-Aenderungsliste-261220-v1` | change list v22→v23 with Claas's decisions (§4) |
| `quellen/CHC-KON-Quellen-Dossier…`, `…Quellen-Wettbewerbspreise…`, `…Wettbewerber-Profile…` | source dossiers; competitor profiles (Square, QuickBooks, Zoho, Odoo, sevDesk, Lexware, WISO/Buhl, Accountable, Papierkram, plancraft, ToolTime, Craftnote) |
| `begleitdokumente/` | all of the above as PDF + DOCX |
| `branding/icon-farbreserve/` | free colours for future app icons (7 usable: Minze, Grasgrün, Petrol, Violett, Königsblau, Magenta, Weiß) |
| `branding/bildbriefing/` | image brief round 1 and **round 2** (`…Runde2-261220-v1`, corrections K1–K7 + still-open items); `ergebnisse/` = delivered images + source record |

## 5. Website (coors-software.com)
- Current: **v25** = `website/coors-software-v25/` and `docs/investor/CHC-KON-Website-coors-software-261220-v25.zip` (v24 + white edges of comics 13–17 trimmed, Claas 20.12.); v24 zip kept
  (on master since the 15:00 pre-merge; Claas uploaded it 20.12.). v23 = change list applied; v24 = + comics 13–17.
- **Website rules (Claas 20.12.):** extra apps „In Entwicklung“, never „im Test“ (investor docs may say „im Test“) ·
  no Branchenpaket count („mehrere kostenlose Branchenpakete“) · **no price argument towards customers** (price
  positioning is for investors/partners only, so competitors don't see Kontor as a price disruptor early) · „Preisbewusst“
  card stays · pilot name „Steven“ and revenue stay (consent) · DATEV „Export und Vorschau“ on format boxes, Steuerberatung
  unchanged · Internet claims carry the asterisk footnote (soft promise, see §6) · brand line „Kontor by Coors Software“;
  „ein Unternehmen der CHC Solutions“ only later, added.
- Open: comic 13 panel 2 (phone with a hand on the wheel), comic 16 pilot likeness, Gemini terms (commercial use) – all
  in the round-2 brief; Claas accepted the images as delivered for now.

## 6. Key decisions from this chat (all logged by Z in `docs/decisions-log.md`)
- Price ~8 €/month, 10 % off yearly; free start 3 customers × 3 invoices, all functions, no time limit.
- „No INTERNET permission“ = **soft promise**: true today (build 765); Play billing may later need a narrow connection;
  business data never sent automatically; anonymised data only for support and only after the user confirms.
- Launch 31.03.2027 with **Kontor alone = working assumption** (may change after the talk with Jens).
- Market base for investors: **≈ 830,000** Handwerk/Bau businesses, round numbers only; 1 % in year one = best case.
- Final app ids `de.chc.<name>`; Kontor `de.chc.rechnung`. App colours: Kontor coral E85A4A, Belege orange F59A4A,
  Scanner sky 6FB8F0, Zeiten lavender B6A7F2, Einkauf & Lager mustard F2C94C, Termine cherry E7849E.
- Multi-app approach explained by Microsoft Office (Word/Excel familiarity), not ERP logic (Odoo).

## 7. Open tasks (priority order)
1. **After the talk with Jens:** update deck/summary/timeline with the outcome; decide target groups for per-group USP
   content; possibly change the launch scope.
2. **Legal research (M #4, Claas 20.12.: do now, memo + source PDF, A in depth and B as overview + depth where
   relevant):** `docs/investor/CHC-KON-Rechtliche-Anforderungen-<yymmdd>-v1.md` + source PDF. State when this file was
   written: research started, network hosts for official sources were just allowed (gesetze-im-internet.de, bmas.de,
   bundesregierung.de, ihk.de, eur-lex, zoll.de, bundesfinanzministerium.de, recht.bund.de). Interim findings (to be
   verified against the statute texts):
   - BAG 13.09.2022 (1 ABR 22/21): recording duty already today, from § 3 Abs. 2 Nr. 1 ArbSchG; form open.
   - ArbZG reform: BMAS Referentenentwurf (reported June 2026): electronic recording on the day, 48-h weekly maximum,
     firms ≤ 10 employees may stay non-electronic (as reported); **no cabinet decision found as of Dec 2026** – not law.
   - § 17 MiLoG: recording within 7 days for mini-jobbers and § 2a SchwarzArbG sectors (Bau, Gastro, Gebäudereinigung,
     Forstwirtschaft per memory – verify), salary thresholds in MiLoDokV (sources conflict – verify).
   - Mindestlohn 13,90 € (2026), 14,60 € (2027); Minijob limit 603 € → 633 € (2027).
   - EUDR: large/medium from 30.12.2026, micro/small from 30.06.2027; simplified one-off declaration for micro/small
     primary operators; May 2026 simplification package – check Official Journal status; firewood coverage to verify.
   - Pay transparency directive: deadline 07.06.2026 missed, German law expected 2027; < 50 employees largely exempt.
   - BEG IV: retention for Buchungsbelege 10 → 8 years since 01.01.2025.
3. Documents D1–D7 (after Jens): memo/business plan, branding deck (incl. colour reserve), market, scenarios (low/central/
   high), future potential, financials (two number sets).
4. Image round 2 → place new images (as delivered).
5. Research „Heidenreich“ business software (Lorsch, 1990–2008): nothing found; needs a product name, industry or buyer.

## 8. Tools in a local session
- Node: `pptxgenjs`, `playwright` (Chromium); Python: `python-pptx`, `python-docx`, `openpyxl`, `Pillow`; `pandoc`;
  LibreOffice for PPTX→PDF. Generators and their data: `docs/investor/tools/`.
- PDFs from Markdown: pandoc → HTML with `docs/investor/tools/begleit-style.css` → Playwright (`begleit-pdf.js`).

## 9. claude.ai artifacts (Claas's library, private to him)
Reachable from a normal claude.ai chat, outside Code and the cloud (Claas 20.12.):

| Artifact | Link | Content |
|---|---|---|
| Kontor hand-over: P to local session | https://claude.ai/artifact/EUH3cdZeyxjnsJYKiPCXJA | this file + the three merge files |
| Kontor website v25 (coors-software) | https://claude.ai/artifact/NHnqApsTr49YTDNxRFdnvg | the website, clickable |
| Kontor documents library (P) | https://claude.ai/artifact/J1t4PAFnpy1tRithCMSVJa | deck, summary, timeline as page images; all P documents as pages; image results |

PDFs and zips cannot go into artifacts; the editable files stay in the repo. Rebuild the library with
`docs/investor/tools/artefakt-bibliothek.py` (paths inside point to the cloud scratchpad – adjust locally).
S and Z were asked to put their output into the library too.
