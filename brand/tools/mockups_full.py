"""Full style-sheet look of the seven optional app styles, light AND dark, ten screens each — for Claas to decide
which elements of which style go into the app and which stay out (legibility, contrast). Nordlicht II, the default
that stays as it is, is shown with real app screenshots (Roborazzi, StyleSampleShotsTest) as the reference.

Source of each look: the round-1/2 style samples (mockups_styles.py) and the Drive-In screens (mockups.py). Each of
those was drawn in one look only; the other look is derived here by mapping the style's colours onto the light/dark
palette the app already uses for that style (ui/theme/styles/*.kt), with glows dropped in light looks (the style
guides keep glow for dark). All data is sample data with the TEST prefix.

    python3 brand/tools/mockups_full.py && node brand/tools/render_full.js
"""
import os
import re

import mockups as M
import mockups_styles as S

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "styles")
SHOTS = os.path.abspath(os.path.join(HERE, "..", "..", "build", "guide-shots"))

TEXT_RE = re.compile(r"(--(?:ink|mut|sub|link|onacc|onink|greet|tsub|ok|warn)|(?<![-\w])color)(:\s*)#([0-9A-Fa-f]{6})([0-9A-Fa-f]{2})?(?![0-9A-Fa-f])")
HEX_RE = re.compile(r"#([0-9A-Fa-f]{6})([0-9A-Fa-f]{2})?(?![0-9A-Fa-f])")
GLOW_RE = re.compile(r"0 0 \d+px (?:rgba\([^)]*\)|#[0-9A-Fa-f]{6,8})")


def derive(css, key, fill, text, glow_off=False, extra=""):
    """The other look of a style: same rules, scoped to .ph.<key>.alt, colours mapped."""
    fill = {k.upper(): v for k, v in fill.items()}
    text = {k.upper(): v for k, v in text.items()}
    out = css.replace(f".ph.{key}", f".ph.{key}.alt")

    def t(m):
        h = m.group(3).upper()
        v = text.get(h, fill.get(h, "#" + h))
        return f"{m.group(1)}{m.group(2)}{v.replace('#', '#@@')}{m.group(4) or ''}"  # @@: not mapped again below
    out = TEXT_RE.sub(t, out)

    def f(m):
        h = m.group(1).upper()
        return fill.get(h, "#" + h) + (m.group(2) or "")
    out = HEX_RE.sub(f, out).replace("#@@", "#")
    if glow_off:
        out = GLOW_RE.sub("0 0 0 transparent", out).replace("text-shadow:", "--x-text-shadow:")
        out = re.sub(r"rgba\(\d+,\d+,\d+,\.\d+\)", "transparent", out)
    return out + "\n" + extra.replace("&", f".ph.{key}.alt")


