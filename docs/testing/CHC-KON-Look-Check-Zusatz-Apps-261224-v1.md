# Look and accessibility check, the five other apps (first result)

24.12.2026. Belege, Scanner, Zeiten, Einkauf, Termine. Measuring, pictures and report only; **no app code was
changed**. Measured on branch `claude/sharp-volta-zyjcz5` (lead branch plus the Kontor fixes 4–6, not merged yet).
Companion to `CHC-KON-Look-Check-261223-v1.md` (Kontor).

**Update 24.12., early morning: findings 1–6 are fixed on this branch, not merged.** Claas sees the
[before/after pictures](look-261224/CHC-KON-Look-Zusatz-Apps-VorherNachher-261224-v1.png) first. The summary and
tables below describe the state **before**; see „Fixes“.

## Summary

- At **normal text size** there is one real defect: in the Einkauf order form the unit „Festmeter“ reads
  „:tmeter“. Also, one repetition choice in Termine („jeden Monat“) sits completely off the phone screen.
- From **1.5×**, Scanner buttons lose their last word, „Datei wählen“ (Belege) falls apart into single letters,
  and several field values are cut.
- At **2×**, the two answers in the Termine delivery dialog run into each other.
- **Screen readers:** the main „+“ button in Belege, Zeiten, Einkauf and Termine has no name.
- Contrast and touch size: nothing flagged.
- Kontor shows the **same Belege and Zeiten screens** (shared code), so their findings are likely there too;
  not measured inside Kontor.
- Three fixes would likely clear a large part: a name on each „+“ button, minimum instead of fixed button
  heights in Scanner, and the Kontor helpers for rows and field pairs (`FieldPair`, `FitText`) in these apps.

## Findings, ranked

Size = the device's text size setting. Phone 360 dp wide, tablet 1333 × 800 dp landscape.

### A. Can mislead, block a task or lead to a wrong action

| # | Finding | Screen, size | Code | Suggested fix |
|---|---|---|---|---|
| 1 | **Fixed.** Unit „Festmeter“ shows as „:tmeter“; from 1.5× the item name is cut too. „Festmeter“ is the firewood dealer's everyday unit. [picture](look-261224/04-einkauf-einheit-100.png) | Einkauf, new order, phone, **from 1.0** | `einkauf/…/OrderScreens.kt:251-252` | Price on its own line, or a wider unit field that grows with the text |
| 2 | **Fixed.** Buttons lose their last word: „Foto oder PDF“ (auswählen), „Text lesen und PDF“ (erstellen). [picture](look-261224/02-scanner-knoepfe-150-200.png) | Scanner start and pages, from 1.5× | `scanner/…/Screens.kt:126`, `:234` | `heightIn(min = …)` instead of a fixed height |
| 3 | **Fixed.** Delivery dialog: „Als geliefert markieren“ and „Nein, nur erledigt“ sit staggered and their text boxes overlap by a quarter. A wrong tap changes the order. [picture](look-261224/03-termine-dialog-200.png) | Termine, appointment done, 2× | `termine/…/TerminScreen.kt:135-136` | The two answers below each other with space |
| 4 | **Fixed.** The main „+“ button says nothing to a screen reader. The library (material3 1.3.0) drops the button text for screen readers, so the icon must carry the name; here it has none. | All sizes. Belege, Zeiten, Einkauf (suppliers, items, orders, stock), Termine | 7 calls: `BelegeScreens.kt:93`, `ZeitenScreens.kt:154`, `ArticleScreens.kt:90`, `OrderScreens.kt:99`, `SupplierScreens.kt:69`, `LagerScreens.kt:100`, `WeekScreen.kt:141` | Give each icon the button's text as `contentDescription` |

### B. Information cut off or out of sight

