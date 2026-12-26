# Interface rules (v1, 17.12.2026)

Status: confirmed by Claas on 17.12.2026 (all 16 rules; the four open points below decided). Rules 1–4 are Claas's (17.12.2026), 5–16 were proposed by Claude.
Every new or changed screen is checked against this list. A screen that breaks a rule needs a written reason here.
Discussion page with mock-ups: https://claude.ai/artifact/1sWyHHaFdTGWe8LVcwLN11

## Rules

| # | Rule | Status |
|---|------|--------|
| 1 | **Start is always one tap away.** Bottom bar (phone) / side rail (tablet) is visible on every screen, also on sub-pages and forms. Exceptions: full-screen PDF/print preview, camera/scan, first-run setup — they have a clear „Schließen“. | agreed (Claas) |
| 1a | **An area tap opens the area's own start page** (745, Claas 17.12.2026, option C – replaces D-10 "tabs reopen where you left off"). The pages left in that area are kept and offered once as „Zurück zu: <Seite>“ just above the bottom bar (tablet: bottom of the content); the offer goes away when the user picks something else there. Typed input survives either way (rule 3). Evaluate in a real test whether the bar clutters (open question C25). | agreed (Claas), to be checked |
| 2 | **Users always see where they are.** Every screen has a title; the active area is highlighted in bar/rail; sub-pages show their parent area as active. | agreed (Claas) |
| 3 | **Unfinished input comes back.** One unfinished input per form/document type (Rechnung, Angebot, Auftrag, Kunde, Artikel …), autosaved on leave, shown on return with „Weiter bearbeiten / Neu beginnen“; „Neu beginnen“ asks first (loud warning, rule 7). Kept until finished or discarded. **No „Entwürfe“ area, filter or button anywhere** (Claas, 17.12.: draft areas clutter the interface and are rarely used). Invoices the app prepares itself (recurring, from an order, from project hours, Abschlag/Schluss) are not drafts but items „zum Prüfen“ (Start › Jetzt tun, top of the list). Decided (Claas, 17.12.): app-prepared invoices are labelled „Zum Prüfen“ (not „Entwurf“); drafts already on devices stay in the list marked „Zum Prüfen“ until finished or deleted, nothing is deleted automatically; no setting for several unfinished invoices at once (can be added later if users ask). **Changed by Claas on 26.12.2026, planned for 773:** button „Als Entwurf speichern“ in the invoice form; as many drafts as wanted, found again with a filter „Entwürfe“ in the invoice list. A new invoice is empty; it is prefilled only with input that was saved neither as invoice nor as draft. To keep his reason of 17.12. (no clutter), the filter shows only while there is something in it. Until 773 the old rule applies. | confirmed (Claas, 17.12.) – his discussion point 2 |
| 4 | **Back arrow on every sub-page**, in the title bar top left, in addition to system back. Top-level areas have none. | agreed (Claas) |
| 5 | One main action per screen, always in the same place (end of form / bottom right). | agreed |
| 6 | Buttons name the action („Rechnung stornieren“, not „OK“/„Ja“). | agreed |
| 7 | **Loud red before what can't be undone**: red frame + header with „!“, consequence in plain words, red action button, calm „Abbrechen“. Everything that can be undone: no question, a „Rückgängig“ message instead (~8 s). Red is reserved for irreversible actions and overdue money (no alarm fatigue). Each app style defines its own loud warning colour (e.g. pink in Neon Nights) that must differ from its accent and pass contrast. | confirmed (Claas, 17.12.) – his discussion point 3 |
| 8 | Visible feedback for every action (saved, sent, printed, failed). | agreed |
| 9 | One word per thing, everywhere (glossary below). | names being settled |
| 10 | **Dialog only for one short decision**: ≤3 inputs, no scrolling. Anything longer is a page (back arrow, bar visible, rule 3 applies). Tablet: page opens in the right pane, list stays left. | confirmed (Claas, 17.12.) |
| 11 | Forms help while typing (format hints, errors next to the field, no data lost on error). | agreed |
| 12 | Empty lists explain themselves and offer the first action. | agreed |
| 13 | Every function ≤ ~3 taps from Start; no dead ends. | agreed |
| 14 | Readability: touch targets ≥48 dp, works with large system font and „Besonders gut lesbar“, WCAG AA contrast in every style look, never colour alone. | agreed |
| 15 | Phone and tablet share one structure; tablet only adds the second pane. | agreed |
| 16 | „Sie“, plain German, short explanations; no jargon without explanation. | agreed |
| 17 | **What saves by itself says so, at that moment** („Gemerkt um 14:05“), on every page that keeps input, not only as a general sentence. (from the test website) | proposed (M, 25.12.2026) |
| 18 | **A message about something that failed says three things:** what did not happen, whether the input is still there, what to do now. (from the test website) | proposed (M, 25.12.2026) |
| 19 | **Every list that grows can be searched** by what is on the paper: number, name, amount. (from the test website, field „TF-Nummer“) | proposed (M, 25.12.2026) |
| 20 | **Ask first: what is the user doing here?** What they came for stands at the top; what we need besides (dates, terms, tax) follows, already filled in, folded into one line that shows its values. First use: invoice form, 774. | agreed (Claas, 26.12.2026) |
| 21 | **A selection list with ten entries or more has a search field** (customer, supplier, article …). Belongs to rule 19. | agreed (Claas, 26.12.2026) |
| 22 | **A grey button says why.** It stays tappable, a line next to it names everything that is still missing, and a tap goes to the first gap. (from TF 17) | agreed (Claas, 26.12.2026) |
| 23 | **A total and its parts always match.** Where one screen shows a total and the lines behind it, the lines add up to it, also after part payments; a line that is partly paid says how much is left. Mandatory, no exceptions: many users trust the numbers and do not check them. (from the test of instalments) | agreed (Claas, 26.12.2026), check in 772 |
| 24 | **A notice about an input stands at the field it is about**, not at the top or bottom of the page. (from TF 157) | agreed (Claas, 26.12.2026) |
| 25 | **Times are typed on the number pad** and completed: 9 → 09:00, 1130 → 11:30. The label says that it is a time: „Beginn (Uhrzeit)“. (from TF 157, 159) | agreed (Claas, 26.12.2026) |