# ------------------------------------------------------------------------------------------- the seven styles
# key: (name, sheet look, mapping for the other look, elements to decide on)
LOOKS = {
    "klar": dict(name="Klare Linie", base="hell", fill={
        "F6F1E4": "#1B1A17", "FFFFFF": "#2A2823", "EFE6CF": "#23221E", "D9CFB8": "#4A463D", "1E1E1E": "#D9D2C0",
        "2A5D9A": "#8DB4E8", "E2662A": "#F5A35C", "C8362E": "#FF5A5F", "C9D6EA": "#2F3F55", "4A4A4A": "#B5AFA0",
        "555555": "#B5AFA0", "3F6B2F": "#8CC78A", "8A5A0E": "#F0B860"},
        text={"1E1E1E": "#F2EDE0", "FFFFFF": "#1B1A17"},
        extra="& .btn{background:#2A2823} & .btn.p,& .fab{color:#1E1E1E} & .nav a.on span.pill{color:#1E1E1E} "
              "& .odc{color:#1B1A17!important} & .st.od{color:#1B1A17} & .bar h1{color:#F5A35C} & .note{background:#2A2823}"),
    "noir": dict(name="Nordlicht Noir", base="dunkel", fill={
        "0A0A0A": "#F7F4EC", "121418": "#FFFFFF", "1A1D22": "#EFEAE0", "262A30": "#D9D2C3", "4A525A": "#B8AF9C",
        "8C7853": "#A08A5C", "D4AF37": "#A8862A", "2E2A20": "#E6DCC2", "F9F9FB": "#0A0A0A", "A9AEB4": "#4A525A",
        "8FC9A2": "#2E6B45", "6F93C7": "#0B1D33"},
        text={"0A0A0A": "#0A0A0A", "D4AF37": "#7A5C10", "F9F9FB": "#0A0A0A"},
        extra="& .kpi .card:first-child{color:#F7F4EC} & .kpi .card:first-child .lbl{color:#EBCB66!important} "
              "& .kpi .card:first-child .sub{color:#C9CED4} & .st.od{background:#0B1D33;color:#EBCB66;border-color:#0B1D33}"),
    "werk": dict(name="Werk 17", base="dunkel", fill={
        "121417": "#ECEDEE", "1C1F23": "#FFFFFF", "2A2E33": "#D5D8DC", "3A3F46": "#9AA0A7", "24282D": "#F4F5F6",
        "0D0F11": "#DADDE0", "6C727A": "#8A9098", "E5A910": "#B07F00", "23C55E": "#1F7A3D", "E8E4DC": "#1C1F23",
        "A9AFB6": "#4E555D", "000000": "#00000055"},
        text={"121417": "#121417", "FF6B00": "#A84300", "E5A910": "#7A5A00", "23C55E": "#1F7A3D", "E8E4DC": "#1C1F23"},
        extra="& .bar{background:linear-gradient(180deg,#2A2E33,#1C1F23)} & .bar h1{color:#E8E4DC} "
              "& .bar::after{background:repeating-linear-gradient(-45deg,#E5A910 0 8px,#121417 8px 16px)} & .timer{color:#E8E4DC}"),
    "schu": dict(name="Schutzraum", base="hell", fill={
        "EDE6D3": "#10161D", "F8F3E6": "#1B2430", "FFFFFF": "#2A3644", "E2D9C2": "#26313F", "CFC5AC": "#3A4656",
        "004B87": "#2A6CB0", "002E54": "#0B2440", "4A525A": "#8A9098", "BE3A14": "#FF6B4A", "1B2430": "#EDE6D3",
        "8A9098": "#A9B0B8", "6A737C": "#5A636C", "BFD4EA": "#BFD4EA", "2E7A2E": "#7CC79A", "9A4A00": "#F0A040",
        "C9CED4": "#C9CED4", "1B243033": "#00000066"},
        text={"1B2430": "#EDE6D3", "004B87": "#8FC1FF", "FFFFFF": "#FFFFFF", "4A525A": "#C9CED4", "BE3A14": "#FF6B4A"},
        extra="& .card{box-shadow:inset 0 0 0 1px #2A3644,3px 3px 0 #00000066} & .odc{color:#10161D!important} "
              "& .st.od{color:#10161D} & .lbl{color:#FFFFFF}"),
    "anst": dict(name="Anstoß", base="dunkel", fill={
        "0A1126": "#F2F5FA", "0D1530": "#FFFFFF", "111B3A": "#FFFFFF", "14224A": "#DCE4F2", "16244C": "#FFFFFF",
        "1E3A7A": "#C9D8F5", "22305A": "#B8C4DC", "00E5FF": "#00697F", "5FF2FF": "#2AA3BA", "00B8D4": "#00879E",
        "10B981": "#0F7A55", "FF007A": "#C8004A", "FF2E95": "#C8004A", "B00056": "#8E0035", "FF8AC4": "#E0609A",
        "FFFFFF": "#0A1126", "A9B6D6": "#3E4A66"},
        text={"0A1126": "#0A1126", "00E5FF": "#00697F", "FFFFFF": "#0A1126", "F3B61F": "#8A5E08", "A9B6D6": "#3E4A66"},
        glow_off=True,
        extra="& .odc,& .odc *{color:#FFFFFF!important} & .fab{border-color:#0A1126} & .st.od{color:#FFFFFF} "
              "& .bar{background:linear-gradient(180deg,#14224A,#0A1126);color:#FFFFFF;border-bottom-color:#00697F}"),
    "neon": dict(name="Neon Nights", base="dunkel", fill={
        "12002B": "#F7F3FC", "1E0645": "#FFFFFF", "2C0B5E": "#EDE5F7", "3B1673": "#CDBDE6", "FFF1F8": "#1E0B36",
        "C9B6E8": "#5B4A78", "FF2E97": "#C2185B", "18E0FF": "#6A2BC2", "B166FF": "#7B3FD0", "3DFFB4": "#1E7A55",
        "FFD23D": "#8A5A0E"},
        text={"12002B": "#FFFFFF", "FFF1F8": "#1E0B36", "18E0FF": "#6A2BC2", "FF2E97": "#C2185B"},
        glow_off=True,
        extra="& .bar h1{color:#1E0B36} & .greet{color:#C2185B!important} & .av{background:#FFFFFF}"),
}

