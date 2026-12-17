"""Builds the Drive-In brand guide: drive-in/index.html and drive-in/logos/*.svg.

Run:  python3 brand/tools/build_guide.py
Then: node brand/tools/render.js   (PNG exports + PDF)
"""
import html
import os
import marks
from marks import C, MODULES, COMPANY

OUT = os.path.join(marks.HERE, "..", "drive-in")
FILES = marks.all_files()


# ---------------------------------------------------------------- colour maths
def lum(h):
    h = h.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    c = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def ratio(a, b):
    la, lb = sorted([lum(a), lum(b)], reverse=True)
    return (la + 0.05) / (lb + 0.05)


def rgb(h):
    h = h.lstrip("#")
    return [int(h[i:i + 2], 16) for i in (0, 2, 4)]


def cmyk(h):
    r_, g, b = [v / 255 for v in rgb(h)]
    k = 1 - max(r_, g, b)
    if k >= 1:
        return "0 0 0 100"
    return " ".join(str(round(v * 100)) for v in [(1 - r_ - k) / (1 - k), (1 - g - k) / (1 - k), (1 - b - k) / (1 - k), k])


def grade(rt, large_only=False):
    if rt >= 4.5:
        return f"{rt:.1f}:1 · AA", "ok"
    if rt >= 3:
        return f"{rt:.1f}:1 · large/graphics", "warn"
    return f"{rt:.1f}:1 · decor only", "bad"


# ---------------------------------------------------------------- helpers
def inline(name, cls=""):
    s = FILES[name]
    return s.replace("<svg ", f'<svg class="{cls}" ', 1) if cls else s


def esc(t):
    return html.escape(t)


def head(no, title, lead=""):
    l = f'<p class="lead">{lead}</p>' if lead else ""
    return f'<div class="no">No. {no}</div><h1>{title}</h1><div class="stripe"><i></i><i></i></div>{l}'


def page(body, cls="", footer=True, label=""):
    f = ""
    if footer:
        f = (f'<footer><span>{label}</span><b>Intern · Entwurf</b>'
             f'{inline("coors-software-lockup-light", "flogo")}</footer>')
    return f'<section class="page {cls}">{body}{f}</section>'


def notes(items, cols=2):
    out = "".join(f'<div><b>{t}.</b><p>{d}</p></div>' for t, d in items)
    return f'<div class="notes c{cols}">{out}</div>'


def logo_card(name, title, dark=False, h=78):
    bg = "dk" if dark else "lt"
    return (f'<figure class="lc"><div class="art {bg}">{inline(name)}</div>'
            f'<figcaption><b>{title}</b><code><a href="logos/{name}.svg">{name}</a> · '
            f'<a href="logos/{name}.svg">SVG</a> · <a href="logos/png/{name}.png">PNG</a></code></figcaption></figure>'
            ).replace('<svg ', f'<svg style="height:{h}px" ', 1)


# ---------------------------------------------------------------- pages
pages = []

# Cover --------------------------------------------------------------------
marks_row = (inline("chc-solutions-mark-light") + inline("coors-software-mark-light")
             + inline("coors-advisory-mark-light") + inline("kontor-icon"))
pages.append(page(f"""
<div class="race big"></div><div class="checks cover-ck"></div>
<div class="palms">{''.join(f'<svg viewBox="0 0 40 48" class="pm {p}">{marks.palm(0, 0)}</svg>' for p in ('tl', 'tr', 'bl', 'br'))}</div>
<div class="cover-hero">{inline("kontor-hero-light")}</div>
<div class="cover-text">
  <div class="no">Brand guidelines</div>
  <h1 class="display">Coors · CHC<br>Brand System</h1>
  <p class="lead">One family of marks for CHC Solutions, Coors Software, Coors Advisory and Kontor — warm, a little nostalgic, and built to last like a good diner sign.</p>
  <p class="meta">Drive-In · Version 4.0 · December 2026</p>
</div>
<div class="cover-marks">{marks_row}</div>
<ol class="toc"><li>Brand architecture</li><li>Logos</li><li>Colour</li><li>Typography</li><li>Layout and elements</li><li>Kontor and its modules</li><li>The CHC seal</li><li>Mascot and illustration</li><li>Applications and voice</li></ol>""", "cover", footer=False))

# 01 Architecture ---------------------------------------------------------------
arch = [
    ("chc-solutions-lockup-light", "CHC Solutions", "chc-solutions.com",
     "Group / holding. Owner of the Coors companies; contracts across both, legal footer, investor and bank contact.",
     "Round seal with CC monogram", "Ketchup inner C facing the outer C"),
    ("coors-software-lockup-light", "Coors Software", "coors-software.com",
     "Develops, sells and supports Kontor and future products.", "Enamel plate around cs", "Ketchup bar and script"),
    ("coors-advisory-lockup-light", "Coors Advisory", "coors-advisory.com",
     "Consulting: change management (OCM), AI adoption, process work, Kontor implementations.",
     "Enamel plate around ca", "Palm bar and script"),
    ("kontor-lockup-light", "Kontor", "product of Coors Software",
     "The app: invoices, customers, stock and time — one platform with modules.",
     "Diner tile with K and four module stars", "All four module colours"),
]
cards = "".join(
    f'<div class="ac"><div class="art lt">{inline(n)}</div><h3>{t}</h3><div class="url">{u}</div><p>{d}</p>'
    f'<dl><dt>Mark</dt><dd>{m}</dd><dt>Accent</dt><dd>{a}</dd></dl></div>' for n, t, u, d, m, a in arch)
