import json, os, html
S = os.path.dirname(os.path.abspath(__file__)) + "/.."
NL = os.path.abspath(S + "/nl2/Nordlicht II")
ICONS = "/home/user/rechnungs-app/brand/icons/CHC-KON-App-Icons-261220-v1"
tok = json.load(open(NL + "/tokens.json"))
C = {t["name"]: t for t in tok["color"]["tokens"]}
def hexv(n, theme="light"):
    v = C[n]["value"]; return v[theme] if isinstance(v, dict) else v
e = html.escape
def img(path, h=None, w=None, cls=""):
    st = (f"height:{h};" if h else "") + (f"width:{w};" if w else "")
    return f'<img class="{cls}" src="file://{path}" style="{st}">'
LOGO = NL + "/assets/Logos/"; MOD = NL + "/assets/Kontor-Module/"
pages = []
def page(label, body, dark=False, n=[0]):
    n[0] += 1
    logo = LOGO + ("chc-solutions-lockup-dark.svg" if dark else "chc-solutions-lockup-light.svg")
    pages.append(f'''<section class="page{' dark' if dark else ''}">{body}
<footer><span class="lbl">{e(label)} · {n[0]:02d}</span><span class="conf">Intern · Stand 22.12.2026</span>{img(logo, h="7mm")}</footer></section>''')
def kicker(t): return f'<div class="kicker">{e(t)}</div>'
def ticks(inner, colour="var(--coral)"): return f'<div class="ticks" style="--tc:{colour}">{inner}</div>'

# 1 Cover
page("Nordlicht II", f'''<div class="cover">
{kicker("Coors · CHC Brand System")}
<h1 class="display">Nordlicht II</h1>
<p class="lead">The brand system of the Coors / CHC group: CHC Solutions, Coors Software, Coors Advisory and the product Kontor. Cool, crisp and built to grow.</p>
<div class="coverlogos">{img(LOGO+"chc-solutions-lockup-dark.svg",h="14mm")}{img(LOGO+"coors-software-lockup-dark.svg",h="14mm")}{img(LOGO+"coors-advisory-lockup-dark.svg",h="14mm")}{img(LOGO+"kontor-lockup-dark.svg",h="14mm")}</div>
<p class="meta">Design system version of 10.12.2026 (based on guide v3.0, November 2026), with the additions decided up to 22.12.2026.</p></div>''', dark=True)

# 2 Architecture
rows = [("CHC Solutions","chc-solutions.com","Group / holding","CC monogram in a circle","coral","Coral inner C","chc-solutions-icon.svg"),
        ("Coors Software","coors-software.com","Develops and sells Kontor and future products","Corner ticks around cs","coral","Coral bar","coors-software-icon.svg"),
        ("Coors Advisory","coors-advisory.com","Consulting: change management, AI adoption, process work, Kontor implementations","Corner ticks around ca","mint","Mint bar","coors-advisory-icon.svg"),
        ("Kontor","by Coors Software","The app","Midnight tile, k, ticks in four module colours","coral","Four module colours","kontor-icon.svg")]
tr = "".join(f'<tr><td>{img(LOGO+f,h="12mm")}</td><td><b>{e(a)}</b><br><span class="muted">{e(b)}</span></td><td>{e(c)}</td><td>{e(d)}</td><td><span class="sw" style="background:{hexv(col)}"></span>{e(acc)}</td></tr>' for a,b,c,d,col,acc,f in rows)
page("Brand architecture", f'''{kicker("01 · Brand architecture")}<h2>Four names, three kinds of mark</h2>
<table class="t"><tr><th></th><th>Name</th><th>Role</th><th>Mark</th><th>Accent</th></tr>{tr}</table>
<div class="cols3">
<div class="card">{ticks("<b>Corner ticks</b> = the Coors companies.<br><b>Circle</b> = the group.<br><b>Tile</b> = the product.")}</div>
<div class="card"><h3>Group naming</h3><p>Add „Ein Unternehmen der CHC Solutions“ under the Coors lockup. Never two logos side by side at the same size.</p></div>
<div class="card warn"><h3>Open</h3><p>Registered domains are coors-solutions.com and chc-advisory.com; the guide uses CHC Solutions and Coors Advisory. Align before first external use.</p></div></div>''')