| # | Finding | Screen, size | Code | Suggested fix |
|---|---|---|---|---|
| 5 | **Fixed.** „Datei wählen“ is squeezed: „Da/tei/w/äh/le/n“ at 1.5×, one letter per line at 2×. Still tappable. [picture](look-261224/01-belege-datei-150-200.png) | Belege receipt and statement forms, phone, from 1.5× | `app/…/belege/ui/BelegeScreens.kt:188` | The two buttons below each other when narrow |
| 6 | **Fixed** (repetition only). Repetition „jeden Monat“ is completely off screen, „alle 2 Wochen“ partly; reachable by swiping sideways. The same happens with the staff filter in the week view. | Termine new appointment, phone, **from 1.0** | `termine/…/TerminForm.kt:150` | Wrap onto a second line, like the „Art“ choices above |
| 7 | Values cut inside fields: postcode (supplier, 1.5×; Scanner, tablet 2×), price on the order, date and month (2×). [picture](look-261224/07-einkauf-plz-150-wahl-200.png) | Einkauf, Belege statement, Scanner, from 1.5× | `SupplierScreens.kt:152`, `BelegeScreens.kt:532`, `scanner/…/FieldsScreen.kt:184` | As Kontor findings 4–6: fields side by side only while they fit |
| 8 | Choice buttons „Ware/Material“ and „Betriebsausgabe“ are cut. (right half of picture 7) | Einkauf, split an invoice, phone, 2× | `einkauf/…/InvoiceScreens.kt:238` | One choice per line when narrow |
| 9 | Names and titles end in „…“: appointment titles (staff view already at 1.0), supplier names (receipt list), project and customer names (Zeiten, from 1.0), column values in the Scanner list. [picture](look-261224/08-belege-name-200.png), [picture](look-261224/09-scanner-liste-150.png) | Lists in Termine, Belege, Zeiten, Scanner | — | Allow a second or third line where the name is the main information |

### C. Hard to read

| # | Finding | Screen, size | Code | Suggested fix |
|---|---|---|---|---|
| 10 | Words and numbers break in the middle: filter „Alle“ as „A/ll/e“, order number „B-20/26-0/01“, labels „Zahlungsziel“, „Lieferzeit“, „Artikelnummer“, „Menge“, „Einheit“. [picture](look-261224/06-einkauf-nummer-200.png) | Einkauf, from 1.5× | several | Rows that wrap instead of squeezing; `FitText` with wrapping |
| 11 | Times break: „08:00–1/0:00“, „ganztägi/g“ (fixed column width). [picture](look-261224/05-termine-zeiten-tablet-200.png) | Termine week, tablet 2× (staff view from 1.5×), phone 2× | `termine/…/WeekScreen.kt:165` | Column width grows with the text size |
| 12 | Tab „Kontoauszü/ge (1)“; labels „Paus/e Min.“, „Stundensa/tz netto“. | Belege 2×, Zeiten new entry 2× | `BelegeScreens.kt:103`, `ZeitenScreens.kt:746` | Shorter label or one field per line |

### D. Small or taste

| # | Finding | Screen, size |
|---|---|---|
| 13 | „Kontoauszug hinzufügen“ runs 16 dp off the left edge; the text stays readable. [picture](look-261224/10-belege-auszug-knopf-200.png) | Belege statements, 2× |
| 14 | The two halves of „Rechnung / Beleg – Liste“ get different heights. | Scanner pages, from 1.5× |

## Fixes (24.12.)

One commit per finding, each with a test that failed before and passes now (16 tests in all).

| Finding | What changed |
|---|---|
| 1 | Quantity and unit share a row, the price has its own line, long item names wrap |
| 2 | The three big Scanner buttons have a minimum height instead of a fixed one |
| 3 | From about 1.3× the two answers of both „done“ questions stand below each other. Cause: Material's dialog places them over each other when „yes“ needs two lines and „no“ one |
| 4 | Each „+“ button carries its text as its name. Correction: an earlier version also named the Kontor template editor; its button type keeps the text and needed nothing |
| 5 | „Datei wählen“ moves below „Foto aufnehmen“ when both no longer fit |
| 6 | The repetition choices wrap onto a second line |

- **Normal size:** compared pixel by pixel, only the screens of findings 1 and 6 differ (phone and tablet).
- **Tests:** five apps and the Kontor tests touching these screens pass after merging the lead branch (build 771).
- **Merge repair:** the lead's new price test did not compile with Kontor fixes 4–6; `PriceCell`'s size is now optional.
- **Still open:** findings 7–14, and the staff filter in the Termine week view, which still scrolls sideways. That one
  is a matter of taste: with many staff, wrapping would push the week down.