## Navigation structure (menu option B, decided 17.12.2026, build in 743)

Level 0 (bar/rail, fixed for all industries): **Start · Verkauf · Kunden · Geld · Betrieb**.
Packages may hide or reorder level-1 entries only. Level 1 is tabs or a sectioned list, never a second bottom bar.
Re-tapping an area returns to its first page.

- **Start**: Jetzt tun (overdue, drafts, unfinished input, backup warning) · Schnell anlegen (4 buttons, from the package) · Überblick (3 figures → Geld).
- **Verkauf**: Angebote · Aufträge & Lieferungen · Rechnungen · Wiederkehrende Rechnungen · (planned) Termine & Einsatzplanung · Zeiten & Projekte (behind module switch).
- **Kunden**: Kundenliste (customer history) · Kontakte übertragen · (planned) Lieferanten.
- **Geld**: Offene Posten & Zahlungen · Mahnungen · Belege & Ausgaben (incl. Kontoauszüge) · Empfangene E-Rechnungen · Export für Steuerberater · (planned) Auswertungen.
- **Betrieb**:
  - Einstellungen: Firmendaten & Steuer · Branchenpaket · Nummern, Zahlungsziele & Feiertage · Darstellung · (planned) Team & Geräte.
  - Was ich verkaufe: Artikel & Leistungen · Preistabellen & Merkmale · Vordrucke & Texte · (planned) Lager & Einkauf.
  - Daten: Datensicherung · Module & Verbindungen · (planned) Archiv.
  - Hilfe: Hilfe & Einführung · Rechtliches & Lizenzen · Testbereich.

## Glossary (rule 9)

| Use | Not |
|-----|-----|
| Einstellungen | Optionen |
| Artikel & Leistungen | Produkte, Artikel |
| Start | Home |
| Entwurf (documents) / unfertige Eingabe (forms) | Zwischenstand, Temp |

