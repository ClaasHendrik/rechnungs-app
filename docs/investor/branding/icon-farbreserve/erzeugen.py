import json, base64, os, glob
exec(open('calc.py').read().split('CAND=')[0])
ICDIR='/tmp/claude-0/s/862880627162/scratchpad/m1/icons'
A=[("Minze","8FD6C0"),("Grasgrün","5BBE6E"),("Petrol","2FB3A6"),("Violett","7A52DC"),("Königsblau","3F66E8"),("Magenta","C24FC0"),("Weiß","F5F6F8")]
B=[("Limette","A8DC6A","nah an Grasgrün"),("Türkis","45D0E6","nah an Scanner"),("Gold","D9A520","nah an Einkauf & Lager"),("Kupfer","C98250","nah an Belege"),("Eisblau","A9C8F0","nah an Scanner"),("Rosé","F28DB2","fast wie Termine")]
for f in glob.glob('svg/*.svg'): os.remove(f)
os.makedirs('svg',exist_ok=True)
fn=lambda n: n.replace("ä","ae").replace("ö","oe").replace("ü","ue").replace("ß","ss").replace("é","e")
def svg(h):
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="512" height="512"><defs><clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="16"/></clipPath></defs><g clip-path="url(#c)"><path d="M0,0 h108 v108 h-108 Z" fill="#101A33"/><path d="M0,81.1 h108 v26.9 h-108 Z" fill="#{h}"/><g transform="translate(18.95,18.25) scale(0.1369,0.1369)"><path d="M104,104 h100 v30 h-100 Z M104,104 h30 v100 h-30 Z M308,378 h100 v30 h-100 Z M378,308 h30 v100 h-30 Z" fill="#{h}"/></g><text x="54.5" y="62" text-anchor="middle" font-family="Arial, Helvetica, sans-serif" font-weight="700" font-size="24" fill="#F5F6F8">?</text></g></svg>'''
b64=lambda t: base64.b64encode(t.encode()).decode()
def tile(svgtxt,name,hexv,line2,warn=False):
    return f'<div class="t"><img src="data:image/svg+xml;base64,{b64(svgtxt)}"><div class="n">{name}</div><div class="h">#{hexv}</div><div class="m{" w" if warn else ""}">{line2}</div></div>'
taken=[("kontor","Kontor","E85A4A"),("belege","Belege & Ausgaben","F59A4A"),("scanner","Scanner","6FB8F0"),("zeiten","Zeiten & Projekte","B6A7F2"),("einkauf","Einkauf & Lager","F2C94C"),("termine","Termine","E7849E")]
row0=''.join(tile(open(f'{ICDIR}/{k}.svg').read(),n,h,f'Kontrast {contrast(h,"101A33"):.1f} : 1') for k,n,h in taken)
def info(h):
    near=min(TAKEN.items(),key=lambda kv:de2000(h,kv[1])); return near[0],de2000(h,near[1]),contrast(h,"101A33")
rowA=rowB=''
for n,h in A:
    open(f'svg/CHC-KON-Icon-Farbe-{fn(n)}-{h}.svg','w').write(svg(h)); near,d,c=info(h)
    rowA+=tile(svg(h),n,h,f'Kontrast {c:.1f} : 1 · Abstand {d:.0f} ({near})')
for n,h,why in B:
    open(f'svg/CHC-KON-Icon-Farbe-{fn(n)}-{h}.svg','w').write(svg(h)); near,d,c=info(h)
    rowB+=tile(svg(h),n,h,f'{why} · Abstand {d:.0f}',warn=True)
strip=''.join(f'<img src="data:image/svg+xml;base64,{b64(open(f"{ICDIR}/{k}.svg").read())}">' for k,_,_ in taken)+''.join(f'<img src="data:image/svg+xml;base64,{b64(svg(h))}">' for _,h in A)
html=f'''<!doctype html><html lang="de"><head><meta charset="utf-8"><title>CHC-KON-Icon-Farbreserve-261220-v1</title><style>
@page{{size:A4 landscape;margin:0}} body{{font-family:Arial,Helvetica,sans-serif;color:#101A33;background:#F5F6F8;margin:0;padding:7mm 9mm}}
h1{{font-size:18pt;margin:0 0 1mm}} .k{{color:#4C566B;font-size:9.5pt;margin:0 0 2mm}}
h2{{font-size:11pt;margin:3mm 0 1.8mm}} .row{{display:flex;flex-wrap:wrap;gap:3mm}}
.t{{width:32mm;background:#fff;border:1px solid #DDE1E8;border-radius:3mm;padding:2mm;text-align:center;box-shadow:0 1px 3px rgba(16,26,51,.08)}}
.t img{{width:17mm;height:17mm}} .n{{font-weight:700;font-size:9pt;margin-top:1mm}} .h{{font-size:8pt;color:#4C566B}}
.m{{font-size:7pt;color:#2B7449;margin-top:.6mm;line-height:1.2}} .m.w{{color:#C2412F}}
.note{{font-size:8pt;color:#4C566B;margin-top:3mm;line-height:1.35}}
.dark{{background:#101A33;border-radius:3mm;padding:2.5mm;display:flex;gap:2.5mm;flex-wrap:wrap}} .dark img{{width:11mm;height:11mm}}
</style></head><body>
<h1>Freie Farben für künftige Apps</h1><p class="k">Gleicher Aufbau wie die App-Icons (Familie B v3): Ecken und Band in der App-Farbe, weißes Symbol – hier ein „?“. Stand 20.12.2026, Vorschlag P.</p>
<h2>Vergeben: die sechs Apps</h2><div class="row">{row0}</div>
<h2>Gut geeignet: klar anders als alle sechs</h2><div class="row">{rowA}</div>
<h2>Nur mit Einschränkung</h2><div class="row">{rowB}</div>
<h2>Alle nebeneinander, wie im Launcher</h2><div class="dark">{strip}</div>
<p class="note"><b>So gelesen:</b> „Kontrast“ = Farbe gegen das Mitternachtsblau der Icons (ab 3 : 1 gut erkennbar für Grafik). „Abstand“ = Farbabstand ΔE2000 zur ähnlichsten vergebenen App-Farbe; die zwei ähnlichsten heutigen Apps (Kontor und Termine) liegen bei 19 – ab etwa 20 gilt eine Farbe hier als „klar anders“.
<b>Achtung untereinander:</b> Minze und Petrol (13), Violett und Königsblau (11), Minze und Grasgrün (16) sind sich zu ähnlich, um beide zu nehmen – realistisch passen gleichzeitig etwa fünf weitere Apps, z. B. Grasgrün, Petrol, Violett, Magenta und Weiß. Werte gerechnet, nicht auf einem Gerät geprüft.</p>
</body></html>'''
open('CHC-KON-Icon-Farbreserve-261220-v1.html','w').write(html)