# 3 Logos
def logo_row(dark):
    sfx = "dark" if dark else "light"
    items = [("coors-software-lockup",""),("coors-advisory-lockup",""),("chc-solutions-lockup",""),("kontor-lockup","")]
    return "".join(f'<div class="lg">{img(LOGO+f"{n}-{sfx}.svg",h="13mm")}</div>' for n,_ in items)
marks = "".join(f'<div class="lg sm">{img(LOGO+f,h="16mm")}<span>{e(f.replace(".svg",""))}</span></div>' for f in ["coors-software-mark-light.svg","coors-advisory-mark-light.svg","chc-solutions-monogram-light.svg","coors-software-icon.svg","coors-advisory-icon.svg","chc-solutions-icon.svg","kontor-icon.svg"])
page("Logos", f'''{kicker("02 · Logos")}<h2>Lockups, marks and icons</h2>
<div class="logogrid light">{logo_row(False)}</div><div class="logogrid darkbg">{logo_row(True)}</div>
<div class="markrow">{marks}</div>
<p class="note">-light files on Snow or white (Midnight letters, Dusk ticks); -dark files on Midnight (Snow letters, Frost ticks). The coral bar turns coral-light on Midnight. Icons are Midnight tiles and work on both.</p>''')

# 4 Logo rules
page("Logo rules", f'''{kicker("03 · Logo rules")}<h2>Place the files, never retype them</h2>
<div class="cols2">
<div><h3>Do</h3><ul>
<li>Always place the supplied files; never retype the wordmark or the cs / ca letters.</li>
<li><b>Clear space:</b> half the mark height (½ H) on every side.</li>
<li><b>Minimum size:</b> mark 24 px on screen, 8 mm in print; below that use the app icon.</li>
<li><b>Construction:</b> mark and wordmark share one height H, gap 0.17 H, ticks 5 % of H. „Coors“ in DM Sans Bold, descriptor in DM Sans Regular.</li>
<li>CHC monogram: Midnight disc with a Snow outer C on light grounds, Snow disc with a Midnight outer C on dark; inner C always Coral.</li></ul></div>
<div><h3>Don't</h3><ul class="dont">
<li>Swap bar colours.</li><li>Close the ticks into a frame.</li><li>Use the circle for a Coors company.</li>
<li>Put a logo on a busy photo.</li><li>Stretch, rotate, outline, add shadow or gradient.</li></ul>
<div class="clear">{img(LOGO+"coors-advisory-lockup-light.svg",h="16mm")}<span>clear space ½ H</span></div></div></div>
<p class="note">Note from the design system: the logo files were redrawn from the guide PDF because the original files were not available; replace them with the official files when available. The endorsed lockup („Ein Unternehmen der CHC Solutions“) is not yet part of the file set.</p>''')

# 5 Brand colours
pant = {"midnight":"Pantone 289 C","coral":"Pantone 7625 C","coral-deep":"Pantone 7626 C","mint":"Pantone 337 C","dusk":"Pantone 7545 C","mustard":"Pantone 142 C"}
def sw(n, big=False):
    v = hexv(n); u = __import__("re").sub(r"\s*Pantone [0-9]+ C\.?","",C[n]["usage"].replace("Brand: ","").replace("Extended: ",""))
    return f'<div class="swc{" big" if big else ""}"><div class="chip" style="background:{v}"></div><b>{e(n)}</b><span class="mono">{v}{(" · "+pant[n]) if n in pant else ""}</span><small>{e(u)}</small></div>'
page("Colour", f'''{kicker("04 · Colour")}<h2>Midnight and Snow carry the identity; Coral and Mint say which company</h2>
<div class="swgrid">{"".join(sw(n,True) for n in ["midnight","snow","coral","mint"])}</div>
<div class="swgrid s4">{"".join(sw(n) for n in ["coral-deep","coral-light","dusk","frost"])}</div>
<div class="prop"><div style="flex:70;background:{hexv("snow")};color:{hexv("midnight")}">70 % ground</div><div style="flex:25;background:{hexv("midnight")}">25 % ink and neutrals</div><div style="flex:5;background:{hexv("coral")}">5 %</div></div>
<ul class="small2"><li>Text on Snow: ink, ink-muted, accent (Coral deep). Coral as text only from 24 px.</li>
<li>Primary buttons: accent-fill with on-accent (Midnight) text, never white.</li>
<li>Contrast: text 4.5:1 (AA); 3:1 for text from 24 px, icons, bars and borders.</li></ul>''')

