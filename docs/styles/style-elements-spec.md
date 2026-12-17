# Optional app styles – full element spec (for M)

Status: **decided by Claas, 17.12.2026** – the 7 optional styles take *everything* from their style sheets (shapes,
fonts, colours, relations), with the changes and tweaks below. Nordlicht II (default) stays exactly as it is.
Written by S (style session). Machine-readable values: `docs/styles/style-elements.json` (same content as the tables).

Visual reference (what Claas approved):
- `brand/styles/CHC-KON-App-Stile-Volle-Ansicht-261217-v2.pdf` – all 7 styles, light + dark, 10 screens each.
- `brand/styles/CHC-KON-App-Stile-Aenderungen-261217-v1.pdf` – his changes of 17.12. (overdue, Schutzraum bar).
- Source of the mock-ups: `brand/tools/mockups_full.py` (+ `mockups_styles.py`, `mockups.py`); the values below
  were read from the rendered mock-ups with `brand/tools/style_probe.js` (computed CSS), so they match the PDFs.

## 1. What a style now covers (proposal for new slots – M decides the shape)

| Area | Today in `AppStyle` | Needed for the full look |
|---|---|---|
| Colours | `ColorScheme` + `AppPalette` light/dark | unchanged, plus: overdue fill/text, bar bg/title/rule colours, outline colour, shadow colour, glow colour (dark only) |
| Corners | one `corner` | per component: button, chip, card, input, badge, FAB shape (circle / rounded square / diamond / coin) |
| Outlines | – | width per component (1–3 dp), style (solid / dashed for "add" rows) |
| Shadow | – | hard offset (x, y, colour) for card / button / FAB, or glow (blur, colour) – one per element, dark only for glow |
| Top bar | Material default | bg (colour or gradient), title font/colour/transform (CAPS, skew), bottom treatment (rule, double rule, stripe pair, hazard stripes, tube glow) |
| Fonts | heading font only | heading, **body**, **figures** (amounts, KPI numbers), label (small caps line), greeting (script / display, one line only) |
| Text style | – | CAPS + letter spacing for buttons / labels / nav per style, italic (Anstoß) |
| Chips | Material shape | shape, outline, active fill; skew (Anstoß); **active always with a check icon** (tweak 3) |
| Decoration | – | optional per style: rivets (Werk 17), speech-bubble hint (Klare Linie), steel plaque labels (Schutzraum), gradient text + speed stripes (Anstoß), gold coin FAB (Noir) |

