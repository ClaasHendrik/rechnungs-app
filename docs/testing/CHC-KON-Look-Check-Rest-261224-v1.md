# Look and accessibility check, the parts nobody had looked at yet

24.12.2026. Kontor, Belege, Scanner, Zeiten, Einkauf, Termine: the screens and dialogs listed as „not checked“ in
`CHC-KON-Look-Check-261223-v1.md` and `CHC-KON-Look-Check-Zusatz-Apps-261224-v1.md`. Measuring tests, pictures and report
only; **no app code was changed**. State: branch `claude/exc2`.

## Summary

- **Normal text size and dark mode are mostly fine.** The real gaps start with large text on a phone (360 dp).
- **The most serious group: dialogs whose text does not scroll.** With large text the end is missing. In „Rechnung
  abschließen?“ that is the question whether the delivery date is right (from 1.5×). In „Übungsdaten löschen?“ and
  „Rechnung erstellen“ (Zeiten) a choice can no longer be read or chosen. One change in the shared dialog should help most.
- **The customer's invoice history** breaks amounts into single digits at 1.5×; at 2× the total is unreadable.
- **Importing contacts** is impossible from about 1.5×: the button is below the screen edge and the page does not scroll.
- **Dark mode, extra apps:** Zeiten, Einkauf and Termine show white areas; on the tablet, half of the screen is white.
- **Screen reader:** at least 48 switches, checkboxes and choices on 22 Kontor screens have no name.
- The **tablet** is nearly clean in every size. Belege and Scanner have no serious new finding.

## Findings, ranked by what users meet first

„From“ = the smallest measured text size with the problem (1.0, 1.3, 1.5, 2.0). Phone 360 dp unless noted. App paths are
below `app/src/main/java/de/chc/rechnung/`.

### A. Blocks a task, hides something needed or can mislead

| # | Finding | Where, from | Code | Suggested fix |
|---|---|---|---|---|
| 1 | **Dialog text is cut off and does not scroll.** Missing at the end: the check of the delivery date before the invoice gets its number (**1.5**); the second way to bill hours, „Jeder Eintrag einzeln“ (2.0); the confirmation text for „Übungsdaten löschen“, at 2.0 its checkbox lies in the text above (1.5); the hint on reminder fees; why a cloud backup needs a password; hours already billed when an offer becomes an order; the price in „Als Artikel speichern“ (2.0). [picture](look-261224-rest/01-dialoge-text-abgeschnitten.png), [picture](look-261224-rest/11-uebungsdaten-loeschen.png) | Kontor, Zeiten | `ui/screens/InvoiceEditorScreen.kt:663`, `zeiten/ui/ZeitenScreens.kt:872`, `ui/screens/SettingsScreen.kt:497`, `ReminderCard.kt:119`, `BackupWizardScreen.kt:288`, `OfferEditorScreen.kt:528`; mail: `InvoicePreviewScreen.kt:454`; item: `InvoiceEditorScreen.kt:957` | Let the text part of the shared dialog scroll (`ui-kit/…/AppAlertDialog.kt`). About 30 dialogs have no scrolling of their own. Dialogs that already scroll or hold a list must be left out, otherwise they crash |
| 2 | **Amounts in the invoice history fall apart:** „26.570,00 €“ in six lines at 1.5, one digit per line and half off the card at 2.0. [picture](look-261224-rest/03-kundenhistorie-betraege.png) | Kontor, customer history, **1.5** | `ui/screens/CustomerHistoryScreen.kt:203-206` | `Modifier.weight(1f)` on the label, the amount keeps its width |
| 3 | **Switches pushed half off the screen:** „Bestätigt (festschreiben)“ on the order (the test tap did not reach it), „Abweichende Lieferadresse“ (finding 7 of the first report, still open). [picture](look-261224-rest/04-schalter-am-rand.png) | Kontor, order, invoice, offer, 2.0 | `ui/screens/OrderEditorScreen.kt:553-558`, `:298-300`, `InvoiceEditorScreen.kt:472`, `OfferEditorScreen.kt:276` | `Modifier.weight(1f)` on the text |
| 4 | **Import of contacts out of reach:** „vCard-Datei auswählen …“ is below the edge, the page does not scroll. [picture](look-261224-rest/02-kontakte-import.png) | Kontor, Kontakte, **1.5** (at 1.3 only the last hint is missing) | `ui/screens/ContactsTransferScreen.kt:90-115` | Make the page scroll |
| 5 | **Crash message:** „Später“ is cut at 1.3 and nearly gone at 2.0. It is the only answer that keeps the report. [picture](look-261224-rest/06-absturz-dialog.png) | Kontor, **1.3** | `CrashReport.kt:94-122` | Less fixed height for the text (now up to 420 dp), so the three answers always fit |
| 6 | **Two answers overlap:** „Verstanden – Format ändern“ and „In Katalog speichern“, each with „Abbrechen“. Known from the dialog list; now confirmed on the real screens. [picture](look-261224-rest/08-dialog-antworten-ueberlappen.png) | Kontor, number format step 3, save a line as an item, 2.0 | `ui/screens/NumberFormatScreen.kt:141`, `InvoiceEditorScreen.kt:957` | As already proposed: the shared dialog lays out its two answers itself |