DRIVE_ELEMENTS = None  # Drive-In uses mockups.py directly (it has its own .dark look)

# Elements per style: (element, what the sheet does, verdict for the app). Verdict: ok / watch / out.
ELEMENTS = {
    "drive": [
        ("Top bar", "Always dark Asphalt bar, Mustard + Ketchup stripe below", "ok – strong identity, readable in both looks"),
        ("Cards", "2 px ink outline + hard 4 px offset shadow", "ok – the signature; shadow needs a calm outline colour in dark"),
        ("Buttons", "Outline + hard shadow; main action filled Ketchup", "watch – Ketchup clashes with rule 7 (red = warning)"),
        ("Chips", "Pill, 2 px outline, active filled Asphalt", "ok"),
        ("+ button", "Ketchup circle with Mustard offset shadow", "ok"),
        ("Headings", "Titan One (already in the app)", "ok – headings only"),
        ("Body / figures", "Roboto Condensed, figures in Roboto Mono", "watch – a body-font change needs a full layout check"),
        ("Decoration", "Script greeting (Yellowtail), checker strip", "watch – script only for one greeting line"),
    ],
    "klar": [
        ("Top bar", "Light, title in orange Fredoka, 2 px ink line", "ok"),
        ("Cards", "2 px black ink outline, no shadow", "ok – very clear, best legibility of the seven"),
        ("Buttons", "Ink outline; main action orange with black text", "ok"),
        ("Chips", "Pill with ink outline, active blue", "ok"),
        ("+ button", "Orange with ink outline", "ok"),
        ("Hints", "Speech bubble with tail", "ok – charming, hints only"),
        ("Body / figures", "Nunito ExtraBold figures, Comic Neue greeting", "watch – Comic Neue only for the greeting"),
    ],
    "noir": [
        ("Top bar", "Black, gold hairline + double rule", "ok"),
        ("Cards", "1 px gold-brown hairline with inner double frame", "ok in dark; watch in light – hairlines get faint"),
        ("Buttons", "Gold gradient main action, outlined gold capitals", "watch – spaced capitals take width; gold text on light is weak"),
        ("Chips", "Square, hairline; active = gold outline", "watch – active state shown by colour only, needs an icon"),
        ("+ button", "Gold coin with ring", "ok"),
        ("Inputs", "Underline only, no box", "out – below Material input visibility, hard for older users"),
        ("Fonts", "Cinzel / Jost; app uses Cormorant SC for headings", "ok as in the app"),
    ],
    "werk": [
        ("Top bar", "Steel gradient, hazard stripes below (both looks)", "ok – stripes are decoration only"),
        ("Cards", "Steel plate with 4 rivets, hard shadow", "watch – rivets busy in long lists; fine for summary cards"),
        ("Buttons", "Square, capitals; main action orange + hard shadow", "ok"),
        ("Chips", "Square, capitals, active orange", "ok"),
        ("+ button", "Rounded square, Mustard offset shadow", "ok"),
        ("Figures", "Share Tech Mono (terminal)", "watch – mono widens amounts; ok for totals"),
        ("Greeting", "Saira Stencil", "watch – stencil only at large sizes"),
    ],
    "schu": [
        ("Top bar", "Green steel plate with bolts, yellow skewed title", "ok in light; dark keeps the green plate"),
        ("Cards", "3 px steel frame, inner white line", "ok"),
        ("Buttons", "3 px frame; main action blue with yellow underline bar", "ok"),
        ("Chips", "Square-ish, capitals", "ok"),
        ("+ button", "Blue with yellow ring and dotted gear edge", "watch – gear edge fine, but busy at 56 dp"),
        ("Labels", "Steel plaques for small labels", "ok"),
        ("Bottom bar", "Blue with yellow top line", "ok"),
        ("Figures", "Share Tech Mono", "watch – as Werk 17"),
    ],
    "anst": [
        ("Top bar", "Navy with three speed stripes, gold gradient title (navy in both looks)", "watch – gradient text can't be read by every screen reader setting; keep plain text underneath"),
        ("Cards", "Gradient border (cyan → pink), glass fill", "ok in dark; light gets flat borders"),
        ("Key figure", "Gold 'player card' for the first figure", "ok – one per screen"),
        ("Buttons", "Italic capitals, glow; main action gold gradient", "watch – glow costs on old phones; italic capitals harder to read"),
        ("Chips", "Skewed (slanted) chips", "ok"),
        ("+ button", "Rotated square (diamond) with glow", "ok"),
        ("Figures", "Teko, tall condensed", "watch – Teko at 22 px is the floor"),
    ],
    "neon": [
        ("Top bar", "Pink tube line with glow", "ok in dark; light: flat line"),
        ("Cards", "Violet tube outline, key card glows cyan", "ok"),
        ("Buttons", "Outlined cyan capitals; main action pink with glow", "watch – glow only in dark; capitals with wide spacing"),
        ("Chips", "Outline, active = cyan tube glow", "watch – active by colour only, needs an icon"),
        ("+ button", "Pink with glow", "ok"),
        ("Greeting", "Monoton (neon sign)", "watch – only ≥32 px, never for data"),
        ("Body", "Rajdhani (small lowercase)", "watch – body at 17 px minimum"),
    ],
}

