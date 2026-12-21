import subprocess, glob, os, html
S='/tmp/claude-0/s/862880627162/scratchpad'; L=S+'/lib'; R='/home/user/rechnungs-app/docs/investor'
CSS='''<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Space+Grotesk:wght@600&family=Inter:wght@400;600&display=swap">
<style>
:root{color-scheme:light dark;--bg:light-dark(#fff,#0a0d18);--ink:light-dark(#111,#e8ebf5);--z:light-dark(#eef2ff,#141a30);--c:#1240e0;--l:light-dark(#d5dbef,#28304d)}
:root[data-theme=light]{color-scheme:light}:root[data-theme=dark]{color-scheme:dark}
*{box-sizing:border-box;min-width:0}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.55 Inter,system-ui,sans-serif;overflow-x:clip}
header{background:var(--c);color:#fff;padding:24px 16px}header a{color:#fff}
header code{background:rgba(255,255,255,.18);color:#fff}
header div,main{max-width:1180px;margin:0 auto}
h1,h2,h3,h4{font-family:"Space Grotesk",sans-serif;line-height:1.15}
header h1{font-size:clamp(26px,4.5vw,42px);margin:0 0 6px}header p{margin:0;max-width:75ch}
main{padding:8px 16px 64px}
p,li{max-width:85ch}
.scroll{overflow-x:auto}
table{border-collapse:collapse;width:100%;font-size:14px;margin:12px 0}
th{background:var(--z);text-align:left}th,td{border-bottom:1px solid var(--l);padding:8px;vertical-align:top}
code{font-size:13px;background:var(--z);padding:1px 4px;border-radius:4px;overflow-wrap:anywhere}
pre{background:var(--z);padding:12px;border-radius:6px;overflow-x:auto}pre code{background:none}
blockquote{border-left:3px solid var(--l);margin:8px 0;padding:2px 12px;color:light-dark(#333,#c8cde0)}
img{max-width:100%;height:auto}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(100%,300px),1fr));gap:16px;margin:16px 0}
.card{display:block;background:var(--z);border-radius:8px;padding:16px;color:var(--ink);text-decoration:none}
.card:hover,.card:focus-visible{outline:2px solid var(--c)}
.card b{display:block;font-family:"Space Grotesk",sans-serif;font-size:18px;margin-bottom:4px}
.card span{font-size:14px}
.pages figure{margin:0 0 20px}.pages img{border:1px solid var(--l);border-radius:6px}
.pages figcaption{font-size:13px;color:light-dark(#555,#9aa3bd)}
section{margin-top:36px}section>h2{font-size:clamp(22px,3vw,30px);border-top:4px solid var(--c);padding-top:10px}
</style>'''
def page(fn,title,intro,body,search):
    open(f'{L}/{fn}','w').write(f'''<!DOCTYPE html><html lang="de"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{html.escape(title)}</title><meta name="claude:search" content="{html.escape(search)}">{CSS}</head><body>
<header><div><p><a href="index.html">← Kontor documents library</a></p><h1>{html.escape(title)}</h1><p>{intro}</p></div></header><main>{body}</main></body></html>''')
def md(path):
    out=subprocess.run(['pandoc',path,'-t','html','--shift-heading-level-by=1'],capture_output=True,text=True,check=True).stdout
    return out.replace('<table>','<div class="scroll"><table>').replace('</table>','</table></div>')
def gallery(prefix,label):
    fs=sorted(glob.glob(f'{L}/img/{prefix}-*.jpg'))
    return '<div class="pages">'+''.join(f'<figure><img src="img/{os.path.basename(f)}" alt="{label}, Seite {i+1}" loading="lazy"><figcaption>{label} · Seite {i+1}</figcaption></figure>' for i,f in enumerate(fs))+'</div>'
