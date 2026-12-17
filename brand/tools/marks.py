"""Kontor "Drive-In" brand artwork: every mark is built here as outlined SVG.

Text is converted to paths with fontTools, so the files need no fonts.
"""
import html
import math
import os
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

HERE = os.path.dirname(os.path.abspath(__file__))
FONTS = os.path.join(HERE, "..", "drive-in", "fonts")

# ---------------------------------------------------------------- colours
C = dict(
    ink="#22282B",        # Asphalt
    cream="#F6EEDC",      # Cream
    paper="#FFFBF2",      # Paper
    red="#C8312B",        # Ketchup
    red_deep="#A3241F",   # Ketchup deep
    red_light="#F0806F",  # Ketchup light
    mustard="#EDB443",    # Mustard
    palm="#3E8657",       # Palm
    palm_light="#7CC79A",  # Palm light
    seafoam="#6DBAB1",    # Seafoam
    cherry="#E7849E",     # Cherry (milkshake pink)
    sky="#6FA8DC",        # Sky
    tangerine="#E8833A",  # Tangerine
    grape="#8467B0",      # Grape
    slate="#5E605C",      # Slate
    dust="#BDB6A6",       # Dust
    check="#EADFC6",      # Checker
    line="#DCCFB3",       # Line
)


# ---------------------------------------------------------------- text to outlines
class Font:
    def __init__(self, name):
        self.f = TTFont(os.path.join(FONTS, name))
        self.gs = self.f.getGlyphSet()
        self.cmap = self.f.getBestCmap()
        self.upm = self.f["head"].unitsPerEm
        self.hmtx = self.f["hmtx"]
        self.kern = self._kern()

    def _kern(self):
        pairs = {}
        if "GPOS" not in self.f:
            return pairs
        gpos = self.f["GPOS"].table
        for lookup in gpos.LookupList.Lookup:
            for st in lookup.SubTable:
                if lookup.LookupType == 9:
                    st = st.ExtSubTable
                if getattr(st, "LookupType", lookup.LookupType) != 2:
                    continue
                if st.Format == 1:
                    for i, g1 in enumerate(st.Coverage.glyphs):
                        for pvr in st.PairSet[i].PairValueRecord:
                            v = pvr.Value1.XAdvance if pvr.Value1 and hasattr(pvr.Value1, "XAdvance") else 0
                            if v:
                                pairs.setdefault((g1, pvr.SecondGlyph), v)
                elif st.Format == 2:
                    c1 = st.ClassDef1.classDefs
                    c2 = st.ClassDef2.classDefs
                    for g1 in st.Coverage.glyphs:
                        rec = st.Class1Record[c1.get(g1, 0)]
                        for g2, k2 in c2.items():
                            r = rec.Class2Record[k2]
                            v = r.Value1.XAdvance if r.Value1 and hasattr(r.Value1, "XAdvance") else 0
                            if v:
                                pairs.setdefault((g1, g2), v)
        return pairs

    def _glyphs(self, text):
        return [self.cmap[ord(ch)] for ch in text]

    def width(self, text, size, ls=0.0):
        gl = self._glyphs(text)
        w = 0
        for i, g in enumerate(gl):
            w += self.hmtx[g][0]
            if i + 1 < len(gl):
                w += self.kern.get((g, gl[i + 1]), 0) + ls * self.upm
        return w * size / self.upm

    def path(self, text, x, y, size, anchor="start", ls=0.0):
        s = size / self.upm
        w = self.width(text, size, ls)
        if anchor == "middle":
            x -= w / 2
        elif anchor == "end":
            x -= w
        pen = SVGPathPen(self.gs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
        gl = self._glyphs(text)
        cx = 0
        for i, g in enumerate(gl):
            tp = TransformPen(pen, (s, 0, 0, -s, x + cx * s, y))
            self.gs[g].draw(tp)
            cx += self.hmtx[g][0]
            if i + 1 < len(gl):
                cx += self.kern.get((g, gl[i + 1]), 0) + ls * self.upm
        return pen.getCommands()


TITAN = Font("TitanOne-Regular.ttf")
SCRIPT = Font("Yellowtail-Regular.ttf")
COND = Font("RobotoCondensed-Regular.ttf")
COND_B = Font("RobotoCondensed-Bold.ttf")


def svg(w, h, body, vb=None, title=""):
    vb = vb or f"0 0 {w:g} {h:g}"
    title = html.escape(title, quote=True)
    t = f"<title>{title}</title>" if title else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" width="{w:g}" height="{h:g}" '
            f'role="img" aria-label="{title}">{t}{body}</svg>')