Rough effort (S's estimate, 17.12.): slots + shared components (top bar, button, card, chip, FAB, input, badge) 3–4
days; then ½–1 day per style. Download size: shapes/shadows are code (a few KB); fonts ≈ 0.1–0.25 MB per style.

## 2. Rules that apply to every style

1. **Overdue / negative highlight (Claas 17.12.):** overdue card, „Überfällig“ badge, „N Tage überfällig“ are a
   **filled** alert colour with light text, **identical in light and dark**:
   Klare Linie C8362E / FFFFFF · Schutzraum BE3A14 / FFFFFF · Drive-In C8312B / F6EEDC · Nordlicht Noir 8E1B24 /
   F9F9FB (+ 1 px rose inner line D9A0A5, quieter than a signal red) · Neon Nights D6116E / FFFFFF (glow in dark only) ·
   Werk 17 FF6B00 / 121417 · Anstoß gradient FF2E95→B00056 / FFFFFF. Never only an outline.
2. **Tweaks accepted by Claas (17.12.)** where the sheet clashes with `docs/ui-rules.md`:
   - **Drive-In main action = Mustard EDB443 with Asphalt text** (as in the app today), *not* Ketchup – rule 7: red
     is the warning colour. Ketchup stays for overdue and `LoudConfirmDialog`. (The mock-up tables still show the
     sheet's Ketchup/salmon main button – the tweak wins.)
   - **Nordlicht Noir inputs: hairline box** (1 px, outline colour, radius 2), not the sheet's underline-only field.
   - **Active chips get a check icon** in every style (sheet: Noir and Neon mark it by colour only – rule 14).
3. Rule 7 loud warning (`LoudConfirmDialog`) keeps each style's `error` as now (checked in all 8 styles, S #4).
4. Rule 14: never colour alone, 48 dp targets – component shapes must keep the 48 dp touch area even when drawn
   smaller (badges, chips).
5. **„Besonders gut lesbar“** should keep switching to Atkinson for *all* text (body, figures, headings, greeting) and
   drop decoration fonts; shapes and colours can stay. (Proposal – today it only switches the heading font off.)
6. **Contrast test:** extend `StyleContrastTest` with the new pairs: overdue text/fill, bar title/bar bg, active chip
   text/fill, main button text/fill, label/surface, figures on cards. All ≥ 4.5 (outline ≥ 3).
7. Glow only in dark looks; light looks are flat (style guides).

## 3. Fonts

All from Google Fonts. Check each licence and Reserved Font Name before subsetting (subset of an RFN font must be
renamed → ship RFN fonts unmodified, as with Titan One / Passion One / Saira today), add licence text + entry in
„Open-Source-Lizenzen“.

| Style | Headings (in the app today) | Body | Figures | Other |
|---|---|---|---|---|
| Klare Linie | Fredoka SemiBold (in app) | Nunito | Nunito ExtraBold, tabular | Comic Neue Bold (greeting, hints) |
| Nordlicht Noir | **Cormorant SC Bold** (in app; replaces the sheet's Cinzel, accepted 17.12. – Cinzel ~23 % too wide) | Jost | Jost, tabular | – |
| Drive-In | Titan One (in app) | Roboto Condensed | Roboto Mono Medium | Yellowtail (greeting only) |
| Schutzraum | Passion One (in app) | Saira Condensed | Share Tech Mono | – |
| Werk 17 | Saira Condensed (in app) | Saira Condensed | Share Tech Mono | Saira Stencil One (greeting, ≥ 28 sp) |
| Anstoß | Titillium Web Bold Italic in app; **sheet uses Exo 2 Black Italic** – open: S proposes Exo 2 if it fits the width checks | Titillium Web | Teko (≥ 22 sp) | – |
| Neon Nights | Rajdhani Bold (in app) | Rajdhani (body ≥ 17 sp) | Rajdhani Bold | Monoton (greeting, ≥ 32 sp, never data) |

Where the tables below show *Roboto Condensed* or *Titan One* outside Drive-In, that is a leftover of the shared
mock-up base (inputs, initials tiles) – use the style's body / heading font there.

## 4. Per style – element values (from the mock-ups)

Colours are hex; "@0.5" = alpha. Sizes are CSS px at a 390 px wide phone ≈ dp. The light/dark look a sheet was *not*
drawn in (Klare Linie / Schutzraum dark; Noir / Werk 17 / Anstoß / Neon light) was derived by S from the app's
existing style colours; Claas approved it with the PDF. Where a value here differs from the app's current
`ColorScheme` for the same role, the app's contrast-tested value may win – ask S if unsure.

### Klare Linie (`KLARE_LINIE`)

Fonts in the mock-up: Comic Neue, Fredoka, Nunito, Roboto Condensed.  
Decoration: Speech-bubble hint box (2 px ink outline, radius 18, tail bottom-left) for hints only; greeting in Comic Neue Bold.

| Element | Light (hell) | Dark (dunkel) |
|---|---|---|
| Screen (bg / text / body font) | bg #F6F1E4; text #1E1E1E; Nunito 500 16px | bg #1B1A17; text #F2EDE0; Nunito 500 16px |
| Top bar | bg #F6F1E4; text #1E1E1E; Nunito 500 16px; bottom line 2px #1E1E1E | bg #1B1A17; text #F2EDE0; Nunito 500 16px; bottom line 2px #D9D2C0 |
| Top-bar title | text #E2662A; Fredoka 700 24px | text #F5A35C; Fredoka 700 24px |
| Section heading | text #1E1E1E; Fredoka 600 22px | text #F2EDE0; Fredoka 600 22px |
| Card | bg #FFFFFF; text #1E1E1E; Nunito 500 16px; border 2px solid #1E1E1E; radius 6px | bg #2A2823; text #F2EDE0; Nunito 500 16px; border 2px solid #D9D2C0; radius 6px |
| Key figure card | bg #FFFFFF; text #1E1E1E; Nunito 500 16px; border 2px solid #1E1E1E; radius 6px | bg #2A2823; text #F2EDE0; Nunito 500 16px; border 2px solid #D9D2C0; radius 6px |
| Overdue card | bg #C8362E; text #FFFFFF; Nunito 500 16px; border 2px solid #1E1E1E; radius 6px | bg #C8362E; text #FFFFFF; Nunito 500 16px; border 2px solid #C8362E; radius 6px |
| Big figure | text #1E1E1E; Nunito 800 22px | text #F2EDE0; Nunito 800 22px |
| Amounts in lists | text #1E1E1E; Nunito 800 16px | text #F2EDE0; Nunito 800 16px |
| Small label | text #2A5D9A; Fredoka 600 12px; CAPS +0.72px | text #8DB4E8; Fredoka 600 12px; CAPS +0.72px |
| Button | bg #FFFFFF; text #1E1E1E; Fredoka 600 16px; border 2px solid #1E1E1E; radius 8px | bg #2A2823; text #F2EDE0; Fredoka 600 16px; border 2px solid #D9D2C0; radius 8px |
| Main action button | bg #E2662A; text #1E1E1E; Fredoka 600 18px; border 2px solid #1E1E1E; radius 8px | bg #F5A35C; text #1E1E1E; Fredoka 600 18px; border 2px solid #D9D2C0; radius 8px |
| Chip | bg #FFFFFF; text #1E1E1E; Fredoka 500 14px; border 2px solid #1E1E1E; radius 999px | bg #2A2823; text #F2EDE0; Fredoka 500 14px; border 2px solid #D9D2C0; radius 999px |
| Chip, active | bg #2A5D9A; text #FFFFFF; Fredoka 500 14px; border 2px solid #1E1E1E; radius 999px | bg #8DB4E8; text #1B1A17; Fredoka 500 14px; border 2px solid #D9D2C0; radius 999px |
| FAB (+) | bg #E2662A; text #1E1E1E; Nunito 500 16px; border 2px solid #1E1E1E; radius 50% | bg #F5A35C; text #1E1E1E; Nunito 500 16px; border 2px solid #D9D2C0; radius 50% |
| Input field | bg #FFFFFF; text #1E1E1E; Roboto Condensed 400 16px; border 2px solid #1E1E1E; radius 6px | bg #2A2823; text #F2EDE0; Roboto Condensed 400 16px; border 2px solid #D9D2C0; radius 6px |
| Status badge (e.g. offen) | text #8A5A0E; Fredoka 600 11px; CAPS +0.44px; border 2px solid #8A5A0E; radius 999px | text #F0B860; Fredoka 600 11px; CAPS +0.44px; border 2px solid #F0B860; radius 999px |
| Status badge, overdue | bg #C8362E; text #FFFFFF; Fredoka 600 11px; CAPS +0.44px; border 2px solid #1E1E1E; radius 999px | bg #C8362E; text #FFFFFF; Fredoka 600 11px; CAPS +0.44px; border 2px solid #C8362E; radius 999px |
| Bottom navigation | bg #FFFFFF; text #1E1E1E; Nunito 500 16px; border 2px solid #1E1E1E | bg #2A2823; text #F2EDE0; Nunito 500 16px; border 2px solid #D9D2C0 |
| Nav, active item | bg #E2662A; text #1E1E1E; Fredoka 500 12px; radius 999px; shadow #1E1E1E 0px 0px 0px 2px inset | bg #F5A35C; text #1E1E1E; Fredoka 500 12px; radius 999px; shadow #D9D2C0 0px 0px 0px 2px inset |
| Initials tile | bg #2A5D9A; text #FFFFFF; Fredoka 700 24px; border 2px solid #1E1E1E; radius 50%; shadow #6FA8DC 4px 4px 0px 0px | bg #8DB4E8; text #1B1A17; Fredoka 700 24px; border 2px solid #D9D2C0; radius 50%; shadow #6FA8DC 4px 4px 0px 0px |
| Greeting line | text #2A5D9A; Comic Neue 700 20px | text #8DB4E8; Comic Neue 700 20px |

### Nordlicht Noir (`NORDLICHT_NOIR`)

Fonts in the mock-up: Cinzel, Jost, Roboto Condensed, Titan One.  
Decoration: Bar: 1 px gold line + second hairline 3 px below (double rule). Cards: 1 px hairline + outer ring (3 px gap, 1 px). FAB: gold coin (radial gradient) with ring. Key card navy with gold outline.

| Element | Light (hell) | Dark (dunkel) |
|---|---|---|
| Screen (bg / text / body font) | bg #F7F4EC; text #0A0A0A; Jost 400 16px | bg #0A0A0A; text #F9F9FB; Jost 400 16px |
| Top bar | bg #F7F4EC; text #F6EEDC; Jost 400 16px; bottom line 1px #A8862A; shadow #F7F4EC 0px 3px 0px 0px, #A08A5C 0px 4px 0px 0px | bg #0A0A0A; text #F6EEDC; Jost 400 16px; bottom line 1px #D4AF37; shadow #0A0A0A 0px 3px 0px 0px, #8C7853 0px 4px 0px 0px |
| Top-bar title | text #7A5C10; Cinzel 700 19px; CAPS +2.66px | text #D4AF37; Cinzel 700 19px; CAPS +2.66px |
| Section heading | text #0A0A0A; Cinzel 700 21px | text #F9F9FB; Cinzel 700 21px |
| Card | bg #0B1D33; text #F7F4EC; Jost 400 16px; border 1px solid #A8862A; radius 2px; shadow #F7F4EC 0px 0px 0px 3px, #E6DCC2 0px 0px 0px 4px | bg #0B1D33; text #F9F9FB; Jost 400 16px; border 1px solid #D4AF37; radius 2px; shadow #0A0A0A 0px 0px 0px 3px, #2E2A20 0px 0px 0px 4px |
| Key figure card | bg #0B1D33; text #F7F4EC; Jost 400 16px; border 1px solid #A8862A; radius 2px; shadow #F7F4EC 0px 0px 0px 3px, #E6DCC2 0px 0px 0px 4px | bg #0B1D33; text #F9F9FB; Jost 400 16px; border 1px solid #D4AF37; radius 2px; shadow #0A0A0A 0px 0px 0px 3px, #2E2A20 0px 0px 0px 4px |
| Overdue card | bg #8E1B24; text #F9F9FB; Jost 400 16px; border 1px solid #8E1B24; radius 2px; shadow #8E1B24 0px 0px 0px 3px inset, #D9A0A5 0px 0px 0px 4px inset | bg #8E1B24; text #F9F9FB; Jost 400 16px; border 1px solid #8E1B24; radius 2px; shadow #8E1B24 0px 0px 0px 3px inset, #D9A0A5 0px 0px 0px 4px inset |
| Big figure | text #F7F4EC; Cinzel 600 21px | text #F9F9FB; Cinzel 600 21px |
| Amounts in lists | text #0A0A0A; Jost 500 16px | text #F9F9FB; Jost 500 16px |
| Small label | text #EBCB66; Jost 500 11px; CAPS +2.64px | text #D4AF37; Jost 500 11px; CAPS +2.64px |
| Button | text #7A5C10; Cinzel 700 13px; CAPS +1.3px; border 1px solid #A8862A; radius 2px | text #D4AF37; Cinzel 700 13px; CAPS +1.3px; border 1px solid #D4AF37; radius 2px |
| Main action button | bg linear-gradient(#EBCB66, #A8862A 45%, #A8862A); text #0A0A0A; Cinzel 700 18px; CAPS +1.8px; border 1px solid #EBCB66; radius 2px; shadow #F7F4EC 0px 0px 0px 3px, #A08A5C 0px 0px 0px 4px | bg linear-gradient(#EBCB66, #D4AF37 45%, #A8862A); text #0A0A0A; Cinzel 700 18px; CAPS +1.8px; border 1px solid #EBCB66; radius 2px; shadow #0A0A0A 0px 0px 0px 3px, #8C7853 0px 0px 0px 4px |
| Chip | text #0A0A0A; Jost 500 14px; border 1px solid #B8AF9C; radius 2px | text #F9F9FB; Jost 500 14px; border 1px solid #4A525A; radius 2px |
| Chip, active | text #7A5C10; Jost 500 14px; border 1px solid #A8862A; radius 2px | text #D4AF37; Jost 500 14px; border 1px solid #D4AF37; radius 2px |
| FAB (+) | bg radial-gradient(circle at 35% 30%, #F0D474, #A8862A 45%, #9A7A22); text #0A0A0A; Jost 400 16px; border 1px solid #F0D474; radius 50%; shadow #F7F4EC 0px 0px 0px 4px, #A08A5C 0px 0px 0px 5px | bg radial-gradient(circle at 35% 30%, #F0D474, #D4AF37 45%, #9A7A22); text #0A0A0A; Jost 400 16px; border 1px solid #F0D474; radius 50%; shadow #0A0A0A 0px 0px 0px 4px, #8C7853 0px 0px 0px 5px |
| Input field | text #0A0A0A; Roboto Condensed 400 16px; bottom line 1px #A08A5C | text #F9F9FB; Roboto Condensed 400 16px; bottom line 1px #8C7853 |
| Status badge (e.g. offen) | text #7A5C10; Jost 500 11px; CAPS +1.76px; border 1px solid #7A5C10; radius 2px | text #D4AF37; Jost 500 11px; CAPS +1.76px; border 1px solid #D4AF37; radius 2px |
| Status badge, overdue | bg #8E1B24; text #F9F9FB; Jost 500 11px; CAPS +1.76px; border 1px solid #8E1B24; radius 2px | bg #8E1B24; text #F9F9FB; Jost 500 11px; CAPS +1.76px; border 1px solid #8E1B24; radius 2px |
| Bottom navigation | bg #F7F4EC; text #0A0A0A; Jost 400 16px; border 1px solid #A08A5C | bg #0A0A0A; text #F9F9FB; Jost 400 16px; border 1px solid #8C7853 |
| Nav, active item | text #7A5C10; Jost 500 11px; CAPS +1.32px; radius 2px; shadow #A8862A 0px 0px 0px 1px inset | text #D4AF37; Jost 500 11px; CAPS +1.32px; radius 2px; shadow #D4AF37 0px 0px 0px 1px inset |
| Initials tile | bg #22282B; text #F6EEDC; Titan One 400 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px | bg #22282B; text #F6EEDC; Titan One 400 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px |
| Greeting line | text #7A5C10; Cinzel 600 15px; CAPS +3.3px | text #D4AF37; Cinzel 600 15px; CAPS +3.3px |

### Drive-In (`DRIVE_IN`)

Fonts in the mock-up: Roboto Condensed, Roboto Mono, Titan One, Yellowtail.  
Decoration: Bar: always dark, 4 px Mustard bottom line + 4 px Ketchup line below. Hard offset shadows (4 px cards, 3 px buttons). Script greeting (Yellowtail) – one line only. FAB: Mustard offset shadow.

| Element | Light (hell) | Dark (dunkel) |
|---|---|---|
| Screen (bg / text / body font) | bg #F6EEDC; text #22282B; Roboto Condensed 400 16px | bg #22282B; text #F6EEDC; Roboto Condensed 400 16px |
| Top bar | bg #22282B; text #F6EEDC; Roboto Condensed 400 16px; bottom line 4px #EDB443; shadow #C8312B 0px 4px 0px 0px | bg #1A1F21; text #F6EEDC; Roboto Condensed 400 16px; bottom line 4px #EDB443; shadow #C8312B 0px 4px 0px 0px |
| Top-bar title | text #F6EEDC; Titan One 400 22px | text #F6EEDC; Titan One 400 22px |
| Section heading | text #22282B; Titan One 400 24px | text #F6EEDC; Titan One 400 24px |
| Card | bg #FFFBF2; text #22282B; Roboto Condensed 400 16px; border 2px solid #22282B; radius 14px; shadow #22282B 4px 4px 0px 0px | bg #2D3438; text #F6EEDC; Roboto Condensed 400 16px; border 2px solid #BDB6A6; radius 14px; shadow #0C0F10 4px 4px 0px 0px |
| Key figure card | bg #FFFBF2; text #22282B; Roboto Condensed 400 16px; border 2px solid #22282B; radius 14px; shadow #22282B 4px 4px 0px 0px | bg #2D3438; text #F6EEDC; Roboto Condensed 400 16px; border 2px solid #BDB6A6; radius 14px; shadow #0C0F10 4px 4px 0px 0px |
| Overdue card | bg #C8312B; text #F6EEDC; Roboto Condensed 400 16px; border 2px solid #22282B; radius 14px; shadow #22282B 4px 4px 0px 0px | bg #C8312B; text #F6EEDC; Roboto Condensed 400 16px; border 2px solid #C8312B; radius 14px; shadow #0C0F10 4px 4px 0px 0px |
| Big figure | text #22282B; Roboto Mono 500 21px | text #F6EEDC; Roboto Mono 500 21px |
| Amounts in lists | text #22282B; Roboto Mono 500 16px | text #F6EEDC; Roboto Mono 500 16px |
| Small label | text #A3241F; Roboto Condensed 700 12px; CAPS +1.44px | text #F0806F; Roboto Condensed 700 12px; CAPS +1.44px |
| Button | bg #FFFBF2; text #22282B; Roboto Condensed 700 16px; border 2px solid #22282B; radius 10px; shadow #22282B 3px 3px 0px 0px | bg #2D3438; text #F6EEDC; Roboto Condensed 700 16px; border 2px solid #BDB6A6; radius 10px; shadow #0C0F10 3px 3px 0px 0px |
| Main action button | bg #C8312B; text #F6EEDC; Roboto Condensed 700 18px; border 2px solid #22282B; radius 10px; shadow #22282B 3px 3px 0px 0px | bg #F0806F; text #22282B; Roboto Condensed 700 18px; border 2px solid #22282B; radius 10px; shadow #0C0F10 3px 3px 0px 0px |
| Chip | bg #FFFBF2; text #22282B; Roboto Condensed 700 14px; border 2px solid #22282B; radius 999px | bg #2D3438; text #F6EEDC; Roboto Condensed 700 14px; border 2px solid #BDB6A6; radius 999px |
| Chip, active | bg #22282B; text #F6EEDC; Roboto Condensed 700 14px; border 2px solid #22282B; radius 999px | bg #F6EEDC; text #22282B; Roboto Condensed 700 14px; border 2px solid #BDB6A6; radius 999px |
| FAB (+) | bg #C8312B; text #F6EEDC; Roboto Condensed 400 16px; border 2px solid #22282B; radius 50%; shadow #EDB443 4px 4px 0px 0px | bg #F0806F; text #22282B; Roboto Condensed 400 16px; border 2px solid #22282B; radius 50%; shadow #EDB443 4px 4px 0px 0px |
| Input field | bg #FFFBF2; text #22282B; Roboto Condensed 400 16px; border 2px solid #22282B; radius 10px | bg #2D3438; text #F6EEDC; Roboto Condensed 400 16px; border 2px solid #BDB6A6; radius 10px |
| Status badge (e.g. offen) | text #8A5A0E; Roboto Condensed 700 11px; CAPS +0.88px; border 2px solid #8A5A0E; radius 6px | text #EDB443; Roboto Condensed 700 11px; CAPS +0.88px; border 2px solid #EDB443; radius 6px |
| Status badge, overdue | bg #C8312B; text #F6EEDC; Roboto Condensed 700 11px; CAPS +0.88px; border 2px solid #C8312B; radius 6px | bg #C8312B; text #F6EEDC; Roboto Condensed 700 11px; CAPS +0.88px; border 2px solid #C8312B; radius 6px |
| Bottom navigation | bg #FFFBF2; text #22282B; Roboto Condensed 400 16px; border 2px solid #22282B | bg #2D3438; text #F6EEDC; Roboto Condensed 400 16px; border 2px solid #BDB6A6 |
| Nav, active item | bg #EDB443; text #22282B; Roboto Condensed 700 12px; radius 999px | bg #EDB443; text #22282B; Roboto Condensed 700 12px; radius 999px |
| Initials tile | bg #22282B; text #F6EEDC; Titan One 400 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px | bg #22282B; text #F6EEDC; Titan One 400 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px |
| Greeting line | text #C8312B; Yellowtail 400 26px | text #C8312B; Yellowtail 400 26px |

### Schutzraum (`SCHUTZRAUM`)

Fonts in the mock-up: Passion One, Roboto Condensed, Saira Condensed, Share Tech Mono, Titan One.  
Decoration: Bar: plain green radial gradient, no frame/bolts (Claas 17.12.); title Passion One, yellow, skewed -10°. Small labels as steel plaques (grey gradient, white text). Main button: inset 5 px yellow bottom bar. FAB: yellow ring + dotted blue gear edge.

| Element | Light (hell) | Dark (dunkel) |
|---|---|---|
| Screen (bg / text / body font) | bg #EDE6D3; text #1B2430; Saira Condensed 500 17px | bg #10161D; text #EDE6D3; Saira Condensed 500 17px |
| Top bar | bg radial-gradient(at 50% 30%, #2A5E4A, #1F4A3A 70%); text #F6EEDC; Saira Condensed 500 17px | bg radial-gradient(at 50% 30%, #2A5E4A, #1F4A3A 70%); text #F6EEDC; Saira Condensed 500 17px |
| Top-bar title | text #FFD100; Passion One 700 27px; text-shadow #0E2A20 2px 2px 0px; transform matrix(1, 0, -0.176327, 1, 0, 0) | text #FFD100; Passion One 700 27px; text-shadow #0E2A20 2px 2px 0px; transform matrix(1, 0, -0.176327, 1, 0, 0) |
| Section heading | text #004B87; Passion One 700 23px | text #8FC1FF; Passion One 700 23px |
| Card | bg #F8F3E6; text #1B2430; Saira Condensed 500 17px; border 3px solid #004B87; radius 8px; shadow #FFD100 0px -5px 0px 0px inset, #1B2430@0.2 3px 3px 0px 0px | bg #1B2430; text #EDE6D3; Saira Condensed 500 17px; border 3px solid #2A6CB0; radius 8px; shadow #FFD100 0px -5px 0px 0px inset, #EDE6D3@0.2 3px 3px 0px 0px |
| Key figure card | bg #F8F3E6; text #1B2430; Saira Condensed 500 17px; border 3px solid #004B87; radius 8px; shadow #FFD100 0px -5px 0px 0px inset, #1B2430@0.2 3px 3px 0px 0px | bg #1B2430; text #EDE6D3; Saira Condensed 500 17px; border 3px solid #2A6CB0; radius 8px; shadow #FFD100 0px -5px 0px 0px inset, #EDE6D3@0.2 3px 3px 0px 0px |
| Overdue card | bg #BE3A14; text #FFFFFF; Saira Condensed 500 17px; border 3px solid #1B2430; radius 8px; shadow #FFFFFF 0px 0px 0px 1px inset, #1B2430@0.2 3px 3px 0px 0px | bg #BE3A14; text #FFFFFF; Saira Condensed 500 17px; border 3px solid #BE3A14; radius 8px; shadow #2A3644 0px 0px 0px 1px inset, #000000@0.4 3px 3px 0px 0px |
| Big figure | text #1B2430; Share Tech Mono 500 22px | text #EDE6D3; Share Tech Mono 500 22px |
| Amounts in lists | text #1B2430; Share Tech Mono 500 17px | text #EDE6D3; Share Tech Mono 500 17px |
| Small label | bg linear-gradient(#6A737C, #4A525A); text #FFFFFF; Saira Condensed 700 11px; CAPS +1.1px; radius 3px | bg linear-gradient(#5A636C, #8A9098); text #FFFFFF; Saira Condensed 700 11px; CAPS +1.1px; radius 3px |
| Button | bg #F8F3E6; text #1B2430; Passion One 400 18px; border 3px solid #4A525A; radius 8px; shadow #1B2430@0.2 3px 3px 0px 0px | bg #1B2430; text #EDE6D3; Passion One 400 18px; border 3px solid #8A9098; radius 8px; shadow #EDE6D3@0.2 3px 3px 0px 0px |
| Main action button | bg #004B87; text #FFD100; Passion One 400 18px; border 3px solid #002E54; radius 8px; shadow #FFD100 0px -5px 0px 0px inset, #1B2430@0.2 3px 3px 0px 0px | bg #2A6CB0; text #FFD100; Passion One 400 18px; border 3px solid #0B2440; radius 8px; shadow #FFD100 0px -5px 0px 0px inset, #EDE6D3@0.2 3px 3px 0px 0px |
| Chip | bg #F8F3E6; text #1B2430; Saira Condensed 700 13px; CAPS +0.78px; border 2px solid #4A525A; radius 6px | bg #1B2430; text #EDE6D3; Saira Condensed 700 13px; CAPS +0.78px; border 2px solid #8A9098; radius 6px |
| Chip, active | bg #004B87; text #FFD100; Saira Condensed 700 13px; CAPS +0.78px; border 2px solid #002E54; radius 6px | bg #2A6CB0; text #FFD100; Saira Condensed 700 13px; CAPS +0.78px; border 2px solid #0B2440; radius 6px |
| FAB (+) | bg #004B87; text #FFD100; Saira Condensed 500 17px; border 3px solid #FFD100; radius 50% | bg #2A6CB0; text #FFD100; Saira Condensed 500 17px; border 3px solid #FFD100; radius 50% |
| Input field | bg #F8F3E6; text #1B2430; Roboto Condensed 400 16px; border 3px solid #4A525A; radius 6px | bg #1B2430; text #EDE6D3; Roboto Condensed 400 16px; border 3px solid #8A9098; radius 6px |
| Status badge (e.g. offen) | text #9A4A00; Saira Condensed 700 11px; CAPS +0.88px; border 2px solid #9A4A00; radius 4px | text #F0A040; Saira Condensed 700 11px; CAPS +0.88px; border 2px solid #F0A040; radius 4px |
| Status badge, overdue | bg #BE3A14; text #FFFFFF; Saira Condensed 700 11px; CAPS +0.88px; border 2px solid #BE3A14; radius 4px | bg #BE3A14; text #FFFFFF; Saira Condensed 700 11px; CAPS +0.88px; border 2px solid #BE3A14; radius 4px |
| Bottom navigation | bg #004B87; text #1B2430; Saira Condensed 500 17px; border 4px solid #FFD100 | bg #2A6CB0; text #EDE6D3; Saira Condensed 500 17px; border 4px solid #FFD100 |
| Nav, active item | bg #FFD100; text #004B87; Saira Condensed 700 11px; CAPS +0.66px; radius 999px | bg #FFD100; text #8FC1FF; Saira Condensed 700 11px; CAPS +0.66px; radius 999px |
| Initials tile | bg #22282B; text #F6EEDC; Titan One 500 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px | bg #22282B; text #F6EEDC; Titan One 500 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px |
| Greeting line | text #BE3A14; Passion One 700 21px | text #FF6B4A; Passion One 700 21px |

### Werk 17 (`WERK_17`)

Fonts in the mock-up: Roboto Condensed, Saira Condensed, Saira Stencil One, Share Tech Mono.  
Decoration: Bar: steel gradient + 8 px hazard stripes (-45°, Mustard/black) below, both looks. Cards: steel plate with 4 rivets (2 px dots, 9 px from corners), hard 3 px black shadow. Greeting in Saira Stencil One (large only). Figures in Share Tech Mono.

| Element | Light (hell) | Dark (dunkel) |
|---|---|---|
| Screen (bg / text / body font) | bg #ECEDEE; text #1C1F23; Saira Condensed 500 17px | bg #121417; text #E8E4DC; Saira Condensed 500 17px |
| Top bar | bg linear-gradient(#2A2E33, #1C1F23); text #F6EEDC; Saira Condensed 500 17px; below: repeating-linear-gradient(-45deg, #E5A910 0px, #E5A910 8px, #121417 8px, #121417 16px) | bg linear-gradient(#2A2E33, #1C1F23); text #F6EEDC; Saira Condensed 500 17px; below: repeating-linear-gradient(-45deg, #E5A910 0px, #E5A910 8px, #121417 8px, #121417 16px) |
| Top-bar title | text #E8E4DC; Saira Condensed 800 23px; CAPS +1.38px | text #F6EEDC; Saira Condensed 800 23px; CAPS +1.38px |
| Section heading | text #1C1F23; Saira Condensed 800 21px; CAPS +0.63px | text #E8E4DC; Saira Condensed 800 21px; CAPS +0.63px |
| Card | bg radial-gradient(circle at 9px 9px, #8A9098 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) 9px, #8A9098 2px, #000000@0 2.6px), radial-gradient(circle at 9px calc(100% - 9px), #8A9098 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) calc(100% - 9px), #8A9098 2px, #000000@0 2.6px), linear-gradient(#F4F5F6, #FFFFFF); text #1C1F23; Saira Condensed 500 17px; border 2px solid #B07F00; radius 4px; shadow #FFFFFF@0.06 0px 1px 0px 0px inset, #000000 3px 3px 0px 0px | bg radial-gradient(circle at 9px 9px, #6C727A 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) 9px, #6C727A 2px, #000000@0 2.6px), radial-gradient(circle at 9px calc(100% - 9px), #6C727A 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) calc(100% - 9px), #6C727A 2px, #000000@0 2.6px), linear-gradient(#24282D, #1C1F23); text #E8E4DC; Saira Condensed 500 17px; border 2px solid #E5A910; radius 4px; shadow #FFFFFF@0.06 0px 1px 0px 0px inset, #000000 3px 3px 0px 0px |
| Key figure card | bg radial-gradient(circle at 9px 9px, #8A9098 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) 9px, #8A9098 2px, #000000@0 2.6px), radial-gradient(circle at 9px calc(100% - 9px), #8A9098 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) calc(100% - 9px), #8A9098 2px, #000000@0 2.6px), linear-gradient(#F4F5F6, #FFFFFF); text #1C1F23; Saira Condensed 500 17px; border 2px solid #B07F00; radius 4px; shadow #FFFFFF@0.06 0px 1px 0px 0px inset, #000000 3px 3px 0px 0px | bg radial-gradient(circle at 9px 9px, #6C727A 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) 9px, #6C727A 2px, #000000@0 2.6px), radial-gradient(circle at 9px calc(100% - 9px), #6C727A 2px, #000000@0 2.6px), radial-gradient(circle at calc(100% - 9px) calc(100% - 9px), #6C727A 2px, #000000@0 2.6px), linear-gradient(#24282D, #1C1F23); text #E8E4DC; Saira Condensed 500 17px; border 2px solid #E5A910; radius 4px; shadow #FFFFFF@0.06 0px 1px 0px 0px inset, #000000 3px 3px 0px 0px |
| Overdue card | bg #FF6B00; text #121417; Saira Condensed 500 17px; border 2px solid #FF6B00; radius 4px; shadow #FFFFFF@0.06 0px 1px 0px 0px inset, #000000 3px 3px 0px 0px | bg #FF6B00; text #121417; Saira Condensed 500 17px; border 2px solid #FF6B00; radius 4px; shadow #FFFFFF@0.06 0px 1px 0px 0px inset, #000000 3px 3px 0px 0px |
| Big figure | text #1C1F23; Share Tech Mono 400 22px | text #E8E4DC; Share Tech Mono 400 22px |
| Amounts in lists | text #1C1F23; Share Tech Mono 400 17px | text #E8E4DC; Share Tech Mono 400 17px |
| Small label | text #7A5A00; Share Tech Mono 400 12px; CAPS +1.2px | text #E5A910; Share Tech Mono 400 12px; CAPS +1.2px |
| Button | text #7A5A00; Saira Condensed 800 16px; CAPS +1.28px; border 2px solid #B07F00; radius 2px | text #E5A910; Saira Condensed 800 16px; CAPS +1.28px; border 2px solid #E5A910; radius 2px |
| Main action button | bg #FF6B00; text #121417; Saira Condensed 800 18px; CAPS +1.44px; border 2px solid #FF6B00; radius 2px; shadow #000000 3px 3px 0px 0px | bg #FF6B00; text #121417; Saira Condensed 800 18px; CAPS +1.44px; border 2px solid #FF6B00; radius 2px; shadow #000000 3px 3px 0px 0px |
| Chip | bg #FFFFFF; text #1C1F23; Saira Condensed 700 13px; CAPS +0.65px; border 2px solid #9AA0A7; radius 2px | bg #1C1F23; text #E8E4DC; Saira Condensed 700 13px; CAPS +0.65px; border 2px solid #3A3F46; radius 2px |
| Chip, active | bg #FF6B00; text #121417; Saira Condensed 700 13px; CAPS +0.65px; border 2px solid #FF6B00; radius 2px | bg #FF6B00; text #121417; Saira Condensed 700 13px; CAPS +0.65px; border 2px solid #FF6B00; radius 2px |
| FAB (+) | bg #FF6B00; text #121417; Saira Condensed 500 17px; border 2px solid #ECEDEE; radius 6px; shadow #B07F00 3px 3px 0px 0px | bg #FF6B00; text #121417; Saira Condensed 500 17px; border 2px solid #121417; radius 6px; shadow #E5A910 3px 3px 0px 0px |
| Input field | bg #ECEDEE; text #1C1F23; Roboto Condensed 400 16px; border 2px solid #8A9098; radius 2px | bg #121417; text #E8E4DC; Roboto Condensed 400 16px; border 2px solid #6C727A; radius 2px |
| Status badge (e.g. offen) | text #7A5A00; Share Tech Mono 400 11px; CAPS +0.88px; border 2px solid #7A5A00; radius 2px | text #E5A910; Share Tech Mono 400 11px; CAPS +0.88px; border 2px solid #E5A910; radius 2px |
| Status badge, overdue | bg #FF6B00; text #121417; Share Tech Mono 400 11px; CAPS +0.88px; border 2px solid #FF6B00; radius 2px | bg #FF6B00; text #121417; Share Tech Mono 400 11px; CAPS +0.88px; border 2px solid #FF6B00; radius 2px |
| Bottom navigation | bg #FFFFFF; text #1C1F23; Saira Condensed 500 17px; shadow #D5D8DC 0px -4px 0px 0px | bg #1C1F23; text #E8E4DC; Saira Condensed 500 17px; shadow #2A2E33 0px -4px 0px 0px |
| Nav, active item | bg #FF6B00; text #121417; Saira Condensed 700 12px; CAPS +0.6px; radius 3px | bg #FF6B00; text #121417; Saira Condensed 700 12px; CAPS +0.6px; radius 3px |
| Initials tile | bg #D5D8DC; text #A84300; Saira Stencil One 500 24px; border 2px solid #8A9098; radius 4px; shadow #6FA8DC 4px 4px 0px 0px | bg #2A2E33; text #FF6B00; Saira Stencil One 500 24px; border 2px solid #6C727A; radius 4px; shadow #6FA8DC 4px 4px 0px 0px |
| Greeting line | text #A84300; Saira Stencil One 500 30px; CAPS | text #FF6B00; Saira Stencil One 500 30px; CAPS |

### Anstoß (`ANSTOSS`)

Fonts in the mock-up: Exo 2, Roboto Condensed, Teko, Titan One, Titillium Web.  
Decoration: Bar: navy gradient with three slanted speed stripes (cyan/green/pink) at the right, navy in both looks. Headings/title: gold gradient text (keep a plain text layer for accessibility). Cards: gradient border cyan→pink. First KPI card = gold 'player card'. Chips skewed -10°. FAB: rotated square (diamond). Glow only in dark.

| Element | Light (hell) | Dark (dunkel) |
|---|---|---|
| Screen (bg / text / body font) | bg radial-gradient(80% 30% at 50% 0px, #C9D8F5@0.533, #000000@0), none; text #0A1126; Titillium Web 400 16px | bg radial-gradient(80% 30% at 50% 0px, #1E3A7A@0.533, #000000@0), none; text #FFFFFF; Titillium Web 400 16px |
| Top bar | bg linear-gradient(#14224A, #0A1126); text #FFFFFF; Titillium Web 400 16px; bottom line 2px #00697F; shadow #000000@0 0px 0px 0px 0px | bg linear-gradient(105deg, #000000@0 80%, #00E5FF 80.3%, #00E5FF 81.3%, #000000@0 81.6%, #000000@0 83.5%, #10B981 83.8%, #10B981 84.5%, #000000@0 84.8%, #000000@0 86.6%, #FF007A 86.9%, #FF007A 87.5%, #000000@0 87.8%), linear-gradient(#14224A, #0A1126); text #F6EEDC; Titillium Web 400 16px; bottom line 2px #00E5FF; shadow #00E5FF@0.4 0px 0px 14px 0px |
| Top-bar title | bg linear-gradient(#FFF4C2, #F3B61F 50%, #B07A0A); Exo 2 900 italic 22px; CAPS +0.22px | bg linear-gradient(#FFF4C2, #F3B61F 50%, #B07A0A); Exo 2 900 italic 22px; CAPS +0.22px |
| Section heading | bg linear-gradient(#FFF4C2, #F3B61F 50%, #B07A0A); Exo 2 900 italic 22px; CAPS | bg linear-gradient(#FFF4C2, #F3B61F 50%, #B07A0A); Exo 2 900 italic 22px; CAPS |
| Card | bg linear-gradient(160deg, #FFE58A, #F3B61F 45%, #B07A0A), linear-gradient(120deg, #FFF4C2, #8A5E08); text #0A1126; Titillium Web 400 16px; border 2px solid; radius 12px | bg linear-gradient(160deg, #FFE58A, #F3B61F 45%, #B07A0A), linear-gradient(120deg, #FFF4C2, #8A5E08); text #0A1126; Titillium Web 400 16px; border 2px solid; radius 12px |
| Key figure card | bg linear-gradient(160deg, #FFE58A, #F3B61F 45%, #B07A0A), linear-gradient(120deg, #FFF4C2, #8A5E08); text #0A1126; Titillium Web 400 16px; border 2px solid; radius 12px | bg linear-gradient(160deg, #FFE58A, #F3B61F 45%, #B07A0A), linear-gradient(120deg, #FFF4C2, #8A5E08); text #0A1126; Titillium Web 400 16px; border 2px solid; radius 12px |
| Overdue card | bg linear-gradient(160deg, #C8004A, #8E0035), linear-gradient(120deg, #E0609A, #C8004A); text #FFFFFF; Titillium Web 400 16px; border 2px solid #C8004A; radius 12px | bg linear-gradient(160deg, #FF2E95, #B00056), linear-gradient(120deg, #FF8AC4, #FF007A); text #FFFFFF; Titillium Web 400 16px; border 2px solid #FF007A; radius 12px |
| Big figure | text #0A1126; Teko 600 36px | text #0A1126; Teko 600 36px |
| Amounts in lists | text #0A1126; Teko 500 22px | text #FFFFFF; Teko 500 22px |
| Small label | text #3A2A00; Exo 2 800 italic 12px; CAPS +0.96px | text #3A2A00; Exo 2 800 italic 12px; CAPS +0.96px |
| Button | bg #FFFFFF; text #00697F; Exo 2 800 italic 15px; CAPS +0.45px; border 2px solid #00697F; radius 10px; shadow #000000@0 0px 0px 0px 0px | bg #0D1530; text #00E5FF; Exo 2 800 italic 15px; CAPS +0.45px; border 2px solid #00E5FF; radius 10px; shadow #00E5FF@0.267 0px 0px 10px 0px |
| Main action button | bg linear-gradient(#FFE58A, #F3B61F 50%, #C98A0A); text #0A1126; Exo 2 800 italic 18px; CAPS +0.54px; border 2px solid #FFF4C2; radius 10px; shadow #000000@0 0px 0px 0px 0px | bg linear-gradient(#FFE58A, #F3B61F 50%, #C98A0A); text #0A1126; Exo 2 800 italic 18px; CAPS +0.54px; border 2px solid #FFF4C2; radius 10px; shadow #F3B61F@0.467 0px 0px 16px 0px |
| Chip | bg #FFFFFF; text #0A1126; Exo 2 700 italic 12px; CAPS; border 2px solid #B8C4DC; radius 8px | bg #0D1530; text #FFFFFF; Exo 2 700 italic 12px; CAPS; border 2px solid #22305A; radius 8px |
| Chip, active | bg linear-gradient(#FFE58A, #F3B61F); text #0A1126; Exo 2 700 italic 12px; CAPS; border 2px solid #FFF4C2; radius 8px | bg linear-gradient(#FFE58A, #F3B61F); text #0A1126; Exo 2 700 italic 12px; CAPS; border 2px solid #FFF4C2; radius 8px |
| FAB (+) | bg linear-gradient(#2AA3BA, #00879E); text #0A1126; Titillium Web 400 16px; border 2px solid #0A1126; radius 16px; shadow #000000@0 0px 0px 0px 0px; transform matrix(0.707107, 0.707107, -0.707107, 0.707107, 0, 0) | bg linear-gradient(#5FF2FF, #00B8D4); text #0A1126; Titillium Web 400 16px; border 2px solid #FFFFFF; radius 16px; shadow #00E5FF@0.667 0px 0px 18px 0px; transform matrix(0.707107, 0.707107, -0.707107, 0.707107, 0, 0) |
| Input field | bg #FFFFFF; text #0A1126; Roboto Condensed 400 16px; border 2px solid #B8C4DC; radius 10px | bg #0D1530; text #FFFFFF; Roboto Condensed 400 16px; border 2px solid #22305A; radius 10px |
| Status badge (e.g. offen) | text #8A5E08; Exo 2 800 italic 11px; CAPS +0.88px; border 2px solid #8A5E08; radius 6px | text #F3B61F; Exo 2 800 italic 11px; CAPS +0.88px; border 2px solid #F3B61F; radius 6px |
| Status badge, overdue | bg #C8004A; text #FFFFFF; Exo 2 800 italic 11px; CAPS +0.88px; border 2px solid #C8004A; radius 6px | bg #FF007A; text #FFFFFF; Exo 2 800 italic 11px; CAPS +0.88px; border 2px solid #FF007A; radius 6px |
| Bottom navigation | bg #FFFFFF; text #0A1126; Titillium Web 400 16px; border 2px solid #B8C4DC | bg #0D1530; text #FFFFFF; Titillium Web 400 16px; border 2px solid #22305A |
| Nav, active item | bg linear-gradient(#FFE58A, #F3B61F); text #0A1126; Exo 2 700 italic 11px; CAPS; radius 999px | bg linear-gradient(#FFE58A, #F3B61F); text #0A1126; Exo 2 700 italic 11px; CAPS; radius 999px |
| Initials tile | bg #22282B; text #F6EEDC; Titan One 400 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px | bg #22282B; text #F6EEDC; Titan One 400 24px; border 2px solid #22282B; radius 12px; shadow #6FA8DC 4px 4px 0px 0px |
| Greeting line | text #00697F; Exo 2 800 italic 17px; CAPS +1.02px | text #00E5FF; Exo 2 800 italic 17px; CAPS +1.02px |

### Neon Nights (`NEON_NIGHTS`)

Fonts in the mock-up: Monoton, Rajdhani, Roboto Condensed.  
Decoration: Everything is a 'tube': 2 px coloured outline; glow (0 0 10–18 px) in dark only, one glow per element; greeting in Monoton (≥ 32 px only, never data).

| Element | Light (hell) | Dark (dunkel) |
|---|---|---|
| Screen (bg / text / body font) | bg #F7F3FC; text #1E0B36; Rajdhani 500 17px | bg #12002B; text #FFF1F8; Rajdhani 500 17px |
| Top bar | bg #F7F3FC; text #F6EEDC; Rajdhani 500 17px; bottom line 2px #C2185B; shadow #000000@0 0px 2px 14px 0px | bg #12002B; text #F6EEDC; Rajdhani 500 17px; bottom line 2px #FF2E97; shadow #FF2E97@0.55 0px 2px 14px 0px |
| Top-bar title | text #1E0B36; Rajdhani 700 21px; CAPS +2.52px; text-shadow #18E0FF@0.8 0px 0px 8px | text #FFF1F8; Rajdhani 700 21px; CAPS +2.52px; text-shadow #18E0FF@0.8 0px 0px 8px |
| Section heading | text #1E0B36; Rajdhani 700 22px | text #FFF1F8; Rajdhani 700 22px |
| Card | bg #FFFFFF; text #1E0B36; Rajdhani 500 17px; border 2px solid #6A2BC2; radius 14px; shadow #000000@0 0px 0px 0px 0px | bg #1E0645; text #FFF1F8; Rajdhani 500 17px; border 2px solid #18E0FF; radius 14px; shadow #18E0FF@0.45 0px 0px 14px 0px |
| Key figure card | bg #FFFFFF; text #1E0B36; Rajdhani 500 17px; border 2px solid #6A2BC2; radius 14px; shadow #000000@0 0px 0px 0px 0px | bg #1E0645; text #FFF1F8; Rajdhani 500 17px; border 2px solid #18E0FF; radius 14px; shadow #18E0FF@0.45 0px 0px 14px 0px |
| Overdue card | bg #D6116E; text #FFFFFF; Rajdhani 500 17px; border 2px solid #D6116E; radius 14px | bg #D6116E; text #FFFFFF; Rajdhani 500 17px; border 2px solid #D6116E; radius 14px; shadow #FF2E97@0.5 0px 0px 14px 0px |
| Big figure | text #1E0B36; Rajdhani 700 24px | text #FFF1F8; Rajdhani 700 24px |
| Amounts in lists | text #1E0B36; Rajdhani 700 17px | text #FFF1F8; Rajdhani 700 17px |
| Small label | text #6A2BC2; Rajdhani 700 12px; CAPS +1.68px | text #18E0FF; Rajdhani 700 12px; CAPS +1.68px |
| Button | text #6A2BC2; Rajdhani 700 15px; CAPS +1.5px; border 2px solid #6A2BC2; radius 12px | text #18E0FF; Rajdhani 700 15px; CAPS +1.5px; border 2px solid #18E0FF; radius 12px |
| Main action button | bg #C2185B; text #FFFFFF; Rajdhani 700 18px; CAPS +1.8px; border 2px solid #C2185B; radius 12px; shadow #000000@0 0px 0px 0px 0px | bg #FF2E97; text #12002B; Rajdhani 700 18px; CAPS +1.8px; border 2px solid #FF2E97; radius 12px; shadow #FF2E97@0.6 0px 0px 16px 0px |
| Chip | text #1E0B36; Rajdhani 700 14px; border 2px solid #CDBDE6; radius 999px | text #FFF1F8; Rajdhani 700 14px; border 2px solid #3B1673; radius 999px |
| Chip, active | text #6A2BC2; Rajdhani 700 14px; border 2px solid #6A2BC2; radius 999px; shadow #000000@0 0px 0px 0px 0px | text #18E0FF; Rajdhani 700 14px; border 2px solid #18E0FF; radius 999px; shadow #18E0FF@0.5 0px 0px 10px 0px |
| FAB (+) | bg #C2185B; text #FFFFFF; Rajdhani 500 17px; border 2px solid #C2185B; radius 50%; shadow #000000@0 0px 0px 0px 0px | bg #FF2E97; text #12002B; Rajdhani 500 17px; border 2px solid #FF2E97; radius 50%; shadow #FF2E97@0.7 0px 0px 18px 0px |
| Input field | bg #FFFFFF; text #1E0B36; Roboto Condensed 400 16px; border 2px solid #CDBDE6; radius 12px | bg #1E0645; text #FFF1F8; Roboto Condensed 400 16px; border 2px solid #3B1673; radius 12px |
| Status badge (e.g. offen) | text #8A5A0E; Rajdhani 700 12px; CAPS +0.96px; border 2px solid #8A5A0E; radius 999px | text #FFD23D; Rajdhani 700 12px; CAPS +0.96px; border 2px solid #FFD23D; radius 999px |
| Status badge, overdue | bg #D6116E; text #FFFFFF; Rajdhani 700 12px; CAPS +0.96px; border 2px solid #D6116E; radius 999px | bg #D6116E; text #FFFFFF; Rajdhani 700 12px; CAPS +0.96px; border 2px solid #D6116E; radius 999px |
| Bottom navigation | bg #F7F3FC; text #1E0B36; Rajdhani 500 17px; border 2px solid #CDBDE6 | bg #12002B; text #FFF1F8; Rajdhani 500 17px; border 2px solid #3B1673 |
| Nav, active item | text #6A2BC2; Rajdhani 700 12px; radius 999px; shadow #000000@0 0px 0px 0px 0px inset, #000000@0 0px 0px 0px 0px | text #18E0FF; Rajdhani 700 12px; radius 999px; shadow #18E0FF 0px 0px 0px 2px inset, #18E0FF@0.5 0px 0px 10px 0px |
| Initials tile | bg #FFFFFF; text #6A2BC2; Rajdhani 700 24px; border 2px solid #6A2BC2; radius 50%; shadow #6FA8DC 4px 4px 0px 0px | bg #12002B; text #18E0FF; Rajdhani 700 24px; border 2px solid #18E0FF; radius 50%; shadow #6FA8DC 4px 4px 0px 0px |
| Greeting line | text #C2185B; Monoton 500 34px; text-shadow #FF2E97@0.7 0px 0px 12px | text #FF2E97; Monoton 500 34px; text-shadow #FF2E97@0.7 0px 0px 12px |