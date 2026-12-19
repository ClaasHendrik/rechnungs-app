#!/usr/bin/env python3
"""M #43: navigation storyboard Kontor <-> extra apps (as built + proposal). Builds an HTML page set from real screen
renders and prints it to PDF with Playwright (render_storyboard.js). Usage: make_nav_storyboard.py <out.pdf>"""
import html, os, subprocess, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
IMG = os.path.join(ROOT, 'tools/testprotokoll/img')
def pick(*cands):
    for c in cands:
        p = os.path.join(ROOT, c)
        if os.path.isfile(p): return 'file://' + p
    raise SystemExit('missing image: ' + ' | '.join(cands))

P = {  # phone screens
 'start': pick('build/guide-shots/phone__NAV_01_start.png', 'tools/testprotokoll/img/phone/N743_01_start.jpg'),
 'mehr': pick('build/guide-shots/phone__NAV_02_mehr.png', 'tools/testprotokoll/img/PHONE_01_mehr.jpg'),
 'apps': pick('build/guide-shots/phone__NAV_03_zusatz_apps.png', 'tools/testprotokoll/img/phone/N745_01_zusatzbereiche.jpg'),
 'ba': pick('belege/build/protocol-shots/phone/BA_01_start.png'),
 'ba_no': pick('belege/build/protocol-shots/phone/BA_03_ohne_kontor.png'),
 'zp': pick('tools/testprotokoll/img/phone/ZP_01_start.jpg'),
 'zp_proj': pick('tools/testprotokoll/img/phone/ZP_02_projekt.jpg'),
 'zp_no': pick('tools/testprotokoll/img/phone/ZP_03_ohne_kontor.jpg'),
 'zp_no763': pick('zeiten/build/protocol-shots/phone/ZP_03_ohne_kontor.png'),
 'ek': pick('tools/testprotokoll/img/phone/EK_01_lieferanten.jpg'),
 'ek_inv': pick('tools/testprotokoll/img/phone/EK_07_rechnungen.jpg'),
 'sc': pick('tools/testprotokoll/img/phone/SC_01_start.jpg'),
 'invoice': pick('tools/testprotokoll/img/phone/T06_01_rechnung.jpg'),
}
T = {  # tablet screens
 'start': pick('build/guide-shots/NAV_01_start.png', 'tools/testprotokoll/img/HOME_01_start.jpg'),
 'apps': pick('build/guide-shots/NAV_03_zusatz_apps.png', 'tools/testprotokoll/img/N745_01_zusatzbereiche.jpg'),
 'zp': pick('tools/testprotokoll/img/ZP_01_start.jpg'),
 'ek': pick('tools/testprotokoll/img/EK_01_lieferanten.jpg'),
 'ek_split': pick('einkauf/build/protocol-shots/tablet/EK_02_lieferant.png'),
 'ba': pick('belege/build/protocol-shots/tablet/BA_01_start.png'),
}

def e(s): return html.escape(s)
def shot(src, cap, tag=None, cls='ph'):
    t = f'<span class="tag {tag[0]}">{e(tag[1])}</span>' if tag else ''
    return f'<figure class="{cls}"><img src="{src}"><figcaption>{t}{e(cap)}</figcaption></figure>'
def arrow(txt, kind=''):
    return f'<div class="arr {kind}"><div class="lbl">{e(txt)}</div><div class="line">→</div></div>'
def row(*parts): return '<div class="row">' + ''.join(parts) + '</div>'
def page(title, sub, body, n):
    return f'<section class="pg"><header><h1>{e(title)}</h1><p>{e(sub)}</p></header>{body}<footer>CHC-KON · Navigation Kontor ↔ Zusatz-Apps · v1 · Seite {n}</footer></section>'

pages = []
pages.append(page('Navigation zwischen Kontor und den Zusatz-Apps', 'Storyboard für Claas (M #43) – Stand 19.12.2026, echte Bildschirme aus den Test-Renderings',
 '''<div class="intro">
 <h2>Kurz</h2>
 <ul>
 <li><b>So ist es heute:</b> In Kontor gibt es <b>einen</b> Weg in alle Zusatz-Apps: <i>Mehr → Zusatzbereiche → Zusatz-Apps → „Öffnen“</i>. Die Startseite springt nur noch in eine App, wenn Daten früher dorthin „umgezogen“ sind – seit dem 19.12. liegen alle Daten in Kontor, damit fällt dieser Sprung weg.</li>
 <li><b>Zurück zu Kontor</b> geht aus den Apps nur über die Systemtaste „Zurück“ bzw. den App-Wechsel; Zeiten & Projekte öffnet Rechnungen, Angebote und Aufträge direkt in Kontor.</li>
 <li><b>Ohne Kontor</b> zeigt jede App einen ruhigen Hinweis „Kontor installieren“ – aber jede etwas anders (Text, Ort, was noch geht).</li>
 <li><b>App nicht installiert:</b> Kontor zeigt „Nicht installiert“, ohne Link (bewusst, 758: kein Drängeln).</li>
 </ul>
 <h2>Vorschlag (Seite 5) – noch nichts gebaut</h2>
 <ol>
 <li>Einstiege auf der Startseite und in den Bereichen öffnen die installierte App – oder bleiben in Kontor (<b>Geschmacksfrage → Einstellung</b>).</li>
 <li>„Zurück“ führt immer dorthin, woher man kam (App startet im selben Ablauf wie Kontor).</li>
 <li>Ein gemeinsamer Hinweis „ohne Kontor“ für alle Apps.</li>
 <li>Zusatz-Apps auch direkt unter „Mehr“ (eine Zeile pro installierter App), nicht nur eine Ebene tiefer.</li>
 </ol>
 <p class="legend"><span class="tag built">heute</span> so in den Test-Builds · <span class="tag new">763</span> in der nächsten Übergabe · <span class="tag prop">Vorschlag</span> nicht gebaut</p>
 </div>''', 1))