def r(v):
    return f"{v:.2f}".rstrip("0").rstrip(".")


# ---------------------------------------------------------------- ornaments
def star(cx, cy, rad, fill, k=0.28):
    """Four-point sparkle."""
    pts = []
    for i in range(8):
        a = math.pi / 4 * i - math.pi / 2
        rr = rad if i % 2 == 0 else rad * k
        pts.append(f"{r(cx + rr * math.cos(a))},{r(cy + rr * math.sin(a))}")
    return f'<polygon points="{" ".join(pts)}" fill="{fill}"/>'


def palm(x, y, s=1.0, col=C["palm"]):
    """Small palm-tree ornament, 40 x 48 units at s=1, origin top left."""
    leaves = [
        "M20 12 Q10 4 0 10 Q10 8 20 14Z",
        "M20 12 Q30 4 40 10 Q30 8 20 14Z",
        "M20 12 Q8 12 4 24 Q12 14 20 14Z",
        "M20 12 Q32 12 36 24 Q28 14 20 14Z",
        "M20 12 Q16 2 22 0 Q20 6 21 13Z",
    ]
    body = "".join(f'<path d="{d}" fill="{col}"/>' for d in leaves)
    body += f'<path d="M20 13 Q24 30 18 48" fill="none" stroke="{col}" stroke-width="3" stroke-linecap="round"/>'
    body += f'<circle cx="19" cy="15" r="2.2" fill="{col}"/><circle cx="22.5" cy="15.5" r="2.2" fill="{col}"/>'
    return f'<g transform="translate({r(x)} {r(y)}) scale({r(s)})">{body}</g>'


def checker(x, y, w, h, cell, col, clip_id=None):
    out = []
    rows = int(math.ceil(h / cell))
    cols = int(math.ceil(w / cell))
    for i in range(rows):
        for j in range(cols):
            if (i + j) % 2 == 0:
                out.append(f'<rect x="{r(x + j * cell)}" y="{r(y + i * cell)}" width="{r(cell)}" height="{r(cell)}"/>')
    cp = f' clip-path="url(#{clip_id})"' if clip_id else ""
    return f'<g fill="{col}"{cp}>{"".join(out)}</g>'


# ---------------------------------------------------------------- CHC seal (circle = group)
def arc(cx, cy, rad, a1, a2):
    x1, y1 = cx + rad * math.cos(math.radians(a1)), cy + rad * math.sin(math.radians(a1))
    x2, y2 = cx + rad * math.cos(math.radians(a2)), cy + rad * math.sin(math.radians(a2))
    large = 1 if (a2 - a1) % 360 > 180 else 0
    return f"M{r(x1)} {r(y1)} A{r(rad)} {r(rad)} 0 {large} 1 {r(x2)} {r(y2)}"


def chc_seal_body(dark=False):
    """The CHC monogram: two nested Cs facing each other, a large outer C opening right and a small
    Ketchup C inside it opening left. The two Cs are Claas' master monogram 1:1 (relative radii,
    shared stroke width, openings +-37 deg / +-50 deg), only scaled as a pair. The surround is the
    Drive-In seal (pin-line, dotted ring, Mustard star) and may change; the Cs may not."""
    disc, fg = (C["cream"], C["ink"]) if dark else (C["ink"], C["cream"])
    k = 1.1                       # pair scale; master: radii 27.6 / 14.3, stroke 7.2 on the r58 disc
    sw = 7.2 * k
    b = f'<circle cx="60" cy="60" r="58" fill="{disc}"/>'
    b += f'<circle cx="60" cy="60" r="51" fill="none" stroke="{fg}" stroke-width="2.4"/>'
    b += f'<circle cx="60" cy="60" r="46.5" fill="none" stroke="{fg}" stroke-width="1" stroke-dasharray="1.2 3.2"/>'
    b += f'<path d="{arc(60, 60, 27.6 * k, 37, 323)}" fill="none" stroke="{fg}" stroke-width="{r(sw)}" stroke-linecap="round"/>'
    b += f'<path d="{arc(60, 60, 14.3 * k, 230, 130)}" fill="none" stroke="{C["red"]}" stroke-width="{r(sw)}" stroke-linecap="round"/>'
    b += star(60, 9.5, 4.6, C["mustard"])
    return b


