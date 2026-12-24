# Look and accessibility check, Kontor daily screens (first result)

23.12.2026, measured on the lead branch at 601ef8e (build 770 line). Status: **first result, not final**.
Update 24.12.2026: **findings 1–6 are fixed** (1–3 in a036772, merged into the lead branch; 4–6 in e067d5a, not merged yet; Claas's go).
The descriptions below show the state before. See "Fixes so far".

## Summary

- At normal text size the daily screens are mostly fine.
- From **1.5× text size**, several screens hide controls or show values wrongly. At 2× one warning dialog loses
  its "Abbrechen" button.
- Screen readers cannot tell the price fields and several switches apart.
- Contrast passes apart from two small places. No touch area under 48 dp was measured.
- Four fixes would likely clear most of it: the warning dialog's layout, auto-fit button text that may wrap,
  rows that wrap instead of squeezing, and field heights and widths that grow with the text size.

## Findings, ranked

### A. Can block a task or lead to a wrong action

| # | Finding | Screen, size | Code | Rule | Suggested fix |
|---|---|---|---|---|---|
| 1 | **Fixed.** "Abbrechen" is squashed to a thin line; only the destructive button can be read, and its label is cut. Back gesture still cancels. [picture](look-261223/01-storno-abbrechen-200.png) | Warning "Rechnung stornieren?", 2× | `ui-kit/.../components/LoudConfirm.kt:74-87` | ui-rules 7, 14; WCAG 1.4.4 | Give the scrolling text `Modifier.weight(1f, fill = false)` so the buttons are measured first. The dialog is used in 24 places. |
| 2 | **Fixed.** "+ Frei" (free line) shrinks to a tiny "+" at 1.5× and vanishes at 2×. [picture](look-261223/02-frei-150.png) | Invoice draft, order, offer, 1.5× and 2× | `InvoiceEditorScreen.kt:509-521`, `OfferEditorScreen.kt:250`, `OrderEditorScreen.kt:344` | ui-rules 14; WCAG 1.4.4 | `FlowRow`, or put both buttons under the heading. |
| 3 | **Fixed.** "Merkmale" has no width left: invisible on the invoice draft (leaving a large gap), single letters under each other on the order at 2×. [picture](look-261223/03-merkmale-150.png) | Invoice draft, order, 1.5× and 2× | `InvoiceEditorScreen.kt:1025-1036`, `OrderEditorScreen.kt:592-593` | same | `Modifier.weight(1f)` on the summary text beside it. |

### B. Information unreadable or misleading

| # | Finding | Screen, size | Code | Rule | Suggested fix |
|---|---|---|---|---|---|
| 4 | **Fixed.** Prices are cut at the bottom: at 1.5× "110,00" looks like "110.00"; at 2× the digits are halved and headers read "Abholu…". At normal size the second column already runs off a 360 dp phone. [picture](look-261223/06-preise-150.png) | Artikel & Leistungen price table | `ProductsScreen.kt:398-415, 450` | ui-rules 14 | Cell height and width grow with the text size; narrower row-label column on phones. |
| 5 | **Fixed.** The day is cut off: ".12.2026". [picture](look-261223/04-datum-150.png) | Invoice, order, offer dates, 1.5× and 2× | `ui-kit/.../components/FormHelpers.kt:27`, `InvoiceEditorScreen.kt:381-387` | same | One date field per row from text size 1.3×. |
| 6 | **Fixed.** Main button labels lose their end: "Rechnung abschließen (Nummer verge", "Änderungen speichern (noch keine Num". The same component cuts the warning's confirm button (finding 1). [picture](look-261223/09-hauptknoepfe-150.png) | Invoice and offer editors, 1.5× and 2× | `ui-kit/.../components/FitText.kt:22-45`, `InvoiceEditorScreen.kt:571, 585`, `OfferEditorScreen.kt:291` | ui-rules 6, 14 | After shrinking to the minimum, let the label wrap to a second line. |
| 7 | The switch of "Abweichende Lieferadresse" is half outside its card. [picture](look-261223/05-schalter-150.png) | Invoice, order, offer, 1.5× and 2× | `InvoiceEditorScreen.kt:438-442`, `OfferEditorScreen.kt:220`, `OrderEditorScreen.kt:298` | ui-rules 14 | `Modifier.weight(1f)` on the text. |
| 8 | Quick buttons read "Zahlung erfa", "Neues Angeb", "Neuer Auftra". [picture](look-261223/07-start-knoepfe-200.png) | Start, 2× (a few pixels at 1.5×) | `HomeScreen.kt:206-216` | same | One button per row from 1.3×, `heightIn(min = 48.dp)`. |

### C. Harder to use

| # | Finding | Screen, size | Code | Rule | Suggested fix |
|---|---|---|---|---|---|
| 9 | A screen reader gets no name for the 30 price fields (it reads only the number) and for switches and checkboxes that stand beside their text. | Price table; Start ("Hochrechnung"), invoice, order, offer, customer, Firmendaten | `ProductsScreen.kt:463`; `KleinunternehmerLimitCard.kt:77`, `InvoiceEditorScreen.kt:441`, `OrderEditorScreen.kt:298, 561`, `CustomersScreen.kt:579`, `SettingsScreen.kt:237, 300` and further rows below | WCAG 4.1.2 | Describe each price field (wood, dryness, delivery); make the whole row toggleable so text and switch are read as one. |
| 10 | The title is cut in the middle of the name without "…", already at normal size. [picture](look-261223/08-titel-100.png) | Invoice draft, order, offer | `InvoiceEditorScreen.kt:335` (same pattern in order and offer) | ui-rules 2, 14 | `overflow = TextOverflow.Ellipsis`. |
| 11 | Words break in the middle: "Rechnung-sdatum", "Merkmal-e", "Nummernformat-e"; the tax note on a line item becomes a narrow column. | Many, 1.5× and 2× | theme typography; `InvoiceEditorScreen.kt:1066`, `OrderEditorScreen.kt:631` | ui-rules 14 | Try automatic hyphenation in the theme (check on a device); tax note on its own line. |

### D. Small

| # | Finding | Code | Suggested fix |
|---|---|---|---|
| 12 | Greyed but tappable "Speichern": 4.03:1 (needs 4.5:1). Seen on "Neuer Kunde". | `checks/FormChecks.kt:246-247` | Text alpha 0.6 → 0.75. |
| 13 | Status "Offen" on the order: 4.19:1 at 11 sp. | `ui-kit/.../components/StatusLabel.kt:39` | Darker text on that chip. |
| 14 | The "!" in the red warning icon is cut from 1.5×. | `LoudConfirm.kt:66-67` | Draw the icon in a size that does not grow, or let the circle grow. |

## Fixes so far

- **Warning dialog (finding 1):** the buttons are measured first and the message scrolls; the red button's label
  wraps instead of being cut. All warnings of all apps use this dialog.
- **"+ Frei" and "Merkmale" (findings 2, 3):** one shared heading and one shared row
  (`app/.../ui/components/LineEditorRows.kt`), used by the invoice, offer and order editors. The heading wraps;
  the "Merkmale" button keeps its width.
- **Checked:** `LargeTextButtonsTest` (2×, 360 dp; all three cases failed before and pass now). In the walk, no
  "cut" or "broken word" finding is left on "Abbrechen", "Frei", "Merkmale" or the red button. At normal text size
  only the two red buttons differ from before, by one pixel. All modules' unit tests compile.
- **Related screen tests:** 98, of which 92 passed, 4 are switched off in the code, and 2 failed in the big run but
  passed when run alone
  (`Guide744TabletTest.customerIncompleteAndLoudDelete`, `CustomerPageDarkTest.historyInvoicePaymentBack`).
- **One hang, not explained:** in one parallel walk the invoice draft on the tablet at 2× never got idle
  ("Compose did not get idle"). It did not happen again in three further walks and 210 openings of that screen.
  No cause was found in the change (at tablet width the new rows do not wrap). Worth opening a draft on a real
  tablet with large text.

### Findings 4–6 (24.12.)

- **Dates:** two date fields stand one below the other where half the width would cut a date (`FieldPair` in
  `ui-kit/.../components/Layout.kt`; invoice, offer, tax adviser export, purchase order).
- **Price table:** fields grow with the text size, rows follow the longest name. On a 360 dp phone at normal size both
  price columns now fit; the row name "ofenfertig (trocken)" wraps for that. With large text the table scrolls sideways
  and the next column peeks in.
- **Long buttons:** the label shrinks, then wraps, and shrinks further rather than breaking a word, never below the
  normal text size. Bottom bar, segmented choices, quick buttons and the preview title stay on one line.
- **Checked:** `LargeTextValuesTest` (2×, 360 dp; both cases failed before and pass now). In the walk, "cut" findings
  went from 89 to 43 on the phone at 2×, 151 to 51 on the tall window at 2×, 105 to 15 on the tablet at 2×. No new
  finding comes from the change; the five that are new against the run before are on the customer page and were
  there before any fix. At normal text size only the price table looks different (and the dates, a day later).
  Tax adviser export and purchase order are not in the walk; checked by picture at 1× and 2×.
- **Tests:** app screen, guide and look tests 122: 115 passed, 4 switched off in the code, 3 failed in the big run and
  passed when run alone (`StevenOptionenTest`, `OfferDuplicateUiTest`: timed out; `PaymentLargeFontTest`: layout
  crash raised inside the test tool). All tests of the other six modules passed (261).
- **Repeat:** the layout crash did not come back in 8 further passes of the four payment variants, all green.
- **After merging the lead branch** (19 commits, 552ec29): the unit tests of every module compile; offer, screen,
  guide and look tests 81 (77 passed, 4 switched off) and Zeiten 31 passed; the walk shows no new finding. In one
  setup the customer page did not load within 20 s; the walk had the same kind of timeout before any fix.

### Seen while fixing, still open (large text)

- "Überweisung" (payment choice) and "Letztes Quartal" (tax adviser period) are cut; one-line segmented buttons.
- "Artikel hinzufügen" in Einkauf breaks inside the word at 2×.

## What was checked

- **22 screens:** Start; invoice list, new, draft, finished; dialogs payment, cancel, delete; customer list, edit,
  new; offer list and draft; order list and order; article list and new article; Offene Posten; the areas
  Rechnungen, Geld, Mehr; Firmendaten.
- **Setups:** phone 360×740 dp at 1×, 1.5×, 2×; dark at 1×; tablet 1333×800 dp at 1× and 2×; and a very tall phone
  window (1×, 1× dark, 1.5×, 2×) so long forms are measured below the fold.
- **Data:** invented, `TEST` names, including a very long customer name and a large amount.
- **Method:** simulated screens (Robolectric) with measurements from the screen's own element tree; contrast from
  the drawn pixels. Every finding with a picture was also checked by eye; 9, 12 and 13 rest on the measurement,
  as do the order and offer cases in 2 and 3 where no picture shows them.
- **Run:** `LOOK_AUDIT=1 ./gradlew testGeneralDebugUnitTest --rerun --tests 'de.chc.rechnung.look.*'` (results in
  `build/look/`). Without the variable the tests are skipped, so the full suite does not get slower.

## Not checked yet

- The seven other styles and the font "Besonders gut lesbar" (sample planned for the final report).
- The other five apps.
- A real device: TalkBack, sunlight, the real keyboard.
- Keyboard focus order, contrast of icons and borders, landscape phones, phones shorter than 740 dp
  (findings 1 and 2 would likely show earlier there).