pages.append(page(head("01", "Brand architecture",
                       "Four names, three kinds of mark. The shape tells you what something is; the colour tells you which company.")
                  + f'<div class="g4 arch">{cards}</div>'
                  + notes([("Enamel plate = the Coors companies",
                            "A dark plate with a pin-line and two rivets frames the initials, like a sign over a workshop door. The bar under the letters names the company: Ketchup for Software, Palm for Advisory."),
                           ("Seal = the group",
                            "The CC monogram in a round seal belongs to CHC Solutions only. It never stands in for a Coors company."),
                           ("Tile = the product",
                            "Kontor and its modules are framed diner tiles on Asphalt. Kontor carries all four module colours; each module carries one."),
                           ("One endorsement line",
                            "Where the group must be named, add “Ein Unternehmen der CHC Solutions” under the Coors lockup — never place two logos side by side at the same size.")]),
                  label="Brand architecture"))

# 02 Logos ------------------------------------------------------------------------
pages.append(page(head("02", "Logos", "Every file is outlined artwork — no fonts needed. <b>SVG</b> for print and web, <b>PNG</b> for Office.")
                  + '<h2>Hero wordmark</h2><p class="sub">Kontor’s sign: the neon arrow, the three-layer wordmark and the banner. For covers, the website hero, the van and merchandise — at 60 mm / 320 px wide and up.</p>'
                  + '<div class="g2">' + logo_card("kontor-hero-light", "Kontor hero — on light", h=230)
                  + logo_card("kontor-hero-dark", "Kontor hero — on dark", True, h=230) + '</div>',
                  label="Logos"))
pages.append(page('<h2 class="top">Lockups</h2><div class="g2">'
                  + logo_card("coors-software-lockup-light", "Coors Software — on light")
                  + logo_card("coors-software-lockup-dark", "Coors Software — on dark", True)
                  + logo_card("coors-advisory-lockup-light", "Coors Advisory — on light")
                  + logo_card("coors-advisory-lockup-dark", "Coors Advisory — on dark", True)
                  + logo_card("chc-solutions-lockup-light", "CHC Solutions — on light", h=82)
                  + logo_card("chc-solutions-lockup-dark", "CHC Solutions — on dark", True, h=82)
                  + '</div>', label="Logos"))
pages.append(page('<div class="g2">'
                  + logo_card("kontor-lockup-light", "Kontor compact — on light", h=82)
                  + logo_card("kontor-lockup-dark", "Kontor compact — on dark", True, h=82)
                  + '</div><h2>Endorsed lockup</h2><p class="sub">For footers, legal pages and documents where the group must be named.</p><div class="g2">'
                  + logo_card("coors-software-endorsed-light", "Endorsed lockup — on light", h=96)
                  + logo_card("coors-software-endorsed-dark", "Endorsed lockup — on dark", True, h=96)
                  + '</div>', label="Logos"))
mk = "".join(logo_card(n, t, d, h=60) for n, t, d in [
    ("coors-software-mark-light", "Coors Software mark — light", False),
    ("coors-software-mark-dark", "Coors Software mark — dark", True),
    ("coors-advisory-mark-light", "Coors Advisory mark — light", False),
    ("coors-advisory-mark-dark", "Coors Advisory mark — dark", True),
    ("chc-solutions-mark-light", "CHC Solutions mark — light", False),
    ("chc-solutions-mark-dark", "CHC Solutions mark — dark", True)])
ic = "".join(logo_card(n, t, h=64) for n, t in [
    ("coors-software-icon", "Coors Software icon"), ("coors-advisory-icon", "Coors Advisory icon"),
    ("chc-solutions-icon", "CHC Solutions icon"), ("kontor-icon", "Kontor icon")])
pages.append(page(f'<h2 class="top">Marks</h2><div class="g6">{mk}</div><h2>App and avatar icons</h2><div class="g4">{ic}</div>',
                  label="Logos"))

# construction
cons_art = FILES["coors-software-lockup-light"].replace("<svg ", '<svg style="height:150px" ', 1)
pages.append(page(f"""<h2 class="top">Construction and use</h2>
<div class="cons"><div class="cz"><span class="t">0.2 H</span><span class="h">H</span><span class="q">½ H clear space</span><div class="ci">{cons_art}</div></div></div>"""
                  + notes([("Clear space", "Keep free space of half the plate height (½ H) on every side. Nothing — text, edges, photos, other logos — enters it."),
                           ("Minimum size", "Plate height at least 28 px on screen and 9 mm in print. Below that, use the Kontor icon on its Asphalt tile (the Android launcher icon is always the module mark, not the Kontor icon). The hero wordmark starts at 60 mm / 320 px wide."),
                           ("Construction", "Plate and word pair share one height H; gap 0.2 H. “Coors” in Titan One at 0.40 H on the plate’s centre line, the descriptor in Yellowtail at 0.36 H, set slightly in. The bar is 0.08 H high, square ends."),
                           ("Light and dark", "On Cream or Paper use the -light files (Asphalt plate, Cream letters). On Asphalt use the -dark files (Cream plate, Asphalt letters). The bar and script brighten on dark: Ketchup light, Palm light."),
                           ("Single colour", "Stamp, emboss, engraving, vinyl cut: everything in Asphalt, or everything in Cream on dark. The bar stays, in the same single colour."),
                           ("Hero layers", "Asphalt outline and drop shadow, Cream inline, Ketchup fill. Never drop a layer; in one colour, use the compact lockup instead.")]),
                  label="Logos"))