def chc_mark(dark=False):
    return svg(120, 120, chc_seal_body(dark), title="CHC Solutions")


# ---------------------------------------------------------------- Coors plates (enamel sign = company)
COMPANY = {
    "software": dict(initials="cs", word="Software", bar=C["red"], bar_dark=C["red_light"],
                     script=C["red_deep"], script_dark=C["red_light"]),
    "advisory": dict(initials="ca", word="Advisory", bar=C["palm"], bar_dark=C["palm_light"],
                     script=C["palm"], script_dark=C["palm_light"]),
}


def plate_body(co, dark=False):
    d = COMPANY[co]
    plate, fg = (C["cream"], C["ink"]) if dark else (C["ink"], C["cream"])
    bar = d["bar_dark"] if dark else d["bar"]
    b = f'<rect x="2" y="2" width="116" height="80" rx="16" fill="{plate}"/>'
    b += f'<rect x="8.5" y="8.5" width="103" height="67" rx="10.5" fill="none" stroke="{fg}" stroke-width="2"/>'
    b += f'<circle cx="17" cy="42" r="2.6" fill="{C["mustard"]}"/><circle cx="103" cy="42" r="2.6" fill="{C["mustard"]}"/>'
    b += f'<path d="{TITAN.path(d["initials"], 60, 52, 40, "middle", 0.01)}" fill="{fg}"/>'
    b += f'<rect x="38" y="58.5" width="44" height="6.5" fill="{bar}"/>'
    return b


def company_mark(co, dark=False):
    return svg(120, 84, plate_body(co, dark), title=f"Coors {COMPANY[co]['word']}")


# ---------------------------------------------------------------- Kontor tile (tile = product)
MODULES = [
    # key (file name on the website), name, colour name, colour, part of the app at launch?
    ("kunden-rechnungen", "Kunden & Rechnungen", "Ketchup", C["red"], True),
    ("e-rechnung", "E-Rechnung", "Ketchup", C["red"], True),
    ("angebote", "Angebote", "Cherry", C["cherry"], True),
    ("auftraege-lieferscheine", "Aufträge & Lieferscheine", "Sky", C["sky"], True),
    ("belege-steuerexport", "Belege, Ausgaben & Steuerexport", "Tangerine", C["tangerine"], True),
    ("wiederkehrende-rechnungen", "Wiederkehrende Rechnungen", "Ketchup", C["red"], True),
    ("mahnwesen-zahlungsabgleich", "Zahlungen & Erinnerungen", "Tangerine", C["tangerine"], True),
    ("branchenpakete", "Branchenpakete", "Seafoam", C["seafoam"], True),
    ("desktop-begleiter", "Desktop-Begleiter", "Palm", C["palm"], True),
    ("einkauf-lieferanten", "Einkauf & Bezugsquellen", "Mustard", C["mustard"], False),
    ("zeiterfassung", "Zeiterfassung", "Grape", C["grape"], False),
    ("bankabgleich", "Bankabgleich", "Tangerine", C["tangerine"], False),
    ("baustellendoku", "Projekt- & Baustellendoku", "Sky", C["sky"], False),
    ("kontakte-crm", "Kontakte & Kundennotizen", "Cherry", C["cherry"], False),
    ("lager-bestand", "Lager & Bestand", "Mustard", C["mustard"], False),
    ("team-sync", "Team & Sync", "Grape", C["grape"], False),
]
GLYPHS = __import__("json").load(open(os.path.join(HERE, "module_glyphs.json")))


def tile_frame(frame_col, uid):
    b = f'<defs><clipPath id="p{uid}"><rect x="15" y="15" width="90" height="90" rx="14"/></clipPath></defs>'
    b += f'<rect x="0" y="0" width="120" height="120" rx="28.8" fill="{C["ink"]}"/>'
    b += f'<rect x="6.5" y="6.5" width="107" height="107" rx="22.5" fill="{frame_col}"/>'
    b += f'<rect x="15" y="15" width="90" height="90" rx="14" fill="{C["cream"]}"/>'
    b += checker(15, 87, 90, 18, 6, C["check"], f"p{uid}")
    b += f'<rect x="15" y="15" width="90" height="90" rx="14" fill="none" stroke="{C["ink"]}" stroke-width="2.5"/>'
    return b