docs=[
 ('deck.html','Talk deck for Jens – v12','Monday 21.12., 11:00. Editable PPTX and PDF are in the repo (<code>docs/investor/2612-Gespraech-Jens/CHC-KON-Gespraech-Jens-261221-v12</code>).',lambda:gallery('deck','Deck v12'),'Slide deck shown as page images: talk with a tax adviser about the Kontor app suite, modules, promises, market, competitors and timeline.'),
 ('zusammenfassung.html','Summary for Jens – v6 (landscape)','Short graphic summary. Portrait version and PPTX in the repo (<code>…Zusammenfassung-Jens-hoch/quer-261220-v6</code>).',lambda:gallery('zusammenfassung','Zusammenfassung v6'),'A short graphic summary of the Kontor app suite shown as page images.'),
 ('zeitplan.html','Timeline / critical path – v5','Launch plan with gates, risks and scenarios; Kontor alone on 31.03.2027 is a working assumption. PPTX/XLSX in the repo (<code>…Zeitplan-261220-v5</code>).',lambda:gallery('zeitplan','Zeitplan v5'),'Project timeline and critical path for a software launch shown as slide images, with gates, risks and scenarios.'),
 ('leitlinien.html','Guiding principles for investor documents','',lambda:md(R+'/CHC-KON-Leitlinien-Investor-261220-v1.md'),'A list of guiding principles for writing investor documents: helpful investors, pessimistic numbers, exact facts, graphics, no emotional appeals, underpromise.'),
 ('faktenbasis.html','Fact base','Every figure used in investor documents, with its source.',lambda:md(R+'/CHC-KON-Faktenbasis-Investor-261220-v1.md'),'A fact base table of product, plan, competitor and market figures with sources.'),
 ('dokumentenplan.html','Document plan D1–D7 and financial model draft','',lambda:md(R+'/CHC-KON-Dokumentenplan-Investor-261220-v1.md'),'A plan for a set of investor documents with structure, audience and a draft financial model.'),
 ('hintergrund-jens.html','Background: the talk with Jens','First name only.',lambda:md(R+'/CHC-KON-Hintergrund-Jens-261220-v1.md'),'Background notes for a meeting with a tax adviser: goals, ideas such as white label and testers.'),
 ('wettbewerber.html','Competitor profiles','Origin, story, set-up and prices of 12 competitors.',lambda:md(R+'/quellen/CHC-KON-Wettbewerber-Profile-261220-v1.md'),'Profiles of invoicing and business software competitors with history, story and pricing.'),
 ('quellen-preise.html','Sources: competitor prices','',lambda:md(R+'/quellen/CHC-KON-Quellen-Wettbewerbspreise-261220-v1.md'),'Source passages for competitor price figures.'),
 ('quellen-dossier.html','Source dossier','Original passages behind the analyses, each with what it was used for.',lambda:md(R+'/quellen/CHC-KON-Quellen-Dossier-261220-v1.md'),'A dossier of quoted source passages used in investor analyses.'),
 ('konsistenzcheck.html','Website consistency check','',lambda:md(R+'/CHC-KON-Konsistenzcheck-Website-261220-v1.md'),'A consistency check between a product website and investor documents.'),
 ('recht.html','Legal requirements – working time and other laws (memo)','',lambda:md(R+'/CHC-KON-Rechtliche-Anforderungen-261220-v1.md'),'An internal research memo on legal requirements for micro businesses.'),
 ('recht-quellen.html','Legal requirements – source dossier','',lambda:__import__('re').search(r'<body>(.*)</body>',open('/tmp/claude-0/s/862880627162/scratchpad/beg/CHC-KON-Rechtliche-Anforderungen-Quellen-261220-v1.html').read(),__import__('re').S).group(1).replace('<h1>','<h2>').replace('</h1>','</h2>'),'Original passages of legal sources.'),
 ('app-namen.html','App names and ids – proposal','',lambda:md('/home/user/rechnungs-app/docs/investor/CHC-KON-App-Namen-Vorschlag-261220-v1.md'),'A proposal for the names of the six apps.'),
 ('playstore.html','Play Store listing texts – draft','',lambda:md('/home/user/rechnungs-app/docs/investor/CHC-KON-PlayStore-Texte-261220-v1.md'),'Draft store texts and data safety answers for the six apps.'),
 ('pilot-steven.html','Pilot guide Einkauf & Lager (Steven)','',lambda:md('/home/user/rechnungs-app/docs/testing/CHC-KON-Pilot-Steven-EinkaufLager-261220-v1.md'),'A pilot guide for the first tester of Einkauf & Lager.'),
 ('aenderungsliste.html','Website change list v22 → v23, with decisions','',lambda:md(R+'/CHC-KON-Website-Aenderungsliste-261220-v1.md'),'A page-by-page change list for a website with the decisions taken.'),
 ('bildbriefing.html','Image brief – round 2 (v2)','Corrections to round 1 and the still-open images. Round 1 and the reference images are in the repo (<code>docs/investor/branding/bildbriefing/</code>).',lambda:md(R+'/branding/bildbriefing/CHC-KON-Bildbriefing-Runde2-261220-v2.md'),'An image generation brief with comic strip prompts, characters, style rules and checklists.'),
 ('bilder.html','Images: round 1 results and icon colour reserve','Delivered images as used (the website uses them with the white edge trimmed). Source record below.',lambda:''.join(f'<figure class="pages"><img src="img/{os.path.basename(f)}" alt="{os.path.basename(f)}" loading="lazy"><figcaption>{os.path.basename(f)}</figcaption></figure>' for f in sorted(glob.glob(L+'/img/CHC-KON-*.jpg')))+'<section><h2>Icon colour reserve</h2><img src="img/farbreserve.jpg" alt="Colour reserve for future app icons"></section>'+md(R+'/branding/bildbriefing/ergebnisse/CHC-KON-Bildquellen-261220-v1.md'),'A gallery of generated comic strips and character sheets plus a colour sheet of app icon colours.'),
]
for fn,t,intro,body,search in docs: page(fn,t,intro,body(),search)
import re
def short(intro,search):
    x=re.sub(r'\s*\(?<code>.*?</code>\)?','',intro).strip()
    x=re.sub(r'<[^>]+>','',x).strip().rstrip(':').strip()
    return html.escape(x if len(x)>12 else search.split('.')[0]+'.')
