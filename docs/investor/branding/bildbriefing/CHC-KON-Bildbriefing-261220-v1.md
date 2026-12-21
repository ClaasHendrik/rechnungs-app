# Image brief: comics, key images, deck images – CHC-KON-Bildbriefing-261220-v1

Written by P, 20.12.2026. For Claas's image generation. Everything you need is in this file: style rules, characters,
prompts per image, sizes, file names and checklists. Reference images (same folder): `ref-bestehende-comics.jpg`
(all 12 website comics), `ref-stil-ein-tag.jpg`, `ref-stil-zwei-mandanten.jpg` – **upload one of them with every
prompt as a style reference** if your tool allows it.

**How to use it:**
1. Generate the **character sheets** (§3) first and keep the best result as the reference for everything else.
2. For each comic, choose **Variant A** (complete image incl. texts) or **Variant B** (art only, no text – P adds the
   titles, tabs, captions and screen texts afterwards). **Recommended: B.** Image tools still garble text (example:
   comic 08 shows „Reculamtung import“ instead of a real word), and B guarantees correct German and correct app content.
3. Save with the file names in §8 and put the files in the repo folder or send them; P places them (website, decks).

---

## 1. Priorities

| Prio | Item | For | Count |
|---|---|---|---|
| 1 | Character sheets | consistency of everything else | 3 |
| 1 | New comics 13–16 (module family, free start, old invoices, trade packages) | website, investor/Jens decks | 4 |
| 2 | New comics 17–19 (Zeiten, Belege/Scanner, Einkauf & Lager) | module page | 3 |
| 2 | Key images H1–H6 (website page heroes) | website | 6 |
| 3 | Deck images D1–D5 | investor documents | 5 |
| 3 | Before/after pairs V1–V3 | website, decks | 3 pairs |
| later | Comic 20 (Termine) – only once the app is further along | module page | 1 |
| fix | Existing comics: text errors (§7) | website | 3 |

---

## 2. Style rules (match the 12 existing comics)

**Drawing style (paste into every prompt):**
> Hand-drawn digital comic illustration, clean confident ink outlines, soft cel shading, warm natural light, muted
> realistic colours, friendly adult characters with expressive but not exaggerated faces, everyday German small-business
> settings (workshop, van, building site, kitchen table, small office), modern European look, no anime, no 3D render,
> no photorealism. Consistent characters across panels.

**Layout of a comic strip (website standard):**

- Canvas **2400 × 1028 px** (ratio 2.33 : 1); web export 1200 × 514. Background solid **midnight navy #101A33**.
- Top left: small kicker in light grey capitals („KONTOR · THEMA“), below it the **headline** in a bold, rounded,
  uppercase display font, off-white, German quotation marks „…“.