def big_k(cx, base, size):
    d = TITAN.path("K", cx, base, size, "middle")
    b = f'<path d="{d}" transform="translate(3.2 3.2)" fill="{C["ink"]}" stroke="{C["ink"]}" stroke-width="6" stroke-linejoin="round"/>'
    b += f'<path d="{d}" fill="{C["ink"]}" stroke="{C["ink"]}" stroke-width="6" stroke-linejoin="round"/>'
    b += f'<path d="{d}" fill="{C["red"]}" stroke="{C["cream"]}" stroke-width="2.2" stroke-linejoin="round" paint-order="stroke"/>'
    return b


def favicon_body():
    """32 px and below: tile, frame and the K only (no checker floor, no stars)."""
    b = f'<rect x="0" y="0" width="120" height="120" rx="28.8" fill="{C["ink"]}"/>'
    b += f'<rect x="7" y="7" width="106" height="106" rx="22" fill="{C["red"]}"/>'
    b += f'<rect x="17" y="17" width="86" height="86" rx="13" fill="{C["cream"]}" stroke="{C["ink"]}" stroke-width="3"/>'
    d = TITAN.path("K", 60, 90, 74, "middle")
    b += f'<path d="{d}" fill="{C["red"]}" stroke="{C["ink"]}" stroke-width="5" stroke-linejoin="round" paint-order="stroke"/>'
    return b


def kontor_tile_body(uid="k"):
    b = tile_frame(C["red"], uid)
    b += big_k(58, 84, 62)
    # four module studs, clockwise from top right
    b += star(94, 26, 7, C["red"]) + star(94, 76, 7, C["palm"])
    b += star(26, 76, 7, C["mustard"]) + star(26, 26, 7, C["seafoam"])
    return b


def sym_rechnungen():
    ink, red = C["ink"], C["red"]
    b = f'<rect x="40" y="31" width="38" height="50" fill="{C["paper"]}" stroke="{ink}" stroke-width="3" stroke-linejoin="round"/>'
    b += f'<rect x="35" y="25" width="48" height="10" rx="5" fill="{C["paper"]}" stroke="{ink}" stroke-width="3"/>'
    b += f'<rect x="35" y="77" width="48" height="10" rx="5" fill="{C["paper"]}" stroke="{ink}" stroke-width="3"/>'
    b += "".join(f'<rect x="46" y="{y}" width="{w}" height="3" fill="{ink}"/>' for y, w in [(42, 26), (50, 22), (58, 26)])
    b += f'<path d="{TITAN.path("€", 53, 75, 18, "middle")}" fill="{red}"/>'
    # quill
    b += f'<path d="M89 22 Q72 34 66 60 L69 61 Q80 40 92 26Z" fill="{C["cream"]}" stroke="{ink}" stroke-width="2.6" stroke-linejoin="round"/>'
    b += f'<path d="M66 60 L64 67" stroke="{ink}" stroke-width="2.6" stroke-linecap="round"/>'
    return b


def sym_kunden():
    ink = C["ink"]
    b = f'<circle cx="74" cy="44" r="10" fill="{C["slate"]}"/>'
    b += f'<path d="M56 84 Q56 60 74 60 Q92 60 92 84Z" fill="{C["slate"]}"/>'
    b += f'<circle cx="50" cy="48" r="12" fill="{C["paper"]}" stroke="{ink}" stroke-width="3"/>'
    b += f'<path d="M28 88 Q28 64 50 64 Q72 64 72 88Z" fill="{C["paper"]}" stroke="{ink}" stroke-width="3" stroke-linejoin="round"/>'
    b += f'<path d="M42 66 L50 71 L58 66 L58 76 L50 71 L42 76Z" fill="{C["red"]}" stroke="{ink}" stroke-width="1.6" stroke-linejoin="round"/>'
    return b