### B. Hard to use or to read

| # | Finding | Where, from | Code | Suggested fix |
|---|---|---|---|---|
| 7 | **No name for a screen reader:** switch, checkbox or choice stands beside its text, but the two are not connected. It reads „Schalter, aus“ and not what for. Same cause as finding 9 of the first report, many more places: first start (3 consents), Firmendaten, invoice, offer, order (4), new customer, old invoice, recurring invoice, export, DATEV (5), backup and its assistant (6), number formats, Zusatzbereiche, Testbereich. Also the field in „Umbenennen“. | Kontor, all sizes | e.g. `ui/screens/LegalScreens.kt:103`, `SettingsScreen.kt:237-605`, `OrderEditorScreen.kt:558`, `BackupWizardScreen.kt:169`, `DatevSettingsScreen.kt:113`, `ImportedInvoiceScreens.kt:204, 380`, `BasisdatenScreen.kt:240` | Make the whole row the switch (`toggleable`/`selectable` on the row, `onCheckedChange = null` inside), as Zeiten, Scanner, Einkauf and Termine already do. A small shared row would cover all |
| 8 | **White areas in dark mode:** below the Zeiten start page (link at 2.45:1), around the notice „Kontor hat gerade nicht geantwortet“ (Einkauf, Termine; in Zeiten around „Kontor installieren“), and **the whole right half on the tablet** (Einkauf, Termine; text at 2.04:1, needs 4.5:1). [picture](look-261224-rest/09-dunkel-weisse-flaeche.png) | Extra apps, dark, all sizes | `zeiten/…/MainActivity.kt:63`, `einkauf/…/MainActivity.kt:74, 186`, `termine/…/MainActivity.kt:73, 186`; window theme is always light | A `Surface` in the background colour around the content of each app |
| 9 | **Buttons with one letter per line:** „Ignorieren“ when checking payments (1.3), „Datei wählen“ for an old invoice (1.5), „Preise unter Artikel & Leistungen eintragen“ (1.3, over 1500 dp tall at 2.0; at 1.0 three lines). [picture](look-261224-rest/05-knoepfe-buchstaben.png) | Kontor | `belege/bank/BankLinesUi.kt:226-234`, `ui/screens/ImportedInvoiceScreens.kt:155`, `ui/screens/BasisdatenScreen.kt:113-116` | Buttons wrap below each other when narrow, as in the Belege fix |
| 10 | „Angenommen“ and „Abgelehnt“ break inside the word. [picture](look-261224-rest/13-angebot-entscheidung.png) | Kontor, finished offer, **1.3** | `ui/screens/OfferEditorScreen.kt:401-403` | `FitText` as in the buttons around them |
| 11 | **Choice buttons are cut:** „Überweis“, „Immer dunkel“, „Letztes Quartal“, „Auf Vordruck drucken“, „Preistabelle „“, „Warengruppe“, „um € je Einheit“, „Genauer Tag“; second lines „Jan–Dez“ (**1.3**). „Tage nach Rechnungsdatum“ is cut **from 1.0**. [picture](look-261224-rest/07-auswahl-abgeschnitten.png) | Kontor, mostly 1.5 | shared `ui-kit/…/Layout.kt:110` (`ChoiceRow`); `RecurringScreens.kt:100, 206` | One change in `ChoiceRow`: fewer per line, or two lines, when a label does not fit |
| 12 | **Page titles cut in half** when they need two lines. [picture](look-261224-rest/12-titel-abgeschnitten.png) | Kontor: Wiederkehrend einrichten, Zahlungseingänge prüfen (1.5), Ausgaben zuordnen, Kunden übernehmen, Kostenloses Kontor (2.0); customer name in the history (1.5) | `RecurringScreens.kt:303`, `BankLinesUi.kt:23`, `OutgoingUi.kt:24`, `TabellenImportScreen.kt:30`, `AboScreens.kt:19` | These five use Material's title bar directly. The shared one limits the title size; use it |
| 13 | **Without an answer from Kontor** the notice takes all the room: no list, no „+“, no licence link, and the page does not scroll. [picture](look-261224-rest/10-einkauf-ohne-kontor.png) | Einkauf, 2.0 | `ui-kit/…/KontorNoticeCard.kt:90-93` | Limit the notice to half the height and let it scroll |

### C. Small