CSS_EXTRA = """
.sty{display:flex;align-items:baseline;gap:10px} .sty h1{margin:0}
.grid{display:grid;grid-template-columns:repeat(5,1fr);gap:3mm 4mm;margin-top:3mm;justify-items:center}
.cap{font-size:10px;font-weight:700;text-align:center;margin-top:2px}
.el{width:100%;border-collapse:collapse;font-size:11px} .el td,.el th{border-bottom:1px solid #DCCFB3;padding:3px 6px;text-align:left;vertical-align:top}
.el th{font-size:10px;text-transform:uppercase;letter-spacing:.06em;color:#5E605C}
.v-ok{color:#2E7045;font-weight:700} .v-watch{color:#8A5A0E;font-weight:700} .v-out{color:#B42A24;font-weight:700}
.shot{border:1.5px solid #22282B;border-radius:14px;overflow:hidden;box-shadow:3px 3px 0 #22282B}
"""


def phone(key, fnc, scale, alt=False, drive_dark=False):
    w, h = (390 + 20) * scale, (844 + 20) * scale
    cls = f"ph {key}{' alt' if alt else ''}" if key != "drive" else f"ph{' dark' if drive_dark else ''}"
    return (f'<div style="width:{w:.1f}px;height:{h:.1f}px;flex:none"><div class="sc" style="transform:scale({scale})">'
            f'<div class="shell" style="box-shadow:4px 4px 0 #22282B"><div class="{cls}">{fnc()}</div></div></div></div>')