donts = ["Retype the wordmark or the cs / ca letters — always place the supplied files.",
         "Swap bar colours (Ketchup = Software, Palm = Advisory) or invent new ones.",
         "Put the plate on a company’s app tile without the Asphalt ground, or round it into a circle.",
         "Use the seal for a Coors company, or a plate for CHC Solutions.",
         "Put a logo on a busy photo or mid-tone; use an Asphalt or Cream panel.",
         "Stretch, rotate, add glows, bevels or gradients. The hero is flat print, not chrome.",
         "Use the hero wordmark for Coors Software or Coors Advisory — it is Kontor’s sign.",
         "Set body text in Titan One or Yellowtail.",
         "Let the mascot hold, lean on or point at a company logo."]
dsv = '<svg viewBox="0 0 24 24" class="no-ic"><circle cx="12" cy="12" r="10" fill="none" stroke="#A3241F" stroke-width="3"/><path d="M5 5 L19 19" stroke="#A3241F" stroke-width="3"/></svg>'
pages.append(page('<h2 class="top">Don’t</h2><div class="g3 donts">' + "".join(f'<div>{dsv}<p>{d}</p></div>' for d in donts) + '</div>',
                  label="Logos"))

# 03 Colour ---------------------------------------------------------------------
SW = [
    ("Asphalt", C["ink"], "Pantone 433 C (approx.)", "Primary ink and dark ground. Plates, tiles, outlines, headers, title slides, text on Cream."),
    ("Cream", C["cream"], "No ink: cream / ivory stock. Match by eye.", "Primary light ground. Pages, content slides, text on Asphalt."),
    ("Ketchup", C["red"], "Pantone 7626 C (approx.)", "Coors Software, Kontor, the CHC inner C. Bars, buttons (Cream text), stripes, headlines. Passes AA on Cream (4.6:1)."),
    ("Ketchup deep", C["red_deep"], "Pantone 7621 C (approx.)", "Small text and links on light grounds; script descriptor of Coors Software; errors."),
    ("Ketchup light", C["red_light"], "Screen only — use Ketchup in print", "Ketchup on Asphalt: links, bars, focus, script on dark. Screen only."),
    ("Mustard", C["mustard"], "Pantone 142 C (approx.)", "Neon arrow, banner tails, stars, rivets, pinstripes. Modules Einkauf, Lager. Graphic only on Cream — never text."),
    ("Palm", C["palm"], "Pantone 7741 C (approx.)", "Coors Advisory. Bars, palms, module Desktop-Begleiter. Text only from 24 px on Cream (3.8:1)."),
    ("Seafoam", C["seafoam"], "Pantone 7472 C (approx.)", "Module Branchenpakete; charts and topic coding. Graphic only on Cream."),
    ("Slate", C["slate"], "Pantone Cool Gray 11 C (approx.)", "Secondary text, descriptor lines, captions on light."),
    ("Dust", C["dust"], "Match from a swatch book", "Secondary text and descriptor lines on Asphalt."),
    ("Checker", C["check"], "Tint — 30 % Mustard + 10 % Asphalt", "Checkerboard floors, sunken areas, table stripes."),
    ("Line", C["line"], "—", "Hairlines and card borders on Cream."),
]


def swatch(n, h, p, use):
    dark_text = lum(h) > 0.3
    tc = C["ink"] if dark_text else C["cream"]
    r_, g, b = rgb(h)
    return (f'<div class="sw"><div class="chip" style="background:{h};color:{tc}"><b>{n}</b><span>{h}</span></div>'
            f'<dl><dt>HEX</dt><dd><button data-c="{h}">{h}</button></dd><dt>RGB</dt><dd><button data-c="{r_} {g} {b}">{r_} {g} {b}</button></dd>'
            f'<dt>CMYK</dt><dd><button data-c="{cmyk(h)}">{cmyk(h)}</button></dd><dt>Print</dt><dd>{p}</dd></dl><p>{use}</p></div>')


pages.append(page(head("03", "Colour", "Asphalt and Cream carry the identity; Ketchup and Palm say which company; Mustard is the neon. Click any value to copy it. Pantone references are approximations — confirm against a physical swatch before ordering print.")
                  + '<div class="g3 sws">' + "".join(swatch(*s) for s in SW[:6]) + '</div>', label="Colour"))


# module colours (screen only, graphic use: tile frames, chips, bars)
modstrip = '<h2>Module colours</h2><p class="sub">Screen colours for tile frames, chips and bars only — never text. Tile frames in Ketchup, Cherry, Sky, Tangerine, Seafoam, Palm, Mustard, Grape.</p><div class="mstrip">' + "".join(
    f'<span style="background:{h};color:{C["ink"] if lum(h) > 0.25 else C["cream"]}"><b>{n}</b>{h}</span>' for n, h in [("Ketchup", C["red"]), ("Cherry", C["cherry"]), ("Sky", C["sky"]), ("Tangerine", C["tangerine"]), ("Seafoam", C["seafoam"]), ("Palm", C["palm"]), ("Mustard", C["mustard"]), ("Grape", C["grape"])]) + '</div>'

# proportion + contrast
prop = (f'<div class="prop"><span style="flex:62;background:{C["cream"]}">Cream 62 %</span>'
        f'<span style="flex:24;background:{C["ink"]};color:{C["cream"]}">Asphalt 24 %</span>'
        f'<span style="flex:8;background:{C["red"]}"></span><span style="flex:4;background:{C["mustard"]}"></span>'
        f'<span style="flex:2;background:{C["palm"]}"></span></div>')
pages.append(page('<div class="g3 sws top">' + "".join(swatch(*s) for s in SW[6:]) + '</div>'
                  + '<h2>Proportion</h2><p class="sub">Mostly Cream and Asphalt. Ketchup is the sign’s light; Mustard and Palm are trim.</p>' + prop, label="Colour"))
pairs_l = [("Asphalt on Cream", C["ink"], C["cream"]), ("Slate on Cream", C["slate"], C["cream"]),
           ("Ketchup on Cream", C["red"], C["cream"]), ("Palm on Cream", C["palm"], C["cream"]),
           ("Mustard on Cream", C["mustard"], C["cream"])]
