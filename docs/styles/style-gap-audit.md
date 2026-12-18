# Style gap audit – 7 optional styles vs. their sheets (block for build 751)

Written by Z, 18.12.2026, for M #21/#22. Target = `docs/styles/style-elements-spec.md` (values read from
`brand/styles/CHC-KON-App-Stile-Volle-Ansicht-261217-v2.pdf`) **plus Claas's logged changes** (marked
**„changed by Claas“** – there the change is the target, not the sheet). Nordlicht II is the default and stays
pixel-identical; it is not audited.

Method: every spec row compared with the code that draws it (`ui/theme/StyleSpec.kt`, `ui/theme/styles/*Style.kt`,
`ui/components/Controls.kt`, `Cards.kt`, `AppTopBar.kt`, `StatusLabel.kt`, `AppTextField.kt`, `theme/Theme.kt`).
Status: **ok** = matches · **gap** = differs, to fix · **partly** = some of the row matches · **ask** = a sheet value
would break a rule (contrast, 48 dp, rule 7) → Claas decides before it changes. Before/after shots: the style walk
(`StyleDriveIn…`, `StyleAnstoss…`, `SampleNordlichtII…` tests) is re-run with the 751 changes; shots go into the
protocol per style.

## A. Gaps that every (or almost every) style shares – fixed once in the shared components

| # | Element | Sheet | App today | Fix (new slot, default = as before) |
|---|---|---|---|---|
| A1 | Chip, active | style's own active fill (e.g. Drive-In asphalt, Schutzraum blue/yellow text, Werk 17 orange, Anstoß gold gradient; Noir/Neon outline-only) | always `colorScheme.primary` fill + `onPrimary` text | `chipActiveFill: Brush?`, `chipActiveContent: Color?`, `chipActiveBorder` in `LookExtras`; check icon stays (**changed by Claas**: check on active chips everywhere) |
| A2 | Chip label | style's chip font (Fredoka, Exo 2 italic, Saira Cond. 700 …), CAPS in Schutzraum / Werk 17 / Anstoß | body font, no caps | `chipFont`, `chipCaps`, `chipLetterSpacing` in `StyleSpec` |
| A3 | Chip skew | Anstoß −10° | none | `chipSkew: Float` (draw-only transform, 48 dp touch area unchanged, label counter-skewed) |
| A4 | Main action button | gradients (Noir gold, Anstoß gold), Schutzraum inset yellow bottom bar, CAPS in Noir / Werk 17 / Neon / Anstoß | flat `accentFill`, no caps, no inset | `mainButtonBrush: Brush?`, `mainButtonInset: Pair<Dp, Color>?`, `buttonCaps` |
| A5 | Button labels CAPS | Noir, Werk 17, Neon, Anstoß (buttons + main button) | font + spacing only | `buttonCaps` (uppercase at draw time; the semantics text stays as written) |
| A6 | Top-bar title | CAPS (Noir, Werk 17, Neon, Anstoß), skew −10° + hard text shadow (Schutzraum), gold gradient text (Anstoß), cyan text glow (Neon) | colour only (`barTitle`), heading font via `titleLarge` | `barTitleCaps`, `barTitleSkew`, `barTitleShadow`, `barTitleBrush`, `barTitleGlow` |
| A7 | Section headings | gradient text (Anstoß), CAPS (Werk 17, Anstoß) | heading font only | `headingBrush`, `headingCaps` – plain text semantics kept |
| A8 | Figures (amounts, KPI numbers) | own figures font: Drive-In Roboto Mono, Schutzraum / Werk 17 Share Tech Mono, Anstoß Teko, Klare Linie Nunito ExtraBold | body font | `figuresFont` + a `Figures` text style used by amount texts (`formatEuro` call sites in lists, KPI cards) |
| A9 | Small labels (section captions) | CAPS + spacing per style; Schutzraum steel plaque (grey gradient, white text) | `labelSmall`, no caps | `labelCaps`, `labelSpacing`, `labelPlaque: Brush?` |
| A10 | Status badge („offen“ …) | outlined badge, CAPS, style radius | icon + coloured text, no outline / caps | outlined variant in `StatusLabel` when a style is active; overdue = filled (ok, see A12) |
| A11 | FAB | Noir gold coin (radial gradient + ring), Anstoß cyan gradient diamond, Schutzraum 3 dp yellow ring, coloured offset shadow (Drive-In mustard, Werk 17 B07F00 / E5A910) | `accentFill` flat; shadow uses the card shadow colour | `fabBrush`, `fabRing`, `fabShadowColor` |
| A12 | Overdue card / badge / „N Tage überfällig“ (**changed by Claas**: filled, same in light + dark, colours per style) | filled `errorContainer` per style | badge ✔ (`StatusLabel`), Start-page line ✔; **overdue cards are not filled** (Offene Posten, invoice list rows, KPI „Überfällig“) – this is what Claas saw in Noir and Neon | one `OverdueCard` wrapper used by those three places; Noir rose inner line D9A0A5 |
| A13 | Bottom nav active item | gradient pill (Anstoß), outline-only ring + glow (Neon dark, Noir), radius 3 (Werk 17) | solid `navIndicator`, Material pill | `navIndicatorBrush`, `navIndicatorRing`, `navIndicatorShape` |
| A14 | Cards with a gradient border / special KPI card | Anstoß cyan→pink border, gold „player card“ for the first KPI; Noir navy KPI card | solid outline | **done (18.12., Z):** `cardBorderBrush` (Anstoß: light 00697F→C8004A, dark 00E5FF→FF007A), `kpiBrush`/`kpiContent`/`kpiLabel` on the first Start figure. Anstoß gold, caption navy (sheet 3A2A00 is only 3.7:1 on the dark gold stop); Noir navy 0B1D33, figure white, caption gold. Off in legible mode. Checked by StyleContrastTest |
| A15 | Glow (dark only) | Neon: every tube element (cards, buttons, chips, nav, FAB, bar); Anstoß: buttons, main button, FAB, bar | main button, FAB, active chip | **done (18.12., Z):** `glowCards` / `glowOutlined` / `glowNav` / `glowBar` in the dark looks. Neon: all four; Anstoß: outlined buttons and bar. The bar glow takes the colour of the bottom rule (Neon pink, Anstoß cyan) |
| A16 | Greeting line (Start page) | decoration fonts per sheet | **done (18.12., Z):** „Guten Morgen/Tag/Abend!“ above the company name in Comic Neue (Klare Linie), Cinzel caps (Noir), Yellowtail (Drive-In), Passion One (Schutzraum), Saira Stencil One caps (Werk 17), Exo 2 caps (Anstoß), Monoton with glow (Neon). Nordlicht II: no greeting. One line, ellipsis. „Besonders gut lesbar“: body font, no caps/glow. Drive-In dark DC4139 instead of C8312B (2.8:1). Fonts OFL / Apache 2.0, listed in „Open-Source-Lizenzen“, +356 KB | `greetingFont`, `greetingColor`, `greetingGlow` |
| A17 | „Besonders gut lesbar“ | Atkinson for all text, no decoration fonts (spec rule 5) | switches heading font only | apply to body, figures, chip, button, greeting fonts too |

