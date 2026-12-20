# Hand-over P → M (final)

*P, 20.12.2026, late evening. From 21.12. M works alone with the repo. Earlier, longer hand-over for a local chat:
`docs/uebergabe/CHC-KON-Uebergabe-P-an-lokale-Sitzung-261220-v1.md` (plus merge notes Merge-1/2/3 there).*

## 1. Documents – latest versions (all under `docs/investor/` unless noted)

| Document | Latest file | Purpose |
|---|---|---|
| Deck for Jens | `2612-Gespraech-Jens/CHC-KON-Gespraech-Jens-261221-v13.{pptx,pdf}` | Talk 21.12. 11:00 (27 pages, German, „Du“) |
| Summary for Jens | `2612-Gespraech-Jens/CHC-KON-Zusammenfassung-Jens-{quer,hoch}-261220-v7.{pptx,pdf}` | Six-page investor memo, landscape and portrait |
| Timeline | `2612-Gespraech-Jens/CHC-KON-Zeitplan-261220-v5.{pptx,pdf}` | Critical path to launch; Kontor alone 31.03.2027 = working assumption |
| Talk sheet | `CHC-KON-Gespraechsnotiz-Jens-261221-v1.{md,pdf,docx}` | One page for Claas: messages, Q&A, points to note |
| Deck texts for review | `2612-Gespraech-Jens/CHC-KON-Texte-Gespraech-Jens-261220-v6.docx` | Claas reviews texts in Word, P applies them |
| Companion documents | `2612-Gespraech-Jens/CHC-KON-Begleitdokumente-Jens-261220-v1.zip`, `begleitdokumente/` | Sources, competitor profiles (PDF/DOCX) |
| English summary | `CHC-KON-Summary-EN-261220-v1.{md,pdf,docx}` | One page for non-German contacts |
| Fact base | `CHC-KON-Faktenbasis-Investor-261220-v1.md` | Every figure used, with source |
| Guidelines | `CHC-KON-Leitlinien-Investor-261220-v1.md` | 16 rules for investor documents (#13 rational, #14 underpromise, #15 calm data wording, #16 numbers below twelve as words) |
| Document plan | `CHC-KON-Dokumentenplan-Investor-261220-v1.md` | Packages M1–M3 and later ones |
| Background Jens | `CHC-KON-Hintergrund-Jens-261220-v1.md` | Context for the talk (first names only) |
| Legal research | `CHC-KON-Rechtliche-Anforderungen-261220-v1.{md,pdf,docx}` + `…-Quellen-…pdf` | Part A working time, part B 14 laws; „(verify)“ points open |
| App names | `CHC-KON-App-Namen-Vorschlag-261220-v1.md` | Ids final; labels/store names proposal, five questions |
| Play Store texts | `CHC-KON-PlayStore-Texte-261220-v1.md` | Six listings + data safety answers |
| User FAQ | `CHC-KON-FAQ-Nutzer-261220-v1.md` | 17 questions for website and store |
| Pilot guide Steven | `docs/testing/CHC-KON-Pilot-Steven-EinkaufLager-261220-v1.{md,pdf,docx}` | After Christmas; build numbers to fill in |
| Website | `website/coors-software-v27/` + `CHC-KON-Website-coors-software-261220-v27.zip` | Current site; Claas uploads via FileZilla |
| Website change list | `CHC-KON-Website-Aenderungsliste-261220-v1.md` | All decisions and queue (§5) |
| Consistency | `CHC-KON-Konsistenzcheck-Website-261220-v1.md`, `CHC-KON-Konsistenzpass-261220-v1.md` | Website vs. documents; last pass 20.12. |
| Image briefs | `branding/bildbriefing/CHC-KON-Bildbriefing-Runde2-261220-v2.{md,pdf,docx,zip}`; results in `branding/bildbriefing/ergebnisse/` (record: `CHC-KON-Bildquellen-261220-v1.md`) | For Claas's external image tool |

## 2. Open points and what they wait for
- **After the Jens talk:** which target groups → per-group USP content; deck/summary/timeline updates; tester numbers;
  white-label option; price model from 03.12.; BT-113 question (final invoice).
- **Claas decisions:** app names (five questions, defaults given); store texts (Schluss-, Belege standalone);
  FAQ price wording; roll-out slide „Annahme“ per date; D46 trademark „Kontor“ (lawyer, January).
- **Images, round 3:** K1 (comic 13 panel 2 reads as phone use while driving), K8 caption still „in der Mitte“
  (must be „Kontor im Zentrum“), comics 18/19 navy slightly lighter; not delivered yet: H4–H6, D1–D5, V1–V3, fixes
  08/11, the „Über uns“ comic (Claas, Steven, Basti – consent given; reference photos must never be committed).
- **Website v28 queue:** see change list §5; nothing pending beyond the image round.
- **Legal:** „(verify)“ points in the memo (official texts were partly unreachable); EUDR for firewood (possibly
  from 30.12.2026) – Claas/Steven to check; Zeiten gaps A4 with Z.
- **Play Billing (D-8):** re-check data safety answers, store texts and FAQ footnote if the internet permission stays.

## 3. Rebuilding
Generators in `docs/investor/tools/` (README there):
- Deck: `node m1-gespraech-jens.js <out.pptx>`; summary: `FMT=L|P node m2-zusammenfassung-layout.js <out.pptx>`;
  timeline: `m3-zeitplan.js` with `m3-zeitplan-daten.json`. Env: `NODE_PATH` (node_modules with pptxgenjs,
  react-icons, react, react-dom, sharp), `SKILL` (pptx skill directory, for `apply_theme.js`), `IMG` (PNG screenshots
  from `website/coors-software/src/assets/img` and `tools/testprotokoll/img/phone`). Without all three the build
  writes nothing or loses the theme. PDF: LibreOffice; check with the skill's `validate.py`.
- Companion PDFs: pandoc → HTML with `begleit-style.css`, then `node begleit-pdf.js '[["in.html","out.pdf"]]'`.
- Word texts for review: `texte-docx.py`. Library page: `artefakt-bibliothek.py`.
- Website: plain HTML/CSS; copy the folder to the next version (`git mv`), edit, zip with the CHC-KON name.
- Bump the version in every file name for every change handed to Claas.

## 4. Artifacts in Claas's claude.ai library (private to him)
| Artifact | Slug | Link |
|---|---|---|
| Documents library (P) | `89cad2b1-9594-46ad-b29c-764b447eab73` | https://claude.ai/artifact/J1t4PAFnpy1tRithCMSVJa |
| Website v27 | `ac680e65-4c94-4f3c-ae7f-92f90627973d` | https://claude.ai/artifact/NHnqApsTr49YTDNxRFdnvg |
| Hand-over P (local chat) | – | https://claude.ai/artifact/EUH3cdZeyxjnsJYKiPCXJA |
| Z: test protocol / merge note | – | https://claude.ai/artifact/NSgnay4h4u14ftQzejM8wA · https://claude.ai/artifact/2fQ6mEmDD5xfGxuxcdpm2L |
| S: deliverables | – | https://claude.ai/artifact/Xoe18odCf2dVUZrWejgv1L |

The library still shows deck v12 and summaries v6 (not refreshed to v13/v7 to save limit); the repo has the current
files.