pairs_d = [("Cream on Asphalt", C["cream"], C["ink"]), ("Dust on Asphalt", C["dust"], C["ink"]),
           ("Ketchup light on Asphalt", C["red_light"], C["ink"]), ("Mustard on Asphalt", C["mustard"], C["ink"]),
           ("Cream on Ketchup", C["cream"], C["red"])]


def ctile(n, fg, bg):
    t, k = grade(ratio(fg, bg))
    return f'<div class="ct" style="background:{bg};color:{fg}"><span class="aa">Aa</span><b>{n}</b><em class="{k}">{t}</em></div>'


pages.append(page('<h2 class="top">Contrast</h2><p class="sub">Text needs 4.5:1 (AA). 3:1 is enough for text from 24 px and for icons, bars and borders. Ratios computed from the hex values.</p>'
                  + '<div class="g5">' + "".join(ctile(*p) for p in pairs_l) + "".join(ctile(*p) for p in pairs_d) + '</div>' + modstrip,
                  label="Colour"))

# UI tokens
TOK = [
    ("surface", C["cream"], C["ink"], "Page / slide / app background", None),
    ("surface-raised", C["paper"], "#2D3438", "Cards, tables, dialogs, inputs", None),
    ("surface-sunken", "#EFE4CC", "#1A1F21", "Sidebar, table header, code", None),
    ("line", C["line"], "#3A4246", "Hairlines, card borders (decorative)", None),
    ("line-strong", C["ink"], C["dust"], "Input borders, checkboxes, card outlines with hard shadow", "s"),
    ("ink", C["ink"], C["cream"], "Primary text", "s"),
    ("ink-muted", C["slate"], C["dust"], "Secondary text, descriptor line", "s"),
    ("ink-subtle", "#6B6A63", "#A39D90", "Captions, placeholders (minimum)", "s"),
    ("accent", C["red"], C["red_light"], "Links, active state, focus ring", "s"),
    ("accent-fill", C["red"], C["red_light"], "Primary button background", "s"),
    ("on-accent", C["cream"], C["ink"], "Text on accent-fill", "a"),
    ("advisory", C["palm"], C["palm_light"], "Coors Advisory graphic accent — text only from 24 px on light", "s"),
    ("success", "#2E7045", "#7CC79A", "Positive status (always with icon)", "s"),
    ("warning", "#8A5A0E", C["mustard"], "Caution status (always with icon)", "s"),
    ("danger", C["red_deep"], C["red_light"], "Errors, destructive actions (always with icon)", "s"),
]


def tokcell(v, ref, mode):
    g = ""
    if mode:
        t, k = grade(ratio(v, ref))
        g = f'<em class="{k}">{t}</em>'
    return f'<i style="background:{v}"></i>{v}{g}'


rows = ""
for n, lv, dv, use, mode in TOK:
    lref, dref = (C["cream"], C["ink"]) if mode != "a" else (C["red"], C["red_light"])
    rows += f'<tr><td><code>{n}</code></td><td>{tokcell(lv, lref, mode)}</td><td class="dk">{tokcell(dv, dref, mode)}</td><td>{use}</td></tr>'
pages.append(page('<h2 class="top">UI tokens — light and dark</h2><p class="sub">For Kontor, the websites and anything built in code. Ratios are measured against the theme’s surface (on-accent against the button colour).</p>'
                  f'<table class="tok"><thead><tr><th>Token</th><th>Light</th><th>Dark</th><th>Use</th></tr></thead><tbody>{rows}</tbody></table>',
                  label="Colour"))

# 04 Typography -------------------------------------------------------------------
fcards = f"""<div class="g2 fonts">
<div class="fc"><div class="fn ti">Titan One</div><p>Heavy, rounded display face with the warmth of a hand-painted sign. Logos, display and H1 only — from 32 px. Free (SIL OFL) — <code>fonts.google.com/specimen/Titan+One</code></p><div class="ab"><span class="ti">Aa</span><small>Regular 400</small></div></div>
<div class="fc"><div class="fn ye">Yellowtail</div><p>The diner script. Descriptors in the logos, one short accent per page (“No. 4”, “Danke!”). Never more than four words. Free (SIL OFL).</p><div class="ab"><span class="ye">Aa</span><small>Regular 400</small></div></div>
<div class="fc"><div class="fn rc">Roboto Condensed</div><p>The workhorse — headings H2/H3, text and interface. Narrow, upright, easy to read in tables. Free (SIL OFL).</p><div class="ab"><span class="rc" style="font-weight:400">Aa</span><small>Regular 400</small><span class="rc" style="font-weight:500">Aa</span><small>Medium 500</small><span class="rc" style="font-weight:700">Aa</span><small>Bold 700</small><span class="rc" style="font-weight:700;font-style:italic">Aa</span><small>Bold Italic</small></div></div>
<div class="fc"><div class="fn rm">Roboto Mono</div><p>Invoice numbers, amounts in lists, codes and key figures. They line up and read as data.</p><div class="ab"><span class="rm" style="color:{C['red_light']}">RE-2026-0481</span><small>Medium 500</small></div></div>
</div>"""
pages.append(page(head("04", "Typography") + fcards, label="Typography"))
scale = [
    ("Display", "56/60 px · Titan One · 0", "Title slides, hero headlines", '<span class="ti" style="font-size:56px;line-height:60px">Rechnungen schreiben.</span>'),
    ("H1", "40/44 px · Titan One · 0", "Slide titles, page titles", '<span class="ti" style="font-size:40px;line-height:44px">Ihre Daten bleiben bei Ihnen.</span>'),
    ("H2", "28/34 px · Roboto Condensed 700", "Section heads", '<span class="rc" style="font-size:28px;font-weight:700">Wächst mit Ihrem Unternehmen.</span>'),
    ("H3", "20/26 px · Roboto Condensed 700", "Card titles, sub-sections", '<span class="rc" style="font-size:20px;font-weight:700">Tablet &amp; Smartphone</span>'),
    ("Script accent", "26/30 px · Yellowtail", "Section numbers, one accent per page", f'<span class="ye" style="font-size:26px;color:{C["red"]}">Versprechen Nr. 1</span>'),
    ("Body L", "18/27 px · 400", "Lead paragraphs", '<span class="rc" style="font-size:18px">Kunden, Preise und Rechnungen auf Tablet, Smartphone und PC.</span>'),
    ("Body", "16/24 px · 400", "Running text, emails, documents", '<span class="rc" style="font-size:16px">Kontor gleicht Belege automatisch ab. Sie sehen auf einen Blick, was offen ist.</span>'),
    ("UI", "15/20 px · 500", "App interface, buttons, tables", '<span class="rc" style="font-size:15px;font-weight:500">Rechnung freigeben</span>'),
    ("Label", "12/16 px · 700 · caps · +0.08em", "Footers, status, table heads", '<span class="rc lbl">Stand: Dezember 2026 · Intern</span>'),
]
pages.append(page('<div class="scale top">' + "".join(f'<div><div class="sl"><b>{a}</b><small>{b}</small><small>{c}</small></div><div class="sx">{d}</div></div>' for a, b, c, d in scale) + '</div>',
                  label="Typography"))
