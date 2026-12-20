import sys
from pptx import Presentation
from docx import Document
from docx.shared import Pt, RGBColor, Cm
from docx.enum.section import WD_ORIENT
from docx.oxml.ns import qn
from docx.oxml import OxmlElement

src, out = sys.argv[1], sys.argv[2]
prs = Presentation(src)
doc = Document()
sec = doc.sections[0]
sec.orientation = WD_ORIENT.LANDSCAPE
sec.page_width, sec.page_height = Cm(29.7), Cm(21.0)
for m in ("left_margin", "right_margin", "top_margin", "bottom_margin"):
    setattr(sec, m, Cm(1.8))
st = doc.styles["Normal"]; st.font.name = "Arial"; st.font.size = Pt(10)
for h in ("Heading 1", "Heading 2"):
    doc.styles[h].font.name = "Arial"; doc.styles[h].font.color.rgb = RGBColor(0x10, 0x1A, 0x33)

def shade(cell, hexcol):
    tcPr = cell._tc.get_or_add_tcPr(); sh = OxmlElement("w:shd")
    sh.set(qn("w:val"), "clear"); sh.set(qn("w:color"), "auto"); sh.set(qn("w:fill"), hexcol); tcPr.append(sh)

doc.add_heading("Texte zur Durchsicht – Gespräch mit Jens (Deck v9)", 1)
p = doc.add_paragraph("Quelle: CHC-KON-Gespraech-Jens-261221-v10.pptx. Je Folie eine Tabelle: links der aktuelle Text, rechts Platz für Ihre neue Fassung. "
                      "Leere rechte Zelle = Text bleibt. Kommentare gern direkt in Word. Sprechernotizen stehen jeweils unter der Tabelle.")
p.runs[0].font.color.rgb = RGBColor(0x4C, 0x56, 0x6B)

def texts(shapes):
    for sh in shapes:
        if sh.shape_type == 6:  # group
            yield from texts(sh.shapes)
        elif sh.has_text_frame:
            t = "\n".join(par.text for par in sh.text_frame.paragraphs).strip()
            if t: yield (sh.top or 0, sh.left or 0, t)

for i, slide in enumerate(prs.slides, 1):
    items = list(texts(slide.shapes))
    # placeholders (title, kicker) first, then reading order top-to-bottom, left-to-right
    ph = [(s.placeholder_format.idx, "\n".join(p.text for p in s.text_frame.paragraphs).strip()) for s in slide.placeholders if s.has_text_frame and not "\n".join(p.text for p in s.text_frame.paragraphs).strip().isdigit()]
    ph_texts = {t for _, t in ph}
    body = sorted([x for x in items if x[2] not in ph_texts and not (x[2].isdigit() and len(x[2]) <= 2)], key=lambda x: (round(x[0] / 300000), x[1]))
    title = ph[0][1] if ph else (body[0][2] if body else "")
    doc.add_heading(f"Folie {i} – {title.splitlines()[0] if title else ''}", 2)
    tbl = doc.add_table(rows=1, cols=3); tbl.style = "Table Grid"
    hdr = tbl.rows[0].cells
    for c, t in zip(hdr, ("#", "Aktueller Text", "Neue Fassung")):
        c.text = t; c.paragraphs[0].runs[0].bold = True; shade(c, "DDE1E8")
    rows = [("Titel" if k == 0 else "Unterzeile", t) for k, (_, t) in enumerate(ph)] + [(str(n), t) for n, (_, _, t) in enumerate(body, 1)]
    for lab, t in rows:
        r = tbl.add_row().cells
        r[0].text = lab; r[1].text = t; r[2].text = ""
    tbl.autofit = False
    for col, w in zip(tbl.columns, (Cm(2.3), Cm(12.2), Cm(11.6))): col.width = w
    for row in tbl.rows:
        row.cells[0].width, row.cells[1].width, row.cells[2].width = Cm(2.3), Cm(12.2), Cm(11.6)
    if slide.has_notes_slide:
        n = slide.notes_slide.notes_text_frame.text.strip()
        if n:
            q = doc.add_paragraph(); r = q.add_run("Sprechernotiz: " + n); r.italic = True; r.font.color.rgb = RGBColor(0x4C, 0x56, 0x6B)
doc.save(out)
print("saved", out)