pages.append(page('Telefon · Kontor → Zusatz-App', 'Der eine Weg aus Kontor in jede Zusatz-App (heute)',
 row(shot(P['start'], 'Kontor: Start', ('built','heute')), arrow('unten „Mehr“'),
     shot(P['mehr'], 'Mehr', ('built','heute')), arrow('„Zusatzbereiche“'),
     shot(P['apps'], 'Zusatz-Apps: „Öffnen“ oder „Nicht installiert“', ('built','heute')), arrow('„Öffnen“')) +
 row(shot(P['ba'], 'Belege & Ausgaben'), shot(P['zp'], 'Zeiten & Projekte'), shot(P['ek'], 'Einkauf & Lager'), shot(P['sc'], 'Scanner'),
     '<div class="note"><b>Startseite:</b> „Beleg erfassen“ und „Zeit erfassen“ öffnen Kontors <i>eigene</i> Eingabe. Die App öffnet sich dort nur, wenn die Daten früher in die App umgezogen waren. Seit 763 liegen alle Daten in Kontor – dieser Sprung kommt also nicht mehr vor.<br><br><b>Einkauf & Lager, Scanner:</b> kein Einstieg auf der Startseite.</div>'), 2))

pages.append(page('Telefon · Zusatz-App → Kontor', 'Zurück, Datensatz in Kontor öffnen, ohne Kontor',
 row(shot(P['zp_proj'], 'Zeiten: Projekt', ('built','heute')), arrow('„Rechnung öffnen“ (auch Angebot/Auftrag)'),
     shot(P['invoice'], 'Kontor öffnet genau diese Rechnung', ('built','heute')),
     '<div class="note"><b>Systemtaste „Zurück“</b> in Kontor führt <i>nicht</i> zurück in Zeiten, sondern in Kontors eigenen Verlauf (Kontor läuft als eigene Aufgabe). Zurück zur App nur über den App-Wechsel – <b>Sackgasse</b>.<br><br><b>Einkauf & Lager</b>: Lieferantenrechnungen kommen aus Kontors Belegen, es gibt aber keinen Knopf „In Kontor öffnen“. <b>Belege</b>: keiner nötig (alles in der App).</div>') +
 row(shot(P['ba_no'], 'Belege ohne Kontor: Hinweis oben, Belege nur ansehen', ('built','heute')),
     shot(P['zp_no'], 'Zeiten ohne Kontor (heute): Hinweis, Stunden weiter erfassen', ('built','heute')),
     shot(P['zp_no763'], 'Zeiten ohne Kontor ab 763: nur der Hinweis (Daten liegen in Kontor)', ('new','763')),
     '<div class="note"><b>Drei Apps, drei Varianten:</b> Text, Ort (Karte oben / ganze Seite) und was noch geht sind unterschiedlich. Einkauf & Lager: Hinweis oben, Listen leer. Scanner: arbeitet ganz ohne Kontor (eigene Scans), nur „An Kontor übergeben“ fehlt.</div>'), 3))

pages.append(page('Tablet', 'Dieselben Wege im Querformat',
 row(shot(T['start'], 'Kontor: Start', ('built','heute'), 'tb'), arrow('Mehr → Zusatzbereiche'),
     shot(T['apps'], 'Zusatz-Apps', ('built','heute'), 'tb')) +
 row(shot(T['zp'], 'Zeiten & Projekte', ('built','heute'), 'tb'), shot(T['ek'], 'Einkauf & Lager heute: Liste über die ganze Breite', ('built','heute'), 'tb'),
     shot(T['ek_split'], 'Einkauf & Lager ab 763: Liste links, Eintrag rechts', ('new','763'), 'tb')), 4))

