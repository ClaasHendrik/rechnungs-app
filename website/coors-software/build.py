#!/usr/bin/env python3
"""Builds coors-software.com from src/pages/*.html (page content only) plus one shared header/footer.

dist/     complete static site, ready to upload to STRATO (SFTP) as-is.
preview/  the same files, except index.html in the form the claude.ai preview expects (no <html>/<head>/<body>).

Run: python3 build.py   (no dependencies)
"""
import json
import re
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SRC = ROOT / "src"
DRAFT = False  # True shows "INTERN · ENTWURF · NICHT ZUR WEITERGABE" and noindex on every page

NAV = [
    ("kunden-rechnungen.html", "Kunden & Rechnungen"),
    ("module.html", "Module"),
    ("warum-kontor.html", "Warum Kontor"),
    ("ueber-uns.html", "Über uns"),
]

ICONS = {
    "home": '<path d="M3 11 12 4l9 7"/><path d="M5 10v10h14V10"/><path d="M10 20v-6h4v6"/>',
    "lock": '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
    "shield": '<path d="M12 3 20 6v6c0 4.6-3.4 8.3-8 9-4.6-.7-8-4.4-8-9V6l8-3Z"/><path d="m8.5 12 2.5 2.5 4.5-5"/>',
    "devices": '<rect x="2" y="5" width="14" height="11" rx="2"/><rect x="17" y="8" width="5" height="11" rx="1.5"/><path d="M7 19h5"/>',
    "keyboard": '<rect x="2" y="6" width="20" height="12" rx="2"/><path d="M6 10h.01M10 10h.01M14 10h.01M18 10h.01M7 14h10"/>',
    "offline": '<path d="M2 2l20 20"/><path d="M5.8 9.2A6 6 0 0 0 6 21h11"/><path d="M10.3 6.2A6 6 0 0 1 18 10.2 4 4 0 0 1 21 17"/>',
    "cards": '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 9h18M8 14h4"/>',
    "tap": '<path d="M9 11V5a2 2 0 0 1 4 0v6"/><path d="M13 9a2 2 0 0 1 4 0v3a7 7 0 0 1-7 7h-.5a6 6 0 0 1-5-2.7L3 14a2 2 0 0 1 3.3-2.2L9 15"/>',
    "check": '<circle cx="12" cy="12" r="9"/><path d="m8 12 3 3 5-6"/>',
    "save": '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 21h14"/>',
    "people": '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20a6.5 6.5 0 0 1 13 0"/><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14a6 6 0 0 1 3.5 6"/>',
    "doc": '<path d="M6 2h9l5 5v15H6z"/><path d="M14 2v6h6M9 13h8M9 17h6"/>',
    "box": '<path d="M12 3 21 8v8l-9 5-9-5V8z"/><path d="m3 8 9 5 9-5M12 13v8"/>',
    "export": '<path d="M14 3h7v7"/><path d="M21 3 11 13"/><path d="M19 14v6H4V5h6"/>',
    "practice": '<path d="M4 4h16v12H4z"/><path d="M8 20h8M12 16v4M8 9l2 2 4-4"/>',
    "history": '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5M12 7v5l3 2"/>',
    "honest": '<path d="M20 7 9 18l-5-5"/>',
}


def icon(name):
    return (f'<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" '
            f'stroke-linecap="square" stroke-linejoin="miter" aria-hidden="true">{ICONS[name]}</svg>')


def head(meta, preview_index=False):
    lines = []
    if not preview_index:
        lines += ['<meta charset="utf-8">', '<meta name="viewport" content="width=device-width, initial-scale=1">']
    else:
        lines += ['<meta name="claude:viewport-fit-sides" content="cover">']
    lines += [
        f'<title>{meta["title"]}</title>',
        f'<meta name="description" content="{meta["description"]}">',
        '<meta name="robots" content="noindex, nofollow">' if DRAFT else '',
        '<link rel="icon" href="favicon.ico" sizes="48x48">',
        '<link rel="icon" type="image/svg+xml" href="assets/favicon.svg">',
        '<link rel="icon" type="image/png" sizes="32x32" href="assets/favicon-32.png">',
        '<link rel="apple-touch-icon" href="assets/apple-touch-icon.png">',
        '<link rel="stylesheet" href="assets/css/site.css">',
    ]
    return "\n".join(l for l in lines if l)


def header(active):
    current = ' aria-current="page"'
    links = "".join(
        f'<a href="{href}"{current if href == active else ""}>{label}</a>' for href, label in NAV)
    return f"""<header class="site-header">
<div class="wrap">
<a class="brand" href="index.html"><img src="assets/logos/kontor-lockup-dark.svg" alt="Kontor by Coors Software" width="112" height="40"></a>
<nav class="nav" aria-label="Hauptnavigation">{links}<a class="btn btn-primary" href="ueber-uns.html#kontakt">Kontakt</a></nav>
<details class="nav-mobile"><summary>Menü</summary><div class="panel">{links}<a href="ueber-uns.html#kontakt">Kontakt</a></div></details>
</div>
</header>
"""


def footer():
    nav = "".join(f'<li><a href="{h}">{l}</a></li>' for h, l in NAV)
    intern = '<p class="intern">INTERN · ENTWURF · NICHT ZUR WEITERGABE</p>' if DRAFT else '<p></p>'
    return f"""<footer class="site-footer">
<div class="wrap">
<div class="cols">
<div><img src="assets/logos/kontor-lockup-dark.svg" alt="Kontor by Coors Software" width="112" height="40" style="height:40px;width:auto"></div>
<div><h2>Kontor</h2><ul>{nav}</ul></div>
<div><h2>Rechtliches</h2><ul><li><a href="impressum.html">Impressum</a></li><li><a href="datenschutz.html">Datenschutz (Website)</a></li><li><a href="datenschutz-app.html">Datenschutz (App)</a></li></ul></div>
</div>
<div class="bottom"><p>© 2026 Coors Software</p>{intern}<a class="sender" href="index.html"><img src="assets/logos/coors-software-lockup-dark.svg" alt="Coors Software" width="90" height="32"></a></div>
</div>
</footer>
"""


def render(fragment):
    return re.sub(r"\{\{icon:(\w+)\}\}", lambda m: icon(m.group(1)), fragment)


def build(out, preview):
    if out.exists():
        shutil.rmtree(out)
    shutil.copytree(SRC / "assets", out / "assets")
    for f in (SRC / "root").iterdir():  # files served from the site root (favicon.ico)
        shutil.copy2(f, out / f.name)
    for page in sorted((SRC / "pages").glob("*.html")):
        text = page.read_text(encoding="utf-8")
        m = re.match(r"\s*<!--\s*meta\s*(\{.*?\})\s*-->\s*", text, re.S)
        meta = json.loads(m.group(1))
        body = header(page.name) + render(text[m.end():]) + footer()
        if preview and page.name == "index.html":
            html = head(meta, preview_index=True) + "\n" + body
        else:
            html = f'<!doctype html>\n<html lang="de">\n<head>\n{head(meta)}\n</head>\n<body>\n{body}</body>\n</html>\n'
        (out / page.name).write_text(html, encoding="utf-8")


if __name__ == "__main__":
    build(ROOT / "dist", preview=False)
    build(ROOT / "preview", preview=True)
    print("built dist/ and preview/")