def verdict(v):
    k = v.split(" ")[0].strip("–")
    return f'<span class="v-{k}">{k}</span>{v[len(k):]}'



# Claas, 17.12.2026 (after v1 of the decision sheet): overdue ("negative highlight") is the same filled alert colour in
# light and dark; Noir and Neon Nights fill it instead of outlining it; Schutzraum's top bar is plain green, no frame.
FIXES = """
.ph.klar.alt .odc{background:#C8362E!important;border-color:#C8362E!important;color:#FFFFFF!important}
.ph.klar.alt .odc *{color:#FFFFFF!important}
.ph.klar.alt .st.od{background:#C8362E;border-color:#C8362E;color:#FFFFFF}
.ph.schu.alt .odc{background:#BE3A14!important;border-color:#BE3A14!important;color:#FFFFFF!important}
.ph.schu.alt .odc .big,.ph.schu.alt .odc span:not(.lbl){color:#FFFFFF!important}
.ph.schu.alt .odc .lbl{background:#FFD100;color:#1B2430!important}
.ph.schu.alt .st.od{background:#BE3A14;border-color:#BE3A14;color:#FFFFFF}
.ph.schu .bar,.ph.schu.alt .bar{border:0!important;box-shadow:none!important;background:radial-gradient(ellipse at 50% 30%,#2A5E4A,#1F4A3A 70%)!important}
.ph.noir .odc,.ph.noir.alt .odc{background:#8E1B24!important;border:1px solid #8E1B24!important;color:#F9F9FB!important;box-shadow:inset 0 0 0 3px #8E1B24,inset 0 0 0 4px #D9A0A5!important}
.ph.noir .odc *,.ph.noir.alt .odc *,.ph.noir .odc .lbl,.ph.noir.alt .odc .lbl{color:#F9F9FB!important}
.ph.noir .st.od,.ph.noir.alt .st.od{background:#8E1B24;border-color:#8E1B24;color:#F9F9FB}
.ph.neon .odc,.ph.neon.alt .odc{background:#D6116E!important;border-color:#D6116E!important;color:#FFFFFF!important}
.ph.neon .odc *,.ph.neon.alt .odc *{color:#FFFFFF!important}
.ph.neon .st.od,.ph.neon.alt .st.od{background:#D6116E;border-color:#D6116E;color:#FFFFFF}
.ph.neon.alt .odc{box-shadow:none!important}
.ph.dark .odc{background:#C8312B!important;border-color:#C8312B!important;color:#F6EEDC!important}
.ph.dark .odc *{color:#F6EEDC!important}
.ph.dark .st.od{background:#C8312B;border-color:#C8312B;color:#F6EEDC}
"""


def all_css():
    keys = ["klar", "noir", "drive", "schu", "werk", "anst", "neon"]
    sheet = {s["key"]: s for s in S.STYLES}
    css = "\n".join(sheet[k]["css"] for k in keys if k in sheet)
    for k in keys:
        if k in LOOKS:
            L = LOOKS[k]
            css += "\n" + derive(sheet[k]["css"], k, L["fill"], L["text"], L.get("glow_off", False), L.get("extra", ""))
    return css + FIXES


