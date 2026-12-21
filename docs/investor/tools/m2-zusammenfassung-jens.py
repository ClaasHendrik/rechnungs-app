import sys, os
from PIL import Image, ImageDraw, ImageFont
from docx import Document
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.oxml import OxmlElement

OUT = sys.argv[1]
ICONS = "/tmp/claude-0/s/862880627162/scratchpad/m1/icons"
G = "/tmp/claude-0/s/862880627162/scratchpad/m2"
F = "/usr/share/fonts/truetype/liberation/LiberationSans-%s.ttf"
def font(sz, b=False): return ImageFont.truetype(F % ("Bold" if b else "Regular"), sz)
MID, CORAL, CORALD, DUSK, FROST, SNOW, LINE = "#101A33", "#E85A4A", "#C2412F", "#4C566B", "#A9B2C3", "#F5F6F8", "#DDE1E8"

# --- graphic 1: app family
apps = [("kontor", "Kontor", "Haupt-App"), ("belege", "Belege &", "Ausgaben"), ("scanner", "Scanner", ""), ("zeiten", "Zeiten &", "Projekte"), ("einkauf", "Einkauf &", "Lager"), ("termine", "Termine", "")]
W, H = 2400, 520; im = Image.new("RGB", (W, H), "white"); d = ImageDraw.Draw(im)
for i, (k, a, b) in enumerate(apps):
    x = 60 + i * 390; ic = Image.open(f"{ICONS}/{k}.png").convert("RGBA").resize((300, 300))
    im.paste(ic, (x, 20), ic)
    d.text((x + 150, 350), a, font=font(44, True), fill=MID, anchor="ma")
    if b: d.text((x + 150, 410), b, font=font(40), fill=DUSK, anchor="ma")
im.save(f"{G}/apps.png")

# --- graphic 2: market funnel
W, H = 2400, 760; im = Image.new("RGB", (W, H), "white"); d = ImageDraw.Draw(im)
rows = [("rund 1 Mio.", "Handwerksbetriebe (ZDH, 2025)", 1.0, DUSK), ("rund 830.000", "davon unter 10 Beschäftigte – unsere Zielgruppe", 0.8, CORAL), ("0,1 % = rund 830", "zahlende Betriebe im vorsichtigen Fall", 0.62, MID)]
for i, (big, t, f, c) in enumerate(rows):
    y = 30 + i * 240; w = int(1100 * f)
    d.rounded_rectangle((20, y, 20 + w, y + 200), radius=28, fill=c)
    d.text((60, y + 100), big, font=font(70, True), fill="white", anchor="lm")
    d.text((1160, y + 100), t, font=font(44), fill=MID, anchor="lm")
im.save(f"{G}/markt.png")

# --- graphic 3: timeline
W, H = 2400, 560; im = Image.new("RGB", (W, H), "white"); d = ImageDraw.Draw(im)
gates = [("01.01.", "Pilotbetrieb", "live"), ("29.01.", "Funktions-", "stopp"), ("01.02.", "Geschlossener", "Test (12+)"), ("22.02.", "Freigabe", "Google"), ("26.03.", "Go / No-Go", ""), ("31.03.", "Marktstart", "Google Play")]
d.line((80, 250, 2320, 250), fill=MID, width=8)
for i, (dt, a, b) in enumerate(gates):
    x = 140 + i * 424; c = CORAL if i in (2, 5) else MID
    d.ellipse((x - 34, 216, x + 34, 284), fill=c, outline="white", width=6)
    d.text((x, 170), dt, font=font(52, True), fill=CORALD if i in (2, 5) else MID, anchor="ms")
    d.text((x, 340), a, font=font(42, True), fill=MID, anchor="ma")
    if b: d.text((x, 396), b, font=font(40), fill=DUSK, anchor="ma")
d.text((80, 520), "Koralle = kritische Kette: Geschlossener Test und Marktstart. Puffer bis Ende Q2 2027.", font=font(38), fill=DUSK, anchor="ls")
im.save(f"{G}/zeitplan.png")