AZ = "ABCDEFGHIJKLMNOPQRSTUVWXYZ ÄÖÜ"
az = "abcdefghijklmnopqrstuvwxyz äöüß 0123456789 €"
spec = ('<div class="spec">'
        f'<div class="ti">{AZ}</div>'
        f'<div class="rc" style="font-weight:700">{AZ}<br>{az}</div>'
        f'<div class="rc" style="font-weight:700;font-style:italic">{AZ}<br>{az}</div>'
        f'<div class="rc">{AZ}<br>{az}</div></div>')
pages.append(page('<h2 class="top">Specimen</h2>' + spec + '<h2>Rules</h2>' + notes([
    ("Three voices, one job each", "Titan One shouts (logo, display, H1). Roboto Condensed talks (everything else). Yellowtail winks — a descriptor or one accent per page, never a sentence."),
    ("Sentence case", "Headlines in sentence case, short and declarative. Capitals only for labels in Roboto Condensed Bold (12 px, +0.08em)."),
    ("Numbers in Roboto Mono", "Invoice numbers, KPIs and codes use Roboto Mono — they line up and read as data. Tables in Roboto Condensed use tabular figures."),
    ("The logo letters are artwork", "The cs / ca letters, the KONTOR layers and the banner script are supplied as outlines. Never set the logo yourself."),
    ("Office fallback", "Where the fonts cannot be installed: Arial Narrow for Roboto Condensed, Arial Black for Titan One, Consolas for Roboto Mono. No fallback for Yellowtail — leave the accent out. Embed fonts when exporting PDFs."),
    ("No fake retro", "No distressed textures, fake halftones or typewriter faces. The nostalgia comes from colour, shape and the script — the text stays crisp and modern."),
]), label="Typography"))

# 05 Layout and elements ---------------------------------------------------------------
dev = f"""<div class="g3 devs">
<div><div class="dv"><div class="race demo"></div></div><b>Racing stripe</b><p>Ketchup band between two Mustard pinstripes, always at −12°. One per view, edge to edge. On title slides, the van, the cap, website hero.</p></div>
<div><div class="dv"><div class="checks demo2"></div></div><b>Checkerboard</b><p>Checker on Cream, 24 px squares (8 mm in print). Floors and footers only — never behind text.</p></div>
<div><div class="dv">{marks.svg(220, 90, marks.star(40, 45, 26, C["red"]) + marks.star(95, 50, 14, C["mustard"]) + marks.star(135, 40, 9, C["red"]) + '<g transform="translate(160 20)">' + marks.palm(0, 0, 1.1) + '</g>')}</div><b>Stars and palms</b><p>Four-point stars in Ketchup or Mustard to lift a headline or price; palms in Palm as corner ornaments. At most three stars and four palms per view.</p></div>
</div>"""
pages.append(page(head("05", "Layout and elements") + dev + notes([
    ("Grounds", "Asphalt for title, section and closing slides and for headers and footers; Cream for content. Paper only for cards on Cream and for app surfaces."),
    ("Hard shadows", "Cards and buttons carry a 2 px Asphalt outline and a 4 px offset shadow, no blur — like a printed sticker. Inputs get the outline without the shadow."),
    ("Shape", "Corners: 10 px for buttons and inputs, 14 px for cards, 24 % of the width for app tiles. Bars and stripes have square ends — they echo the logo bar."),
    ("Spacing", "8 px grid: 8 · 16 · 24 · 32 · 48 · 64 · 96. Slide margins 96 px at 1920 × 1080; document margins 25 mm."),
    ("Proportion", "About 60 % ground, 30 % ink and neutrals, 10 % colour. The racing stripe counts toward the 10 %."),
    ("Footer", "Every slide and page: page label left, confidentiality note in Ketchup deep caps centred (“INTERN · ENTWURF”), sender logo right — the company that sends it."),
]), label="Layout and elements"))