# 6 Extended + UI tokens
ext = ["mustard","purple","rose","sky","lime","orange"]
ui = ["surface","surface-raised","surface-sunken","line","line-strong","ink","ink-muted","ink-subtle","accent","accent-fill","on-accent","advisory","success","warning","danger"]
uirows = "".join(f'<tr><td class="mono">{n}</td><td><span class="sw" style="background:{hexv(n)}"></span><span class="mono">{hexv(n)}</span></td><td><span class="sw" style="background:{hexv(n,"dark")}"></span><span class="mono">{hexv(n,"dark")}</span></td><td class="muted">{e(C[n]["usage"])}</td></tr>' for n in ui)
page("Colour · tokens", f'''{kicker("05 · Extended colours and UI tokens")}<h2>Module colours are graphic only on Snow</h2>
<div class="swgrid s6">{"".join(sw(n) for n in ext)}<div class="swc"><div class="chip" style="background:#E7849E"></div><b>cherry</b><span class="mono">#E7849E</span><small>Added 19.12.2026 for the Termine app (furthest from every existing colour).</small></div></div>
<table class="t tight"><tr><th>Token</th><th>Light</th><th>Dark</th><th>Use</th></tr>{uirows}</table>
<p class="note">mint, mustard, purple and the other module colours: bars, ticks, fills and charts on Snow, never text there; on Midnight they may be text. Status colours always come with an icon.</p>''')

# 7 Typography
st = []
for g in tok["type"]["groups"]:
    for s_ in g["styles"]:
        fam = "'DM Mono'" if g["family"]=="mono" else "'DM Sans'"
        sample = "RE-2026-0481" if s_["name"]=="figure" else ("Kicker · Label" if s_["name"]=="label" else "Kontor gleicht Belege ab")
        css = f"font-family:{fam};font-size:{s_['fontSize']};line-height:{s_['lineHeight']};font-weight:{s_['fontWeight']};letter-spacing:{s_.get('letterSpacing','0')};text-transform:{s_.get('textTransform','none')}"
        st.append(f'<tr><td class="mono">{s_["name"]}<br><span class="muted">{s_["fontSize"]} / {s_["lineHeight"]} · {s_["fontWeight"]}</span></td><td><div style="{css};white-space:nowrap">{sample}</div></td><td class="muted">{e(s_["usage"])}</td></tr>')
page("Typography", f'''{kicker("06 · Typography")}<h2>Two cuts of one family</h2>
<p class="small2">DM Sans: headings Bold 700, text Regular 400, interface Medium 500; sentence case, short declarative headlines. DM Mono: labels, kickers, key figures, codes; labels uppercase, 12 px, +0.14em. Both SIL OFL. Office fallback: Arial and Consolas. Embed fonts in PDFs. Slides at 1920 × 1080 use about twice the web size.</p>
<table class="t type">{"".join(st)}</table>''')

# 8 Layout & elements
sp = "".join(f'<div class="spc"><div style="width:{t["value"]};height:{t["value"]};background:var(--coral)"></div><span class="mono">{t["name"]} · {t["value"]}</span></div>' for t in tok["spacing"]["tokens"])
page("Layout and elements", f'''{kicker("07 · Layout and elements")}<h2>Grounds, ticks, shape, spacing</h2>
<div class="cols3">
<div class="card"><h3>Grounds</h3><div class="grounds"><div style="background:{hexv("midnight")};color:#fff">Midnight<br><small>title, section, closing slides; headers, footers</small></div><div style="background:{hexv("snow")}">Snow<br><small>content</small></div><div style="background:#fff;border:1px solid {hexv("line")}">White<br><small>cards and app surfaces only</small></div></div></div>
<div class="card"><h3>Corner ticks</h3>{ticks('<span class="mono" style="font-size:22pt">94 %</span><br>one figure, quote or call to action per view')}<p class="small">Two ticks, top left and bottom right. 4 px on screen, Coral (Software), Mint (Advisory) or Dusk (neutral).</p></div>
<div class="card"><h3>Shape</h3><div class="shapes"><div style="border-radius:8px">control<br>8 px</div><div style="border-radius:13px">card<br>12–14 px</div><div class="tile">tile<br>24 %</div></div><p class="small">Bars have square ends.</p></div></div>
<div class="cols2"><div><h3>Spacing · 8 px grid</h3><div class="spacing">{sp}</div><p class="small">Slide margins 96 px; document margins 25 mm.</p></div>
<div><h3>Footer</h3><div class="footdemo"><span>Page label</span><span class="conf">INTERN · ENTWURF</span><span>sender logo</span></div><p class="small">On every slide and page: page label left, confidentiality note centred in accent caps, sender logo right.</p></div></div>''')