## B. Per style – rows that differ beyond section A

### Klare Linie
| Element | Status | Note |
|---|---|---|
| Top bar, title | ok | Fredoka title orange: light **B54A14** (4.7:1) instead of the sheet's E2662A (3.0:1) – **changed by Claas** (18.12., via M); dark F5A35C as on the sheet |
| Cards, buttons, inputs | ok | 2 dp ink outline, radii 6/8/6 |
| Main button | ok | E2662A / ink, outline |
| Chips | gap | A1 (active 2A5D9A/white), A2 (Fredoka) |
| Speech-bubble hint box | gap | decoration for hint cards (2 dp ink outline, radius 18, tail) – new `HintCard` look |
| Greeting, labels | gap | A16 (Comic Neue), A9 (Fredoka CAPS blue) |

### Nordlicht Noir
| Element | Status | Note |
|---|---|---|
| Top bar | gap | sheet light: ivory bar (F7F4EC) with gold title 7A5C10 + double rule; app: black bar in light too → follow sheet. **Done in 753** (ivory bar, gold title, double rule) |
| Title | gap | A6 CAPS + spacing (Cormorant SC instead of Cinzel – **changed by Claas**, accepted 17.12.) |
| Card | gap | sheet: **navy** card (0B1D33) with light text in both looks + outer ring; app: white / 15171B with ring → navy cards need contrast check of every text on them (**ask** if a pair fails) |
| Main button | gap | A4 gold gradient, CAPS, ring |
| Chips | gap | A1 outline-only active (gold) + check |
| FAB | gap | A11 gold coin |
| Inputs | ok | hairline box (**changed by Claas**) |
| Overdue | gap | A12 (fill missing on cards) + rose inner line |