slide_title = f"""<div class="sl-t"><div class="race slide"></div>
<div class="sl-hero">{inline("kontor-hero-dark")}</div>
<div class="sl-copy"><span class="ye">Für kleine Betriebe</span><div class="ti">Rechnungen schreiben.<br>Einfach. Und bei Ihnen.</div></div>
<div class="sl-f"><span></span><b>Intern · Entwurf</b>{inline("coors-software-lockup-dark")}</div></div>"""
slide_content = f"""<div class="sl-c"><div class="checks sl-ck"></div><span class="ye">Versprechen Nr. 1</span><div class="ti">Ihre Daten bleiben bei Ihnen.</div>
<p>Die App speichert alles auf Ihren Geräten. Kein Konto, kein Hersteller-Server.</p>
<div class="sl-opts"><span>Tablet &amp; Smartphone</span><span>Am Schreibtisch</span><span class="on">Auch offline</span></div>
<div class="sl-f"><span>Kontor · Rechnungen 2</span><b>Intern · Entwurf</b>{inline("coors-software-lockup-light")}</div></div>"""
nav = "".join(
    f'<li class="{"on" if k == "kunden-rechnungen" else ""}" style="--m:{col}">{inline(f"kontor-{k}-icon")}{n}</li>' for k, n, _, col, live in MODULES[:5])
ui = f"""<div class="ui"><div class="ui-top">{inline("kontor-lockup-dark")}<span>Bäckerei Lind &amp; Co. · Dezember</span></div>
<div class="ui-b"><ul class="ui-nav">{nav}</ul><div class="ui-main"><div class="ui-h"><h4>Rechnungen</h4><span class="star">{marks.svg(18, 18, marks.star(9, 9, 9, C["mustard"]))} 2 offen</span></div>
<table><tr><td class="m">RE-2026-0481</td><td>Bäckerei Lind</td><td class="n">1.284,50 €</td><td><span class="st ok">Bezahlt</span></td></tr>
<tr><td class="m">RE-2026-0482</td><td>Malerbetrieb Kraus</td><td class="n">612,00 €</td><td><span class="st wa">Offen</span></td></tr>
<tr><td class="m">RE-2026-0483</td><td>Café am Markt</td><td class="n">96,40 €</td><td><span class="st wa">Offen</span></td></tr></table>
<div class="ui-btn"><button class="b2">Entwurf speichern</button><button class="b1">Rechnung freigeben</button></div></div></div></div>"""
pages.append(page(f'<h2 class="top">Presentations</h2><div class="g2 slides">{slide_title}{slide_content}</div><p class="cap">Asphalt title slide with one racing stripe and the hero; Cream content slide with a checker floor; sender logo bottom right. Sample content.</p><h2>Interface</h2>{ui}',
                  label="Layout and elements"))

# 06 Kontor and modules ---------------------------------------------------------------
fam = f'<div class="fam"><div>{inline("kontor-icon")}<b>Kontor</b><small>Platform · all colours</small></div>' + "".join(
    f'<div{"" if live else ' class="later"'}>{inline(f"kontor-{k}-icon")}<b>{n}</b><small>{cn}{"" if live else " · später"}</small></div>' for k, n, cn, _, live in MODULES) + "</div>"
pages.append(page(head("06", "Kontor and its modules") + '<div class="g2">'
                  + logo_card("kontor-lockup-light", "Kontor compact — on light", h=92)
                  + logo_card("kontor-lockup-dark", "Kontor compact — on dark", True, h=92)
                  + '</div><h2>The app family</h2>' + fam, label="Kontor"))
files = "".join(logo_card(n, t, h=58) for n, t in [("kontor-icon", "Kontor icon")] + [(f"kontor-{k}-icon", f"{n} icon") for k, n, _, _, _ in MODULES[:9]])
sizes = "".join(f'<div><svg viewBox="0 0 120 120" style="width:{s}px;height:{s}px">{marks.kontor_tile_body("s" + str(s))}</svg><small>{s} px</small></div>' for s in (128, 64, 48, 32, 16))
pages.append(page(f'<h2 class="top">Icon files</h2><div class="g5">{files}</div><div class="sizes">{sizes}</div>' + notes([
    ("Icon", "Asphalt tile (24 % corners), Ketchup frame, Cream panel with a checker floor, a three-layer K and four stars — one per module colour, clockwise from top right: Ketchup, Palm, Mustard, Seafoam. The platform visibly contains its modules."),
    ("Modules", "Each module gets the same tile with its frame in the module colour and its own line symbol in Asphalt. The symbols are the website’s module glyphs (24 grid), drawn at 2.3 px on the tile. All 16 files are in logos/; the grid above shows the modules available at launch."),
    ("At 32 px and below", "Drop the checker floor and the stars; keep tile, frame and symbol. A 16 px favicon is the frame and the K only."),
    ("Lockup", "Tile + “Kontor” in Titan One + “by Coors Software” in Yellowtail. Drop the endorsement inside the app; keep it on the website, in app stores and in sales material."),
]), label="Kontor"))
next_mod = marks.module_icon("auftraege", C["mustard"], "Aufträge").replace("<svg ", '<svg style="width:96px;height:96px" ', 1)
pages.append(page('<h2 class="top">Adding a module</h2>'
                  f'<div class="addm">{next_mod}<div><b>Example: Aufträge</b><p>Hammer and folding rule, from the style sample — the illustrated variant for posters and the van. In the app and on the website a module uses a line glyph on the 24 grid. Module colours come from eight: Ketchup (invoicing), Cherry (offers, contacts), Sky (orders, site documentation), Tangerine (receipts, payments, bank), Seafoam (industry packs), Palm (desktop), Mustard (purchasing, stock), Grape (time, team). Related modules share a colour and are told apart by symbol.</p></div></div>'
                  + notes([("In the app", "Both themes are built from the UI tokens. One primary action per view in accent-fill with Cream text. The active module shows its colour as a 4 px bar on the left of the navigation item."),
                           ("In the store", "Screenshots on Cream with the racing stripe across the top third; headline in Titan One, one sentence in Roboto Condensed. No device mock-ups at angles.")]),
                  label="Kontor"))