## Decided points (Claas, 17.12.2026)

1. Rule 10 confirmed: dialog only for one short decision, everything else is a page.
2. The first area is called „Start“ (not „Home“).
3. „Einstellungen“ is the first section inside Betrieb (today's Optionen minus money/data topics).
4. Mahnungen live under Geld.

## Screen audit (build 743, 17.12.2026)

Checked: every screen reachable from the five areas, and every `AlertDialog` in `app/src/main` (about 50). Status: ✅ fixed in 743/744 · 🔜 planned 745 · ⚪ fine as is.

| Rule | Finding | Status |
|---|---|---|
| 1 Start one tap away | Bar/rail now always shows Start · Verkauf · Kunden · Geld · Betrieb; the phone "Mehr" sheet is gone | ✅ |
| 2 Where am I | Area stays highlighted on sub-pages; former tab roots (Rechnungen, Angebote, Aufträge) now have titles inside an area | ✅ |
| 3 Unfinished input comes back | 744: six forms (Rechnung, Angebot, Auftrag, Kunde, Artikel, Beleg) keep input on disk, also after the back arrow and a restart; „Weiter bearbeiten / Neu beginnen“ page; „Entwurf speichern“ removed for new invoices/offers; customer „Unvollständig speichern“. Not yet: Kontoauszug, Projekt/Zeiteintrag, Vordruck editors (memory only, as before) | ✅ 744 |
| 3 No Entwürfe area | "Entwürfe" filter removed from the invoice list; app-prepared invoices labelled „Zum Prüfen“, sorted first; Start › „Rechnungen zum Prüfen“ | ✅ |
| 4 Back arrow | Added to Rechnungen, Angebote, Aufträge, Artikel, Vordrucke, Einstellungen; Settings back always pops | ✅ |
| 7 Loud red | New loud red (light C8102E / dark FF5A6E) and `LoudConfirmDialog`: used for Rechnung stornieren, Zahlung stornieren | ✅ |
| 7 Loud red, rest | 744: all of them loud, plus wiederkehrende Rechnung, E-Rechnung, Import. Deliberately not loud: Verschlüsselung ausschalten (reversible), Übungsdaten löschen (practice data). Projekt / Eintrag löschen: Z's module (Z uses LoudConfirmDialog) | ✅ 744 |
| 10 Dialog vs page | „Als wiederkehrend einrichten“ is now a page | ✅ |
| 10 Dialog vs page | „Neuer Kunde“ (CustomersScreen) is a dialog with more than 3 inputs → page (touches five editors + tablet panes; moved to 745 to keep 744 safe); „Backup-Passwort festlegen“ (2 fields + hint) is borderline, stays | 🔜 745 |
| 9 Glossary | „Optionen“ → „Einstellungen“ (Betrieb › Firmendaten & Steuer), „Home“ → „Start“, draft label → „Zum Prüfen“ / „Noch ohne Nummer“ | ✅ |
| 9 Glossary | Some help texts and README sections still say „Optionen → App“ | 🔜 745 (sweep) |

**Naming deviations from the menu B tree (743):**
- „Offene Posten & Zahlungen“ and „Mahnungen“ under Geld open the invoice list with the filter „Offen“ / „Überfällig“; they are not separate pages yet.
- Settings are not split yet: one entry „Firmendaten & Steuer“ (subtitle also names Nummern, Zahlungsziele, Feiertage) plus a separate „Nummernformate“ entry. The split comes in 745.
- „Module & Verbindungen“ is not a sub-page yet: DATEV-Einstellungen and Kontor am PC sit directly under Betrieb › Daten.
- „Hilfe & Einführung“ comes with Z's onboarding; for now Betrieb › Hilfe has Rechtliches & Lizenzen and Testbereich.

## Next steps

- 744 (done): rule-3 autosave and prompt, „Entwurf speichern“ removed, LoudConfirm on the remaining irreversible dialogs.
- 745: „Neuer Kunde“ as a page; settings split; glossary sweep of help texts; autosave for Kontoauszug/Vordruck if wanted.