### Drive-In
| Element | Status | Note |
|---|---|---|
| Top bar | ok | asphalt bar, mustard + ketchup rules |
| Cards, buttons | ok | 2 dp ink, hard shadow (sheet: 4 dp on cards, 3 dp on buttons – app 3 dp for both → small gap, `cardShadowOffset`) |
| Main button | ok | Mustard / asphalt (**changed by Claas**, rule 7) |
| Chips | gap | A1 (asphalt fill / cream), font Roboto Cond. 700 |
| FAB | gap | A11 mustard offset shadow (app: asphalt) |
| Figures | gap | A8 Roboto Mono |
| Greeting | gap | A16 Yellowtail |

### Schutzraum
| Element | Status | Note |
|---|---|---|
| Top bar | partly | green gradient ok (**changed by Claas**: plain green, no frame/bolts); title A6 skew −10° + shadow missing |
| Cards | gap | inset 5 dp yellow bottom bar missing (sheet on cards and main button) |
| Main button | gap | A4 inset bar; 004B87 fill + FFD100 text: app uses `accentFill` = yellow with ink text → **gap** (sheet: blue button, yellow text) |
| Labels | gap | A9 steel plaques |
| Chips | gap | A1 (blue / yellow text), A2 CAPS |
| Bottom nav | ok | blue with yellow top line |
| FAB | gap | A11 yellow ring |
| Figures | gap | A8 Share Tech Mono |

### Werk 17
| Element | Status | Note |
|---|---|---|
| Top bar | ok | steel gradient + hazard stripes; title A6 CAPS missing |
| Cards | partly | rivets + outline ok; card border sheet B07F00 / E5A910 (yellow), app 8A9098 / 6C727A (grey) → gap; steel gradient face missing (small) |
| Buttons | gap | A5 CAPS |
| Chips | gap | A1 (orange / dark text), A2 CAPS |
| FAB | gap | A11 shadow B07F00 / E5A910 |
| Figures, labels | gap | A8, A9 Share Tech Mono |
| Greeting | gap | A16 Saira Stencil One |

### Anstoß (known gaps from M #21)
| Element | Status | Note |
|---|---|---|
| Top bar | gap | speed stripes (cyan / green / pink) right side missing; dark glow missing |
| Title + headings | gap | A6/A7 gold gradient text, CAPS |
| Cards | gap | A14 cyan→pink gradient border; first KPI card gold „player card“ |
| Main button | gap | A4 gold gradient (shows teal/gold flat now), CAPS |
| Chips | gap | A1 gold gradient active, A2 Exo 2 italic CAPS, A3 skew −10° |
| Bottom nav | gap | A13 gold gradient pill |
| FAB | gap | A11 cyan gradient diamond |
| Figures | gap | A8 Teko (≥ 22 sp only) |
| Overdue | gap | A12 gradient FF2E95→B00056 (**changed by Claas**) on cards; badge solid C8004A today |
| Heading font | ok | Exo 2 Black Italic in app (spec: open point, now decided by being shipped) |

### Neon Nights
| Element | Status | Note |
|---|---|---|
| Top bar | partly | rule ok; dark tube glow under the bar missing (A15); title CAPS + cyan text glow (A6) |
| Cards | gap | sheet outline 6A2BC2 / 18E0FF; app CDBDE6 / 3B1673 (the chip/input colour) → gap; dark glow (A15) |
| Main button | gap | sheet C2185B / white (light), FF2E97 / 12002B (dark); app `accentFill` = cyan 18E0FF → **gap** |
| Chips | gap | A1 outline-only active (6A2BC2 / 18E0FF + glow) + check |
| FAB | gap | magenta on the sheet, cyan in app (follows main button) |
| Overdue | gap | A12 (fill missing on cards – Claas saw it) |
| Greeting | gap | A16 Monoton (≥ 32 sp, never data) |

## Status after build 751 (Z, 18.12.)

Done in 751 (shared slots in `StyleSpec` / `LookExtras`, defaults = as before; Nordlicht II pixel-identical in the
sample walk – one shot differed only by scroll position):
- **A1** active chip fill / content / border per style (gradient, colour or outline-only) + check icon everywhere.
- **A2 (font only)** chip font per style. **A3** Anstoß chips as a −10° parallelogram (label upright, 48 dp kept).
- **A4 (fill, border, inset)** main button: Noir and Anstoß gold gradients, Schutzraum blue + yellow text + 5 dp
  yellow inset bar, Neon magenta.
- **A11** „+“: Noir gold coin + ring, Anstoß cyan gradient diamond + ring, Schutzraum blue + 3 dp yellow ring, Neon
  magenta, Werk 17 ring + yellow shadow.