def build_changes():
    """Small sheet with only the screens Claas' 17.12. changes touch: Start, Rechnungen, Zahlungen, light + dark."""
    pages = []
    shown = [("klar", "Klare Linie", "Dark: overdue now the same filled red with white text as in light (was salmon with dark text)."),
             ("schu", "Schutzraum", "Top bar plain green, no grey frame or bolts (both looks). Dark: overdue the same filled red with white text as in light."),
             ("noir", "Nordlicht Noir", "Overdue filled in a deep wine red with a fine rose inner line — quieter than a signal red, in both looks (was gold outline)."),
             ("neon", "Neon Nights", "Overdue filled in hot pink with white text, in both looks (was pink outline); glow stays in dark."),
             ("drive", "Drive-In", "Same issue as Klare Linie: dark overdue was salmon with dark text, now Ketchup with cream text as in light.")]
    scr = [("Start", M.s_start), ("Rechnungen", M.s_rechnungen), ("Zahlungen", M.s_zahlungen)]
    for i, (k, nm, what) in enumerate(shown, 1):
        if k == "drive":
            looks = [("hell", False, False), ("dunkel", False, True)]
        else:
            base = LOOKS[k]["base"]
            looks = [("hell", base == "dunkel", False), ("dunkel", base == "hell", False)]
        cells = "".join(f'<div style="display:flex;flex-direction:column;align-items:center">{phone(k, f, 0.4, alt=a, drive_dark=d)}<div class="cap">{t} · {lk}</div></div>'
                        for lk, a, d in looks for t, f in scr)
        pages.append(f"""<section class="pg"><div class="sty"><span class="kd">Change {i}/5</span><h1 class="t" style="font-size:26px">{nm}</h1></div>
<p class="lead" style="font-size:13px;margin:2px 0 0">{what}</p>
<div style="display:flex;justify-content:space-between;margin-top:4mm">{cells}</div>
{M.footer(f"{nm} · changes 17.12.", i).replace("Drive-In screens", "styles in full").replace("Style test · not the app brand", "Decision sheet · changes")}</section>""")
    ff = M.font_faces(lambda nm: "file://" + os.path.abspath(os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts", nm + ".woff2")))
    html = (f'<!doctype html><html lang="de"><head><meta charset="utf-8"><title>Kontor styles · changes</title><style>{ff}{S.faces()}{M.DOC_CSS}{M.PHONE_CSS}{all_css()}{CSS_EXTRA}</style></head>'
            f'<body>{"".join(pages)}</body></html>')
    open(os.path.join(OUT, "styles-changes.html"), "w").write(html)
    return len(pages)


def build():
    keys = ["klar", "noir", "drive", "schu", "werk", "anst", "neon"]
    sheet = {s["key"]: s for s in S.STYLES}
    css = all_css()
    names = {k: (LOOKS[k]["name"] if k in LOOKS else "Drive-In") for k in keys}
    pages, n = [], [0]

    def add(html, label):
        n[0] += 1
        pages.append(f'<section class="pg">{html}{M.footer(label, n[0]).replace("Drive-In screens", "styles in full").replace("Style test · not the app brand", "Decision sheet · styles in full")}</section>')

    screens = [(s[1], s[2]) for s in M.SCREENS]

    # cover
    row = "".join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:4px">'
                  f'<div style="display:flex;gap:4px">{phone(k, M.s_start, 0.17, alt=(k in LOOKS and LOOKS[k]["base"] == "dunkel"))}'
                  f'{phone(k, M.s_start, 0.17, alt=(k in LOOKS and LOOKS[k]["base"] == "hell"), drive_dark=(k == "drive"))}</div>'
                  f'<b style="font-size:11px">{names[k]}</b></div>' for k in keys)
    add(f"""<span class="no" style="font-size:24px">Decision sheet</span><h1 class="t" style="font-size:36px">The seven styles in full — light and dark</h1><div class="rs"></div>
<p class="lead">How each optional style would look with <b>all</b> elements of its style sheet: top bar, outlines, shadows, chip and button shapes, fonts and decoration —
ten screens each, light and dark. Today the app takes only colours, corners and the heading font from each style. Per style, a table lists the elements
with a first verdict (<span class="v-ok">ok</span> / <span class="v-watch">watch</span> / <span class="v-out">out</span>) on legibility and contrast, for you to tick what goes in.
<b>Nordlicht II</b> stays as it is; its real app screens are at the end for reference.</p>
<div style="display:flex;justify-content:space-between;margin-top:7mm">{row}</div>
<p style="font-size:11px;color:#5E605C;margin-top:6mm">Mock-ups, not the app: sheet looks drawn from the style samples of 12.–16.12.; the second look of each style is derived from the light/dark colours the app
already uses for it. Same sample data (TEST) in every style. Each style's sheet was drawn in one look: Klare Linie and Schutzraum light, Nordlicht Noir, Werk 17, Anstoß and Neon Nights dark;
Drive-In both.</p>""", "Cover")

    for k in keys:
        nm = names[k]
        el = "".join(f"<tr><td><b>{a}</b></td><td>{b}</td><td>{verdict(c)}</td></tr>" for a, b, c in ELEMENTS[k])
        if k == "drive":
            looks = [("hell", False, False), ("dunkel", False, True)]
        else:
            base = LOOKS[k]["base"]
            looks = [("hell", base == "dunkel", False), ("dunkel", base == "hell", False)]
        big = "".join(f'<div style="display:flex;flex-direction:column;align-items:center">{phone(k, M.s_start, 0.5, alt=a, drive_dark=d)}<div class="cap">Start · {lk}</div></div>'
                      for lk, a, d in looks)
        add(f"""<div class="sty"><span class="kd">Style</span><h1 class="t" style="font-size:30px">{nm}</h1></div>
<div style="display:flex;gap:8mm;margin-top:4mm;align-items:flex-start"><div style="display:flex;gap:5mm">{big}</div>
<div style="flex:1"><table class="el"><tr><th style="width:18%">Element</th><th style="width:40%">In the style sheet</th><th>First verdict for the app</th></tr>{el}</table>
<p style="font-size:10.5px;color:#5E605C;margin-top:4px">Verdicts are a first read on legibility, contrast and rule 7/14 of the interface rules; size cost of any element is code only (a few KB), fonts aside.</p></div></div>""",
            f"{nm} · elements")
        for lk, a, d in looks:
            cells = "".join(f'<div style="display:flex;flex-direction:column;align-items:center">{phone(k, f, 0.33, alt=a, drive_dark=d)}<div class="cap">{t}</div></div>' for t, f in screens)
            add(f"""<div class="sty"><span class="kd">{lk.capitalize()}</span><h1 class="t" style="font-size:24px">{nm} — {lk}</h1></div>
<div class="grid">{cells}</div>""", f"{nm} · {lk}")

    # Nordlicht II, real app
    order = ["01_start", "02_verkauf", "03_rechnungen", "04_rechnung", "05_neue_rechnung", "06_warnung", "08_kunde", "09_geld", "10_betrieb", "11_darstellung"]
    for lk in ("hell", "dunkel"):
        imgs = "".join(f'<div style="display:flex;flex-direction:column;align-items:center"><img class="shot" style="width:118px" src="file://{SHOTS}/SAMPLE_NORDLICHT_II_{lk}_{o}.png"><div class="cap">{o[3:].replace("_", " ").title()}</div></div>'
                       for o in order if os.path.exists(f"{SHOTS}/SAMPLE_NORDLICHT_II_{lk}_{o}.png"))
        add(f"""<div class="sty"><span class="kd">Reference · real app</span><h1 class="t" style="font-size:24px">Nordlicht II — {lk} (stays as is)</h1></div>
<div style="display:grid;grid-template-columns:repeat(6,1fr);gap:5mm 4mm;margin-top:4mm;justify-items:center">{imgs}</div>""", f"Nordlicht II · {lk}")

    ff = M.font_faces(lambda nm: "file://" + os.path.abspath(os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts", nm + ".woff2")))
    html = (f'<!doctype html><html lang="de"><head><meta charset="utf-8"><title>Kontor styles in full</title><style>{ff}{S.faces()}{M.DOC_CSS}{M.PHONE_CSS}{css}{CSS_EXTRA}</style></head>'
            f'<body>{"".join(pages)}</body></html>')
    open(os.path.join(OUT, "styles-full.html"), "w").write(html)
    return len(pages)


if __name__ == "__main__":
    print(build(), "pages;", build_changes(), "change pages")
