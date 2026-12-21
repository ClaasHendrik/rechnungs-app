"""Builds the „Kontor hand-over: merge note“ artifact page (Claas's claude.ai library) from the merge notes.
Usage: pip install markdown; python3 tools/artefakte/uebergabe-seite.py <outdir>; then publish <outdir>/index.html to artifact
0d75a32c-f27e-481e-82fb-4b4b2d4121b5 (claude-artifacts publish_files). Edit the header lines below to the current state first."""
import markdown, re, html, sys, datetime
import os
ROOT=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
repo=os.path.join(ROOT,'docs/sprint/')
OUT=sys.argv[1] if len(sys.argv)>1 else 'artefakt-uebergabe'
GH='https://github.com/ClaasHendrik/rechnungs-app/blob/claude/zeiten-projekte/docs/sprint/'
def conv(f):
    t=open(repo+f).read()
    h=markdown.markdown(t, extensions=['tables','fenced_code','sane_lists'])
    h=re.sub(r'href="(?!https?:|#)([^"]+)"', lambda m:'href="'+GH+m.group(1)+'"', h)
    return h
main=conv('merge-note-261221.md'); spart=conv('merge-note-S-parts.md')
page=f'''<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Kontor hand-over: merge note</title>
<meta name="claude:search" content="Hand-over document of the Kontor release manager: the state of the merge to master, every app with version and known gaps, schema history, test runs and open points. Read it top to bottom or jump via the section links. It mirrors the merge note in the repository.">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Libre+Caslon+Text&family=Inter:wght@400;600&display=swap">
<style>
:root{{color-scheme:light dark;--bg:light-dark(#fff,#0d1416);--ink:light-dark(#14161a,#e6eaec);--mut:light-dark(#5a6068,#9aa3a8);--rule:light-dark(#dde1e4,#26343a);--acc:light-dark(#0b5d63,#5fc3c9);--band:light-dark(#0b5d63,#0f3c40)}}
:root[data-theme=light]{{color-scheme:light}}:root[data-theme=dark]{{color-scheme:dark}}
*{{box-sizing:border-box;min-width:0}}
body{{margin:0;background:var(--bg);color:var(--ink);font:16px/1.6 Inter,system-ui,sans-serif;overflow-x:clip}}
header{{background:var(--band);color:#fff;padding:40px 16px 32px}}
header>div,main,nav>div{{max-width:900px;margin:0 auto}}
h1{{font:400 clamp(30px,5vw,46px)/1.08 "Libre Caslon Text",Georgia,serif;margin:0 0 14px}}
header p{{margin:4px 0;max-width:70ch;opacity:.92}}
header a{{color:#fff}}
.facts{{display:grid;grid-template-columns:repeat(auto-fit,minmax(170px,1fr));gap:12px;margin-top:22px}}
.facts div{{border-top:1px solid #ffffff55;padding-top:8px}}.facts b{{display:block;font:400 24px/1.2 "Libre Caslon Text",serif}}
nav{{position:sticky;top:0;background:var(--bg);border-bottom:1px solid var(--rule);z-index:1}}
nav div{{display:flex;gap:18px;overflow-x:auto;padding:10px 16px;white-space:nowrap}}nav a{{color:var(--acc);flex:none;text-decoration:none;font-weight:600}}
main{{padding:8px 16px 60px}}
main h1{{font-size:30px;margin-top:48px;border-top:3px solid var(--acc);padding-top:16px}}
h2{{font:400 24px/1.2 "Libre Caslon Text",serif;margin:36px 0 8px}}
h3{{font-size:17px;margin:24px 0 6px}}
a{{color:var(--acc)}}code{{font-size:.9em;background:light-dark(#eef2f3,#18252a);padding:1px 4px;border-radius:3px;overflow-wrap:anywhere}}
pre{{overflow-x:auto;background:light-dark(#eef2f3,#18252a);padding:12px}}
.tw{{overflow-x:auto}}table{{border-collapse:collapse;width:100%;font-size:14px;margin:12px 0}}
th,td{{border-bottom:1px solid var(--rule);padding:6px 8px;text-align:left;vertical-align:top}}th{{color:var(--mut)}}
li{{margin:3px 0}}html{{scroll-padding-top:60px}}
</style></head><body>
<header><div>
<h1>Kontor hand-over: master merge and app status</h1>
<p>Monday's merge to master is a fast-forward and has been approved. The 20:00 pre-merge is on master (5cba3ec, full suite 624 green). The last one runs at 05:00 Monday (Berlin).</p>
<p>From Thursday M takes over Claas's test results. This page mirrors the repository's merge note as of {datetime.datetime.now(datetime.UTC):%d.%m.%Y %H:%M} UTC. Source: <a href="{GH}merge-note-261221.md">docs/sprint/merge-note-261221.md</a>.</p>
<div class="facts"><div><b>0.9.51 (767)</b>Kontor, latest build</div><div><b>624 green</b>full suite, pre-merge 20:00</div><div><b>Schema 43</b>Room database</div><div><b>6 apps</b>all unsigned, Claas signs</div></div>
<p style="margin-top:18px">Test cases with screenshots: <a href="https://claude.ai/artifact/NSgnay4h4u14ftQzejM8wA">Kontor Testprotokoll (artifact)</a></p>
</div></header>
<nav><div><a href="#z">Merge note (Z)</a><a href="#s">S's parts</a></div></nav>
<main><section id="z">{main}</section><section id="s">{spart}</section></main>
</body></html>'''
page=re.sub(r'<table>',"<div class=tw><table>",page); page=page.replace('</table>','</table></div>')
os.makedirs(OUT,exist_ok=True); open(os.path.join(OUT,'index.html'),'w').write(page)
print(len(page))