# 9 Kontor modules
A = [("A01","Kunden & Rechnungen","€ sign","coral"),("A02","E-Rechnung","Sheet with arrow","coral"),("A03","Angebote","Sheet with signature","rose"),("A04","Aufträge & Lieferscheine","Delivery van","sky"),("A05","Belege, Ausgaben & Steuerexport","Receipt","orange"),("A06","Wiederkehrende Rechnungen","Sheet with repeat arrow","coral"),("A07","Zahlungen & Erinnerungen","Bell","orange"),("A08","Branchenpakete","Layers","mint"),("A09","Desktop-Begleiter","Monitor","lime")]
M = [("M01","Einkauf & Bezugsquellen","Shopping cart","mustard"),("M02","Zeiterfassung","Stopwatch","purple"),("M03","Bankabgleich","Bank building","orange"),("M04","Projekt- & Baustellendoku","Camera","sky"),("M05","Kontakte & Kundennotizen","Contact card","rose"),("M06","Lager & Bestand","Stacked boxes","mustard"),("M07","Team & Sync","Sync arrows","purple")]
files = sorted(os.listdir(MOD))
def mtile(code,name,sym,col):
    f = next(x for x in files if x.startswith(code))
    return f'<div class="mt">{img(MOD+f,h="17mm")}<b>{code}</b><span>{e(name)}</span><small><span class="sw" style="background:{hexv(col)}"></span>{col}</small></div>'
page("Kontor modules", f'''{kicker("08 · Kontor and its modules")}<h2>Same tile, own symbol, one module colour</h2>
<div class="mrow"><div class="mhead">Main app · zum Start verfügbar</div>{"".join(mtile(*a) for a in A)}</div>
<div class="mrow"><div class="mhead">Modules · einzeln freischaltbar</div>{"".join(mtile(*m) for m in M)}</div>
<p class="note">Kontor app icon: Midnight tile (radius-tile), white k, four corner ticks (clockwise from top right: Coral, Mint, Mustard, Purple). Module icons: same tile, white line symbol on a 24-unit grid (round caps and joins), two ticks top left and bottom right. Related parts share a colour and are told apart by their symbol. Minimum size 16 px. Lockup: icon + „Kontor“ (DM Sans Bold) + „by Coors Software“ (Regular) – keep the endorsement on the website, in app stores and sales material, drop it inside the app. In the app the active module shows its colour as a 3 px bar left of the navigation item. Status table as of 10.12.2026.</p>''')