pages.append(page('Vorschlag', 'Wo es heute uneinheitlich ist oder eine Sackgasse hat – noch nichts gebaut, erst nach Ihrem „Go“',
 '''<table class="prop">
 <tr><th>#</th><th>Heute</th><th>Vorschlag</th><th>Art</th></tr>
 <tr><td>1</td><td>„Beleg erfassen“ / „Zeit erfassen“ bleiben in Kontor; die App erreicht man nur über Mehr → Zusatzbereiche.</td>
 <td>Ist die App installiert, öffnen diese Einstiege die App (gleiche Daten, die App ist auf das eine Thema zugeschnitten). Für Einkauf & Lager entsprechend „Bestellung“ unter Verkauf/Geld.</td><td><span class="tag prop">Geschmack</span> → Einstellung „Wenn die Zusatz-App da ist: in der App öffnen / in Kontor bleiben“, Standard „in der App“.</td></tr>
 <tr><td>2</td><td>Aus der App in Kontor (z. B. Rechnung öffnen) – „Zurück“ führt nicht zurück in die App.</td>
 <td>Kontor im selben Ablauf öffnen, so dass „Zurück“ wieder in der App landet. Umgekehrt genauso (Kontor → App → Zurück = Kontor).</td><td>Fehler beheben</td></tr>
 <tr><td>3</td><td>Drei verschiedene Hinweise „ohne Kontor“.</td>
 <td>Ein gemeinsamer Hinweis aus dem gemeinsamen Baukasten: gleiche Karte, gleicher Text („… speichert alles in Kontor. Bitte installieren Sie Kontor.“), gleicher Knopf. Scanner nennt nur, was ohne Kontor fehlt.</td><td>Einheitlich</td></tr>
 <tr><td>4</td><td>Zusatz-Apps liegen zwei Ebenen tief (Mehr → Zusatzbereiche).</td>
 <td>Unter „Mehr“ oben je eine Zeile pro <i>installierter</i> App („Zeiten & Projekte öffnen“). Nicht installierte bleiben in Zusatzbereiche.</td><td>Einfacher</td></tr>
 <tr><td>5</td><td>Einkauf & Lager: Lieferantenrechnung ohne Weg zum Beleg in Kontor.</td>
 <td>„In Kontor öffnen“ wie in Zeiten (öffnet den Beleg).</td><td>Einheitlich</td></tr>
 <tr><td>6</td><td>Nicht installierte App: nur „Nicht installiert“.</td>
 <td>Bleibt so (Entscheidung 758: kein Drängeln). Optional ein leiser Textlink „Im Play Store ansehen“, sobald die Apps im Store sind.</td><td><span class="tag prop">Frage</span></td></tr>
 </table>
 <p class="small">Aufwand grob: 1–3 zusammen ca. 1 Tag (alle Apps + Kontor, mit Tests), 4–5 je ein halber Tag. Nichts davon ändert Daten.</p>''', 5))

CSS = '''@page{size:297mm 210mm;margin:0}*{box-sizing:border-box}body{margin:0;font-family:"DM Sans",Arial,sans-serif;color:#1d2433}
.pg{width:297mm;height:210mm;padding:10mm 12mm 9mm;page-break-after:always;position:relative;background:#fff}
header h1{margin:0;font-size:20pt;color:#14203a}header p{margin:2px 0 8px;color:#5a6478;font-size:10pt}
footer{position:absolute;bottom:5mm;left:12mm;right:12mm;font-size:8pt;color:#8a93a6;border-top:1px solid #e3e7ee;padding-top:3px}
.row{display:flex;align-items:center;gap:5mm;margin:3mm 0}
figure{margin:0;text-align:center}figure.ph img{height:64mm;border:1px solid #d5dae3;border-radius:6px}
figure.tb img{height:52mm;border:1px solid #d5dae3;border-radius:6px}
figcaption{font-size:8pt;max-width:42mm;margin:2px auto 0;color:#333}figure.tb figcaption{max-width:85mm}
.arr{display:flex;flex-direction:column;align-items:center;min-width:24mm;max-width:28mm}.arr .line{font-size:26pt;color:#1f6feb;line-height:1}
.arr .lbl{font-size:8pt;background:#eef4ff;border-radius:4px;padding:2px 4px;text-align:center}
.note{font-size:9pt;background:#fff7e6;border-left:3px solid #f0a020;padding:6px 8px;max-width:80mm}
.tag{display:inline-block;font-size:7pt;border-radius:3px;padding:0 4px;margin-right:4px;color:#fff}
.tag.built{background:#3a7d44}.tag.new{background:#1f6feb}.tag.prop{background:#b15dc9}
.intro{font-size:11pt;max-width:250mm}.intro h2{font-size:13pt;margin:6px 0 2px}.intro li{margin:3px 0}.legend{font-size:9pt;margin-top:8px}
table.prop{border-collapse:collapse;font-size:9pt;width:100%}table.prop th,table.prop td{border:1px solid #dde2ea;padding:4px 6px;vertical-align:top;text-align:left}
table.prop th{background:#f2f5f9}.small{font-size:9pt;color:#5a6478}'''
out = sys.argv[1]
h = os.path.splitext(out)[0] + '.html'
open(h, 'w').write(f'<!doctype html><html lang="de"><meta charset="utf-8"><style>{CSS}</style><body>{"".join(pages)}</body></html>')
subprocess.run(['node', os.path.join(os.path.dirname(__file__), 'render_storyboard.js'), h, out], check=True)
print(out)