cards=''.join(f'<a class="card" href="{fn}"><b>{html.escape(t)}</b><span>{short(intro,search)}</span></a>' for fn,t,intro,_,search in docs)
open(f'{L}/index.html','w').write(f'''<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Kontor documents library (P)</title><meta name="claude:search" content="A library page that collects investor and planning documents for the Kontor app suite: a talk deck, summary, timeline, guiding principles, fact base, competitor profiles, website checks, image brief and image results. Cards link to each document page.">{CSS}</head><body>
<header><div><h1>Kontor documents library</h1><p>Everything the planning session P produced, state Sun 20.12.2026. Editable files (PPTX, DOCX, XLSX, PDF, zips) are in the repo under <code>docs/investor/</code>; this library shows them for reading. Other artifacts in your library: <a href="https://claude.ai/artifact/NHnqApsTr49YTDNxRFdnvg" target="_blank" rel="noopener">Kontor website v27</a> · <a href="https://claude.ai/artifact/EUH3cdZeyxjnsJYKiPCXJA" target="_blank" rel="noopener">Hand-over: P to local session</a> · <a href="https://claude.ai/artifact/NSgnay4h4u14ftQzejM8wA" target="_blank" rel="noopener">Kontor Testprotokoll (Z, build 767)</a> · <a href="https://claude.ai/artifact/2fQ6mEmDD5xfGxuxcdpm2L" target="_blank" rel="noopener">Hand-over: merge note (Z + S)</a> · <a href="https://claude.ai/artifact/Xoe18odCf2dVUZrWejgv1L" target="_blank" rel="noopener">S deliverables (icons, storyboard, mock-ups, styles)</a>.</p></div></header>
<main><div class="grid">{cards}</div></main></body></html>''')
print('ok', len(docs))