# 10 App icon family
fam = [("kontor","Kontor (main app)","coral","#E85A4A"),("belege","Belege & Ausgaben","orange","#F59A4A"),("zeiten","Zeiten & Projekte","purple","#B6A7F2"),("scanner","Scanner","sky","#6FB8F0"),("einkauf","Einkauf & Lager","mustard","#F2C94C"),("termine","Termine","cherry","#E7849E")]
ft = "".join(f'<div class="mt">{img(ICONS+f"/{f}.svg",h="24mm")}<b>{e(n)}</b><small><span class="sw" style="background:{h}"></span>{c} {h}</small></div>' for f,n,c,h in fam)
page("App icon family", f'''{kicker("09 · App icon family (added 17.–20.12.2026)")}<h2>One family of launcher icons for Kontor and its extra apps</h2>
<div class="mrow fam">{ft}</div>
<div class="cols2"><div><h3>Construction (variant B)</h3><ul class="small2">
<li>Midnight tile #101A33, radius 123/512; two corner ticks (top left, bottom right) in the app colour; white 24-grid line symbol (stroke 2.1).</li>
<li>Android launcher: the whole lower part of the background in the app colour (band from 12.3 % of the visible 72 dp above the bottom); content inside the 33 dp safe circle; monochrome themed icon without the band.</li>
<li>The Kontor „k“ icon with four-colour corners stays the brand icon (website, lockup), not the phone icon.</li></ul></div>
<div><h3>Colour rule for a new app</h3><p class="small2">Pick the colour furthest from every colour already used, judged side by side on a home screen (Claas, 19.12.2026). Einkauf & Lager took Mustard from the parked Bank idea; Termine got Cherry #E7849E because Mint was too close to Scanner Sky.</p>
<p class="small2 muted">Parked or idea only: Bank (Mustard), Fahrer-App (Lime #A8DC6A).</p></div></div>''')

# 11 Voice
page("Voice", f'''{kicker("10 · Voice")}<h2>Plain and specific, calm not loud</h2>
<div class="cols2"><div class="card">{ticks('<p class="big">Say what it does and for whom. Short sentences, full stops, concrete numbers instead of adjectives.</p>', "var(--mint)")}</div>
<div><ul>
<li>„Sie“, not „du“; one language per document.</li>
<li>No superlatives, exclamation marks or buzzword stacks.</li>
<li>No legally risky claims („GoBD-zertifiziert“, „100 % rechtssicher“).</li>
<li><b>Software</b> speaks about the product: „Kontor gleicht Belege ab.“</li>
<li><b>Advisory</b> speaks about people and change: „Wir begleiten Ihr Team.“</li></ul></div></div>''')

# 12 Status
page("Status", f'''{kicker("11 · Status as of 22.12.2026")}<h2>What has been decided since 10.12., and what is still open</h2>
<div class="cols2"><div><h3>Decided</h3><ul class="small2">
<li><b>17.12.:</b> website and app design stay on Nordlicht II. „Drive-In“ (v4.0, 16.12.) remains a worked-out alternative, not in use.</li>
<li><b>17.12.:</b> the app keeps Nordlicht II as its default look; seven optional styles can be chosen by the user in the app's display settings.</li>
<li><b>15.12.:</b> Zeiten & Projekte follows Nordlicht II, colour Purple.</li>
<li><b>17.–20.12.:</b> app icon family variant B and the Android launcher rule (page 10); Einkauf & Lager Mustard; Termine Cherry #E7849E (19.12.).</li>
<li><b>Standing rule (29.11.):</b> ease of use and legibility override Nordlicht II in the app (e.g. a legible-font option, larger touch targets, following the Android text size).</li></ul></div>
<div><h3>Open</h3><ul class="small2">
<li>Domains vs. names: coors-solutions.com / chc-advisory.com vs. CHC Solutions / Coors Advisory.</li>
<li>Official logo files to replace the redrawn ones; endorsed lockup still missing.</li>
<li>Kontor brand icon ticks still show the first four colours (Coral, Mint, Mustard, Purple).</li>
<li>Status wording on the website (proposal: In Testversion / In Entwicklung / Geplant / Später / Idee); A09 Desktop-Begleiter: drop or show as idea.</li>
<li>Cherry is not yet in the design system's token list.</li></ul></div></div>
<p class="note">Sources: Nordlicht II design system (claude.ai, version of 10.12.2026), its package „Nordlicht II_20261210“, the app icon family notes of 17.–20.12.2026 and the project decisions log.</p>''')

css = open(os.path.dirname(os.path.abspath(__file__)) + "/guide.css").read().replace("@NL@", NL)
for k in C:
    css = css.replace(f"@{k}@", hexv(k))
open(os.path.dirname(os.path.abspath(__file__)) + "/guide.html","w").write(f'<!doctype html><html lang="en"><head><meta charset="utf-8"><title>Nordlicht II – Brand System</title><style>{css}</style></head><body>{"".join(pages)}</body></html>')
print(len(pages), "pages")
