"""Picture guides (Bildanleitung) for the extra apps, A4 landscape PDF, German.
Usage: python3 make.py einkauf|zeiten <out.pdf>   (run the app's ProtocolShotsTest first: build/protocol-shots/phone)."""
import base64, os, subprocess, sys, tempfile
R = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
CSS = """@page{size:A4 landscape;margin:12mm}body{font-family:sans-serif;color:#222;margin:0}
.pg{page-break-after:always;height:184mm;overflow:hidden;display:flex;flex-direction:column}.pg:last-child{page-break-after:auto}
h1{font-size:20pt;margin:0 0 2mm}.nr{color:%s;font-weight:bold;font-size:12pt}
.row{display:flex;gap:8mm;flex:1;align-items:flex-start;margin-top:4mm}
figure{margin:0;width:72mm}figure img{height:128mm;width:auto;border:1px solid #ccc;border-radius:3mm}
figcaption{font-size:10pt;margin-top:2mm;line-height:1.35}.cover p{font-size:12pt;max-width:220mm;line-height:1.5}
.foot{font-size:8pt;color:#888}"""
GUIDES = {
 'einkauf': dict(app='Einkauf & Lager', module='einkauf', colour='#D9A21B', tf='TF 130, 137–139, 166', intro=[
   'So sehen die Seiten der App „Einkauf & Lager“ aus, wenn alles stimmt. Die Bilder sind aus dem Telefon-Layout; auf dem Tablet steht die Liste links und die Seite rechts.',
   'Alle Daten sind TEST-Daten. Lieferanten, Artikel, Bestellungen und Bestand liegen in Kontor; ohne Kontor zeigt die App nur einen ruhigen Hinweis (TF 139).'],
  pages=[
   ('TF 130, 137', 'Lieferanten', [('EK_01_lieferanten', 'Lieferanten mit Ort, Ihrer Kundennummer beim Lieferanten, Lieferzeit und Mindestbestellwert. „Kunden auch als Lieferant führen“ macht aus einem Kunden zusätzlich einen Lieferanten.'),
     ('EK_02_lieferant', 'Ein Lieferant: Name ist Pflicht, alles andere freiwillig, auch die IBAN. Sie wird in Vierergruppen gezeigt.')]),
   ('TF 130', 'Artikel und Bezugsquellen', [('EK_03_artikel', 'Artikel mit Einkaufspreis und Lieferant; bei Artikeln, die Sie auch verkaufen, die Spanne in Euro und Prozent.'),
     ('EK_04_bezugsquellen', 'Ein Artikel kann mehrere Bezugsquellen haben; eine ist „bevorzugt“ und wird bei neuen Bestellungen vorgeschlagen.')]),
   ('TF 138', 'Bestellungen', [('EK_05_bestellungen', 'Offene Bestellungen mit Nummer, Lieferant, Datum, erwartetem Liefertermin und Summe; „teilweise geliefert“, wenn noch etwas fehlt.'),
     ('EK_06_neue_bestellung', 'Neue Bestellung: zuerst den Lieferanten wählen, dann stehen seine Preise schon drin. Die Nummer wird oben angezeigt.')]),
   ('TF 130', 'Rechnungen der Lieferanten', [('EK_07_rechnungen', '„Zu prüfen“ und „Erledigt“. Rechnungen von anderen Absendern bleiben bei den Belegen.'),
     ('EK_08_rechnung_aufteilen', 'Jede Position wird als Ware/Material oder Betriebsausgabe eingeordnet; die App schlägt vor, ein Tippen ändert es.')]),
   ('TF 166', 'Vorschlag: passende Bestellung', [('EK_11_bestellvorschlag', 'Passt eine Rechnung zu einer Bestellung, steht oben der Vorschlag mit den Abweichungen (Menge, Preis). „Übernehmen“ ordnet sie zu – nichts geschieht von selbst.')]),
   ('TF 130', 'Lager', [('EK_09_lager', 'Bestand je Artikel mit Mindestbestand. Liegt etwas darunter, steht oben „Nachbestellen“.'),
     ('EK_10_bestand', 'Ein Artikel: Bestand, Mindestbestand, „Bestand korrigieren“ (mit Grund) und alle Bewegungen aus Wareneingängen und Lieferungen.')]),
  ]),
 'zeiten': dict(app='Zeiten & Projekte', module='zeiten', colour='#B497F2', tf='TF 127, 133, 150', intro=[
   'So sehen die Seiten der App „Zeiten & Projekte“ aus, wenn alles stimmt. Die Bilder sind aus dem Telefon-Layout.',
   'Alle Daten sind TEST-Daten. Projekte und Stunden liegen in Kontor; ohne Kontor zeigt die App einen ruhigen Hinweis.'],
  pages=[
   ('TF 127', 'Start und Projekt', [('ZP_01_start', 'Oben die Stunden dieser Woche und was noch nicht abgerechnet ist; darunter die laufenden Projekte mit erfassten und angebotenen Stunden.'),
     ('ZP_02_projekt', 'Ein Projekt: Vergleich mit dem Angebot, „Rechnung erstellen“ (Kontor legt einen Entwurf an), „Zeit erfassen“ und alle Einträge nach Tagen.')]),
   ('TF 133, 150', 'Ohne Kontor', [('ZP_03_ohne_kontor', 'Ist Kontor nicht installiert, erklärt die App ruhig, warum sie Kontor braucht, mit dem Knopf „Kontor installieren“.')]),
  ]),
}
def img(module, name):
    p = os.path.join(R, module, 'build', 'protocol-shots', 'phone', name + '.png')
    return 'data:image/png;base64,' + base64.b64encode(open(p, 'rb').read()).decode()
def build(key, out):
    g = GUIDES[key]; name = os.path.splitext(os.path.basename(out))[0]
    h = ['<!DOCTYPE html><html lang="de"><head><meta charset="utf-8"><style>' + CSS % g['colour'] + '</style></head><body>',
         f'<div class="pg cover"><div class="nr">Kontor · {g["app"]} 0.1.0</div><h1>Bildanleitung zu den Testfällen {g["tf"]}</h1>']
    h += [f'<p>{t}</p>' for t in g['intro']] + [f'<p class="foot">{name}</p></div>']
    for tf, title, figs in g['pages']:
        h.append(f'<div class="pg"><div class="nr">{tf}</div><h1>{title}</h1><div class="row">')
        h += [f'<figure><img src="{img(g["module"], f)}"><figcaption>{c}</figcaption></figure>' for f, c in figs]
        h.append('</div></div>')
    h.append('</body></html>')
    html = os.path.join(tempfile.mkdtemp(), 'g.html'); open(html, 'w').write(''.join(h))
    subprocess.run(['node', '-e', f"(async()=>{{const {{chromium}}=require('playwright');const b=await chromium.launch();const p=await b.newPage();await p.goto('file://{html}');await p.pdf({{path:'{out}',format:'A4',landscape:true,printBackground:true}});await b.close()}})()"], check=True)
if __name__ == '__main__': build(sys.argv[1], sys.argv[2])