- **Not checked:** real phones, TalkBack on a device, dark mode and the other styles.

## Dialogs with two answers, all apps and Kontor (check only, nothing fixed)

**Cause:** Material's dialog puts two answers on two lines when they do not fit side by side, and then places them
wrongly if their heights differ. When „yes“ needs two lines and „no“ one, they overlap by 18–25 dp and **a tap in the
overlap goes to „no“** (tapped in the test).

**Measured:** all 39 dialogs with two answers, rebuilt from their labels on a 360 dp phone at 1.0, 1.5 and 2.0. The
Termine delivery question before its fix is the control and shows the overlap. At 1.0: none.

| Code | Where | „yes“ / „no“ | From | Can the wrong tap change data? |
|---|---|---|---|---|
| `app/…/ausgang/OutgoingUi.kt:203` * | Kontor, payment smaller than the open amount | Rechnung ist bezahlt / Rest ist noch offen | 2.0 | **Yes.** „no“ also books the payment, with the rest left open |
| `app/…/screens/OrderEditorScreen.kt:417` | Kontor, order: confirm and lock | Festschreiben und „Geliefert“ / Abbrechen | **1.5** | No, it only closes |
| `app/…/screens/NumberFormatScreen.kt:141` | Kontor, change the number format | Verstanden – Format ändern / Abbrechen | **1.5** | No |
| `app/…/screens/InvoiceEditorScreen.kt:957` | Kontor, save a line as an item | In Katalog speichern (Trotzdem speichern) / Abbrechen | 2.0 | No |
| `einkauf/…/OrderScreens.kt:404` * | Einkauf, cancel an order | Bestellung stornieren / Nicht stornieren | 2.0 | No, the safe answer wins |
| `termine/…/TerminScreen.kt` | Termine, appointment done | Als geliefert markieren / Nein, nur erledigt | 2.0 | Yes; **fixed on this branch** |

\* calls Material's dialog directly, not the shared one.

**Proposal, one fix instead of many:** let the shared dialog (`ui-kit/…/AppAlertDialog.kt`) lay out the two answers
itself: side by side while they fit (as today), otherwise „yes“ above „no“, each at its real height with 8 dp between.
34 of the 39 dialogs already use it; the other 5 (`CrashReport.kt:94`, `OutgoingUi.kt:203`, `BankLinesUi.kt:151`,
`BackupWizardScreen.kt:288`, `OrderScreens.kt:404`) would switch to it. The Termine special case could then go, and
the measurement (`termine/src/test/…/look/DialogAnswersMeasure.kt`) becomes the test.

**Limits:** label pairs, not the real screens; phone only; where a slot holds two buttons, only the first was measured;
`LoudConfirmDialog` (one control case) lays out its own buttons and showed no overlap.

## Looked at and not counted

- Floating „+“ buttons over list rows: the lists leave room to scroll the row clear.
- „Termine“ over „Kontor“ (tablet 1.5×): a false alarm of the tool, the picture shows them apart.
- Long values in one-line Scanner fields (IBAN, name, e-mail) scroll inside the field, which is standard Android.
- A 22-character IBAN in one line of text breaks inside the number; it has no space to break at.

## What was checked

39 screens in 9 setups (phone, tablet, long phone page; each at 1.0, 1.5, 2.0) = **351 pictures**, standard style,
light, TEST data only. All steps reached their screen. Einkauf 13, Termine 7, Scanner 7, Belege 7, Zeiten 5 screens.
The tool reported 150 different hits; I checked the ones behind the findings above against the pictures, **not
every single hit**.

**Not checked:** dark mode, the other styles, the legible font, real phones or TalkBack on a device, camera
screens, licence screens, export screens, empty and error states, most dialogs (only the delivery dialog), and any
screen not in the list above.

**Run it again:** the walks are tests in `<module>/src/test/java/de/chc/<module>/look/`; they are skipped unless
`LOOK_AUDIT=1` is set (`LOOK_AUDIT=1 ./gradlew :<module>:testDebugUnitTest --rerun --tests 'de.chc.<module>.look.*'`).
Pictures and lists land in `<module>/build/look/`. The measuring tool is copied into each of the five modules;
moving it to one shared place is open.