- **A12** filled overdue cards (Start page group, Offene Posten), Anstoß gradient, Noir rose inner line.
- **A13** nav pill: Anstoß gradient, Noir / Neon ring only, Klare Linie ink ring, Werk 17 radius 3.
- `StyleContrastTest` checks every gradient stop and transparent faces against what shows through.
- Shots: `Guide751OverdueTest` (N751_*), protocol TF 117.

**Ask (Claas, via M):**
1. Anstoß overdue gradient FF2E95→B00056: white text on FF2E95 only 3.5:1 → 751 uses **E0006E**→B00056 (4.8:1).
2. Schutzraum dark blue 2A6CB0 (chip, main button, „+“): yellow text only 3.7:1 → 751 uses **1D5796** (5.0:1).

**Deferred (not in 751):**
- **CAPS** (A2, A5, A6, A7, A9, A10): Compose has no text transform; uppercase would need a `Text` drop-in on every
  screen (M's area) or changed strings. Screen readers also read some all-caps words letter by letter. → M decides.
- A6–A10, A14–A15 (titles, headings, figures, labels, badges, gradient card borders, more glow), A16–A17 (greeting
  fonts, legible mode) and the per-style rows outside A1/A4/A11–A13 (Noir ivory bar + navy cards, Werk 17 yellow card
  border, Neon card outline, Drive-In 4 dp card shadow, Schutzraum card inset bar).

## Status after build 752 (Z, 18.12.)
- **CAPS** (Claas via M #27): shared `Text` drop-in (`ui/components/Text.kt`) + `ProvideCaps`; `buttonCaps`,
  `barTitleCaps` for Werk 17, Neon, Anstoß; `chipCaps` for Werk 17 and Anstoß (Neon chips are not caps on the sheet).
  Semantics keep the normal spelling; „Besonders gut lesbar“ switches caps off. Noir is left out: its Cormorant SC font
  already draws small capitals. Schutzraum chips are CAPS on the sheet but outside the four styles M approved → ask.
- Card outline of its own (`cardOutline`): Neon 6A2BC2 / 18E0FF, Werk 17 B07F00 / E5A910 (contrast test ≥ 3:1 on the
  page); Drive-In `cardShadowOffset` 4 dp.
- 756: **A8 done** – `figuresFont` (Drive-In Roboto Mono, Schutzraum / Werk 17 Share Tech Mono, Anstoß Teko from 22 sp, Klare Linie Nunito ExtraBold) via `figures(style)` on Start-page figures, invoice list, Offene Posten, customer history, Belege list. Fonts OFL, one static weight each (≈ 440 KB), licences in the app. **A17 done** – checked: chips, buttons, headings, body and the new figures all switch to Atkinson.
- 756: **A9 done** – `SmallLabel` (label font, CAPS, letter spacing, colour per look; Schutzraum steel plaque) on the Start-page figure captions and the form captions („Preise als“, „Preis eingeben als“, „Zahlungsart“, „Werttyp“). Hints and warnings stay normal text. All sheet colours pass 4.5:1 except Schutzraum's dark plaque end 8A9098 (white 3.2:1) → 71767D (4.6:1), the nearest grey that passes. Noir and Anstoß keep onSurfaceVariant for the caption colour (sheet colours are meant for their navy/gold KPI cards, which the app does not have).
- 757: **A6/A7 done** – Anstoß gold gradient letters (FFF4C2 → F3B61F → B07A0A): top-bar title in light and dark (the bar is navy in both), headings (≥ 20 sp, heading font) in **dark only** – on the light page the gold reaches 1.0–3.4:1, so light headings stay plain navy. Contrast test checks every stop (large text, 3:1). Drawn with a text brush; semantics and spelling unchanged. CAPS for headings (Werk 17, Anstoß) were already in 753. **A10** was already done in 753 (outlined CAPS badges).
- Nothing open from A1–A17 (18.12., Z).

## C. Order of work (751)

1. Shared slots + components for A1–A5, A11–A13 (the most visible: chips, main button, FAB, overdue cards, nav) –
   contrast test extended for gradient fills (darkest and lightest stop) and every new pair.
2. Per-style values for those slots (B tables), Anstoß first (M #21 point 3), then Noir and Neon (Claas's
   overdue report), then the rest.
3. A6–A10, A14–A15 (titles, headings, figures, labels, badges, card borders, glow).
4. A16–A17 (greeting fonts, legible mode) last – they need new font files and the licence entries.

Rows marked **ask** go to Claas with the measured contrast before anything changes.
