"""Kontor app screens in the Drive-In style (style test only — the app itself stays on Nordlicht II).

One source, two outputs:
  - brand/drive-in/mockups/: screens.html (A4 landscape document) -> PDF via render_mockups.js, plus PNGs
  - a design-canvas project folder (one .dc.html artboard per screen) when called with --canvas <root> <font-map.json>
All data is sample data with the TEST prefix.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "drive-in", "mockups")

FONTS = [("Titan One", 400, "titan-one-400"), ("Yellowtail", 400, "yellowtail-400"),
         ("Roboto Condensed", 400, "roboto-condensed-400"), ("Roboto Condensed", 500, "roboto-condensed-500"),
         ("Roboto Condensed", 700, "roboto-condensed-700"), ("Roboto Mono", 500, "roboto-mono-500")]

# ------------------------------------------------------------------ phone CSS (shared by canvas and PDF)
PHONE_CSS = """
.ph{--bg:#F6EEDC;--raised:#FFFBF2;--sunk:#EFE4CC;--ink:#22282B;--mut:#5E605C;--sub:#6B6A63;--line:#DCCFB3;--ls:#22282B;--acc:#C8312B;--link:#A3241F;--onacc:#F6EEDC;--sh:#22282B;--ok:#2E7045;--warn:#8A5A0E;--bar:#22282B;--chk:#EADFC6;--on:#22282B;--onink:#F6EEDC;--zeit:#8467B0;--greet:#C8312B;--odb:#22282B;--tsub:#BDB6A6;width:390px;height:844px;background:var(--bg);color:var(--ink);font-family:'Roboto Condensed','Arial Narrow',sans-serif;font-size:16px;line-height:1.35;display:flex;flex-direction:column;overflow:hidden;position:relative;box-sizing:border-box}
.ph.dark{--bg:#22282B;--raised:#2D3438;--sunk:#1A1F21;--ink:#F6EEDC;--mut:#BDB6A6;--sub:#A39D90;--line:#3A4246;--ls:#BDB6A6;--acc:#F0806F;--link:#F0806F;--onacc:#22282B;--sh:#0C0F10;--ok:#7CC79A;--warn:#EDB443;--bar:#1A1F21;--chk:#2D3438;--on:#F6EEDC;--onink:#22282B}
.ph *{box-sizing:border-box}.ph svg{flex:none}.ph p{margin:0}.ph h1,.ph h2,.ph h3{margin:0;font-weight:400}
.bar{background:var(--bar);color:#F6EEDC;padding:12px 14px;min-height:64px;border-bottom:4px solid #EDB443;box-shadow:0 4px 0 #C8312B;display:flex;align-items:center;gap:10px;margin-bottom:4px;flex:none}
.bar h1{font-family:'Titan One',sans-serif;font-size:22px;line-height:1.1;flex:1;min-width:0;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.ib{width:44px;height:44px;border-radius:10px;border:0;background:transparent;color:inherit;display:grid;place-items:center;padding:0}
.cnt{flex:1;min-height:0;overflow:hidden;padding:18px 16px 16px;display:flex;flex-direction:column;gap:14px}
.card{background:var(--raised);border:2px solid var(--ls);border-radius:14px;box-shadow:4px 4px 0 var(--sh);padding:14px}
.lbl{font-weight:700;font-size:12px;letter-spacing:.12em;text-transform:uppercase;color:var(--link)}
.h2{font-family:'Titan One',sans-serif;font-size:20px;line-height:1.15}
.ye{font-family:'Yellowtail',cursive;font-size:24px;line-height:1;color:#EDB443}
.m{font-family:'Roboto Mono',monospace;font-weight:500}
.mut{color:var(--mut)}.sub{color:var(--sub);font-size:13px}
.btn{min-height:48px;border-radius:10px;border:2px solid var(--ls);box-shadow:3px 3px 0 var(--sh);font:700 16px 'Roboto Condensed',sans-serif;padding:0 16px;background:var(--raised);color:var(--ink);display:inline-flex;align-items:center;justify-content:center;gap:8px;text-decoration:none}
.btn.p{background:var(--acc);color:var(--onacc);border-color:#22282B}
.btn.w{width:100%}
.fab{position:absolute;right:18px;bottom:88px;width:60px;height:60px;border-radius:50%;background:var(--acc);color:var(--onacc);border:2px solid #22282B;box-shadow:4px 4px 0 #EDB443;display:grid;place-items:center;padding:0}
.chips{display:flex;gap:8px;flex-wrap:wrap}
.chip{border:2px solid var(--ls);border-radius:999px;padding:5px 12px;font-weight:700;font-size:14px;background:var(--raised);color:var(--ink)}
.chip.on{background:var(--on);color:var(--onink)}
.st{display:inline-flex;align-items:center;gap:5px;font-weight:700;font-size:11px;letter-spacing:.08em;text-transform:uppercase;padding:3px 7px;border-radius:6px;border:2px solid currentColor;white-space:nowrap}
.st.ok{color:var(--ok)}.st.wa{color:var(--warn)}.st.dr{color:var(--mut)}
.st.od{background:var(--acc);border-color:var(--acc);color:var(--onacc)}
.row{display:flex;align-items:center;gap:12px;padding:11px 0;border-bottom:1px solid var(--line)}
.row:last-child{border-bottom:0}
.grow{flex:1;min-width:0}.nm{font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.amt{font-family:'Roboto Mono',monospace;font-weight:500;text-align:right;white-space:nowrap}
.fld{display:flex;flex-direction:column;gap:5px}
.fld label,.fl{font-weight:700;font-size:13px;color:var(--mut)}
.in{border:2px solid var(--ls);border-radius:10px;background:var(--raised);min-height:48px;padding:0 12px;display:flex;align-items:center;gap:8px;color:var(--ink);font:400 16px 'Roboto Condensed',sans-serif;width:100%}
.av{width:44px;height:44px;border-radius:12px;background:#22282B;color:#F6EEDC;display:grid;place-items:center;font-family:'Titan One',sans-serif;font-size:17px;border:2px solid #22282B;flex:none}
.nav{display:flex;background:var(--raised);border-top:2px solid var(--ls);flex:none;height:72px}
.nav a{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:3px;font-size:12px;font-weight:700;color:var(--mut);text-decoration:none;border-top:4px solid transparent;margin-top:-2px}
.nav a.on{color:var(--ink);border-top-color:#C8312B}
.nav a.on span.pill{background:#EDB443;color:#22282B}
.nav span.pill{width:52px;height:30px;border-radius:999px;display:grid;place-items:center}
.chk{height:14px;flex:none;background:repeating-conic-gradient(var(--chk) 0 25%,transparent 0 50%) 0 0/14px 14px;border-top:2px solid var(--ls)}
.tot{display:flex;justify-content:space-between;align-items:baseline;padding:4px 0}
.kpi{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
.kpi .card{padding:12px;display:flex;flex-direction:column;gap:2px}
.big{font-family:'Roboto Mono',monospace;font-weight:500;font-size:21px}
.hb{height:14px;border-radius:7px;border:2px solid var(--ls);background:var(--sunk);overflow:hidden}
.hb i{display:block;height:100%;background:var(--zeit)}
.seg{display:flex;border:2px solid var(--ls);border-radius:10px;overflow:hidden}
.seg span{flex:1;text-align:center;padding:10px 4px;font-weight:700;font-size:14px;border-left:2px solid var(--ls)}
.seg span:first-child{border-left:0}.seg span.on{background:var(--on);color:var(--onink)}
.opt{display:flex;gap:12px;align-items:flex-start;padding:12px;border:2px solid var(--ls);border-radius:12px;background:var(--raised)}
.opt.on{box-shadow:4px 4px 0 #C8312B}
.rad{width:22px;height:22px;border-radius:50%;border:2px solid var(--ls);flex:none;margin-top:1px;display:grid;place-items:center}
.opt.on .rad::after{content:"";width:10px;height:10px;border-radius:50%;background:var(--acc)}
.note{font-size:13px;color:var(--mut);border:2px dashed var(--line);border-radius:10px;padding:10px 12px}
.timer{background:#22282B;color:#F6EEDC;border:2px solid #22282B;border-radius:14px;box-shadow:4px 4px 0 var(--zeit);padding:14px;display:flex;align-items:center;gap:12px}
.ph.dark .timer{background:#1A1F21;border-color:#BDB6A6}
"""

# ------------------------------------------------------------------ icons (24 grid, stroked)
P = {
    "back": '<path d="M15 5l-7 7 7 7"/>', "plus": '<path d="M12 5v14M5 12h14"/>',
    "search": '<circle cx="11" cy="11" r="6.5"/><path d="M20 20l-4.2-4.2"/>',
    "more": '<path d="M12 5h.01M12 12h.01M12 19h.01" stroke-width="3.4"/>',
    "filter": '<path d="M4 6h16M7 12h10M10 18h4"/>',
    "share": '<path d="M12 3v12M7 8l5-5 5 5M5 13v7h14v-7"/>',
    "check": '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
    "clock": '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3 2"/>',
    "phone": '<path d="M6.5 3.5h3l1.5 4.5-2.2 1.6a11 11 0 0 0 5.6 5.6l1.6-2.2 4.5 1.5v3a2 2 0 0 1-2 2A16 16 0 0 1 4.5 5.5a2 2 0 0 1 2-2z"/>',
    "mail": '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="M3.5 6.5l8.5 6 8.5-6"/>',
    "pin": '<path d="M12 21s-6.5-5.8-6.5-11a6.5 6.5 0 0 1 13 0c0 5.2-6.5 11-6.5 11z"/><circle cx="12" cy="10" r="2.4"/>',
    "home": '<path d="M3.5 11L12 4l8.5 7M5.5 9.5V20h13V9.5"/><path d="M10 20v-5h4v5"/>',
    "doc": '<path d="M6 3h9l4 4v14H6z"/><path d="M14 3v5h5M9 12h7M9 16h5"/>',
    "users": '<circle cx="9" cy="8" r="3.5"/><path d="M3 20c0-3.5 2.7-6 6-6s6 2.5 6 6M16 4.6a3.5 3.5 0 0 1 0 6.8M18 14.3c1.9.8 3 2.8 3 5.7"/>',
    "offer": '<path d="M5 4h14v16l-3-2-2 2-2-2-2 2-2-2-3 2z"/><path d="M9 9h6M9 13h4"/>',
    "grid": '<rect x="4" y="4" width="7" height="7" rx="1.5"/><rect x="13" y="4" width="7" height="7" rx="1.5"/><rect x="4" y="13" width="7" height="7" rx="1.5"/><rect x="13" y="13" width="7" height="7" rx="1.5"/>',
    "play": '<path d="M8 5.5l11 6.5-11 6.5z"/>', "stop": '<rect x="6.5" y="6.5" width="11" height="11" rx="1.5"/>',
    "bell": '<path d="M6 16v-5a6 6 0 0 1 12 0v5l2 2H4z"/><path d="M10 20.5a2 2 0 0 0 4 0"/>',
    "download": '<path d="M12 3v12M7 10l5 5 5-5M5 20h14"/>',
    "edit": '<path d="M4 20h4L19 9l-4-4L4 16z"/><path d="M14 6l4 4"/>',
    "arrow": '<path d="M5 12h14M13 6l6 6-6 6"/>', "cal": '<rect x="3.5" y="5" width="17" height="15.5" rx="2"/><path d="M3.5 10h17M8 3v4M16 3v4"/>',
    "euro": '<path d="M17.5 7A6.5 6.5 0 1 0 17.5 17M5 10.5h8M5 13.5h8"/>',
    "send": '<path d="M4 12l16-8-6 16-3-7z"/><path d="M11 13l9-9"/>',
    "shield": '<path d="M12 3l8 3v6c0 4.6-3.4 8.3-8 9-4.6-.7-8-4.4-8-9V6z"/><path d="M8.5 12l2.5 2.5 4.5-5"/>',
    "truck": '<path d="M3 6h11v10H3zM14 10h4l3 3v3h-7z"/><circle cx="7" cy="17.5" r="1.8"/><circle cx="17" cy="17.5" r="1.8"/>',
    "sync": '<path d="M20 11a8 8 0 0 0-14.5-4.5L4 8M4 4v4h4M4 13a8 8 0 0 0 14.5 4.5L20 16M20 20v-4h-4"/>',
    "star": '<path d="M12 3.5l2.6 5.6 6 .6-4.5 4 1.3 6-5.4-3.1-5.4 3.1 1.3-6-4.5-4 6-.6z"/>',
}


def ic(name, size=24, sw=2.2, extra=""):
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" '
            f'stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"{extra}>{P[name]}</svg>')


def bar(title, back=True, right=("more",), script=None):
    lft = f'<a class="ib" href="#" aria-label="Zurück">{ic("back")}</a>' if back else ""
    rgt = "".join(f'<a class="ib" href="#" aria-label="{n}">{ic(n)}</a>' for n in right)
    sc = f'<span class="ye" style="font-size:20px">{script}</span>' if script else ""
    return f'<header class="bar">{lft}<h1>{title}</h1>{sc}{rgt}</header>'


NAV = [("start", "Start", "home"), ("rechnungen", "Rechnungen", "doc"), ("kunden", "Kunden", "users"),
       ("angebote", "Angebote", "offer"), ("mehr", "Mehr", "grid")]


def nav(active):
    return '<nav class="nav" aria-label="Hauptnavigation">' + "".join(
        f'<a href="#"{" class=on" if k == active else ""}><span class="pill">{ic(i, 22)}</span>{t}</a>'.replace(" class=on", ' class="on"')
        for k, t, i in NAV) + "</nav>"


def st(kind, text):
    dot = {"ok": ic("check", 12, 3), "wa": ic("clock", 12, 2.6), "od": ic("bell", 12, 2.6), "dr": ic("edit", 12, 2.6)}[kind]
    return f'<span class="st {kind}">{dot}{text}</span>'


# ------------------------------------------------------------------ the ten screens
def s_start():
    return bar("Kontor", back=False, right=("search", "bell")) + f"""<main class="cnt">
<div><p class="ye greet" style="color:var(--greet);font-size:26px">Guten Morgen!</p><h2 class="h2" style="font-size:24px;margin-top:2px">TEST Holzhandel Muster</h2></div>
<div class="kpi">
<div class="card"><span class="lbl">Offen</span><span class="big">1.482,50 €</span><span class="sub">3 Rechnungen</span></div>
<div class="card odc" style="background:var(--acc);color:var(--onacc);border-color:var(--odb)"><span class="lbl" style="color:inherit">Überfällig</span><span class="big">368,00 €</span><span style="font-size:13px">1 Rechnung · seit 9 Tagen</span></div>
<div class="card"><span class="lbl">Bezahlt im Dezember</span><span class="big">4.210,00 €</span><span class="sub">11 Rechnungen</span></div>
<div class="card"><span class="lbl">Angebote offen</span><span class="big">2</span><span class="sub">gültig bis 31.12.</span></div>
</div>
<a class="btn p w" href="#" style="min-height:56px;font-size:18px">{ic("plus")}Neue Rechnung</a>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px"><a class="btn" href="#">{ic("offer")}Neues Angebot</a><a class="btn" href="#">{ic("clock")}Zeit erfassen</a></div>
<div class="card" style="padding:4px 14px">
<div class="row"><div class="grow"><p class="nm">TEST Gasthof Lindenhof</p><p class="sub">RE-2026-0142 · heute</p></div><div style="text-align:right"><p class="amt">612,00 €</p>{st("wa", "Offen")}</div></div>
<div class="row"><div class="grow"><p class="nm">TEST Familie Berger</p><p class="sub">RE-2026-0141 · gestern</p></div><div style="text-align:right"><p class="amt">285,00 €</p>{st("ok", "Bezahlt")}</div></div>
</div>
</main>""" + nav("start")


def s_rechnungen():
    rows = [("TEST Weingut Hahn", "RE-2026-0136 · fällig 07.12.", "368,00 €", "od", "Überfällig"),
            ("TEST Gasthof Lindenhof", "RE-2026-0142 · fällig 30.12.", "612,00 €", "wa", "Offen"),
            ("TEST Bäckerei Sommer", "RE-2026-0140 · fällig 28.12.", "502,50 €", "wa", "Offen"),
            ("TEST Familie Berger", "RE-2026-0141 · 15.12.", "285,00 €", "ok", "Bezahlt"),
            ("TEST Malerbetrieb Kraus", "RE-2026-0139 · 12.12.", "1.140,00 €", "ok", "Bezahlt"),
            ("TEST Hofladen Brandt", "RE-2026-0138 · 10.12.", "96,40 €", "ok", "Bezahlt"),
            ("TEST Familie Özdemir", "Entwurf · 16.12.", "190,00 €", "dr", "Entwurf")]
    body = "".join(f'<div class="row"><div class="grow"><p class="nm">{n}</p><p class="sub m" style="font-size:12px">{d}</p></div>'
                   f'<div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px"><p class="amt">{a}</p>{st(k, t)}</div></div>' for n, d, a, k, t in rows)
    return bar("Rechnungen", back=False, right=("search", "filter")) + f"""<main class="cnt" style="gap:12px">
<div class="chips"><span class="chip on">Alle 142</span><span class="chip">Offen 3</span><span class="chip">Überfällig 1</span><span class="chip">Entwürfe 1</span></div>
<div class="card" style="padding:2px 14px">{body}</div>
<p class="sub" style="text-align:center">Dezember 2026 · 7 von 142</p>
</main><a class="fab" href="#" aria-label="Neue Rechnung">{ic("plus", 28, 2.6)}</a>""" + nav("rechnungen")


def s_rechnung():
    pos = [("Buche, ofenfertig 33 cm", "3 SRM × 95,00 €", "285,00 €"), ("Eiche, ofenfertig 25 cm", "2 SRM × 105,00 €", "210,00 €"),
           ("Anlieferung bis 15 km", "1 × 45,00 €", "45,00 €"), ("Abladen und Stapeln", "1,5 Std. × 48,00 €", "72,00 €")]
    rows = "".join(f'<div class="row" style="align-items:flex-start"><div class="grow"><p style="font-weight:700">{n}</p><p class="sub m" style="font-size:12px">{q}</p></div><p class="amt">{a}</p></div>' for n, q, a in pos)
    return bar("RE-2026-0142", right=("share", "more")) + f"""<main class="cnt" style="gap:12px">
<div class="card" style="display:flex;gap:12px;align-items:center"><div class="av">GL</div><div class="grow"><p class="nm">TEST Gasthof Lindenhof</p><p class="sub">Rechnung vom 16.12.2026 · fällig 30.12.</p></div>{st("wa", "Offen")}</div>
<div class="card" style="padding:4px 14px">{rows}</div>
<div class="card" style="padding:10px 14px">
<div class="tot"><span class="mut">Zwischensumme</span><span class="m">612,00 €</span></div>
<div class="tot" style="border-top:2px solid var(--ls);margin-top:4px;padding-top:8px"><span style="font-weight:700;font-size:18px">Gesamtbetrag</span><span class="m" style="font-size:22px">612,00 €</span></div>
<p class="sub" style="margin-top:6px">Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.</p></div>
<div style="display:flex;gap:10px"><span class="st ok" style="font-size:10px">{ic("check", 12, 3)}ZUGFeRD</span><span class="st ok" style="font-size:10px">{ic("check", 12, 3)}PDF erstellt</span><span class="st dr" style="font-size:10px">Noch nicht versendet</span></div>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-top:auto"><a class="btn" href="#">{ic("euro")}Zahlung</a><a class="btn p" href="#">{ic("send")}Versenden</a></div>
</main>"""


def s_neu():
    return bar("Neue Rechnung", right=()) + f"""<main class="cnt" style="gap:12px">
<div class="fld"><label>Kunde</label><div class="in" style="justify-content:space-between"><span style="font-weight:700">TEST Bäckerei Sommer</span>{ic("search", 20)}</div></div>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px">
<div class="fld"><label>Rechnungsdatum</label><div class="in m" style="font-size:15px">{ic("cal", 18)}16.12.2026</div></div>
<div class="fld"><label>Zahlungsziel</label><div class="in">14 Tage</div></div></div>
<div style="display:flex;justify-content:space-between;align-items:center;margin-top:4px"><span class="lbl">Positionen</span><span class="sub">2</span></div>
<div class="card" style="padding:12px 14px;display:flex;flex-direction:column;gap:10px">
<div style="display:flex;justify-content:space-between;gap:8px"><p style="font-weight:700">Buche, ofenfertig 33 cm</p><p class="amt">475,00 €</p></div>
<div style="display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:8px"><div class="in m" style="min-height:40px;font-size:15px">5</div><div class="in" style="min-height:40px;font-size:15px">SRM</div><div class="in m" style="min-height:40px;font-size:15px">95,00</div></div></div>
<div class="card" style="padding:12px 14px;display:flex;justify-content:space-between"><p style="font-weight:700">Anlieferung bis 15 km</p><p class="amt">27,50 €</p></div>
<a class="btn w" href="#" style="border-style:dashed;box-shadow:none">{ic("plus")}Position aus Preisliste</a>
<div class="note">Kleinunternehmer: Der Hinweis nach § 19 UStG steht automatisch auf der Rechnung.</div>
<div class="card" style="display:flex;justify-content:space-between;align-items:baseline;margin-top:auto;padding:12px 14px"><span style="font-weight:700;font-size:18px">Gesamt</span><span class="m" style="font-size:24px">502,50 €</span></div>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px"><a class="btn" href="#">Entwurf speichern</a><a class="btn p" href="#">Freigeben</a></div>
</main>"""


def s_kunden():
    people = [("BB", "TEST Bäckerei Sommer", "Hauptstraße 12 · Musterstadt", "#C8312B"), ("BE", "TEST Familie Berger", "Am Waldrand 3 · Musterdorf", "#3E8657"),
              ("BR", "TEST Hofladen Brandt", "Feldweg 8 · Musterdorf", "#EDB443"), ("GL", "TEST Gasthof Lindenhof", "Dorfplatz 1 · Musterstadt", "#6FA8DC"),
              ("MK", "TEST Malerbetrieb Kraus", "Gewerbering 5 · Musterstadt", "#E8833A"), ("FÖ", "TEST Familie Özdemir", "Lindenallee 21 · Musterstadt", "#8467B0"),
              ("WH", "TEST Weingut Hahn", "Rebenweg 2 · Musterberg", "#E7849E")]
    rows = "".join(f'<div class="row"><div class="av" style="box-shadow:3px 3px 0 {c}">{i}</div><div class="grow"><p class="nm">{n}</p><p class="sub">{a}</p></div>{ic("arrow", 20)}</div>' for i, n, a, c in people)
    return bar("Kunden", back=False, right=("more",)) + f"""<main class="cnt" style="gap:12px">
<div class="in" style="box-shadow:3px 3px 0 var(--sh)">{ic("search", 20)}<span class="mut">Name, Ort oder Kundennummer</span></div>
<div class="chips"><span class="chip on">Alle 48</span><span class="chip">Privat</span><span class="chip">Gewerbe</span><span class="chip">Mit offenen Posten</span></div>
<div class="card" style="padding:2px 14px">{rows}</div>
</main><a class="fab" href="#" aria-label="Neuer Kunde">{ic("plus", 28, 2.6)}</a>""" + nav("kunden")


def s_kunde():
    hist = [("Rechnung RE-2026-0142", "16.12.2026", "612,00 €", "wa", "Offen"), ("Angebot AN-2026-031", "02.12.2026", "1.240,00 €", "ok", "Angenommen"),
            ("Rechnung RE-2026-0118", "14.11.2026", "430,00 €", "ok", "Bezahlt"), ("Lieferschein LS-2026-077", "14.11.2026", "6 SRM", "ok", "Geliefert")]
    rows = "".join(f'<div class="row"><div class="grow"><p class="nm" style="font-size:15px">{n}</p><p class="sub m" style="font-size:12px">{d}</p></div><div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px"><p class="amt">{a}</p>{st(k, t)}</div></div>' for n, d, a, k, t in hist)
    return bar("Kunde", right=("edit",)) + f"""<main class="cnt" style="gap:12px">
<div style="display:flex;gap:14px;align-items:center"><div class="av" style="width:64px;height:64px;font-size:24px;box-shadow:4px 4px 0 #6FA8DC">GL</div><div><h2 class="h2">TEST Gasthof Lindenhof</h2><p class="sub">Kundennummer K-0023 · Gewerbe</p></div></div>
<div style="display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px"><a class="btn" href="#" style="flex-direction:column;gap:2px;min-height:64px;font-size:13px">{ic("phone")}Anrufen</a><a class="btn" href="#" style="flex-direction:column;gap:2px;min-height:64px;font-size:13px">{ic("mail")}E-Mail</a><a class="btn" href="#" style="flex-direction:column;gap:2px;min-height:64px;font-size:13px">{ic("pin")}Route</a></div>
<div class="card" style="display:flex;flex-direction:column;gap:8px;padding:12px 14px"><div style="display:flex;gap:10px">{ic("pin", 20)}<p>Dorfplatz 1, 12345 Musterstadt</p></div><div style="display:flex;gap:10px">{ic("doc", 20)}<p>E-Rechnung an: <span class="m" style="font-size:14px">test@example.com</span></p></div><div style="display:flex;gap:10px">{ic("edit", 20)}<p class="mut">Holz bitte hinter der Scheune abladen.</p></div></div>
<div style="display:flex;justify-content:space-between;align-items:center"><span class="lbl">Verlauf</span><span class="sub">Umsatz 2026: <span class="m">4.380,00 €</span></span></div>
<div class="card" style="padding:2px 14px">{rows}</div>
</main>"""


def s_angebot():
    pos = [("Buche, ofenfertig 33 cm", "10 SRM × 92,00 €", "920,00 €"), ("Anlieferung in 2 Fahrten", "2 × 45,00 €", "90,00 €"), ("Abladen und Stapeln", "4 Std. × 48,00 €", "192,00 €")]
    rows = "".join(f'<div class="row" style="align-items:flex-start"><div class="grow"><p style="font-weight:700">{n}</p><p class="sub m" style="font-size:12px">{q}</p></div><p class="amt">{a}</p></div>' for n, q, a in pos)
    return bar("AN-2026-032", right=("share", "more")) + f"""<main class="cnt" style="gap:12px">
<div class="card" style="background:#22282B;color:#F6EEDC;border-color:#22282B;box-shadow:4px 4px 0 #E7849E;display:flex;flex-direction:column;gap:6px">
<span class="ye" style="font-size:22px">Angebot</span><h2 class="h2" style="font-size:22px">Wintervorrat Hotel</h2>
<p style="color:#BDB6A6;font-size:14px">TEST Hotel Seeblick · gültig bis 31.12.2026</p></div>
<div style="display:flex;gap:8px">{st("wa", "Wartet auf Antwort")}<span class="st dr">Gesendet 12.12.</span></div>
<div class="card" style="padding:4px 14px">{rows}</div>
<div class="card" style="padding:10px 14px"><div class="tot"><span style="font-weight:700;font-size:18px">Angebotssumme</span><span class="m" style="font-size:22px">1.202,00 €</span></div><p class="sub">Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.</p></div>
<div class="note">Wird das Angebot angenommen, übernimmt Kontor alle Positionen in einen Auftrag oder direkt in die Rechnung.</div>
<div style="display:flex;flex-direction:column;gap:10px;margin-top:auto"><a class="btn p w" href="#">{ic("check")}Angenommen – Auftrag anlegen</a><a class="btn w" href="#">In Rechnung übernehmen</a></div>
</main>"""


def s_zahlungen():
    return bar("Zahlungen", back=False, right=("search",)) + f"""<main class="cnt" style="gap:12px">
<div class="seg"><span class="on">Überfällig 1</span><span>Offen 3</span><span>Eingegangen</span></div>
<div class="card" style="display:flex;flex-direction:column;gap:10px;box-shadow:4px 4px 0 #C8312B">
<div style="display:flex;justify-content:space-between;gap:8px"><div><p class="nm">TEST Weingut Hahn</p><p class="sub m" style="font-size:12px">RE-2026-0136 · fällig 07.12.2026</p></div><p class="amt" style="font-size:18px">368,00 €</p></div>
<div style="display:flex;gap:8px;align-items:center">{st("od", "9 Tage überfällig")}<span class="sub">Noch keine Erinnerung</span></div>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px"><a class="btn" href="#">{ic("euro")}Zahlung</a><a class="btn p" href="#">{ic("bell")}Erinnern</a></div></div>
<span class="lbl" style="margin-top:4px">Zahlung erfassen</span>
<div class="card" style="display:flex;flex-direction:column;gap:12px">
<p style="font-weight:700">RE-2026-0140 · TEST Bäckerei Sommer</p>
<div class="fld"><label>Betrag</label><div class="in m" style="font-size:20px;justify-content:space-between"><span>502,50</span><span class="mut">€</span></div></div>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px"><div class="fld"><label>Eingang am</label><div class="in m" style="font-size:15px">16.12.2026</div></div><div class="fld"><label>Zahlart</label><div class="in">Überweisung</div></div></div>
<div class="note" style="display:flex;gap:8px;align-items:center">{ic("check", 18)}Voller Betrag: Die Rechnung gilt danach als bezahlt.</div>
<a class="btn p w" href="#">Zahlung speichern</a></div>
</main>""" + nav("mehr")


def s_erechnung():
    opts = [("ZUGFeRD 2.3 (PDF mit Daten)", "Für Geschäftskunden. Sieht aus wie Ihre PDF-Rechnung, enthält die Daten für die Buchhaltung.", True),
            ("XRechnung 3.0", "Für Behörden und öffentliche Auftraggeber. Braucht eine Leitweg-ID.", False),
            ("Nur PDF", "Für Privatkundschaft. Keine E-Rechnung nötig.", False)]
    o = "".join(f'<div class="opt{" on" if on else ""}"><span class="rad"></span><div><p style="font-weight:700">{t}</p><p class="sub">{d}</p></div></div>' for t, d, on in opts)
    return bar("E-Rechnung", right=()) + f"""<main class="cnt" style="gap:12px">
<div><span class="lbl">RE-2026-0142 · TEST Gasthof Lindenhof</span><h2 class="h2" style="margin-top:4px">In welchem Format senden?</h2></div>
{o}
<div class="fld"><label>Leitweg-ID (nur XRechnung)</label><div class="in mut m" style="font-size:15px">z. B. 991-12345-67</div></div>
<div class="card" style="display:flex;flex-direction:column;gap:8px;padding:12px 14px">
<div style="display:flex;gap:8px;align-items:center;color:var(--ok)">{ic("shield", 20)}<span style="font-weight:700">Prüfung bestanden</span></div>
<p class="sub">Pflichtangaben vollständig · Steuerfall § 19 UStG · Bankverbindung vorhanden</p></div>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-top:auto"><a class="btn" href="#">{ic("download")}Speichern</a><a class="btn p" href="#">{ic("send")}Senden</a></div>
</main>"""


def s_zeiten():
    entries = [("Mo 14.12.", "Holz spalten, Polter 3", "3:30"), ("Di 15.12.", "Anlieferung Hotel, 1. Fahrt", "2:15"), ("Mi 16.12.", "Anlieferung Hotel, 2. Fahrt", "2:00")]
    rows = "".join(f'<div class="row"><div class="grow"><p class="nm" style="font-size:15px">{t}</p><p class="sub m" style="font-size:12px">{d}</p></div><p class="amt">{h} Std.</p></div>' for d, t, h in entries)
    return bar("Zeiten & Projekte", back=False, right=("more",)) + f"""<main class="cnt" style="gap:12px">
<div class="timer"><a class="ib" href="#" aria-label="Stoppen" style="background:var(--zeit);border:2px solid #F6EEDC;color:#F6EEDC">{ic("stop", 22)}</a>
<div class="grow"><p style="font-size:13px;color:var(--tsub)">Läuft seit 08:12 · Wintervorrat Hotel</p><p class="m" style="font-size:30px;line-height:1.1">1:47:12</p></div></div>
<div class="card" style="display:flex;flex-direction:column;gap:10px;box-shadow:4px 4px 0 var(--zeit)">
<div style="display:flex;justify-content:space-between;gap:8px;align-items:flex-start"><div><span class="lbl" style="color:var(--zeit)">Projekt</span><h2 class="h2" style="font-size:19px">Wintervorrat Hotel</h2><p class="sub">TEST Hotel Seeblick · Auftrag AU-2026-018</p></div>{st("wa", "Läuft")}</div>
<div class="hb"><i style="width:65%"></i></div>
<div style="display:flex;justify-content:space-between" class="sub"><span><span class="m" style="color:var(--ink)">7:45</span> von 12:00 Std. laut Auftrag</span><span>65 %</span></div></div>
<span class="lbl">Diese Woche</span>
<div class="card" style="padding:2px 14px">{rows}</div>
<div class="card" style="display:flex;justify-content:space-between;align-items:center;padding:12px 14px"><div><p style="font-weight:700">Offen zum Abrechnen</p><p class="sub">über alle Projekte</p></div><p class="amt" style="font-size:18px">11:15 Std.</p></div>
</main><a class="fab" href="#" aria-label="Zeit erfassen" style="box-shadow:4px 4px 0 var(--zeit)">{ic("play", 26, 2.4)}</a>""" + nav("mehr")


SCREENS = [
    ("Main", "Start", s_start, "Overview",
     "The first screen after opening the app: what is open, what is overdue, and the one thing most people came for — a new invoice.",
     ["Greeting in Yellowtail — the one script accent on the screen; the company name in Titan One.",
      "Four figure cards in a 2×2 grid; figures in Roboto Mono. The overdue card is filled in Ketchup — the only filled card, so it is seen first.",
      "One primary action (Ketchup, Cream text, full width, 56 px). Secondary actions in outlined buttons with a hard shadow.",
      "Recent activity as a short list in one card; status chips always carry an icon, never colour alone.",
      "Bottom navigation: five places, the active one with a Ketchup bar on top and a Mustard pill behind the icon."]),
    ("Rechnungen", "Rechnungen", s_rechnungen, "List",
     "All invoices, newest first, with filter chips. Overdue items sort to the top.",
     ["Filter chips with counts; the active chip is filled Asphalt (Cream on dark).",
      "Rows: customer bold, number and due date in Roboto Mono, amount right-aligned in Mono, status chip below the amount.",
      "Statuses: Overdue = filled Ketchup + bell; Open = Mustard-brown outline + clock; Paid = green outline + check; Draft = grey outline + pencil.",
      "Floating action button: Ketchup circle with a Mustard offset shadow — the diner sign's neon, used once per screen."]),
    ("Rechnung", "Rechnung", s_rechnung, "Detail",
     "One invoice as the customer will see it, plus what still needs doing.",
     ["Customer card with initials tile and status.",
      "Positions with quantity × price in Mono; totals card with a 2 px rule above the grand total.",
      "§ 19 UStG note shown on screen exactly as on the PDF (first user is a Kleinunternehmer).",
      "Process chips (ZUGFeRD, PDF, not sent yet) show what is done and what is missing.",
      "Two actions at the bottom: secondary 'Zahlung', primary 'Versenden'."]),
    ("NeueRechnung", "Neue Rechnung", s_neu, "Form",
     "Writing an invoice: customer, dates, positions from the price list, total.",
     ["Fields: 2 px Asphalt outline, 10 px corners, 48 px high, label above in bold Slate.",
      "Positions as cards; quantity / unit / price in a 3-column row, 40 px.",
      "'Position aus Preisliste' as a dashed button without shadow — an add slot, not an action.",
      "Dashed note box for automatic hints (§ 19). Never a coloured alert unless something is wrong.",
      "'Entwurf speichern' and 'Freigeben' side by side; only 'Freigeben' is filled."]),
    ("Kunden", "Kunden", s_kunden, "List",
     "Customers with search and filters.",
     ["Search field with a hard shadow — it is the main control on this screen.",
      "Initials tiles in Asphalt with an offset shadow in a module colour; the colour only tells customers apart, it carries no meaning.",
      "Rows lead to the customer detail (arrow)."]),
    ("Kunde", "Kunde", s_kunde, "Detail",
     "One customer: contact, notes, everything that happened.",
     ["Large initials tile + name in Titan One.",
      "Three quick actions as square outlined buttons (call, e-mail, route).",
      "Address, e-invoice address and a free note in one card.",
      "History mixes invoices, offers and delivery notes in one list with their statuses; yearly revenue in Mono."]),
    ("Angebot", "Angebot", s_angebot, "Detail",
     "An offer and the step from offer to order or invoice.",
     ["Asphalt header card with a Cherry offset shadow — Cherry is the offers module colour.",
      "Status 'Wartet auf Antwort' plus the date it was sent.",
      "Positions and sum as on the invoice.",
      "Primary action 'Angenommen – Auftrag anlegen', secondary 'In Rechnung übernehmen'."]),
    ("Zahlungen", "Zahlungen", s_zahlungen, "Task",
     "Overdue and open invoices, reminders and recording a payment.",
     ["Segmented control (Asphalt fill for the active segment).",
      "The overdue invoice card carries a Ketchup shadow and a filled overdue chip — the only red on the screen.",
      "'Erinnern' is the primary action; the reminder text itself is a later screen.",
      "Payment form: amount large in Mono, date and payment type, a dashed hint explaining the result before saving."]),
    ("ERechnung", "E-Rechnung", s_erechnung, "Choice",
     "Choosing the e-invoice format in plain language, with the check result.",
     ["Three options as outlined cards with radio; the selected one gets a Ketchup offset shadow.",
      "Each option says who it is for, not what the format is technically.",
      "Leitweg-ID field shown only as needed (here inactive).",
      "Validation result with shield icon in green; problems would list each missing item."]),
    ("Zeiten", "Zeiten & Projekte", s_zeiten, "Module",
     "Time tracking: running timer, project progress, entries, hours not yet billed.",
     ["Running timer in an Asphalt card with a Grape shadow — Grape is the time module's colour.",
      "Project card: hours bar (Grape fill, 2 px outline) against the hours of the order.",
      "Week list with durations in Mono.",
      "FAB 'Zeit erfassen' with a Grape shadow instead of Mustard to mark the module."]),
]


# ------------------------------------------------------------------ outputs
def font_faces(urlfor):
    return "".join(f"@font-face{{font-family:'{f}';font-weight:{w};font-style:normal;font-display:block;src:url({urlfor(n)}) format('woff2')}}\n"
                   for f, w, n in FONTS)


def dc_file(title, body, urls):
    css = " ".join(l.strip() for l in PHONE_CSS.strip().splitlines())
    return f"""<!doctype html>
<html lang="de">
<head>
<meta charset="utf-8">
<title>Kontor · {title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<style>
{font_faces(lambda n: urls[n])}body{{margin:0}}
a{{color:#A3241F}}a:hover{{color:#C8312B}}
{css}
</style>
</helmet>
<div class="ph {{{{mode}}}}">
{body}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{{"dark":{{"editor":"boolean","default":false}},"$preview":{{"width":390,"height":844}}}}'>
class Component extends DCLogic {{
renderVals() {{
return {{ mode: this.props.dark ? 'dark' : '' }};
}}
}}
</script>
</body>
</html>
"""


def write_canvas(root, urls):
    proj = os.path.join(root, "project")
    os.makedirs(proj, exist_ok=True)
    boards, order = {}, []
    for i, (fn, title, fnc, kind, *_rest) in enumerate(SCREENS):
        path = f"{fn}.dc.html"
        open(os.path.join(proj, path), "w").write(dc_file(title, fnc(), urls))
        boards[path] = {"x": (i % 5) * (390 + 80), "y": (i // 5) * (844 + 120), "w": 390, "h": 844, "title": f"{i + 1:02d} {title}"}
        order.append(path)
    idx = {"v": 3, "createdOnFiles": {"v": 1, "at": "2026-12-16T12:00:00Z"}, "title": "Kontor app screens — Drive-In style test",
           "launch": {"view": "canvas"}, "pages": [], "boards": boards, "order": order,
           "notes": {"t1": {"x": 0, "y": -300, "text": "Kontor app · Drive-In style test (not the app's brand)", "kind": "title1", "maxW": 2270}},
           "designSystems": []}
    json.dump(idx, open(os.path.join(proj, "canvas.json"), "w"), ensure_ascii=False, indent=1)


DOC_CSS = """
@page{size:297mm 210mm;margin:0}
body{margin:0;background:#F6EEDC;color:#22282B;font-family:'Roboto Condensed',sans-serif;-webkit-print-color-adjust:exact;print-color-adjust:exact}
.pg{width:297mm;height:210mm;box-sizing:border-box;padding:16mm 18mm 0;position:relative;overflow:hidden;page-break-after:always;display:flex;flex-direction:column}
.pg:last-child{page-break-after:auto}
.ft{position:absolute;left:18mm;right:18mm;bottom:7mm;display:flex;justify-content:space-between;align-items:center;font-size:10px;color:#5E605C;border-top:1px solid #DCCFB3;padding-top:2.5mm}
.ft b{color:#A3241F;letter-spacing:.12em;text-transform:uppercase}
.no{font-family:'Yellowtail',cursive;color:#C8312B;font-size:22px}
h1.t{font-family:'Titan One',sans-serif;font-weight:400;font-size:34px;margin:0;line-height:1.05}
h2.t{font-family:'Titan One',sans-serif;font-weight:400;font-size:22px;margin:0 0 6px}
.rs{height:6px;width:70px;background:#C8312B;border-block:2px solid #EDB443;margin:8px 0 14px}
.lead{font-size:14px;color:#5E605C;max-width:150mm;margin:0}
.sc{transform-origin:top left}
.shell{border-radius:30px;padding:10px;background:#22282B;box-shadow:6px 6px 0 #C8312B;display:inline-block}
.shell .ph{border-radius:22px}
.ann{display:flex;flex-direction:column;gap:9px}
.ann ol{margin:0;padding-left:20px;display:flex;flex-direction:column;gap:7px;font-size:13.5px;line-height:1.38}
.ann li::marker{font-family:'Titan One';color:#C8312B}
.kd{font-weight:700;font-size:11px;letter-spacing:.12em;text-transform:uppercase;color:#A3241F}
.box{background:#FFFBF2;border:2px solid #22282B;border-radius:14px;box-shadow:4px 4px 0 #22282B;padding:12px 14px}
table.tk{border-collapse:collapse;font-size:12px;width:100%}
table.tk td,table.tk th{border-bottom:1px solid #DCCFB3;padding:4px 6px;text-align:left}
table.tk th{background:#22282B;color:#F6EEDC;font-weight:700;letter-spacing:.08em;text-transform:uppercase;font-size:10.5px}
.sw{display:inline-block;width:12px;height:12px;border:1.5px solid #22282B;border-radius:3px;vertical-align:-2px;margin-right:5px}
.mono{font-family:'Roboto Mono',monospace;font-weight:500}
"""


def phone_html(fnc, dark=False):
    return f'<div class="ph{" dark" if dark else ""}">{fnc()}</div>'


def shell(fnc, scale, dark=False):
    w, h = (390 + 20) * scale, (844 + 20) * scale
    return (f'<div style="width:{w:.1f}px;height:{h:.1f}px;flex:none"><div class="sc" style="transform:scale({scale})">'
            f'<div class="shell"{" style=\"box-shadow:6px 6px 0 #EDB443\"" if dark else ""}>{phone_html(fnc, dark)}</div></div></div>')


def footer(label, n):
    return f'<div class="ft"><span>{label}</span><b>Style test · not the app brand</b><span>Kontor · Drive-In screens · {n}</span></div>'


def build_doc():
    fontdir = os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts")
    ff = font_faces(lambda n: "file://" + os.path.abspath(os.path.join(fontdir, n + ".woff2")))
    pages = []
    n = [0]

    def add(html, label):
        n[0] += 1
        pages.append(f'<section class="pg">{html}{footer(label, n[0])}</section>')

    # cover
    fan = "".join(f'<div style="position:absolute;left:{x}px;top:{y}px;transform:rotate({r}deg)">{shell(f, 0.54, d)}</div>'
                  for x, y, r, f, d in [(565, 110, -6, s_rechnungen, False), (725, 55, 0, s_start, False), (880, 110, 6, s_zeiten, True)])
    add(f"""<div style="position:absolute;left:0;right:0;bottom:120px;height:44px;background:#C8312B;border-block:4px solid #22282B;box-shadow:0 -10px 0 -2px #EDB443,0 10px 0 -2px #EDB443;transform:rotate(-2deg)"></div>
<div style="position:relative;z-index:1;max-width:120mm"><span class="no" style="font-size:28px">Style test</span>
<h1 class="t" style="font-size:46px;margin-top:6px">Kontor app<br>in Drive-In</h1><div class="rs"></div>
<p class="lead">Ten app screens drawn in the Drive-In brand system to see how the diner look holds up in daily use: lists, forms, figures, status and dark mode.</p>
<p class="lead" style="margin-top:10px"><b>Not a decision.</b> The app stays on Nordlicht II (decision 16.12.2026). These mock-ups test the style only; nothing here is built.</p>
<p style="font-size:12px;color:#5E605C;margin-top:18px">Drive-In v4.0 · December 2026 · sample data with TEST prefix · phone 390 × 844</p></div>
{fan}""", "Cover")

    # overview
    tiles = "".join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:6px">{shell(f, 0.3)}<span style="font-size:12px;font-weight:700">{i + 1:02d} {t}</span></div>'
                    for i, (_, t, f, *_r) in enumerate(SCREENS))
    add(f'<h1 class="t">The ten screens</h1><div class="rs"></div><div style="display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:12px 8px;justify-items:center">{tiles}</div>', "Overview")

    # principles + tokens
    toks = [("Background", "#F6EEDC", "#22282B"), ("Card / field", "#FFFBF2", "#2D3438"), ("Outline + shadow", "#22282B", "#BDB6A6 / #0C0F10"),
            ("Text", "#22282B", "#F6EEDC"), ("Secondary text", "#5E605C", "#BDB6A6"), ("Primary action", "#C8312B", "#F0806F"),
            ("Text on primary", "#F6EEDC", "#22282B"), ("Top bar", "#22282B", "#1A1F21"), ("Positive", "#2E7045", "#7CC79A"), ("Caution", "#8A5A0E", "#EDB443")]
    trs = "".join(f'<tr><td>{a}</td><td class="mono"><span class="sw" style="background:{l}"></span>{l}</td><td class="mono"><span class="sw" style="background:{d.split(" ")[0]}"></span>{d}</td></tr>' for a, l, d in toks)
    rules = [("Top bar", "Asphalt with a 4 px Mustard pinstripe and a Ketchup line under it — the racing stripe, reduced. Title in Titan One 22 px."),
             ("Cards", "2 px outline, 14 px corners, hard 4 px offset shadow, no blur. Shadow in Asphalt; in a module colour only to mark that module."),
             ("One primary action", "Ketchup fill, Cream text, per screen at most one. Everything else outlined. Touch targets at least 48 px."),
             ("Figures", "All amounts, numbers and dates in Roboto Mono, right-aligned in lists."),
             ("Status", "Always icon + word + colour. Red fill is reserved for overdue and errors."),
             ("Script", "Yellowtail at most once per screen, for a greeting or a type label — never for data or buttons."),
             ("Checker and stars", "Not inside the app's work areas: they stay on splash, empty states and the store.")]
    rl = "".join(f'<div><span class="kd">{a}</span><p style="margin:2px 0 0;font-size:13px;line-height:1.38">{b}</p></div>' for a, b in rules)
    add(f'<h1 class="t">How the diner look becomes an app</h1><div class="rs"></div><div style="display:grid;grid-template-columns:1.1fr 1fr;gap:12mm">'
        f'<div style="display:flex;flex-direction:column;gap:9px">{rl}</div>'
        f'<div><h2 class="t">Tokens · light and dark</h2><div class="box" style="padding:4px"><table class="tk"><tr><th>Role</th><th>Light</th><th>Dark</th></tr>{trs}</table></div>'
        f'<p style="font-size:11.5px;color:#5E605C;margin-top:8px">Same values as the guide’s UI token table. Ketchup on Cream 4.6:1, Cream on Ketchup 4.6:1, Ketchup light on Asphalt 5.7:1 — all AA.</p></div></div>', "Principles")

    # components sheet (live, inside a phone-width panel without phone frame)
    comp = f"""<div class="ph" style="width:auto;height:auto;background:transparent;display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12mm;overflow:visible">
<div style="display:flex;flex-direction:column;gap:12px"><span class="kd">Buttons</span><a class="btn p" href="#">{ic("plus")}Neue Rechnung</a><a class="btn" href="#">{ic("offer")}Neues Angebot</a>
<a class="btn" href="#" style="border-style:dashed;box-shadow:none">{ic("plus")}Position hinzufügen</a><div style="display:flex;gap:16px;align-items:center"><a class="fab" href="#" style="position:static">{ic("plus", 28, 2.6)}</a><span class="sub">FAB · one per screen</span></div>
<span class="kd" style="margin-top:6px">Chips and status</span><div class="chips"><span class="chip on">Alle 142</span><span class="chip">Offen 3</span></div>
<div class="chips">{st("od", "Überfällig")}{st("wa", "Offen")}{st("ok", "Bezahlt")}{st("dr", "Entwurf")}</div>
<div class="seg"><span class="on">Überfällig</span><span>Offen</span><span>Eingegangen</span></div></div>
<div style="display:flex;flex-direction:column;gap:12px"><span class="kd">Fields</span><div class="fld"><label>Kunde</label><div class="in" style="justify-content:space-between"><b>TEST Bäckerei Sommer</b>{ic("search", 20)}</div></div>
<div class="fld"><label>Betrag</label><div class="in m" style="font-size:20px">502,50 €</div></div><div class="note">Dashed note: automatic hints</div>
<span class="kd" style="margin-top:6px">Options</span><div class="opt on"><span class="rad"></span><div><b>ZUGFeRD</b><p class="sub">Selected: Ketchup shadow</p></div></div><div class="opt"><span class="rad"></span><div><b>XRechnung</b></div></div></div>
<div style="display:flex;flex-direction:column;gap:12px"><span class="kd">Card with list</span><div class="card" style="padding:2px 14px"><div class="row"><div class="av">GL</div><div class="grow"><p class="nm">TEST Gasthof Lindenhof</p><p class="sub">RE-2026-0142</p></div><p class="amt">612,00 €</p></div><div class="row"><div class="av" style="box-shadow:3px 3px 0 #3E8657">BE</div><div class="grow"><p class="nm">TEST Familie Berger</p><p class="sub">RE-2026-0141</p></div><p class="amt">285,00 €</p></div></div>
<span class="kd" style="margin-top:6px">Progress</span><div class="hb"><i style="width:65%"></i></div>
<span class="kd" style="margin-top:6px">Navigation</span><div style="border:2px solid #22282B;border-radius:12px;overflow:hidden">{nav("rechnungen")}</div></div></div>"""
    add(f'<h1 class="t">Components</h1><div class="rs"></div>{comp}', "Components")

    # one page per screen
    for i, (_, title, fnc, kind, purpose, notes) in enumerate(SCREENS):
        ol = "".join(f"<li>{x}</li>" for x in notes)
        add(f"""<div style="display:flex;gap:16mm;align-items:flex-start;height:100%">
{shell(fnc, 0.74)}
<div class="ann" style="padding-top:4mm;flex:1"><span class="no">No. {i + 1:02d} · {kind}</span><h1 class="t">{title}</h1><div class="rs" style="margin:4px 0 6px"></div>
<p class="lead" style="font-size:15px;color:#22282B">{purpose}</p><span class="kd" style="margin-top:8px">What you see</span><ol>{ol}</ol></div></div>""", f"{i + 1:02d} {title}")

    # dark mode
    darks = "".join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:8px">{shell(f, 0.6, True)}<span style="font-size:12px;font-weight:700">{t}</span></div>'
                    for t, f in [("Start", s_start), ("Rechnung", s_rechnung), ("E-Rechnung", s_erechnung), ("Zeiten & Projekte", s_zeiten)])
    add(f'<h1 class="t">Dark mode</h1><div class="rs"></div><p class="lead" style="margin-bottom:12px">Asphalt ground, raised cards in #2D3438, outlines in Dust, Ketchup light for actions with Asphalt text. Top bar and racing stripe stay.</p><div style="display:flex;gap:14px;justify-content:space-between">{darks}</div>', "Dark mode")

    # findings
    find = [("What works", ["Outlined cards with hard shadows read clearly on small screens and in sunlight; status stands out without extra colour.",
                            "Titan One works for screen titles and names; Roboto Condensed keeps long German words on one line.",
                            "The single Ketchup action per screen is easy to find — the diner look makes 'one primary action' stricter, not looser."]),
            ("Watch out", ["Titan One is heavy: above ~24 px in lists it shouts. Keep it to titles and names.",
                           "Hard shadows on every element get busy; lists use one card with rows, not a card per row.",
                           "Yellowtail is not legible below ~18 px and has no tabular figures — never for data.",
                           "The tablet layout (two panes) is not drawn yet; these are phone screens only."]),
            ("If Drive-In is ever chosen for the app", ["Map the tokens 1:1 to AppPalette (light/dark) and swap the fonts (all SIL OFL).",
                                                       "Replace corner ticks with outline + offset shadow in the shared components.",
                                                       "Module colours: Ketchup, Cherry, Sky, Tangerine, Seafoam, Palm, Mustard, Grape (Zeiten).",
                                                       "Screenshot tests (Roborazzi) for every screen in both themes before handing over."])]
    fh = "".join(f'<div class="box"><h2 class="t" style="font-size:19px">{h}</h2><ul style="margin:6px 0 0;padding-left:18px;font-size:13px;line-height:1.42;display:flex;flex-direction:column;gap:6px">{"".join(f"<li>{x}</li>" for x in xs)}</ul></div>' for h, xs in find)
    add(f'<h1 class="t">Findings</h1><div class="rs"></div><div style="display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:8mm">{fh}</div>', "Findings")

    html = f'<!doctype html><html lang="de"><head><meta charset="utf-8"><title>Kontor app screens — Drive-In style test</title><style>{ff}{DOC_CSS}{PHONE_CSS}</style></head><body>{"".join(pages)}</body></html>'
    os.makedirs(OUT, exist_ok=True)
    open(os.path.join(OUT, "screens.html"), "w").write(html)
    # single-screen pages for PNG export
    for i, (fn, title, fnc, *_r) in enumerate(SCREENS):
        for dark in (False, True):
            open(os.path.join(OUT, f"_s{i:02d}{'d' if dark else ''}.html"), "w").write(
                f'<!doctype html><html><head><meta charset="utf-8"><style>{ff}body{{margin:0}}{PHONE_CSS}</style></head><body>{phone_html(fnc, dark)}</body></html>')
    return len(pages)


if __name__ == "__main__":
    if len(sys.argv) > 2 and sys.argv[1] == "--canvas":
        write_canvas(sys.argv[2], json.load(open(sys.argv[3])))
        print("canvas written")
    else:
        print(build_doc(), "pages")
