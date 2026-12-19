#!/usr/bin/env python3
"""
Scanner spike (S, 18.12.2026): generates TEST receipts and invoices as images in several capture conditions,
plus a ground-truth file, for measuring OCR quality (run_ocr.py) and the PDF-text parser's hit rates on OCR text.

Only invented TEST data. Fonts: the app's own DM Mono / DM Sans (OFL) from app/src/main/res/font.
Handwriting fonts (Caveat, Kalam; OFL) are fetched by get_fonts.sh into build/scanner-spike/fonts – test-only.
Usage: python3 tools/scanner-spike/make_docs.py <out-dir>
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parents[2]
FONTS = ROOT / "app/src/main/res/font"
MONO = str(FONTS / "dm_mono_regular.ttf")
SANS = str(FONTS / "dm_sans_regular.ttf")
SANS_B = str(FONTS / "dm_sans_bold.ttf")

DOCS = {
    # Thermal receipt, two VAT rates (the case the split editor exists for).
    "R1_baumarkt": dict(kind="receipt", supplier="TEST Baumarkt Sommer", date="03.12.2026", number="4711-22",
        lines=[("Akkuschrauber", "40,00"), ("Blumenerde 2x", "10,70")],
        rates=[(19, "33,61", "6,39", "40,00"), (7, "10,00", "0,70", "10,70")], gross="50,70"),
    # Fuel receipt, one rate.
    "R2_tankstelle": dict(kind="receipt", supplier="TEST Tankstelle Nord", date="05.12.2026", number="99812",
        lines=[("Diesel 34,20 l", "61,20")], rates=[(19, "51,43", "9,77", "61,20")], gross="61,20"),
    # A4 supplier invoice, one rate, thousands separator.
    "I1_holzhandel": dict(kind="invoice", supplier="TEST Holzhandel Beispiel", date="01.11.2026", number="RE-2026-0815",
        lines=[("Buchenholz, 25 cm, 5 RM", "1.050,42")], rates=[(19, "1.050,42", "199,58", "1.250,00")], gross="1.250,00"),
    # A4 supplier invoice, two rates.
    "I2_gartenmarkt": dict(kind="invoice", supplier="TEST Gartenmarkt Weber", date="28.11.2026", number="GW-26-1193",
        lines=[("Kettensägenöl 5 l", "35,70"), ("Pflanzerde 10 Sack", "53,50")],
        rates=[(19, "30,00", "5,70", "35,70"), (7, "50,00", "3,50", "53,50")], gross="89,20"),
}


def receipt(d):
    f = ImageFont.truetype(MONO, 30); fb = ImageFont.truetype(MONO, 34)
    w, lh = 900, 44
    rows = [(d["supplier"], fb, "c"), ("Hauptstr. 1, 68519 TEST-Stadt", f, "c"), ("", f, "l"),
            (f"Bon-Nr. {d['number']}", f, "l"), (f"Datum: {d['date']} 14:05", f, "l"), ("-" * 34, f, "l")]
    rows += [(f"{t:<24}{p:>10}", f, "l") for t, p in d["lines"]]
    rows += [("-" * 34, f, "l"), (f"{'SUMME EUR':<24}{d['gross']:>10}", fb, "l"), ("", f, "l")]
    for r, n, v, g in d["rates"]:
        rows.append((f"MwSt {r:>2}% Netto {n:>7} Steuer {v:>5} Brutto {g:>7}", ImageFont.truetype(MONO, 22), "l"))
    rows += [("", f, "l"), ("Vielen Dank für Ihren Einkauf", f, "c")]
    img = Image.new("L", (w, 80 + lh * len(rows) + 60), 255)
    dr = ImageDraw.Draw(img)
    y = 60
    for text, font, align in rows:
        tw = dr.textlength(text, font=font)
        x = (w - tw) / 2 if align == "c" else 40
        dr.text((x, y), text, font=font, fill=20); y += lh
    return img


def invoice(d):
    # A4 at 200 dpi (1654 x 2339), like a decent phone photo after cropping.
    W, H = 1654, 2339
    img = Image.new("L", (W, H), 255); dr = ImageDraw.Draw(img)
    f = ImageFont.truetype(SANS, 34); fb = ImageFont.truetype(SANS_B, 44); fs = ImageFont.truetype(SANS, 26)
    dr.text((140, 140), d["supplier"], font=fb, fill=15)
    dr.text((140, 200), "Waldweg 7 · 64646 TEST-Heppenheim · Tel. 06252 000000", font=fs, fill=60)
    dr.text((140, 380), "TEST Kunde Brennholz", font=f, fill=20)
    dr.text((140, 425), "Musterstraße 12", font=f, fill=20)
    dr.text((140, 470), "68519 TEST-Viernheim", font=f, fill=20)
    dr.text((140, 640), "Rechnung", font=fb, fill=15)
    dr.text((1000, 640), f"Rechnungsnummer: {d['number']}", font=f, fill=20)
    dr.text((1000, 690), f"Rechnungsdatum: {d['date']}", font=f, fill=20)
    y = 860
    dr.text((140, y), "Pos.  Bezeichnung", font=f, fill=20); dr.text((1300, y), "Betrag €", font=f, fill=20)
    dr.line((140, y + 50, 1514, y + 50), fill=80, width=2); y += 80
    for i, (t, p) in enumerate(d["lines"], 1):
        dr.text((140, y), f"{i}     {t}", font=f, fill=20)
        tw = dr.textlength(p, font=f); dr.text((1430 - tw, y), p, font=f, fill=20); y += 60
    dr.line((140, y, 1514, y), fill=80, width=2); y += 40
    for r, n, v, g in d["rates"]:
        for label, val in ((f"Nettobetrag {r} %", n), (f"zzgl. {r} % USt", v)):
            dr.text((900, y), label, font=f, fill=20)
            tw = dr.textlength(val, font=f); dr.text((1430 - tw, y), val, font=f, fill=20); y += 52
    y += 10
    dr.text((900, y), "Gesamtbetrag", font=fb, fill=15)
    tw = dr.textlength(d["gross"] + " €", font=fb); dr.text((1500 - tw, y), d["gross"] + " €", font=fb, fill=15)
    dr.text((140, 2150), "Zahlbar innerhalb von 14 Tagen ohne Abzug. IBAN DE00 TEST 0000 0000 00", font=fs, fill=60)
    return img


def condition(img, cond, rnd):
    if cond == "clean":
        return img
    if cond == "rot3":
        return img.rotate(3.0, expand=True, fillcolor=255, resample=Image.BICUBIC)
    if cond == "blur":
        return img.filter(ImageFilter.GaussianBlur(1.8))
    if cond == "dim":
        # Low light: compressed contrast, a brightness gradient and sensor noise.
        w, h = img.size
        grad = Image.linear_gradient("L").resize((w, h)).point(lambda v: 70 + v * 0.35)
        dark = Image.eval(img, lambda v: 40 + v * 0.55)
        out = Image.blend(dark, grad, 0.35)
        px = out.load()
        for _ in range(w * h // 12):
            x, y = rnd.randrange(w), rnd.randrange(h)
            px[x, y] = max(0, min(255, px[x, y] + rnd.randint(-45, 45)))
        return out
    if cond == "photo":
        # Hand-held phone photo: paper on a grey table, slight perspective, shadow, softness, lower resolution.
        w, h = img.size
        pad = int(max(w, h) * 0.12)
        canvas = Image.new("L", (w + 2 * pad, h + 2 * pad), 120)
        canvas.paste(img, (pad, pad))
        cw, ch = canvas.size
        dx, dy = cw * 0.04, ch * 0.03
        quad = (dx, dy, 0, ch, cw, ch - dy * 0.5, cw - dx * 0.6, 0)  # source quad for QUAD transform
        out = canvas.transform(canvas.size, Image.QUAD, quad, resample=Image.BICUBIC, fillcolor=110)
        shadow = Image.linear_gradient("L").rotate(90).resize(out.size).point(lambda v: 255 - v * 0.25)
        out = Image.composite(out, Image.eval(out, lambda v: v * 0.8), shadow)
        out = out.filter(ImageFilter.GaussianBlur(1.0))
        return out.resize((int(cw * 0.7), int(ch * 0.7)), Image.LANCZOS)
    raise ValueError(cond)


CONDITIONS = ["clean", "rot3", "blur", "dim", "photo"]

# --- List pages (M #12): customer list and price list, one row = one record. ---
CUSTOMERS = [("TEST Maria Beispiel", "Musterstraße 12", "68519 TEST-Viernheim"),
             ("TEST Josef Hoffmann", "Am Wald 3", "64646 TEST-Heppenheim"),
             ("TEST Gärtnerei Lindner", "Bahnhofstraße 45a", "69469 TEST-Weinheim"),
             ("TEST Anna Özdemir", "Kirchgasse 7", "68623 TEST-Lampertheim"),
             ("TEST Bäckerei Krüger", "Lorscher Straße 118", "64653 TEST-Lorsch"),
             ("TEST Peter Schäfer", "Rosenweg 2", "68526 TEST-Ladenburg")]
PRICES = [("Buche, 25 cm, ofenfertig", "RM", "115,00"), ("Buche, 33 cm, ofenfertig", "RM", "109,00"),
          ("Eiche, 25 cm", "RM", "119,50"), ("Mischholz, 33 cm", "RM", "95,00"),
          ("Anzündholz, Sack 10 kg", "Sack", "8,90"), ("Lieferung bis 15 km", "pauschal", "35,00"),
          ("Holzbriketts, Palette", "Palette", "389,00")]


def table_page(title, header, rows, widths):
    W, H = 1654, 2339
    img = Image.new("L", (W, H), 255); dr = ImageDraw.Draw(img)
    f = ImageFont.truetype(SANS, 32); fb = ImageFont.truetype(SANS_B, 40)
    dr.text((140, 140), title, font=fb, fill=15)
    y = 280; xs = [140]
    for w in widths[:-1]: xs.append(xs[-1] + w)
    for x, h in zip(xs, header): dr.text((x, y), h, font=ImageFont.truetype(SANS_B, 32), fill=15)
    dr.line((140, y + 48, 1514, y + 48), fill=80, width=2); y += 70
    for r in rows:
        for x, v in zip(xs, r): dr.text((x, y), v, font=f, fill=20)
        y += 62
    return img


# --- Handwriting (M #14): short notes in handwriting-style fonts (OFL, test-only, downloaded into build/). ---
HAND = {"H1_notiz_caveat": ("Caveat.ttf", ["TEST Holz Müller", "03.12.2026", "2 RM Buche 230,00", "bar bezahlt"]),
        "H2_quittung_kalam": ("Kalam-Regular.ttf", ["Quittung Nr. 17", "TEST Josef Hoffmann", "05.12.2026", "Betrag 61,20 EUR"])}


def hand_page(font_file, lines):
    f = ImageFont.truetype(str(HAND_FONTS / font_file), 64)
    img = Image.new("L", (1200, 140 + 110 * len(lines)), 250); dr = ImageDraw.Draw(img)
    rnd = random.Random(font_file)
    for i, t in enumerate(lines):
        dr.text((80 + rnd.randint(-15, 15), 70 + i * 110 + rnd.randint(-8, 8)), t, font=f, fill=35)
    return img.rotate(rnd.uniform(-2, 2), fillcolor=250, resample=Image.BICUBIC)


HAND_FONTS = ROOT / "build/scanner-spike/fonts"


def main(out):
    out = Path(out); out.mkdir(parents=True, exist_ok=True)
    rnd = random.Random(748)
    truth = {}
    for key, d in DOCS.items():
        base = receipt(d) if d["kind"] == "receipt" else invoice(d)
        for c in CONDITIONS:
            condition(base, c, rnd).convert("L").save(out / f"{key}__{c}.png")
        truth[key] = {k: d[k] for k in ("kind", "supplier", "date", "number", "gross")} | {
            "rates": [{"rate": r, "net": n, "vat": v, "gross": g} for r, n, v, g in d["rates"]]}
    lists = {"L1_kundenliste": ("Kundenliste", ["Name", "Straße", "PLZ / Ort"], CUSTOMERS, [520, 420, 430]),
             "L2_preisliste": ("Preisliste Brennholz 2026", ["Artikel", "Einheit", "Preis €"], PRICES, [760, 300, 300])}
    for key, (title, header, rows, widths) in lists.items():
        base = table_page(title, header, rows, widths)
        for c in CONDITIONS:
            condition(base, c, rnd).convert("L").save(out / f"{key}__{c}.png")
        truth[key] = {"kind": "list", "rows": [list(r) for r in rows]}
    if HAND_FONTS.is_dir():
        for key, (font_file, lines) in HAND.items():
            base = hand_page(font_file, lines)
            for c in ("clean", "photo"):
                condition(base, c, rnd).convert("L").save(out / f"{key}__{c}.png")
            truth[key] = {"kind": "hand", "lines": lines}
    (out / "truth.json").write_text(json.dumps(truth, ensure_ascii=False, indent=1))
    print(f"{len(list(out.glob('*.png')))} images in {out}")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "build/scanner-spike/docs")