# --- document
doc = Document()
sec = doc.sections[0]
for m in ("left_margin", "right_margin"): setattr(sec, m, Cm(2.2))
sec.top_margin, sec.bottom_margin = Cm(1.8), Cm(1.8)
st = doc.styles["Normal"]; st.font.name = "Arial"; st.font.size = Pt(10.5); st.element.rPr.rFonts.set(qn("w:eastAsia"), "Arial")
st.paragraph_format.space_after = Pt(4)
for h, sz in (("Title", 24), ("Heading 1", 15), ("Heading 2", 12)):
    s = doc.styles[h]; s.font.name = "Arial"; s.font.size = Pt(sz); s.font.color.rgb = RGBColor(0x10, 0x1A, 0x33); s.font.bold = True
    rf = s.element.rPr.rFonts
    for a in ("w:asciiTheme", "w:hAnsiTheme", "w:eastAsiaTheme", "w:cstheme"):
        if rf.get(qn(a)) is not None: del rf.attrib[qn(a)]
    rf.set(qn("w:ascii"), "Arial"); rf.set(qn("w:hAnsi"), "Arial")
fp = sec.footer.paragraphs[0]; fp.text = "Kontor · Zusammenfassung für Jens · Entwurf v1 · 20.12.2026 · vertraulich"; fp.runs[0].font.size = Pt(8); fp.runs[0].font.color.rgb = RGBColor(0x4C, 0x56, 0x6B)

def shade(cell, hexcol):
    tcPr = cell._tc.get_or_add_tcPr(); sh = OxmlElement("w:shd"); sh.set(qn("w:val"), "clear"); sh.set(qn("w:color"), "auto"); sh.set(qn("w:fill"), hexcol); tcPr.append(sh)
def para(t, bold_lead=None, size=None, color=None):
    p = doc.add_paragraph()
    if bold_lead: r = p.add_run(bold_lead); r.bold = True
    r = p.add_run(t)
    if size: r.font.size = Pt(size)
    if color: r.font.color.rgb = RGBColor.from_string(color)
    return p
def bullets(items):
    for it in items:
        p = doc.add_paragraph(style="List Bullet")
        if isinstance(it, tuple): r = p.add_run(it[0]); r.bold = True; p.add_run(it[1])
        else: p.add_run(it)
        p.paragraph_format.space_after = Pt(2)
def box(lines, fill="101A33", fg="FFFFFF"):
    t = doc.add_table(rows=1, cols=1); c = t.rows[0].cells[0]; shade(c, fill); c.text = ""
    for i, (lead, txt) in enumerate(lines):
        p = c.paragraphs[0] if i == 0 else c.add_paragraph()
        if lead: r = p.add_run(lead); r.bold = True; r.font.color.rgb = RGBColor.from_string("F2826F" if fill == "101A33" else "C2412F")
        r = p.add_run(txt); r.font.color.rgb = RGBColor.from_string(fg)
    doc.add_paragraph()
def table(head, rows, widths, headfill="DDE1E8"):
    t = doc.add_table(rows=1, cols=len(head)); t.style = "Table Grid"; t.autofit = False
    for c, h in zip(t.rows[0].cells, head): c.text = h; c.paragraphs[0].runs[0].bold = True; shade(c, headfill)
    for r in rows:
        cells = t.add_row().cells
        for c, v in zip(cells, r): c.text = v
    for col, w in zip(t.columns, widths): col.width = Cm(w)
    for row in t.rows:
        for c, w in zip(row.cells, widths): c.width = Cm(w)
    doc.add_paragraph()

doc.add_paragraph("Kontor – das Büro für die Kleinsten", style="Title")
para("Zusammenfassung für unser Gespräch am 21.12.2026 · Stand 20.12.2026 · erster Entwurf", color="4C566B")

doc.add_heading("Kurz gesagt", 1)
box([("Was: ", "Eine Rechnungs- und Büro-App für Betriebe bis 10 Personen, die heute noch mit Papier, Word oder Excel arbeiten – auf Smartphone und Tablet, komplett offline, ohne Konto."),
     ("Stand: ", "Haupt-App Kontor im Test beim Pilotbetrieb, dazu fünf Zusatz-Apps. Marktstart bei Google Play geplant für den 31.03.2027."),
     ("Warum jetzt: ", "Ab 2025 muss jeder Betrieb E-Rechnungen empfangen, ab 2028 fast jeder im B2B auch ausstellen. Papier und Word reichen dann nicht mehr."),
     ("Wo Du ins Spiel kommst: ", "Kanzleien bekommen die Daten unserer Nutzer. Wenn die Kanzlei zufrieden ist, sinkt die Hürde für den Betrieb – Tester, Ausgabe prüfen, Netzwerk, White Label.")])