- **3 or 4 panels** in a row, each a slightly tilted-looking card with an offset dark shadow, cream paper frame.
- Each panel: a **label tab** top left, mustard yellow **#F2C94C** with dark navy uppercase text (time, place or step).
- Below each picture: **caption box**, cream **#F5F1E6**, dark navy text, one short German sentence („Sie“ form or neutral).
- Screens in panels show **simple, clean UI** (white cards, one green check or a coral button #E85A4A) – no real logos.

**Colour anchors (Nordlicht II):** midnight #101A33 · coral #E85A4A (Kontor, buttons) · mustard #F2C94C (tabs) ·
cream #F5F1E6 · app colours: Belege orange #F59A4A, Scanner sky #6FB8F0, Zeiten lavender #B6A7F2, Einkauf & Lager
mustard #F2C94C, Termine cherry #E7849E.

**Negative prompt / avoid (paste where supported):**
> no real brand logos, no readable fake text, no gibberish letters, no watermark, no signature, no extra fingers, no
> distorted hands, no cloud icons on devices, no server racks, no stock-photo smiles, no anime, no 3D, no photorealism

---

## 3. Characters (recurring cast)

The existing comics already use these people – keep them.

| Code | Name (internal) | Look | Role |
|---|---|---|---|
| **C1** | **Jonas** | man, about 38, short dark-brown hair, light stubble, blue work shirt with rolled sleeves, dark work trousers | owner of a small trade business (painter / carpenter) – main character |
| **C2** | **Lena** | woman, about 32, brown hair in a ponytail, blue work jacket, sometimes yellow hard hat | tradeswoman / owner, on site and in the shop |
| **C3** | **Frau Berger** | woman, about 48, glasses, dark-blonde hair in a bun, grey blazer | tax adviser |
| side | customer couple, auditor (older man, grey hair, glasses, suit), partner at the PC (woman, dark shoulder-length hair) | – | as in comics 03, 04, 09 |

**Prompt – character sheet C1 (repeat for C2, C3 with their row from the table):**
> Character reference sheet, [STYLE RULES]. Jonas, a 38-year-old German tradesman, short dark-brown hair, light stubble,
> blue work shirt with rolled-up sleeves, dark work trousers, sturdy shoes. Front view, three-quarter view, side view,
> plus four facial expressions (focused, relieved, sceptical, laughing). Holding a smartphone in one pose and a tablet
> in another. Plain light-grey background, no text.

Format: 2048 × 1152 px. File: `CHC-KON-Figur-C1-Jonas-261220-v1.png`.

---

## 4. New comics

Each comic: **title**, panels with **tab / scene / caption**, then **Prompt A** (complete) or **Prompt B** (art only).
Prompt B is built from the scenes: *„[STYLE RULES]. Comic strip, N panels in a row on a midnight navy #101A33
background, cream panel frames with offset shadows, empty mustard tabs top left and empty cream caption boxes below
each panel (no text anywhere). Panel 1: … Panel 2: …“* – blank device screens are fine, P fills them in.

### 13 – Module family: „Eine App für jede Aufgabe“ (kicker: KONTOR · MODULE) – Prio 1

| # | Tab | Scene | Caption |
|---|---|---|---|
| 1 | STARTBILDSCHIRM | Close-up of Jonas's phone home screen: the Kontor app icon (`icon-kontor.png`) in the centre, several **blank coloured tiles** around it (orange, sky, lavender, mustard) – no symbols, no text | Kontor in der Mitte – dazu nur, was Ihr Betrieb braucht. |
| 2 | IM TRANSPORTER | Jonas in the van photographs a crumpled receipt with the phone; the receipt is on the dashboard | Beleg fotografiert – landet gleich bei Kontor. |
| 3 | AUF DER BAUSTELLE | Lena on a building site taps a big start button on her phone, a stopwatch-like screen (lavender accent) | Stunden erfasst, ohne Zettel. |
| 4 | ABENDS | Jonas at the kitchen table, tablet shows an invoice draft with a coral button, cup of tea, relaxed | Alles an einem Ort – auf dem eigenen Gerät. |

**Prompt A:** [STYLE RULES] + layout as §2 + headline text „KONTOR · MODULE“ and „EINE APP FÜR JEDE AUFGABE“, tabs and
captions exactly as in the table. *(Check every word after generating.)*
Note: P places the real app icons on the home screen in panel 1 afterwards.

### 14 – Free start: „Erst ausprobieren“ (kicker: KONTOR · PREIS) – Prio 1

| # | Tab | Scene | Caption |
|---|---|---|---|
| 1 | VORHER | Jonas at a laptop, sceptical, a sign-up form with many fields and a credit-card field (no brand) | „Konto anlegen, Karte hinterlegen – nur zum Testen?“ |
| 2 | MIT KONTOR | Jonas installs an app on the phone, the screen shows a single big coral „Los geht's“ button, no form | Installieren und loslegen – ohne Konto. |
| 3 | DIE ERSTEN KUNDEN | Jonas writes the first invoices on the tablet at the workbench, three small customer cards visible | Die ersten Kunden und Rechnungen: kostenlos, mit allen Funktionen. |
| 4 | PASST? | Jonas nods, thumbs up, tablet under the arm, evening light in the workshop | Passt es? Dann geht es zu einem fairen Monatspreis weiter. |

No price figures in the image (the website says „Preise zum Start“).

### 15 – Old invoices come along: „Das ganze Jahr vom ersten Tag an“ (kicker: KONTOR · UMSTIEG) – Prio 1

| # | Tab | Scene | Caption |
|---|---|---|---|
| 1 | DER STAPEL | Lena at the kitchen table, a stack of paper invoices and a laptop with a spreadsheet (grid only, no numbers) | Rechnungen aus Word, Excel und vom Block. |
| 2 | AUFNEHMEN | Lena photographs an old paper invoice with the phone; the screen shows fields for amount and „bezahlt?“ toggle | Betrag, Zahlungsstand, Foto – fertig. |
| 3 | ÜBERSICHT | Tablet shows a clean list with a few green checks and one open amount highlighted in coral | Offene Beträge auf einen Blick – auch die alten. |
| 4 | DIE KANZLEI | Frau Berger at her desk smiles at a monitor showing a complete year overview | Das Jahr ist vollständig – auch für die Steuerberatung. |

### 16 – Trade packages: „Passt zum Beruf“ (kicker: KONTOR · BRANCHENPAKETE) – Prio 1
Four panels, four trades, same layout: person + tablet/phone with a **blank** screen (P inserts real package content).

| # | Tab | Scene | Caption |
|---|---|---|---|
| 1 | MALERBETRIEB | Jonas in white painter's overalls, paint roller, tablet | Quadratmeter statt Stückzahl. |
| 2 | ELEKTRO | Lena in front of an open fuse box, phone in hand | Stunden und Material in einer Rechnung. |
| 3 | REINIGUNG | a woman (about 40, short grey hair, cleaning-company polo shirt) in an office corridor with a cleaning trolley, phone | Wiederkehrende Einsätze, wiederkehrende Rechnungen. |
| 4 | BRENNHOLZ | a man (about 55, beard, checked flannel shirt) next to a pile of split firewood, tablet | Raummeter, Holzart, Lieferung – schon eingestellt. |

The firewood figure must **not** resemble the real pilot (no name, no likeness).

### 17 – Zeiten & Projekte: „Stunden, die nicht verloren gehen“ (kicker: KONTOR · ZEITEN) – Prio 2

| # | Tab | Scene | Caption |
|---|---|---|---|
| 1 | 07:30 · START | Lena arrives at a renovation site, taps start on the phone (lavender accent) | Projekt wählen, Zeit läuft. |
| 2 | 12:00 · PAUSE | Lena on a bucket with a sandwich, phone shows a pause symbol | Pause gehört dazu – und wird mit erfasst. |
| 3 | FREITAG | Jonas at the desk, tablet shows a weekly list of hours per project | Alle Stunden je Projekt und Person. |
| 4 | RECHNUNG | Tablet shows an invoice draft built from the hours, Jonas taps the coral button | Offene Stunden werden zum Rechnungsentwurf. |

### 18 – Belege & Scanner: „Der Beleg im Fußraum“ (kicker: KONTOR · BELEGE) – Prio 2

| # | Tab | Scene | Caption |
|---|---|---|---|
| 1 | IM TRANSPORTER | crumpled receipts in the footwell of a van, Jonas reaches for one | Kennen Sie das? |
| 2 | FOTO | Jonas photographs the receipt, the phone shows a frame around the receipt (sky-blue corners) | Foto machen – auch mehrseitig. |
| 3 | VORSCHLAG | Phone shows fields (supplier, date, amount, VAT) with a small „Vorschlag – bitte prüfen“ chip | Kontor schlägt die Angaben vor. Sie prüfen und bestätigen. |
| 4 | MONATSENDE | Lena hands a phone to nobody – instead, an envelope icon flies to a small office (Frau Berger) | Belege sind beim Export dabei – kein Schuhkarton. |

Honesty rule: the app **suggests**, the user **confirms** – no „automatisch erkannt“ in captions.

### 19 – Einkauf & Lager: „Bestellt, geliefert, abgehakt“ (kicker: KONTOR · EINKAUF) – Prio 2

| # | Tab | Scene | Caption |
|---|---|---|---|
| 1 | BESTELLUNG | Jonas orders material on the tablet in the workshop, shelves in the background | Bestellung beim Lieferanten – in Kontor notiert. |
| 2 | LIEFERUNG | a delivery van at the workshop door, boxes, Jonas checks a delivery note | Ware da? Kurz abgleichen. |
| 3 | RECHNUNG KOMMT | phone shows an incoming supplier invoice and a suggested matching order, coral „Zuordnen“ button | Kontor schlägt die passende Bestellung vor – Sie bestätigen. |
| 4 | LAGER | shelf with labelled boxes (labels blank), tablet shows stock numbers going up | Bestand stimmt, ohne Strichliste. |

### 20 – Termine (later, once the app is further along) – no prompt yet
Idea: weekly plan on the tablet → employee sees today's jobs → „Erledigt“ → invoice draft in Kontor.

---

## 5. Key images (single illustrations, no text)

All: [STYLE RULES], **no text in the image**, **free space on the left third** for the headline (website), 16 : 9,
**2560 × 1440 px**. File: `CHC-KON-Bild-H<n>-<Thema>-261220-v1.png`.

| Code | Page | Prompt (scene) |
|---|---|---|
| **H1** | Startseite | Golden-hour scene, Jonas leaning against an open van at a residential building site, checking a smartphone with a calm, satisfied face; tools in the van; space on the left |
| **H2** | Module | Workbench seen from above, a phone and a tablet lie next to each other; above the phone float six **blank** rounded app tiles in coral, orange, sky blue, lavender, mustard and cherry pink; wood texture, morning light |
| **H3** | Steuerberatung | Frau Berger at a tidy desk, one monitor with a clean table, a single neat folder; in the softly blurred background a shelf with old overflowing paper boxes |
| **H4** | Einfach & mobil | Lena in a basement with bare walls and a single lamp, working on a tablet, a „no signal“ feel (phone on the crate with zero bars, no text); she is relaxed |
| **H5** | Ihre Daten | Small home office in the evening, a tablet on the desk, a USB stick next to it, a small padlock-shaped desk object; warm lamp light, nothing cloud-like |
| **H6** | E-Rechnung | Jonas at the kitchen table holding an official-looking envelope (no logo), the tablet beside it shows a clean invoice card with a green check |

---

## 6. Deck images and before/after pairs

**Deck images** (investor and Jens decks, 16 : 9, 2560 × 1440 px, no text, calm, can be darker for title slides):

| Code | Use | Scene |
|---|---|---|
| **D1** | title slide | night scene, a van parked in front of a small workshop with warm light in the window, phone glowing on the dashboard; lots of dark navy sky (#101A33) for the title |
| **D2** | „Warum jetzt“ | split scene: left a desk buried in paper and envelopes, right the same desk tidy with a tablet; same camera angle |
| **D3** | market slide | four tradespeople (painter, electrician, cleaner, firewood) side by side in a row, each with a phone, neutral background – „our target group“ |
| **D4** | tax advisers | Frau Berger and Jonas at her desk looking at the same tablet, both relaxed, professional, no handshake |
| **D5** | section divider | close-up of hands holding a phone with a coral app tile, workshop background blurred |

**Before/after pairs** (two images each, same angle, 4 : 3, 1600 × 1200 px, no text):

| Code | Before | After |
|---|---|---|
| **V1** | shoebox overflowing with receipts on a kitchen table | the same table, empty box, phone showing a green check |
| **V2** | invoice typed in a word processor on an old laptop, printer with a paper jam | invoice on a phone, sent from the van |
| **V3** | thick software manual and a hotline phone on hold | phone with three big buttons, person on the sofa |

---

## 7. Fixes to the existing 12 comics

| Comic | Problem | Fix |
|---|---|---|
| 08 „Zwei Mandanten“, panel 3 | garbled screen text „Reculamtung import“ | regenerate panel or P overlays correct text („Import“) |
| 08 panel 3, 11 panel 3 | „Texterkennung (OCR) abgeschlossen“ – text recognition is the Scanner module (in test) | keep only if the Scanner is part of the story; else „Import erfolgreich, Daten lückenlos geprüft“ |
| 11 panel 1, 12 panel 1 | „DATEV-Format“ shown as finished | per website change list (K4): DATEV format is a preview until a tax firm confirms a test import – caption later, or remove „DATEV“ from the image |

(Content fixes are decided with the website change list `CHC-KON-Website-Aenderungsliste-261220-v1`.)

---

## 8. Formats and file names

| Type | Size (px) | Ratio | File name |
|---|---|---|---|
| comic strip | 2400 × 1028 (web 1200 × 514) | 2.33 : 1 | `CHC-KON-Comic-<Nr>-<thema>-261220-v1.png` e.g. `CHC-KON-Comic-13-module-261220-v1.png` |
| comic art only (Variant B) | same | same | `…-art-261220-v1.png` |
| character sheet | 2048 × 1152 | 16 : 9 | `CHC-KON-Figur-<Code>-<Name>-261220-v1.png` |
| key image | 2560 × 1440 | 16 : 9 | `CHC-KON-Bild-<Code>-<thema>-261220-v1.png` |
| before/after | 1600 × 1200 each | 4 : 3 | `CHC-KON-Bild-<Code>-vorher-…` / `…-nachher-…` |

PNG, sRGB, no transparency. P converts to WebP (1200/2400) for the website.

---

## 9. Checklists before an image is used

**Licence (your licence rule, 10.12.):**

- [ ] The tool's terms allow **commercial use**; no royalties, no claims on the result.
- [ ] Tool name, date and prompt recorded (P keeps a list next to the open-source licences).
- [ ] No recognisable real person, no real brand, logo or product design.

**Content / honesty („underpromise“):**

- [ ] No price figures, no „zertifiziert“, no DATEV logo, no real authority logos.
- [ ] Scanner/Belege: „schlägt vor – Sie bestätigen“, never „automatisch“.
- [ ] No cloud symbols on devices, no servers (data stays on the device).
- [ ] The pilot business is not shown or recognisable.
- [ ] Module apps that are still in test are not shown as „available in the store“.

**Quality:**

- [ ] Hands, fingers, faces correct; characters match the character sheets.
- [ ] No garbled text anywhere (or Variant B used).
- [ ] Mustard tabs, cream captions, navy background as in the reference.