def sym_lager():
    ink = C["ink"]
    b = f'<path d="M24 76 L24 50 Q24 40 34 40 L74 40 L74 76Z" fill="{C["paper"]}" stroke="{ink}" stroke-width="3" stroke-linejoin="round"/>'
    b += f'<path d="M74 50 L86 50 Q90 50 92 55 L96 64 L96 76 L74 76Z" fill="{C["paper"]}" stroke="{ink}" stroke-width="3" stroke-linejoin="round"/>'
    b += f'<rect x="25.5" y="62" width="47" height="12.5" fill="{C["red"]}"/>'
    b += f'<path d="M78 54 L86 54 L90 62 L78 62Z" fill="{C["seafoam"]}" stroke="{ink}" stroke-width="2"/>'
    b += f'<path d="M24 76 L96 76" stroke="{ink}" stroke-width="3"/>'
    b += "".join(f'<circle cx="{x}" cy="78" r="8" fill="{ink}"/><circle cx="{x}" cy="78" r="3" fill="{C["dust"]}"/>' for x in (40, 82))
    b += f'<rect x="31" y="46" width="12" height="8" rx="2" fill="{C["mustard"]}" stroke="{ink}" stroke-width="2"/>'
    return b


def sym_zeiten():
    ink = C["ink"]
    b = f'<circle cx="60" cy="56" r="29" fill="{C["seafoam"]}" stroke="{ink}" stroke-width="3"/>'
    b += f'<circle cx="60" cy="56" r="22" fill="{C["paper"]}" stroke="{ink}" stroke-width="2"/>'
    for i in range(12):
        a = math.radians(i * 30)
        l = 5 if i % 3 == 0 else 2.5
        x1, y1 = 60 + 19 * math.sin(a), 56 - 19 * math.cos(a)
        x2, y2 = 60 + (19 - l) * math.sin(a), 56 - (19 - l) * math.cos(a)
        b += f'<line x1="{r(x1)}" y1="{r(y1)}" x2="{r(x2)}" y2="{r(y2)}" stroke="{ink}" stroke-width="2"/>'
    b += f'<path d="M60 56 L60 42 M60 56 L70 60" stroke="{ink}" stroke-width="3.4" stroke-linecap="round"/>'
    b += f'<path d="M60 56 L50 69" stroke="{C["red"]}" stroke-width="1.6" stroke-linecap="round"/>'
    b += f'<circle cx="60" cy="56" r="2.6" fill="{C["red"]}"/>'
    b += f'<rect x="56" y="22" width="8" height="6" rx="1.5" fill="{ink}"/>'
    return b


def sym_auftraege():
    ink = C["ink"]
    b = f'<g transform="rotate(45 60 56)"><rect x="26" y="50" width="68" height="12" fill="{C["mustard"]}" stroke="{ink}" stroke-width="2.6"/>'
    b += "".join(f'<line x1="{x}" y1="50" x2="{x}" y2="{56 if i % 2 else 58}" stroke="{ink}" stroke-width="1.6"/>' for i, x in enumerate(range(32, 92, 6)))
    b += '</g>'
    b += f'<g transform="rotate(-45 60 56)"><rect x="28" y="52" width="50" height="8" rx="2" fill="{C["paper"]}" stroke="{ink}" stroke-width="2.6"/>'
    b += f'<path d="M78 42 L92 42 Q96 42 96 46 L96 66 Q96 70 92 70 L78 70Z" fill="{C["red"]}" stroke="{ink}" stroke-width="2.6" stroke-linejoin="round"/></g>'
    return b


SYMBOLS = dict(rechnungen=sym_rechnungen, kunden=sym_kunden, lager=sym_lager, zeiten=sym_zeiten, auftraege=sym_auftraege)


def module_tile_body(key, col):
    """Module tile: frame in the module colour, the module's line symbol in Asphalt on the Cream panel."""
    if key in GLYPHS:
        sym = (f'<g transform="translate(30 27) scale(2.5)" fill="none" stroke="{C["ink"]}" stroke-width="2.3" '
               f'stroke-linecap="round" stroke-linejoin="round">{GLYPHS[key]}</g>')
    else:
        sym = SYMBOLS[key]()
    return tile_frame(col, key) + sym


def kontor_icon():
    return svg(120, 120, kontor_tile_body(), title="Kontor")


def module_icon(key, col, name):
    return svg(120, 120, module_tile_body(key, col), title=f"Kontor {name}")