doc.add_heading("Was Kontor ist", 1)
para("Eine Haupt-App und fünf Zusatz-Apps. Jeder Betrieb installiert nur, was er braucht. Alle Daten liegen in einer Datenbank auf dem Gerät des Betriebs – nichts geht an uns oder in eine fremde Cloud.")
doc.add_picture(f"{G}/apps.png", width=Cm(16.5))
bullets([("Kontor (Haupt-App): ", "Kundschaft, Preise, Angebote, Aufträge, Rechnungen, E-Rechnung, Zahlungen, Export an die Steuerberatung, Datensicherung."),
         ("Zusatz-Apps: ", "Belege & Ausgaben, Scanner (Foto → Text-Vorschläge), Zeiten & Projekte, Einkauf & Lager, Termine – alle im Test."),
         ("Das Büro passt in die Hosentasche: ", "gemacht für das Smartphone, das der Betrieb immer dabei hat; mit Tastatur wird das Tablet zum Arbeitsplatz.")])

doc.add_heading("Stand heute (20.12.2026)", 1)
table(["Seit 02.12.", "Heute", "Was das heißt"],
      [["1 App", "6 Apps", "Kontor plus fünf Zusatz-Apps auf einer gemeinsamen Datenbank im Gerät"],
       ["123 Tests", "585 Tests", "automatische Tests für Kontor, alle grün vor jeder Auslieferung – plus eigene Tests je Zusatz-App"],
       ["Version 0.9.1", "Version 0.9.49", "54 einzeln geprüfte Versionsstände (Build 711 → 765)"]], [3.2, 3.2, 10.1])
bullets([("Preis: ", "rund 8 € im Monat für die Haupt-App, runde Preise ohne ,99 – endgültige Zahl offen. Kostenlos starten mit 3 Kunden und je 3 Rechnungen, ohne Zeitlimit."),
         ("Daten: ", "Kontor hat keine Internet-Berechtigung (bei jedem Build geprüft), kein Konto, kein Hersteller-Server. Nur Komponenten mit freien Lizenzen."),
         ("E-Rechnung: ", "ZUGFeRD und XRechnung senden und empfangen, geprüft mit dem Mustang-Validator (EN 16931, KoSIT-Regeln)."),
         ("DATEV-Format: ", "Export auf dem Gerät vorhanden – bis zum ersten Testimport in einer Kanzlei bewusst als Vorschau bezeichnet.")])

doc.add_heading("Was Betriebe davon haben: fünf Versprechen und ein fairer Preis", 1)
table(["Versprechen", "Konkret"],
      [["1 · Die Daten bleiben im Betrieb", "kein Konto, keine fremden Server; Sicherung täglich automatisch, Ziel nach Wahl"],
       ["2 · Einfach vom ersten Tag an", "erst mit Übungsdaten üben, dann loslegen; aus dem Angebot wird mit einem Tippen die Rechnung"],
       ["3 · Regeln und Formate erledigt", "Pflichtangaben, Steuerfälle, E-Rechnung, Export – geprüft vor dem Ausstellen"],
       ["4 · Alte Rechnungen kommen mit", "Nummern fortführen, alte Rechnungen mit Foto erfassen, Import aus Excel/CSV"],
       ["5 · Passt zum Beruf", "acht kostenlose Branchenpakete, z. B. Brennholz, Handwerk, Reinigung"],
       ["+ Fairer Preis", "rund 8 € im Monat, kostenlos starten; Lesen, PDF, Export und Sicherung bleiben immer möglich"]], [6.0, 10.5])

doc.add_heading("Was Kanzleien davon haben", 1)
para("Jeden Monat, jedes Quartal oder jedes Jahr dieselbe saubere Übergabe – eine Datei statt Schuhkarton.")
bullets([("Ein Paket: ", "Rechnungen und Stornos (CSV + PDF/E-Rechnung), Zahlungseingänge auch in Teilen, Summen nach Steuersatz, empfangene E-Rechnungen im Original, Belege mit Foto, Buchungsdaten im DATEV-Format (Vorschau)."),
         ("Weniger Nachfragen: ", "Vollständigkeit wird vor dem Versand geprüft (Entwürfe, Nummernlücken, offene Posten); lückenlose Nummern, Storno statt Löschen."),
         ("Weniger Abtippen: ", "Import statt Abschreiben; fehlende Belege reicht der Mandant per Foto aus der App nach.")])

