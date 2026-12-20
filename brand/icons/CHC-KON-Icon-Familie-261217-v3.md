# Kontor – app icon family (as of 17.12.2026, preferred draft v3)

Status: Claas's current preference (draft v3, "CHC-KON-Icons-App-Familie-B-261217-v3.pdf"). Style: Nordlicht II. Website: Nordlicht II only for the time being.

## Construction (Variant B)
- Midnight tile #101A33, radius 123/512; two corner ticks (top left, bottom right) and a bottom bar in the app colour; white 24-grid line symbol (stroke 2.1).
- Android launcher version: content scaled to 74 % (safe zone); the bottom bar becomes a short line under the symbol.

## Apps and colours
| App | Symbol | Colour |
|---|---|---|
| Main app | € (current shipping app icon, Rechnungen) + bar | Coral #E85A4A |
| Belege & Ausgaben | receipt | Orange #F59A4A |
| Zeiten & Projekte | clock with flag | Purple #B6A7F2 |
| Scanner (OCR) | scan frame with text lines | Sky #6FB8F0 |
| Bank (parked) | bank building | Mustard #F2C94C |
| Fahrer-App (idea) | route with pin | Green #A8DC6A |
| Einkauf & Lager | shopping cart | Mustard #F2C94C (took over the colour of the parked Bank idea) |
| Termine | calendar sheet with check | Cherry #E7849E (Claas, 19.12.2026: chosen as the colour furthest from every existing one; mint was too close to Scanner Sky) |

- Rule for a new app colour (Claas, 19.12.2026): pick the one furthest from every colour already used, judged side by side on a home screen.
- Kontor "k" icon with four-colour corners = brand icon only (website, lockup), not on the phone.

## Main app area icons (draft v1, same construction without bar)
Rechnungen (coral), Kunden (green), Angebote (pink), Aufträge & Lieferungen (sky), Offene Posten (orange, bell), Export & Backup (mustard), Umstieg + Erste Schritte (purple = Start), Branchenpakete + Styles (mint = Anpassen). Function icons: E-Rechnung, Wiederkehrend, Mehr tab.

## Open
- Status wording on the website (proposal: In Testversion / In Entwicklung / Geplant / Später / Idee).
- A09 Desktop-Begleiter: drop or show as idea.
- Source: /home/claude/icons2/build.py (session-local).

## Android launcher rule for every app of the family (Claas, 18.12.2026)
Reference build: main app icon (`app/src/main/res/drawable/ic_launcher_background.xml` + `ic_launcher_foreground.xml`,
preview `CHC-KON-App-Icon-Vorschau-261218-v3.png`). Every module app's launcher icon is built the same way:
- **Background layer:** midnight #101A33, the **whole lower part in the app colour** – a full-width band from 12.3 % of
  the visible 72 dp above the bottom (y 81.1 dp) down to the edge of the 108 dp layer. No thin line.
- **Foreground layer:** the two corner ticks (app colour) and the white 24-grid line symbol (stroke 2.1), sized and placed
  as in the family mock-up: 58 % of the visible tile, centre at 49 % (main app group: scale 0.1369, translate 18.95/18.25
  on the 512 construction grid). All content inside the 33 dp safe circle.
- **Monochrome (themed icon):** foreground only, no band.
- Round masks show the band as a cap at the bottom – accepted.


Rendered set from the launcher icons in code (20.12.2026): `brand/icons/CHC-KON-App-Icons-261220-v1/` (SVG per app) and `brand/icons/CHC-KON-App-Icons-Familie-261220-v1.png` (overview).
