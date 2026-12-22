# Review of the five extra apps against ui-rules.md (C-3, 22.12.2026)

All five apps were reviewed (Belege, Scanner, Zeiten, Einkauf, Termine), from code and from the phone screenshots the
module tests produce. Small fixes are committed on `claude/busy-darwin-pqa8nf`; the list below is what was not changed.
Not checked: a real device, TalkBack, tablet screenshots.

## Fixed (German texts are „Entwurf – M prüft“)

| App | Commit | What a user notices |
|---|---|---|
| Scanner | `95b9922` | Error messages now also show on the start and pages screens (before: only on the camera screen). „Datei(en)“ and the technical error text are gone. Deleting a scan uses the loud warning with „Scan löschen“. |
| Belege | `1aad585` | „Daten an Kontor zurückgeben“: „1 Beleg“ and „1 Kontoauszug“, plain error message. |
| Zeiten | `f93365f` | Same card: „1 Projekt“, „1 Zeiteintrag“. |
| Einkauf | `f11e7f0` | „1 Bezugsquelle“, „1 Tag“, „1 Position“. „Bezugsquelle entfernen“ with loud warning. „Bestellung stornieren“ on the dialog button. |
| Termine | `da458f3`, `e849f67` | Dialog buttons name the action („Als geliefert markieren“, „Datum übernehmen“, „Nicht übernehmen“, „Jetzt nicht“, „Kunde entfernen“). „Titel *“ marked as required. |

## Open, most important first

| # | App, screen | Where | What a user notices | Proposed fix |
|---|---|---|---|---|
| 1 | Termine, start without Kontor | `termine/.../MainActivity.kt:134`, `ui/WeekScreen.kt:118`, `:141` | The card says „Bitte installieren Sie Kontor“, below it „Kontor hat gerade nicht geantwortet“, and „Neuer Termin“ is still offered although nothing can be saved in Kontor (screenshot TE_09). | When Kontor is missing: hide the button, the filters and the second message, as Belege and Zeiten do. |
| 2 | Scanner, pages | `scanner/.../ui/Screens.kt:202`, `ScanModel.kt:170` | One tap on the bin deletes the page photo at once, without question or „Rückgängig“ (rule 7). The icons sit close together. | Show „Seite entfernt – Rückgängig“ and delete the file only afterwards. |
| 3 | Einkauf, Lager | `einkauf/.../ui/LagerScreens.kt:111`, `:170` | „Unter dem Mindestbestand“ is printed in green, which reads as „all fine“. | Use a warning colour. Which one is a brand decision (M). |
| 4 | Zeiten, delete project (shared screen, `:app`) | `app/.../zeiten/ui/ZeitenScreens.kt:383` | „alle 1 erfassten Zeiten“ (and „alle 0 …“). | Own wording for none and one. |
| 5 | Belege, receipt form (shared screen, `:app`) | `app/.../belege/ui/BelegeScreens.kt:547` | The button under „kein lesbarer Text“ is „OK“ (rule 6). | „Selbst eintragen“. |
| 6 | Einkauf, start on a phone | `einkauf/.../MainActivity.kt` (row of five chips) | „Lager“ is off screen; only a cut-off chip hints that the row scrolls. | Two rows, or shorter spacing. Preference question. |
| 7 | Zeiten, start on a phone (`:app`) | `app/.../zeiten/ui/ZeitenScreens.kt:146` | „Zeiten & Projekte“ wraps into two lines next to „Neues Projekt“. | Smaller title, or move „Neues Projekt“ into the list. |

## Test note

`zeiten` `AllOrNothingTest.crewEntryIsOneStepAndARefusalIsCalm` failed once in a full module run (scroll target not
found) and passed alone, with and without the change. It is already listed in `tools/known-flaky.txt`.

## M's decisions (22.12.2026)

German texts in the „Fixed“ table: approved. Open items 1–7 all go to C as task C-4: 1 as proposed; 2 with „Rückgängig“;
3 the colour Kontor uses for „überfällig“, no new colour; 4 „Dieses Projekt hat keine erfassten Zeiten.“ / „die eine
erfasste Zeit“; 5 „Selbst eintragen“; 6 chips wrap into two rows; 7 „Neues Projekt“ below the title on narrow screens.