def company_icon(co):
    b = f'<rect width="120" height="120" rx="28.8" fill="{C["ink"]}"/>'
    b += f'<g transform="translate(12 24) scale(0.8)">{plate_body(co, dark=True)}</g>'
    return svg(120, 120, b, title=f"Coors {COMPANY[co]['word']}")


def chc_icon():
    b = f'<rect width="120" height="120" rx="28.8" fill="{C["ink"]}"/>'
    b += f'<g transform="translate(14 14) scale(0.7667)">{chc_seal_body(dark=True)}</g>'
    return svg(120, 120, b, title="CHC Solutions")


def chc_profile():
    """Profile picture: the seal fills the square, for platforms that crop to a circle."""
    b = f'<rect width="120" height="120" fill="{C["ink"]}"/>' + chc_seal_body(dark=False)
    return svg(120, 120, b, title="CHC Solutions")


# ---------------------------------------------------------------- lockups
def wordpair(x, word, descriptor, dark, script_col, h):
    """'Coors' in Titan One over a script descriptor; mark height h. Returns (svg, width)."""
    ink = C["cream"] if dark else C["ink"]
    s1 = h * 0.40
    s2 = h * 0.36
    y1 = h * 0.50
    y2 = h * 0.90
    w1 = TITAN.width(word, s1, 0.01)
    w2 = SCRIPT.width(descriptor, s2)
    b = f'<path d="{TITAN.path(word, x, y1, s1, ls=0.01)}" fill="{ink}"/>'
    b += f'<path d="{SCRIPT.path(descriptor, x + h * 0.04, y2, s2)}" fill="{script_col}"/>'
    return b, max(w1, w2 + h * 0.04)


def company_lockup(co, dark=False):
    d = COMPANY[co]
    H = 84
    b = plate_body(co, dark)
    wp, w = wordpair(120 + 0.2 * H, "Coors", d["word"], dark, d["script_dark"] if dark else d["script"], H)
    W = 120 + 0.2 * H + w + 2
    return svg(W, H, b + wp, title=f"Coors {d['word']}")


def endorsed_lockup(co, dark=False):
    d = COMPANY[co]
    H = 84
    b = plate_body(co, dark)
    wp, w = wordpair(120 + 0.2 * H, "Coors", d["word"], dark, d["script_dark"] if dark else d["script"], H)
    W = 120 + 0.2 * H + w + 2
    rule = C["dust"] if dark else C["line"]
    txt = C["dust"] if dark else C["slate"]
    line = "Ein Unternehmen der CHC Solutions"
    size = 15.5
    tw = COND.width(line, size, 0.02)
    W2 = max(W, tw)
    b += f'<rect x="0" y="100" width="{r(W2)}" height="2" fill="{rule}"/>'
    b += f'<path d="{COND.path(line, W2 / 2, 124, size, "middle", 0.02)}" fill="{txt}"/>'
    return svg(W2, 130, b + wp, title=f"Coors {d['word']} – Ein Unternehmen der CHC Solutions")


def chc_lockup(dark=False):
    H = 120
    b = chc_seal_body(dark)
    ink = C["cream"] if dark else C["ink"]
    sc = C["dust"] if dark else C["slate"]
    x = 120 + 0.2 * H
    b += f'<path d="{TITAN.path("CHC", x, 62, 52, ls=0.02)}" fill="{ink}"/>'
    b += f'<path d="{SCRIPT.path("Solutions", x + 4, 106, 44)}" fill="{sc}"/>'
    w = max(TITAN.width("CHC", 52, 0.02), SCRIPT.width("Solutions", 44) + 4)
    return svg(x + w + 2, H, b, title="CHC Solutions")


def kontor_lockup(dark=False):
    """Compact lockup: tile + Kontor + by Coors Software."""
    H = 120
    b = kontor_tile_body("kl")
    ink = C["cream"] if dark else C["ink"]
    sc = C["red_light"] if dark else C["red_deep"]
    x = 120 + 0.2 * H
    b += f'<path d="{TITAN.path("Kontor", x, 66, 56, ls=0.01)}" fill="{ink}"/>'
    b += f'<path d="{SCRIPT.path("by Coors Software", x + 4, 108, 36)}" fill="{sc}"/>'
    w = max(TITAN.width("Kontor", 56, 0.01), SCRIPT.width("by Coors Software", 36) + 4)
    return svg(x + w + 2, H, b, title="Kontor by Coors Software")