# 07 CHC seal ---------------------------------------------------------------------------
pages.append(page(head("07", "The CHC seal") + '<div class="seal">'
                  f'<div class="art lt">{inline("chc-solutions-mark-light")}</div><div class="art dk">{inline("chc-solutions-mark-dark")}</div>'
                  f'<div class="art lt wide">{inline("chc-solutions-lockup-light")}</div></div>'
                  + notes([("The CHC mark", "Two nested Cs facing each other: the large outer C opens right, the small Ketchup C inside it opens left; both share one stroke width. The two Cs are the master monogram — scale them only as a pair, never redraw them. The surround is the Drive-In seal: pin-line, dotted ring and a Mustard star at twelve o’clock. Asphalt disc with Cream on light; Cream disc with Asphalt on dark; the inner C is Ketchup in both."),
                           ("Seal and signature", "As the group mark it works as a seal: on contracts and offers next to the signature, on certificates, as a blind emboss on business cards and folders."),
                           ("Profile picture", "For online accounts use the supplied profile file: the seal fills the square, so platforms that crop to a circle show it cleanly."),
                           ("Not for", "Product UIs, Coors company headers, app icons of Coors companies, merchandise with the mascot.")]),
                  label="CHC Solutions"))

# 08 Mascot & illustration ---------------------------------------------------------------
pages.append(page(head("08", "Mascot and illustration") + f"""<div class="masc">
<figure class="mimg"><img src="img/mascot-sample.jpg" alt="Mascot sketch from the style sample: a smiling diner clerk with paper hat, red bow tie, apron, tool pouch and clipboard"><figcaption>From the style sample — reference, not final artwork.</figcaption></figure>
<div>
<h2 style="margin-top:0">Der Kontor-Mann</h2>
<p class="sub">A friendly counter clerk who keeps the books: paper hat, Ketchup bow tie, white apron, tool pouch, clipboard and pencil. He stands for the promise “we take care of the paperwork” — never for a company.</p>
{notes([("Where he appears", "Kontor only: website, onboarding, empty states, app-store art, the van, trade-fair booth. Not on contracts, invoices, Coors Advisory material or anything from CHC Solutions."),
        ("How he is drawn", "Flat colour from the palette, Asphalt outline 3 px at 600 px height, one Cream highlight, no gradients. Always full figure or from the waist up, facing the content."),
        ("Poses to commission", "Writing on the clipboard (default) · thumbs up (invoice paid) · holding a stopwatch (Zeiten) · carrying a parcel (Lager) · shrugging (empty state) · waving (welcome)."),
        ("What he never does", "Speak in more than one short sentence, point at prices, appear twice in one view, or stand on a busy photo.")], 1)}
</div></div>
<p class="cap">Next step: commission the final vector artwork and pose sheet from an illustrator using this page as the brief. The style sample is in <code>img/style-sample.jpg</code>.</p>""",
                  label="Mascot"))

# 09 Applications & voice ---------------------------------------------------------------
van = f"""<svg viewBox="0 0 520 250" class="van">
<rect x="0" y="228" width="520" height="22" fill="{C['check']}"/>
<path d="M40 200 L40 70 Q40 40 72 40 L360 40 Q392 40 404 66 L440 128 Q470 132 482 150 L486 200Z" fill="{C['paper']}" stroke="{C['ink']}" stroke-width="5" stroke-linejoin="round"/>
<path d="M42 140 L484 140 L486 200 L40 200Z" fill="{C['red']}"/>
<rect x="40" y="134" width="446" height="6" fill="{C['mustard']}"/>
<path d="M370 60 L398 60 L428 122 L370 122Z" fill="{C['seafoam']}" stroke="{C['ink']}" stroke-width="4" stroke-linejoin="round"/>
<path d="M40 200 L486 200" stroke="{C['ink']}" stroke-width="5"/>
<path d="M40 70 Q40 40 72 40 L360 40 Q392 40 404 66 L440 128 Q470 132 482 150 L486 200 L40 200Z" fill="none" stroke="{C['ink']}" stroke-width="5" stroke-linejoin="round"/>
<g transform="translate(78 44) scale(0.4)">{marks.hero_body()}</g>
<path d="{marks.COND_B.path('RECHNUNGEN · KUNDEN · LAGER · ZEITEN', 262, 190, 13, 'middle', 0.06)}" fill="{C['cream']}"/>
{''.join(f'<circle cx="{x}" cy="205" r="26" fill="{C["ink"]}"/><circle cx="{x}" cy="205" r="11" fill="{C["dust"]}"/>' for x in (120, 410))}
</svg>"""
card_front = f'<div class="bc f"><div class="race card"></div><div class="bch">{inline("kontor-hero-dark")}</div></div>'
letter = f"""<div class="lh"><div class="lh-a4"><i class="lh-s"></i>{inline("coors-software-lockup-light")}<div class="lh-l"><b>Angebot AN-2026-0112</b>{''.join('<span></span>' for _ in range(7))}</div><div class="lh-f">Coors Software · Anschrift · Registernummer · USt-IdNr. · Bank<br>Coors Software ist ein Unternehmen der CHC Solutions.</div></div><p class="cap">Letterhead A4: thin stripe along the top, lockup 40 mm wide at top left, 8 pt footer in Slate with the endorsement line. Sample content.</p></div>"""
card_back = f"""<div class="bc b"><div class="checks bc-ck"></div>{inline("coors-software-lockup-light")}<div class="bct"><b>Vorname Nachname</b><span>Geschäftsführung</span><span class="m">+49 000 000 000</span><span>name@coors-software.com</span></div></div>"""
pages.append(page(head("09", "Applications and voice") + f'<div class="apps"><div class="vanbox">{van}<p class="cap">Delivery van: Cream body, Ketchup skirt with Mustard pinstripe, hero on the side. Sample livery.</p></div><div class="cards">{card_front}{card_back}<p class="cap">Business cards 85 × 55 mm: front Asphalt with the stripe and hero, back Cream with the sender’s lockup. Sample contact data.</p>{letter}</div></div>',
                  label="Applications"))