doc.add_heading("Der Markt – vorsichtig gerechnet", 1)
para("Unsere erste Zielgruppe sind Handwerk und Bau. Wir rechnen bewusst nur mit den Betrieben unter 10 Beschäftigten.")
doc.add_picture(f"{G}/markt.png", width=Cm(16.5))
table(["Anteil an rund 830.000", "Zahlende Betriebe", "Brutto / Monat", "Netto / Monat*"],
      [["0,1 %", "rund 830", "6.600 €", "≈ 4.700 €"], ["1 % (bester Fall im 1. Jahr)", "rund 8.300", "66.000 €", "≈ 47.000 €"], ["2 %", "rund 16.600", "133.000 €", "≈ 95.000 €"]], [5.5, 3.6, 3.6, 3.8])
para("* nach Mehrwertsteuer und 15 % Google-Gebühr für Abos, vor allen Kosten. Rechenbeispiel, keine Prognose. Zahlende Betriebe sind weniger als Nutzer, weil es eine kostenlose Version gibt.", size=9, color="4C566B")
para("Ab etwa 0,1 % stehen Entscheidungen an: Firma gründen, Support-Abläufe, eigene Steuerberatung. Ab etwa 1 %: Support-Team, eine lokale KI als Hilfe für den Support, erste Mitarbeitende, Finanzierung.")

doc.add_heading("White Label: drei Wege, über die wir sprechen können", 1)
table(["Weg", "Idee", "Aufwand für uns"],
      [["A · Empfehlen", "Die Kanzlei empfiehlt Kontor; Musterexport zum Testen, Mandanten-Flyer", "kaum"],
       ["B · Gemeinsame Edition", "„Kontor – empfohlen von Kanzlei X“: Name/Logo in App und Export, Kontenwünsche voreingestellt", "mittel"],
       ["C · Eigene Marke", "App unter dem Namen der Kanzlei, eigener Store-Eintrag", "hoch, technisch zu klären"]], [4.0, 9.5, 3.0])
para("Noch offen und gern gemeinsam: Wer zahlt (Kanzlei, Mandant, beide)? Was ist enthalten? Exklusiv oder offen? Fair für den Betrieb?")

doc.add_heading("Wobei Du helfen könntest", 1)
bullets([("Tester: ", "Steuerberaterinnen und Steuerberater (prüfen, was aus der App kommt) und Betriebe aus der Mandantschaft, vor allem Handwerk. Google verlangt für den Marktstart einen geschlossenen Test mit mindestens 12 Testern über 14 Tage ab 01.02.2027 – Ziel: 20 und mehr."),
         ("Ausgabe prüfen: ", "das Paket und den DATEV-Testimport aus Kanzleisicht – damit „Vorschau“ zu „geprüft“ wird."),
         ("Netzwerk: ", "Kolleginnen, Kollegen und weitere Gruppen, die profitieren würden."),
         ("White Label und Preismodell: ", "gemeinsam durchdenken.")])

doc.add_heading("Der Weg bis zum Marktstart", 1)
doc.add_picture(f"{G}/zeitplan.png", width=Cm(16.5))

doc.add_heading("Ehrlich offen", 1)
bullets(["Produktname „Kontor“ ist ein Arbeitstitel – Markenprüfung steht aus.",
         "Firmenform und Gewerbeanmeldung sind noch nicht abgeschlossen.",
         "Endgültiger Preis und Preise der Zusatz-Apps stehen noch nicht fest.",
         "Marktzahlen: eingetragene Betriebe laut ZDH; die Zahl der wirtschaftlich aktiven Betriebe (Destatis) ist kleiner und wird noch geprüft. Der Anteil des Bauhandwerks in Zahlen folgt.",
         "iPhone/iPad: geplant, noch nicht in Entwicklung."])
doc.save(OUT); print("saved", OUT)