# ---------------------------------------------------------------- hero wordmark: neon arrow + KONTOR + banner
def hero_body(dark=False):
    ink = C["ink"]
    b = ""
    # neon arrow: tube from lower left, up and over, pointing right
    tube = "M84 150 C66 96 92 56 170 50 L452 34"
    b += f'<path d="{tube}" fill="none" stroke="{ink}" stroke-width="30" stroke-linecap="round" stroke-linejoin="round"/>'
    b += f'<path d="{tube}" fill="none" stroke="{C["mustard"]}" stroke-width="21" stroke-linecap="round"/>'
    b += f'<path d="{tube}" fill="none" stroke="{C["red"]}" stroke-width="9" stroke-linecap="round"/>'
    b += f'<path d="{tube}" fill="none" stroke="{C["paper"]}" stroke-width="2.6" stroke-linecap="round"/>'
    head = "M444 4 L520 30 L450 66 Q458 36 444 4Z"
    b += f'<path d="{head}" fill="{C["mustard"]}" stroke="{ink}" stroke-width="8" stroke-linejoin="round"/>'
    b += f'<path d="M458 22 L496 31 L462 48 Q466 35 458 22Z" fill="{C["red"]}"/>'
    # KONTOR
    d = TITAN.path("KONTOR", 300, 190, 118, "middle", 0.015)
    b += f'<path d="{d}" transform="translate(7 7)" fill="{ink}" stroke="{ink}" stroke-width="16" stroke-linejoin="round"/>'
    b += f'<path d="{d}" fill="{ink}" stroke="{ink}" stroke-width="16" stroke-linejoin="round"/>'
    b += f'<path d="{d}" fill="{C["cream"]}" stroke="{C["cream"]}" stroke-width="7" stroke-linejoin="round"/>'
    b += f'<path d="{d}" fill="{C["red"]}"/>'
    # banner with folded tails
    g = '<g transform="rotate(-4 300 238)">'
    g += f'<path d="M150 222 L118 226 L132 244 L116 262 L170 258Z" fill="{C["mustard"]}" stroke="{ink}" stroke-width="4" stroke-linejoin="round"/>'
    g += f'<path d="M450 222 L482 226 L468 244 L484 262 L430 258Z" fill="{C["mustard"]}" stroke="{ink}" stroke-width="4" stroke-linejoin="round"/>'
    g += f'<path d="M150 214 Q300 202 450 214 L450 254 Q300 242 150 254Z" fill="{C["paper"]}" stroke="{ink}" stroke-width="4" stroke-linejoin="round"/>'
    g += f'<path d="{SCRIPT.path("by Coors Software", 300, 242, 34, "middle")}" fill="{C["red_deep"]}"/>'
    g += '</g>'
    b += g
    # sparkles
    spark = C["mustard"] if dark else C["red"]
    b += star(548, 86, 15, spark) + star(526, 150, 8, C["mustard"]) + star(60, 92, 10, C["mustard"]) + star(470, 268, 9, spark)
    return b


def hero(dark=False):
    return svg(600, 290, hero_body(dark), vb="20 -6 560 296", title="Kontor by Coors Software")


# ---------------------------------------------------------------- export list
def all_files():
    f = {}
    for dark in (False, True):
        t = "dark" if dark else "light"
        f[f"kontor-hero-{t}"] = hero(dark)
        f[f"kontor-lockup-{t}"] = kontor_lockup(dark)
        f[f"chc-solutions-lockup-{t}"] = chc_lockup(dark)
        f[f"chc-solutions-mark-{t}"] = chc_mark(dark)
        for co in COMPANY:
            f[f"coors-{co}-lockup-{t}"] = company_lockup(co, dark)
            f[f"coors-{co}-endorsed-{t}"] = endorsed_lockup(co, dark)
            f[f"coors-{co}-mark-{t}"] = company_mark(co, dark)
    f["kontor-icon"] = kontor_icon()
    f["kontor-favicon"] = svg(120, 120, favicon_body(), title="Kontor")
    for key, name, _, col, _ in MODULES:
        f[f"kontor-{key}-icon"] = module_icon(key, col, name)
    for co in COMPANY:
        f[f"coors-{co}-icon"] = company_icon(co)
    f["chc-solutions-icon"] = chc_icon()
    f["chc-solutions-profile"] = chc_profile()
    return f