apps = [("Presentations", "16:9. Asphalt title and closing slides with one racing stripe, Cream content slides; script accent + H1 + body; one figure per slide; sender logo bottom right."),
        ("Documents", "A4, 25 mm margins. Coors lockup top left at 40 mm width, thin racing stripe along the top edge. Footer in 8 pt Slate: legal entity, address, register number, VAT ID, bank, endorsement line."),
        ("Websites", "Cream pages, Asphalt header band and footer with checker floor. Kontor’s site opens with the hero wordmark and the mascot. coors-advisory.com uses Palm accents, no mascot. chc-solutions.com uses the seal, no stripes."),
        ("Email signature", "Name, role · company, phone, email, domain — plain text in Arial; the company mark (-mark-light.png, 32 px) is the only image. No banners, no mascot."),
        ("Social and avatars", "Companies: the -icon files (Asphalt tile). Personal / group: the CHC seal profile picture. Kontor posts may use the mascot."),
        ("Merchandise", "Cap: Cream crown, Ketchup front panel with the hero in white-ink outline print, Mustard visor. Mugs, aprons and tool bags carry the hero or the K tile — one mark per object.")]
pages.append(page('<div class="g3 appc top">' + "".join(f'<div><h3>{t}</h3><p>{d}</p></div>' for t, d in apps) + '</div>'
                  + '<h2>Email signature</h2><div class="sig"><b>Vorname Nachname</b><span>Geschäftsführung · Coors Software</span><span>+49 … · name@coors-software.com</span><span>coors-software.com</span><small>Coors Software ist ein Unternehmen der CHC Solutions.</small></div>',
                  label="Applications"))
pages.append(page('<h2 class="top">Voice</h2><p class="sub">The look is nostalgic; the words are not. Friendly like the person behind the counter, precise like a good invoice.</p>' + notes([
    ("Plain and specific", "Say what it does and for whom. Short sentences, full stops, concrete numbers instead of adjectives."),
    ("Warm, not loud", "No superlatives or buzzword stacks. At most one exclamation mark per page — and only from the mascot."),
    ("Sie, not du", "Customer material uses “Sie” unless a client asks otherwise. One language per document."),
    ("Software vs. Advisory", "Software speaks about the product (“Kontor gleicht Belege ab”); Advisory speaks about people and change (“Wir begleiten Ihr Team”)."),
    ("Diner words, sparingly", "One wink per piece is enough: “Frisch abgerechnet.” “Heute auf der Karte: Zeiten.” Never in legal text, invoices or error messages."),
    ("Error messages", "Say what happened and what to do next, in Roboto Condensed, with the danger icon. No mascot, no jokes."),
]) + '<table class="say"><thead><tr><th>Say</th><th>Not</th></tr></thead><tbody>' + "".join(f'<tr><td>{a}</td><td>{b}</td></tr>' for a, b in [
    ("Rechnung RE-2026-0481 ist bezahlt.", "Mega! Ihre Kohle ist da!!!"),
    ("Kontor speichert alles auf Ihrem Gerät.", "Revolutionäre, KI-gestützte Datensouveränität."),
    ("Frisch abgerechnet. (Kontor-Werbung)", "Diner-Wortspiel in einer Mahnung oder Fehlermeldung."),
]) + '</tbody></table>' + f'<div class="bye"><span class="ye">Danke!</span>{inline("chc-solutions-lockup-light")}</div>', label="Voice"))


# ---------------------------------------------------------------- write
CSS = open(os.path.join(marks.HERE, "guide.css")).read()
JS = """{
const fit=()=>{const w=document.documentElement.clientWidth-32;const z=Math.min(1,w/1123);document.querySelectorAll('.page').forEach(p=>p.style.zoom=z)};
if(!matchMedia('print').matches){fit();addEventListener('resize',fit)}
const t=document.getElementById('toast');
document.addEventListener('click',e=>{const b=e.target.closest('button[data-c]');if(!b)return;
navigator.clipboard.writeText(b.dataset.c).then(()=>{t.textContent='Copied '+b.dataset.c;t.classList.add('on');setTimeout(()=>t.classList.remove('on'),1400)}).catch(()=>{})});
}"""

doc = f"""<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Coors · CHC Brand System — Drive-In</title>
<meta name="claude:search" content="A brand guidelines book for a family of companies and a business app, in a retro American diner style. It shows the logos, colour palette with print values and contrast, typography, layout elements such as racing stripes and checkerboards, app icons, a mascot brief and applications like a delivery van and business cards. Laid out as landscape pages like a printed style guide.">
<style>{CSS}</style></head><body>
{''.join(pages)}
<div id="toast" role="status"></div>
<script>{JS}</script></body></html>"""

os.makedirs(os.path.join(OUT, "logos", "png"), exist_ok=True)
with open(os.path.join(OUT, "index.html"), "w") as fh:
    fh.write(doc)
for n, s in FILES.items():
    with open(os.path.join(OUT, "logos", n + ".svg"), "w") as fh:
        fh.write(s)
print(len(pages), "pages,", len(FILES), "logo files")
