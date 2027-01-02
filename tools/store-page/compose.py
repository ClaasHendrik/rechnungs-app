"""Puts one short German line above each raw screen and draws the two feature graphics (see make.sh)."""
import os, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter

raw, out = sys.argv[1], sys.argv[2]
NAVY, CORAL, WHITE, PAPER = (16, 26, 51), (232, 90, 74), (255, 255, 255), (244, 245, 247)
FONTS = os.path.join(os.path.dirname(__file__), "../../ui-kit/src/main/res/font")
font = lambda w, s: ImageFont.truetype(f"{FONTS}/dm_sans_{w}.ttf", s)

LINES = {  # order: what a craftsman asks first
    "01": "Rechnung schreiben – mit wenigen Fingertipps",
    "02": "Sauber als PDF oder E-Rechnung",
    "03": "Wer hat noch nicht bezahlt?",
    "04": "Aus dem Angebot wird die Rechnung",
    "05": "Kunden und Preise immer dabei",
    "06": "Wissen, was noch zu liefern ist",
    "07": "Alles beisammen für die Steuerberatung",
    "08": "Ihre Daten bleiben bei Ihnen",
}
SIZES = {"phone": (1080, 1920), "tablet7": (1920, 1080), "tablet10": (2560, 1440)}


def wrap(d, text, f, width):
    lines = [""]
    for word in text.split():
        test = (lines[-1] + " " + word).strip()
        if d.textlength(test, font=f) <= width or not lines[-1]:
            lines[-1] = test
        else:
            lines.append(word)
    return lines


for size, (w, h) in SIZES.items():
    os.makedirs(f"{out}/{size}", exist_ok=True)
    for nr, text in LINES.items():
        shot = Image.open(f"{raw}/store__{size}__{nr}.png").convert("RGB")
        band = h - shot.height
        page = Image.new("RGB", (w, h), NAVY)
        page.paste(shot, ((w - shot.width) // 2, h - shot.height))
        d = ImageDraw.Draw(page)
        px = int(band * (0.23 if size == "phone" else 0.30))
        f = font("bold", px)
        lines = wrap(d, text, f, w * 0.9)
        lh = int(px * 1.2)
        y = (band - lh * len(lines)) // 2
        for line in lines:
            d.text((w / 2, y + lh / 2), line, font=f, fill=WHITE, anchor="mm")
            y += lh
        page.save(f"{out}/{size}/{nr}.png")


def brackets(d, x0, y0, x1, y1, color, n=44, t=8):
    d.rectangle([x0, y0, x0 + n, y0 + t], fill=color); d.rectangle([x0, y0, x0 + t, y0 + n], fill=color)
    d.rectangle([x1 - n, y1 - t, x1, y1], fill=color); d.rectangle([x1 - t, y1 - n, x1, y1], fill=color)


def card(page, img, box_w, angle, xy):
    img = img.resize((box_w, int(img.height * box_w / img.width)), Image.LANCZOS).convert("RGBA").rotate(angle, expand=True, resample=Image.BICUBIC)
    shadow = Image.new("RGBA", page.size, (0, 0, 0, 0))
    shadow.paste((0, 0, 0, 90), (xy[0] + 6, xy[1] + 12), img.split()[3])
    page.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(14)))
    layer = Image.new("RGBA", page.size, (0, 0, 0, 0))
    layer.paste(img, xy, img)
    page.alpha_composite(layer)


def feature(name, bg, ink, muted, draw_right):
    page = Image.new("RGBA", (1024, 500), bg + (255,))
    draw_right(page)
    d = ImageDraw.Draw(page)
    brackets(d, 48, 104, 560, 396, CORAL)
    d.text((80, 190), "Kontor", font=font("bold", 104), fill=ink, anchor="lm")
    d.text((82, 286), "Angebote, Rechnungen, Zahlungen", font=font("medium", 30), fill=ink, anchor="lm")
    d.text((82, 332), "Für kleine Betriebe. Ohne Konto.", font=font("regular", 28), fill=muted, anchor="lm")
    page.convert("RGB").save(f"{out}/{name}.png")


# The invoice page alone (the raw shot has a paper-coloured margin around it).
inv = Image.open(f"{raw}/store__phone__02.png").convert("RGB")
px = inv.load()
cols = [x for x in range(inv.width) if px[x, inv.height // 2] == WHITE]
rows = [y for y in range(inv.height) if px[cols[0] + 2, y] == WHITE]
inv = inv.crop((cols[0], rows[0], cols[-1] + 1, rows[-1] + 1))
feature("feature_A", NAVY, WHITE, (169, 178, 195), lambda p: card(p, inv, 340, -5, (610, 40)))
due = Image.open(f"{raw}/store__phone__03.png").convert("RGB")
feature("feature_B", PAPER, NAVY, (76, 86, 107), lambda p: card(p, due.crop((0, 0, due.width, min(due.height, 1300))), 360, 0, (610, 60)))
