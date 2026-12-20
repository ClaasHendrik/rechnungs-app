import glob,os,html
os.chdir(os.path.dirname(os.path.abspath(__file__)))
def pages(p): return sorted(os.path.basename(x) for x in glob.glob('img/'+p+'-*.jpg'))
shots=sorted(os.path.basename(x) for x in glob.glob('img/shot_*.jpg'))
def cap(f): return html.escape(f[5:-4].replace('_',' '))
secs=[]
def gallery(files,cls='pg'): return '<div class="%s">'%cls+''.join(f'<a href="img/{f}"><img loading="lazy" src="img/{f}" alt="{cap(f) if f.startswith("shot_") else f}"></a>' for f in files)+'</div>'
icons=['kontor','belege','zeiten','scanner','einkauf','termine']
names={'kontor':'Kontor','belege':'Belege & Ausgaben','zeiten':'Zeiten & Projekte','scanner':'Scanner','einkauf':'Einkauf & Lager','termine':'Termine'}
S=[
('icons','App icons (20.12.)','brand/icons/CHC-KON-App-Icons-261220-v1/*.svg · CHC-KON-App-Icons-Familie-261220-v1.png',
 gallery(['../img/icons-family.png'.replace('../img/','')],'one')),
('nav','Navigation storyboard: Kontor ↔ add-on apps (v2)','docs/sprint/shots/CHC-KON-Navigation-Kontor-Zusatzapps-261219-v2.pdf',gallery(pages('nav'))),
('mock','Mock-up: appointments in Kontor (option D)','docs/sprint/shots/CHC-KON-Mockup-Termine-in-Kontor-261220-v1.pdf',gallery(pages('mock'))),
('start','Start screens of the add-on apps','docs/sprint/shots/CHC-KON-Startscreens-Zusatzapps-261219-v1.png',gallery(['startscreens.png'],'one')),
('termine','Termine: illustrated guide','docs/sprint/shots/CHC-KON-Termine-Bildanleitung-261219-v1.pdf',gallery(pages('tba'))),
('shots','Test protocol screenshots (Termine, Scanner, addresses)','tools/testprotokoll/img/phone/ (TE_*, SC_*, N767_*)',gallery(shots,'ph')),
('stile','App styles: full view (v2)','brand/styles/CHC-KON-App-Stile-Volle-Ansicht-261217-v2.pdf',gallery(pages('stv'))),
('stile-neu','App styles: changes','brand/styles/CHC-KON-App-Stile-Aenderungen-261217-v1.pdf',gallery(pages('sta'))),
('stile-vgl','App styles: comparison and warnings','brand/styles/CHC-KON-App-Stile-Vergleich-261217-v1.pdf · CHC-KON-App-Stile-Warnungen-261217-v1.png',gallery(pages('stc'))+gallery(['warnungen.png'],'one')),
]
docs=[('docs/planung/CHC-KON-App-Verbund-261218-v1.md','App family: how the apps talk to Kontor'),('docs/planung/CHC-KON-Scoping-Termine-261219-v1.md','Termine scoping'),('docs/planung/CHC-KON-Handover-Dev-EinkaufLager-261219-v1.md','Einkauf & Lager handover'),('docs/planung/scanner-spike.md','Scanner spike'),('docs/sprint/merge-note-S-parts.md','Merge note, S parts'),('brand/icons/CHC-KON-Icon-Familie-261217-v3.md','Icon family: colours and glyphs'),('brand/drive-in/','Brand system Drive-In (separate artifact)')]
lab=['Icons','Storyboard','Termine mock-up','Start screens','Termine guide','Screenshots','Styles','Style changes','Style comparison']
nav=''.join(f'<a href="#{S[k][0]}">{lab[k]}</a>' for k in range(len(S)))
body=''.join(f'<section id="{i}"><h2>{html.escape(t)}</h2><p class="src">Repo: <code>{html.escape(p)}</code></p>{g}</section>' for i,t,p,g in S)
dl=''.join(f'<li><code>{html.escape(p)}</code> {html.escape(d)}</li>' for p,d in docs)
page=f'''<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Kontor: S deliverables</title>
<meta name="claude:search" content="Image gallery of design deliverables for the Kontor app family: app icons, a navigation storyboard, an appointments mock-up, app style sheets and test screenshots. Each section shows rendered pages and names the repository file it comes from. Works like a portfolio or design review board.">
<link rel="preconnect" href="https://fonts.googleapis.com"><link href="https://fonts.googleapis.com/css2?family=Space+Grotesk:wght@700&family=Inter:wght@400;600&display=swap" rel="stylesheet">
<style>
:root{{color-scheme:light dark;--bg:light-dark(#fff,#0b0b0b);--ink:light-dark(#111,#f2f2f2);--mint:#b8f5d0;--mut:light-dark(#555,#aaa);--line:light-dark(#e5e5e5,#262626)}}
:root[data-theme=light]{{color-scheme:light}}:root[data-theme=dark]{{color-scheme:dark}}
*{{box-sizing:border-box;min-width:0}}
body{{margin:0;background:var(--bg);color:var(--ink);font:16px/1.55 Inter,system-ui,sans-serif;overflow-x:clip}}
header{{background:var(--mint);color:#111;padding:40px 16px 28px}}
.w{{max-width:1240px;margin:0 auto;padding:0 16px}}
h1{{font:700 clamp(32px,6vw,52px)/1.05 "Space Grotesk",sans-serif;margin:0 0 12px}}
h2{{font:700 26px/1.15 "Space Grotesk",sans-serif;margin:0 0 4px}}
header p{{max-width:70ch;margin:0 0 20px}}
.ic{{display:flex;flex-wrap:wrap;gap:16px;margin:8px 0 20px}}
header .ic figure{{margin:0;text-align:center;width:110px}}header .ic img{{width:96px;height:96px;border-radius:22px;box-shadow:0 2px 10px #0002}}
figcaption{{font-size:13px;margin-top:4px}}
.scroll{{display:flex;gap:6px;overflow-x:auto;padding:10px 16px;border-bottom:1px solid var(--line);background:var(--bg)}}
.scroll a{{flex:none;color:var(--ink);text-decoration:none;padding:10px 12px;border-radius:8px;font-size:14px}}.scroll a:hover,.scroll a:focus-visible{{background:var(--mint);color:#111}}
@media(min-width:900px){{.scroll{{position:sticky;top:0;z-index:2}}}}
html{{scroll-padding-top:72px}}
section{{padding:36px 0;border-bottom:1px solid var(--line)}}
.src{{color:var(--mut);font-size:14px;margin:0 0 16px}}code{{overflow-wrap:anywhere;font-size:13px}}
.pg{{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(100%,520px),1fr));gap:16px}}
.ph{{display:grid;grid-template-columns:repeat(auto-fill,minmax(150px,1fr));gap:12px}}
.one img{{max-width:100%}}
.pg img,.ph img{{width:100%;display:block;border:1px solid var(--line);border-radius:6px;background:#fff}}
section .ic figure{{margin:0;text-align:center;width:110px}}section .ic img{{width:96px;height:96px}}
ul{{padding-left:20px}}li{{margin:6px 0}}footer{{padding:28px 0 48px;color:var(--mut);font-size:14px}}
</style></head><body>
<header><div class="w"><h1>Everything S made for Kontor, in one place</h1>
<p>Icons, the storyboard, the appointments mock-up, app styles and the latest test screenshots. Tap an image to open it full size. The PDFs in the repository are the originals; this page shows their pages as images.</p>
<div class="ic">{''.join(f'<figure><img src="img/{k}.svg" alt=""><figcaption>{html.escape(names[k])}</figcaption></figure>' for k in icons)}</div></div></header>
<nav class="scroll" aria-label="Sections">{nav}<a href="#docs">Documents</a></nav>
<main class="w">{body}
<section id="docs"><h2>Text documents in the repository</h2><p class="src">Branch <code>claude/eloquent-sagan-kr435w</code>; APKs are handed over separately as before.</p><ul>{dl}</ul></section></main>
<footer class="w">State of 20.12.2026. All screenshots use TEST data only.</footer>
</body></html>'''
open('index.html','w').write(page)