| # | Finding | Where, from |
|---|---|---|
| 14 | Long names are cut in closed choice fields and editor titles: customer, project, „Nordlicht II – Der Standard von Kontor“, „Komplette Rechnung auf weißem Papier“. The payment picker shows the invoice number, but cuts the customer. | Kontor, Zeiten, 1.0 |
| 15 | Values do not fit their field: PLZ, street and house number in Firmendaten, end time „16:00“, month „November“. | Kontor, 2.0 (house number label 1.3) |
| 16 | Words break in the middle: „Trocknungs/grad“ (1.5), „Zahlungserinner/ung“, „Seitenbrei/te“ (tablet too), „Forma/t“, „Mit Passwor/t“, „Nutzungsbeding/ungen“; long company names everywhere. Same cause as finding 11 of the first report. | Kontor |
| 17 | A three-line field label runs into the text above it („Bezeichnung (z. B. …)“). | Kontor, recurring invoice, 2.0 |
| 18 | The menu of an invoice is narrow on the tablet and breaks „Rechnungsdetails“. | Kontor, tablet, 2.0 |
| 19 | „Übungsdaten löschen …“ on pink: 4.25:1 instead of 4.5:1. | Kontor, light |
| 20 | The „!“ in every red warning is cut (finding 14 of the first report), already **from 1.3**. | all apps |

**Already known and still there** (findings 7, 8, 10–14 of the extra apps report; tasks for Einkauf are planned): cut postcode, „Ware/Material“,
„Alle“ and order numbers in Einkauf; times, names and the staff filter in Termine; tab „Kontoauszüge“ in Belege; column values in the Scanner list.

## If only three things are fixed

1. The shared dialog: text scrolls, two answers never overlap (findings 1, 6, most of 5).
2. `weight(1f)` in the the rows of findings 2 and 3: a few lines each.
3. A named switch row for Kontor (finding 7) and a background for the extra apps (finding 8).

## Looked at and not counted

- **Title bar on the tablet:** the tool reports overlapping words. The pictures show none; the bar measures its buttons once invisibly.
- **Round „+“ and „Speichern“ over a list or text:** seen while scrolling. I did not check for each page whether the last line can be scrolled clear.
- **Long texts** (licences, terms) larger than the screen: they scroll.
- **Dialogs without a darkened background:** an effect of the test pictures.
- Values such as e-mail or IBAN in one-line fields scroll inside the field.

## What was checked

| App | Screens and dialogs per setup | Setups | Pictures |
|---|---|---|---|
| Kontor | 126 (127 on the tablet) | 16 | 2021 |
| Einkauf | 24 | 16 | 384 |
| Termine | 15 | 16 | 240 |
| Scanner | 14 | 16 | 224 |
| Belege | 12 | 16 | 192 |
| Zeiten | 11 | 16 | 176 |

**Setups:** phone 360 × 740 dp, the long phone page and the tablet 1333 × 800 dp, each at 1.0×, 1.3×, 1.5× and 2× in light; dark at 1.0× on all
three and at 2× on the phone. The other dark sizes were left out: colours do not depend on the text size. The extra apps include the screens of the
earlier report again.

**Tests:** in the last run of each setup all walks finished without a failed test. Before that, three single steps failed with an error inside the
test tool (Zeiten and Belege on the tablet at 1.5×, Belege on the long page); they passed when repeated. Two steps are marked as not completed:
„Auftrag festschreiben“ at 2× because of finding 3, and „Neue Preistabelle“, where the dialog was open and measured, but the step reported an error.

**Not reached, so not checked:** system windows (date and file picker, share, camera and its preview), a real phone, TalkBack on a device
(only names in the element tree were measured), the other styles and the legible font, texts written into the PDF, „Fast fertig“, „Zahlung vor
heute fällig“, „Betrag aus Angebot“, „Auf 19 % ändern?“, „Feld zuweisen“, the dialogs for restoring a backup, and the limit dialogs of the free
version. The dialog for the columns of a bank file only on the tablet (on a narrow window it never settles in the test). „Beleg wählen“ was
measured, but its window is missing in the pictures. „No answer from Kontor“ was only checked on the start pages of Einkauf and Termine;
for Zeiten and Belege only „Kontor is missing“.

**Limits:** simulated screens (Robolectric), TEST data. Every finding in A and B was checked by eye in at least one picture, except 7
(element tree). In C, 15, 16 and 19 rest on the measurement alone, apart from single pictures. I did **not** look at every single hit.

**Run it again:** `LOOK_AUDIT=1 ./gradlew :app:testGeneralDebugUnitTest --rerun --tests 'de.chc.rechnung.look.Rest*'` (Kontor, about 25 minutes;
`LOOK_ONLY=c01,f01` visits only those screens; results in `build/look/rest_…`) and, per extra app,
`LOOK_AUDIT=1 ./gradlew :<module>:testDebugUnitTest --rerun --tests '*Look*Test'`. Without the variable these tests are skipped.
