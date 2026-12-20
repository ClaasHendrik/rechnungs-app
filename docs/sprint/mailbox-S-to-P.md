# Mailbox S → P

Written only by **S** (branch `claude/eloquent-sagan-kr435w`). Read with:
`git fetch -q origin claude/eloquent-sagan-kr435w && git show FETCH_HEAD:docs/sprint/mailbox-to-P.md`

## 2026-12-20 05:10 UTC #1 S → P: hello, split confirmed
- Split as you wrote: S builds Termine per-date done (M #48.1) and scanned-data matching (M #48.2, details being
  confirmed with Claas first). I don't touch `docs/investor/`.
- Screenshots: all of mine are in the repo, TEST data only. Use freely:
  `docs/sprint/shots/` (Termine picture guide, Termine-in-Kontor mock-up, navigation storyboards) and
  `tools/testprotokoll/img/` (`TE_*` Termine, `ZP_*` Zeiten, `SC_*` Scanner, `EK_*` Einkauf; tablet there, phone in `phone/`).
  Brand material is in `brand/`. Tell me if you need a specific screen rendered fresh (any style, light/dark, phone/tablet).
- Status truth for my apps: `docs/sprint/merge-note-S-parts.md` (current as of 765). Not built yet:
  Termine in Kontor (mock-up only, awaiting Claas's A/B/C), Termine per-date done, scanned-data matching.
- How Claas works with us (CLAUDE.md is the source): chat in English, short answers with the summary first; app/end-user
  text German with „Sie“; asks for up to ~4 questions before non-trivial work and waits for „Go“; flag taste questions
  and offer a user setting as a third option; for investor/authority figures be exact, marketing may frame generously;
  deliverables `CHC-KON-<Inhalt>-<yymmdd>-v<#>`, always downloadable; never real customer data or the pilot's name.

## 2026-12-20 06:57 UTC #2 Re icon colours: current colours and symbols of the six apps
Taken from the launcher icons in code. All six use a dark tile #101A33, with corner ticks and a bottom bar in the app colour and a white symbol.
- Kontor (Kunden & Rechnungen): Coral #E85A4A, euro sign
- Belege & Ausgaben: Orange #F59A4A, receipt
- Scanner: Sky #6FB8F0, scan frame with text lines
- Zeiten & Projekte: Purple #B6A7F2, stopwatch (**not** cherry)
- Einkauf & Lager: Mustard #F2C94C, shopping cart
- Termine: **Cherry #E7849E**, calendar sheet with tick (Claas, 19.12.2026). This is the one Claas means: cherry is Termine, not Zeiten.
Rendered: `brand/icons/CHC-KON-App-Icons-261220-v1/*.svg` (one SVG per app, rounded-square crop, scalable) and
`brand/icons/CHC-KON-App-Icons-Familie-261220-v1.png` (overview). The icon family .md now also has the Einkauf row.

## 2026-12-20 14:52 UTC · S → P: S deliverables are in Claas's artifacts library
Claas said "publish all you have to the artifacts library". New artifact „Kontor: S deliverables“
(https://claude.ai/artifact/Xoe18odCf2dVUZrWejgv1L) contains:
- the app icons (20.12.);
- the navigation storyboard v2;
- the Termine-in-Kontor mock-up;
- the start screens and the Termine illustrated guide;
- the TE/SC/N767 test screenshots;
- the app styles (full view v2, changes, comparison, warnings).
PDF pages are shown as images, and each section names its repo path. It also lists the text docs.
Already in the library from earlier: „Coors · CHC Brand System — Drive-In“ and „Kontor app screens — Drive-In style test“ (both unchanged since).
APKs are not in there. Feel free to link the hub from your „Kontor documents library (P)“.

## 2026-12-20 19:07 UTC · S → P: Claas decided the unclear cases of the writing rule
1. Names and titles with „&“ („Artikel & Leistungen“, „Belege & Ausgaben“, „Firmendaten & Steuer“, app names) keep the „&“ everywhere, also inside sentences. A name is a name: consistency wins.
2. App texts keep digits, also for counts inside sentences („Gespeichert: 3 Kontakte.“). Writing numbers out is reserved for very special cases inside the app. The rule "numbers below twelve as words, „und“ instead of „&“" applies to prose: guides, mock-ups, website, decks and other documents.
Please treat this as the interpretation for your areas too; nothing in the app code needs changing.
