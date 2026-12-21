// M2 summary for Jens – graphic layout, A4 landscape or portrait (FMT=L|P). P session, 20.12.2026.
const pptxgen = require("pptxgenjs");
const React = require("react");
const RDS = require("react-dom/server");
const sharp = require("sharp");
const md = require("react-icons/md");
const path = require("path");
const { applyTheme } = require(process.env.SKILL + "/scripts/apply_theme.js");
const IMG = process.env.IMG, ICONS = process.env.ICONS || "/tmp/claude-0/s/862880627162/scratchpad/m1/icons";
const OUT = process.argv[2], FMT = process.env.FMT || "L";
const K = { midnight: "101A33", snow: "F5F6F8", white: "FFFFFF", coral: "E85A4A", coralDeep: "C2412F", coralLight: "F2826F", dusk: "4C566B", frost: "A9B2C3",
  line: "DDE1E8", sunken: "ECEEF2", raised: "1A2647", mint: "8FD6C0", mustard: "F2C94C", purple: "B6A7F2", sky: "6FB8F0", orange: "F59A4A", cherry: "E7849E", lime: "A8DC6A" };
const THEME = { name: "Nordlicht II", headFontFace: "Arial", bodyFontFace: "Arial",
  colors: { dk1: K.midnight, lt1: K.white, dk2: K.dusk, lt2: K.snow, accent1: K.coral, accent2: K.coralDeep, accent3: K.mint, accent4: K.mustard, accent5: K.sky, accent6: K.purple, hlink: K.coralDeep, folHlink: K.dusk } };
const cache = {};
async function icon(name, color) {
  const k = name + color; if (cache[k]) return cache[k];
  const svg = RDS.renderToStaticMarkup(React.createElement(md[name], { color: "#" + color, size: 256 }));
  return (cache[k] = "image/png;base64," + (await sharp(Buffer.from(svg)).png().toBuffer()).toString("base64"));
}
const APPS = [["kontor", "Kontor", "Haupt-App"], ["belege", "Belege &", "Ausgaben"], ["scanner", "Scanner", ""], ["zeiten", "Zeiten &", "Projekte"], ["einkauf", "Einkauf &", "Lager"], ["termine", "Termine", ""]];

(async () => {
  const pres = new pptxgen();
  const L = FMT === "L";
  const W = L ? 11.69 : 8.27, H = L ? 8.27 : 11.69, M = 0.55;
  pres.defineLayout({ name: "A4", width: W, height: H }); pres.layout = "A4";
  pres.title = "Kontor – Zusammenfassung für Jens"; pres.author = "Claas Coors"; pres.company = "Coors Software";
  pres.theme = { headFontFace: "Arial", bodyFontFace: "Arial" };
  const C = pres.SchemeColor;
  pres.defineSlideMaster({ title: "COVER", background: { color: K.midnight }, objects: [] });
  pres.defineSlideMaster({ title: "PAGE", background: { color: K.snow }, objects: [
    { placeholder: { options: { name: "title", type: "title", x: M, y: 0.4, w: W - 2 * M, h: 0.6, fontSize: 24, bold: true, color: C.text1, margin: 0, align: "left", valign: "middle" }, text: "" } },
    { placeholder: { options: { name: "kicker", type: "body", x: M, y: 0.98, w: W - 2 * M, h: 0.35, fontSize: 12, color: C.text2, margin: 0, align: "left", valign: "top" }, text: "" } },
    { text: { text: "Kontor · Zusammenfassung für Jens · Stand 20.12.2026 · vertraulich", options: { x: M, y: H - 0.38, w: 6, h: 0.25, fontSize: 8, color: K.dusk, margin: 0 } } },
  ], slideNumber: { x: W - M - 0.5, y: H - 0.38, w: 0.5, h: 0.25, fontSize: 8, color: K.dusk, align: "right" } });
  const page = (t, k) => { const s = pres.addSlide({ masterName: "PAGE" }); s.addText(t, { placeholder: "title" }); s.addText(k, { placeholder: "kicker" }); return s; };
  const txt = (s, t, o) => s.addText(t, Object.assign({ isTextBox: true, margin: 0, fontSize: 11, color: K.midnight, valign: "top" }, o));
  const card = (s, x, y, w, h, fill = K.white) => s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x, y, w, h, rectRadius: 0.1, fill: { color: fill }, line: { color: fill }, shadow: fill === K.white ? { type: "outer", color: "101A33", opacity: 0.08, blur: 6, offset: 1.5, angle: 90 } : undefined });
  const dot = async (s, x, y, d, fill, ic, c = K.white) => { s.addShape(pres.shapes.OVAL, { x, y, w: d, h: d, fill: { color: fill }, line: { color: fill } }); s.addImage({ data: await icon(ic, c), x: x + d * 0.22, y: y + d * 0.22, w: d * 0.56, h: d * 0.56 }); };
  const label = (s, t, x, y, w, c = K.coralDeep) => txt(s, t.toUpperCase(), { x, y, w, h: 0.25, fontSize: 9, bold: true, color: c, charSpacing: 1.5 });
  const phone = (s, file, x, y, h, ratio) => {
    const w = h * ratio, b = 0.09;
    s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: x - b, y: y - b * 1.6, w: w + 2 * b, h: h + 3.2 * b, rectRadius: 0.22, fill: { color: "0A1124" }, line: { color: K.raised, width: 1.5 }, shadow: { type: "outer", color: "000000", opacity: 0.35, blur: 14, offset: 4, angle: 90 } });
    s.addImage({ path: path.join(IMG, file), x, y, w, h });
  };

  // ---------- blocks (each fills a box x,y,w,h)
  const kurz = async (s, x, y, w, h, cols) => {
    const items = [["MdPhoneAndroid", "Was", "Rechnungs- und Büro-App für Betriebe bis zehn Personen, die noch mit Papier, Word oder Excel arbeiten – offline, ohne Konto."],
      ["MdRocketLaunch", "Stand", "Haupt-App im Test beim Pilotbetrieb, dazu fünf Zusatz-Apps. Marktstart bei Google Play: Kontor allein, Arbeitsannahme 31.03.2027."],
      ["MdGavel", "Warum jetzt", "E-Rechnung: seit 2025 empfangen, ab 2028 im B2B fast alle auch ausstellen. Papier und Word reichen nicht mehr."],
      ["MdHandshake", "Deine Rolle", "Kanzleien bekommen die Daten unserer Nutzer. Ist die Kanzlei zufrieden, sinkt die Hürde für den Betrieb."]];
    const rows = Math.ceil(items.length / cols), g = 0.22, cw = (w - g * (cols - 1)) / cols, ch = (h - g * (rows - 1)) / rows;
    for (const [i, [ic, t, d]] of items.entries()) {
      const cx = x + (i % cols) * (cw + g), cy = y + Math.floor(i / cols) * (ch + g), dark = i === 3;
      card(s, cx, cy, cw, ch, dark ? K.midnight : K.white);
      await dot(s, cx + 0.25, cy + 0.25, 0.62, dark ? K.coral : (i === 0 ? K.coral : K.midnight), ic);
      txt(s, t, { x: cx + 1.05, y: cy + 0.3, w: cw - 1.3, h: 0.5, fontSize: 16, bold: true, color: dark ? K.white : K.midnight, valign: "middle" });
      txt(s, d, { x: cx + 0.25, y: cy + 1.0, w: cw - 0.5, h: ch - 1.15, fontSize: 12, color: dark ? K.frost : K.dusk });
    }
  };
  const stats = (s, x, y, w, h, vertical) => {
    const st = [["Sechs", "Apps auf einer gemeinsamen Datenbank im Gerät"], ["585", "automatische Tests, grün vor jeder Auslieferung"], ["Kein", "Hersteller-Server – die Daten liegen sicher beim Betrieb"]];
    const n = st.length, g = 0.22;
    for (const [i, [big, t]] of st.entries()) {
      const bw = vertical ? w : (w - g * (n - 1)) / n, bh = vertical ? (h - g * (n - 1)) / n : h;
      const bx = vertical ? x : x + i * (bw + g), by = vertical ? y + i * (bh + g) : y;
      card(s, bx, by, bw, bh, i === 0 ? K.coral : K.white);
      txt(s, big, { x: bx + 0.25, y: by + 0.12, w: bw - 0.5, h: bh * 0.55, fontSize: 40, bold: true, color: i === 0 ? K.white : K.coralDeep, valign: "middle" });
      txt(s, t, { x: bx + 0.25, y: by + bh * 0.58, w: bw - 0.5, h: bh * 0.38, fontSize: 11, color: i === 0 ? K.white : K.dusk });
    }
  };
  const apps = (s, x, y, w, h) => {
    card(s, x, y, w, h);
    label(s, "Eine Haupt-App, fünf Zusatz-Apps", x + 0.3, y + 0.22, w - 0.6);
    const n = 6, sz = Math.min(0.95, (w - 0.6) / n - 0.35), step = (w - 0.6) / n;
    for (const [i, [k, a, b]] of APPS.entries()) {
      const cx = x + 0.3 + i * step + (step - sz) / 2;
      s.addImage({ path: path.join(ICONS, k + ".png"), x: cx, y: y + 0.6, w: sz, h: sz, altText: a + " " + b });
      txt(s, [{ text: a, options: { bold: true, breakLine: !!b } }, ...(b ? [{ text: b, options: { color: K.dusk } }] : [])], { x: cx - 0.3, y: y + 0.68 + sz, w: sz + 0.6, h: 0.45, fontSize: 9.5, align: "center" });
    }
    const by = y + 1.3 + sz;
    s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: x + 0.3, y: by, w: w - 0.6, h: 0.5, rectRadius: 0.08, fill: { color: K.midnight }, line: { color: K.midnight } });
    txt(s, [{ text: "Eine Datenbank im Gerät des Betriebs ", options: { bold: true, color: K.white } }, { text: "· nichts geht an uns · jede Zusatz-App nur, wenn der Betrieb sie braucht", options: { color: K.frost } }], { x: x + 0.5, y: by, w: w - 1.0, h: 0.5, fontSize: 10.5, valign: "middle" });
  };
  const promises = async (s, x, y, w, h, cols) => {
    const p = [["MdLock", "Daten bleiben im Betrieb"], ["MdTouchApp", "Einfach vom ersten Tag an"], ["MdRule", "Regeln und Formate erledigt"], ["MdHistory", "Alte Rechnungen kommen mit"], ["MdConstruction", "Passt zum Beruf"], ["MdSavings", "Fairer Preis: 8 € im Monat"]];
    label(s, "Fünf Versprechen und ein fairer Preis", x, y, w);
    const rows = Math.ceil(p.length / cols), g = 0.18, cw = (w - g * (cols - 1)) / cols, ch = (h - 0.35 - g * (rows - 1)) / rows;
    for (const [i, [ic, t]] of p.entries()) {
      const cx = x + (i % cols) * (cw + g), cy = y + 0.35 + Math.floor(i / cols) * (ch + g), last = i === 5;
      card(s, cx, cy, cw, ch, last ? K.midnight : K.white);
      await dot(s, cx + 0.2, cy + (ch - 0.55) / 2, 0.55, last ? K.coral : K.midnight, ic);
      txt(s, [{ text: last ? "Und: " : "Versprechen " + (i + 1), options: { fontSize: 8.5, bold: true, color: last ? K.coralLight : K.coralDeep, breakLine: true } }, { text: t, options: { fontSize: 12, bold: true, color: last ? K.white : K.midnight } }],
        { x: cx + 0.9, y: cy + 0.1, w: cw - 1.05, h: ch - 0.2, valign: "middle" });
    }
  };
  const market = (s, x, y, w, h) => {
    label(s, "Zielgruppe: Handwerk und Bau unter zehn Beschäftigten", x, y, w);
    const bars = [["rund eine Mio.", "Handwerksbetriebe (ZDH)", 1.0, K.dusk], ["rund 830.000", "unter zehn Beschäftigte", 0.8, K.coral]];
    for (const [i, [big, t, f, c]] of bars.entries()) {
      const by = y + 0.4 + i * 0.78, bw = (w - 0.1) * 0.62 * f;
      s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x, y: by, w: bw, h: 0.65, rectRadius: 0.08, fill: { color: c }, line: { color: c } });
      txt(s, big, { x: x + 0.2, y: by, w: bw - 0.3, h: 0.65, fontSize: 18, bold: true, color: K.white, valign: "middle" });
      txt(s, t, { x: x + bw + 0.15, y: by, w: w - bw - 0.15, h: 0.65, fontSize: 11, color: K.midnight, valign: "middle" });
    }
    const sy = y + 2.1, g = 0.16, cw = (w - 2 * g) / 3, chh = h - 2.1;
    label(s, "Rechenbeispiel, keine Prognose – zahlende Betriebe × 8 €", x, sy - 0.05, w, K.dusk);
    const sc = [["0,1 %", "rund 830", "≈ 4.700 €"], ["1 %", "rund 8.300", "≈ 47.000 €"], ["2 %", "rund 16.600", "≈ 95.000 €"]];
    for (const [i, [p, u, n]] of sc.entries()) {
      const cx = x + i * (cw + g), dark = i === 1, cy = sy + 0.3;
      card(s, cx, cy, cw, chh - 0.3, dark ? K.midnight : K.white);
      txt(s, p, { x: cx + 0.18, y: cy + 0.12, w: cw - 0.3, h: 0.5, fontSize: 22, bold: true, color: dark ? K.coralLight : K.coralDeep });
      txt(s, [{ text: u, options: { bold: true, breakLine: true } }, { text: "zahlende Betriebe", options: { fontSize: 9, color: dark ? K.frost : K.dusk, breakLine: true } },
        { text: n, options: { bold: true, breakLine: true } }, { text: "netto / Monat*", options: { fontSize: 9, color: dark ? K.frost : K.dusk } }], { x: cx + 0.18, y: cy + 0.65, w: cw - 0.3, h: chh - 1.0, fontSize: 12.5, color: dark ? K.white : K.midnight });
    }
  };
  const price = (s, x, y, w, h) => {
    card(s, x, y, w, h);
    label(s, "Preis im Vergleich – netto pro Monat", x + 0.25, y + 0.2, w - 0.5);
    const pr = [["Kontor", 6.72], ["WISO MeinBüro XS", 9.00], ["Accountable Plus", 9.90], ["sevDesk „Rechnung“", 11.90], ["Lexware Office M", 12.90], ["Odoo Standard ($)", 24.90], ["ToolTime Solo", 89.00]];
    s.addChart(pres.charts.BAR, [{ name: "€ netto / Monat", labels: pr.map(p => p[0]), values: pr.map(p => p[1]) }], {
      x: x + 0.15, y: y + 0.5, w: w - 0.3, h: h - 1.2, barDir: "bar", catAxisOrientation: "maxMin", chartColors: [K.coral, K.dusk, K.dusk, K.dusk, K.dusk, K.frost, K.frost],
      showValue: true, dataLabelPosition: "outEnd", dataLabelFormatCode: "#,##0.00 €", dataLabelFontSize: 9, dataLabelColor: K.midnight, dataLabelFontFace: "+mn-lt",
      catAxisLabelFontSize: 10, catAxisLabelColor: K.midnight, catAxisLabelFontFace: "+mn-lt", valAxisHidden: true, valGridLine: { style: "none" }, catGridLine: { style: "none" }, showLegend: false, barGapWidthPct: 40 });
    txt(s, "Gratis-Tarife gibt es auch bei sevDesk (drei Rechnungen im Monat), Accountable, Odoo und Papierkram; Kontor: drei Kunden × drei Rechnungen, alle Funktionen. Preise: Anbieterseiten und Vergleichsportale, Dez. 2026 – vor externer Nutzung prüfen.", { x: x + 0.25, y: y + h - 0.62, w: w - 0.5, h: 0.55, fontSize: 8, color: K.dusk });
  };
  const tax = async (s, x, y, w, h) => {
    label(s, "Für Kanzleien: eine Datei statt Schuhkarton", x, y, w);
    const st = [["MdDateRange", "Zeitraum wählen", "Monat, Quartal, Jahr"], ["MdFactCheck", "Vollständigkeit prüfen", "Lücken und Entwürfe zuerst"], ["MdSend", "Paket senden", "E-Mail, USB, Cloud-Ordner"]];
    const g = 0.3, cw = (w - 2 * g) / 3;
    for (const [i, [ic, t, d]] of st.entries()) {
      const cx = x + i * (cw + g);
      card(s, cx, y + 0.35, cw, 1.55);
      await dot(s, cx + 0.2, y + 0.55, 0.55, K.coral, ic);
      txt(s, [{ text: (i + 1) + "  " + t, options: { bold: true, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 10 } }], { x: cx + 0.2, y: y + 1.2, w: cw - 0.35, h: 0.65, fontSize: 11.5 });
      if (i < 2) s.addShape(pres.shapes.LINE, { x: cx + cw + 0.04, y: y + 1.12, w: g - 0.08, h: 0, line: { color: K.coral, width: 1.75, endArrowType: "triangle" } });
    }
    const ry = y + 2.15, chips = ["Rechnungen + Stornos", "Zahlungen", "Summen je Steuersatz", "E-Rechnungen im Original", "Belege mit Foto", "DATEV-Format (Vorschau)"];
    txt(s, "Im Paket:", { x, y: ry, w: 1, h: 0.3, fontSize: 10, bold: true, color: K.dusk });
    let cx = x, cy = ry + 0.32;
    for (const c of chips) {
      const cw2 = 0.12 + c.length * 0.075;
      if (cx + cw2 > x + w) { cx = x; cy += 0.42; }
      s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: cx, y: cy, w: cw2, h: 0.32, rectRadius: 0.16, fill: { color: K.sunken }, line: { color: K.sunken } });
      txt(s, c, { x: cx, y: cy, w: cw2, h: 0.32, fontSize: 9.5, align: "center", valign: "middle" });
      cx += cw2 + 0.12;
    }
  };
  const wl = async (s, x, y, w, h, vertical) => {
    label(s, "White Label: drei Optionen (noch ohne Preise)", x, y, w);
    const o = [["MdRecommend", "A · Empfehlen", "Kanzlei empfiehlt Kontor", 1], ["MdHandshake", "B · Gemeinsame Edition", "„empfohlen von Kanzlei X“", 2], ["MdStars", "C · Eigene Marke", "App unter Kanzlei-Namen", 3]];
    const g = 0.18, n = 3, cw = vertical ? w : (w - g * 2) / 3, ch = vertical ? (h - 0.35 - g * 2) / 3 : h - 0.35;
    for (const [i, [ic, t, d, lvl]] of o.entries()) {
      const cx = vertical ? x : x + i * (cw + g), cy = vertical ? y + 0.35 + i * (ch + g) : y + 0.35;
      card(s, cx, cy, cw, ch, i === 1 ? K.midnight : K.white);
      await dot(s, cx + 0.2, cy + 0.2, 0.5, i === 1 ? K.coral : K.midnight, ic);
      txt(s, [{ text: t, options: { bold: true, breakLine: true, color: i === 1 ? K.white : K.midnight } }, { text: d, options: { fontSize: 10, color: i === 1 ? K.frost : K.dusk } }], { x: cx + 0.85, y: cy + 0.18, w: cw - 1.0, h: 0.7, fontSize: 11.5 });
      txt(s, "Aufwand", { x: cx + 0.2, y: cy + ch - 0.42, w: 0.8, h: 0.25, fontSize: 9, color: i === 1 ? K.frost : K.dusk, valign: "middle" });
      for (let j = 0; j < 3; j++) s.addShape(pres.shapes.OVAL, { x: cx + 0.95 + j * 0.24, y: cy + ch - 0.38, w: 0.17, h: 0.17, fill: { color: j < lvl ? K.coral : (i === 1 ? K.raised : K.line) }, line: { color: j < lvl ? K.coral : (i === 1 ? K.raised : K.line) } });
    }
  };
  const help = async (s, x, y, w, h) => {
    label(s, "Wobei Du helfen könntest", x, y, w);
    const hp = [["MdPeople", "Tester", "Kanzleien und Mandanten"], ["MdFactCheck", "Ausgabe prüfen", "Paket und DATEV-Import"], ["MdHub", "Netzwerk", "Kollegen, Gruppen"], ["MdBrandingWatermark", "White Label", "gemeinsam denken"], ["MdEuro", "Preismodell", "für Kanzleien"]];
    const step = w / 5, d = Math.min(0.9, step - 0.35);
    for (const [i, [ic, t, sub]] of hp.entries()) {
      const cx = x + i * step + (step - d) / 2;
      await dot(s, cx, y + 0.4, d, i === 0 ? K.coral : K.midnight, ic);
      txt(s, [{ text: t, options: { bold: true, breakLine: true } }, { text: sub, options: { fontSize: 9, color: K.dusk } }], { x: x + i * step, y: y + 0.5 + d, w: step, h: 0.55, fontSize: 11, align: "center" });
    }
  };
  const timeline = (s, x, y, w, h) => {
    label(s, "Der Weg zum Roll-Out", x, y, w);
    const gt = [["01.01.", "Pilotbetrieb live"], ["29.01.", "Funktionsstopp"], ["01.02.", "Geschlossener Test"], ["22.02.", "Freigabe Google"], ["26.03.", "Go / No-Go"], ["31.03.", "Marktstart"]];
    const ly = y + 0.95, step = (w - 0.4) / (gt.length - 1);
    s.addShape(pres.shapes.LINE, { x: x + 0.2, y: ly, w: w - 0.4, h: 0, line: { color: K.midnight, width: 2 } });
    for (const [i, [d, t]] of gt.entries()) {
      const cx = x + 0.2 + i * step, crit = i === 2 || i === 5;
      s.addShape(pres.shapes.OVAL, { x: cx - 0.12, y: ly - 0.12, w: 0.24, h: 0.24, fill: { color: crit ? K.coral : K.midnight }, line: { color: K.snow, width: 2 } });
      txt(s, d, { x: cx - 0.6, y: ly - 0.5, w: 1.2, h: 0.3, fontSize: 11, bold: true, align: "center", color: crit ? K.coralDeep : K.midnight });
      txt(s, t, { x: cx - 0.65, y: ly + 0.2, w: 1.3, h: 0.45, fontSize: 9, align: "center", color: K.dusk });
    }
  };
  const open = (s, x, y, w, h) => {
    card(s, x, y, w, h, K.sunken);
    txt(s, [{ text: "Ehrlich offen: ", options: { bold: true, color: K.coralDeep } }, { text: "Name „Kontor“ ist Arbeitstitel (Markenprüfung offen) · Firmenform offen · endgültige Preise offen · Marktzahlen: aktive Betriebe (Destatis) noch zu prüfen · iPhone/iPad geplant" }],
      { x: x + 0.25, y, w: w - 0.5, h, fontSize: 10, valign: "middle", color: K.midnight });
  };

  // ---------- cover
  const cv = pres.addSlide({ masterName: "COVER" });
  cv.addShape(pres.shapes.OVAL, { x: W - (L ? 4.6 : 4.2), y: L ? -1.6 : -1.2, w: L ? 6 : 5.6, h: L ? 6 : 5.6, fill: { color: K.coral, transparency: 8 }, line: { color: K.coral, transparency: 100 } });
  cv.addShape(pres.shapes.OVAL, { x: L ? W - 2.2 : W - 2.0, y: L ? 5.2 : 8.6, w: L ? 3.4 : 3.2, h: L ? 3.4 : 3.2, fill: { color: K.purple, transparency: 25 }, line: { color: K.purple, transparency: 100 } });
  cv.addShape(pres.shapes.OVAL, { x: L ? 6.2 : -0.9, y: L ? 6.6 : 9.9, w: 1.3, h: 1.3, fill: { color: K.mustard, transparency: 20 }, line: { color: K.mustard, transparency: 100 } });
  cv.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: M, y: L ? 0.7 : 0.8, w: 3.4, h: 0.38, rectRadius: 0.19, fill: { color: K.raised }, line: { color: K.coralLight, width: 1 } });
  txt(cv, "INVESTOR-MEMO · KURZFASSUNG", { x: M, y: L ? 0.7 : 0.8, w: 3.4, h: 0.38, fontSize: 10, bold: true, color: K.coralLight, align: "center", valign: "middle", charSpacing: 2 });
  txt(cv, "Kontor", { x: M, y: L ? 1.45 : 1.6, w: 6.5, h: 1.3, fontSize: L ? 72 : 66, bold: true, color: K.white, valign: "middle" });
  txt(cv, [{ text: "Das Büro für Kleinunternehmen –", options: { breakLine: true } }, { text: "in der Hosentasche.", options: { color: K.coralLight } }], { x: M, y: L ? 2.8 : 2.95, w: L ? 6.2 : 7, h: 1.0, fontSize: L ? 24 : 22, bold: true, color: K.white });
  txt(cv, "Offline, ohne Konto, mit E-Rechnung – für die rund 830.000 kleinen Handwerks- und Baubetriebe, die heute noch mit Papier, Word oder Excel arbeiten.", { x: M, y: L ? 3.95 : 4.05, w: L ? 5.8 : 5.0, h: 0.9, fontSize: 13, color: K.frost });
  const iy = L ? 5.15 : 5.2;
  const isz = L ? 0.6 : 0.5, ist = L ? 0.72 : 0.6;
  for (const [i, [k]] of APPS.entries()) cv.addImage({ path: path.join(ICONS, k + ".png"), x: M + i * ist, y: iy, w: isz, h: isz });
  const chips = [["Sechs", "Apps"], ["≈ 830.000", "Zielbetriebe"], ["31.03.2027", "Marktstart (Annahme)"]];
  for (const [i, [a, b]] of chips.entries()) {
    const cx = L ? M + i * 2.05 : M + i * 2.4, cy = L ? 6.2 : 10.1;
    txt(cv, [{ text: a, options: { fontSize: 18, bold: true, color: K.white, breakLine: true } }, { text: b, options: { fontSize: 10, color: K.frost } }], { x: cx, y: cy, w: 2.0, h: 0.7 });
  }
  txt(cv, "Für Jens · Gespräch am 21.12.2026 · Stand 20.12.2026 · vertraulich", { x: M, y: H - 0.55, w: 7, h: 0.3, fontSize: 9, color: K.frost });
  if (L) { phone(cv, "p01.png", 7.0, 1.55, 4.9, 0.462); phone(cv, "TE_01_woche.png", 9.15, 2.45, 4.5, 0.486); }
  else { phone(cv, "p01.png", 4.25, 5.0, 4.0, 0.462); phone(cv, "TE_01_woche.png", 6.1, 5.75, 3.7, 0.486); }

  // ---------- pages
  if (L) {
    let s = page("Auf einen Blick", "Was Kontor ist, wo es steht, warum jetzt – und wo Du ins Spiel kommst");
    await kurz(s, M, 1.55, 7.3, 5.95, 2); stats(s, M + 7.55, 1.55, W - 2 * M - 7.55, 5.95, true);
    s = page("Das Produkt", "Jeder Betrieb installiert nur, was er braucht – alle Daten bleiben auf seinem Gerät");
    apps(s, M, 1.55, W - 2 * M, 2.85); await promises(s, M, 4.65, W - 2 * M, 2.85, 3);
    s = page("Markt und Preis", "Vorsichtig gerechnet: nur Betriebe unter zehn Beschäftigten");
    market(s, M, 1.55, 6.0, 5.4); price(s, M + 6.35, 1.55, W - 2 * M - 6.35, 5.4);
    txt(s, "* nach MwSt. und 15 % Google-Gebühr, vor allen Kosten. Zahlende Betriebe sind weniger als Nutzer (kostenlose Version). Quellen: ZDH 2025, Vergleichsportale – siehe Faktenbasis.", { x: M, y: 7.15, w: W - 2 * M, h: 0.35, fontSize: 8, color: K.dusk });
    s = page("Für Kanzleien", "Jeden Monat, jedes Quartal oder jedes Jahr dieselbe saubere Übergabe");
    await tax(s, M, 1.55, W - 2 * M, 3.1); await wl(s, M, 4.95, W - 2 * M, 2.55, false);
    s = page("Zusammenarbeit und Zeitplan", "Wenn die Kanzlei zufrieden ist, sinkt die Hürde für den Betrieb");
    await help(s, M, 1.55, W - 2 * M, 1.9); timeline(s, M, 3.9, W - 2 * M, 1.7); open(s, M, 6.3, W - 2 * M, 0.9);
  } else {
    let s = page("Auf einen Blick", "Was Kontor ist, wo es steht, warum jetzt – und wo Du ins Spiel kommst");
    await kurz(s, M, 1.55, W - 2 * M, 6.6, 2); stats(s, M, 8.45, W - 2 * M, 2.45, false);
    s = page("Das Produkt", "Jeder Betrieb installiert nur, was er braucht – alle Daten bleiben auf seinem Gerät");
    apps(s, M, 1.55, W - 2 * M, 2.85); await promises(s, M, 4.75, W - 2 * M, 4.2, 2);
    s = page("Markt und Preis", "Vorsichtig gerechnet: nur Betriebe unter zehn Beschäftigten");
    market(s, M, 1.55, W - 2 * M, 4.9); price(s, M, 6.75, W - 2 * M, 3.9);
    txt(s, "* nach MwSt. und 15 % Google-Gebühr, vor allen Kosten. Zahlende Betriebe sind weniger als Nutzer (kostenlose Version). Quellen: ZDH 2025, Vergleichsportale.", { x: M, y: 10.8, w: W - 2 * M, h: 0.4, fontSize: 8, color: K.dusk });
    s = page("Für Kanzleien", "Jeden Monat, jedes Quartal oder jedes Jahr dieselbe saubere Übergabe");
    await tax(s, M, 1.55, W - 2 * M, 3.3); await wl(s, M, 5.3, W - 2 * M, 5.6, true);
    s = page("Zusammenarbeit und Zeitplan", "Wenn die Kanzlei zufrieden ist, sinkt die Hürde für den Betrieb");
    await help(s, M, 1.55, W - 2 * M, 2.0); timeline(s, M, 4.2, W - 2 * M, 1.7);
    label(s, "Nächste Schritte", M, 6.25, W - 2 * M);
    const nx = [["21.12.", "Gespräch: Zielgruppen, Tester und White Label besprechen"], ["Januar", "Tester aus Kanzleien und Mandantschaft gewinnen; DATEV-Testimport in einer Kanzlei"], ["01.02.", "Geschlossener Test bei Google startet – 14 Tage, Ziel 20+ Tester"]];
    for (const [i, [d, t]] of nx.entries()) {
      const y = 6.6 + i * 0.95; card(s, M, y, W - 2 * M, 0.8, i === 0 ? K.midnight : K.white);
      txt(s, d, { x: M + 0.25, y, w: 1.2, h: 0.8, fontSize: 15, bold: true, color: i === 0 ? K.coralLight : K.coralDeep, valign: "middle" });
      txt(s, t, { x: M + 1.5, y, w: W - 2 * M - 1.75, h: 0.8, fontSize: 11.5, color: i === 0 ? K.white : K.midnight, valign: "middle" });
    }
    open(s, M, 9.6, W - 2 * M, 1.2);
  }
  await pres.writeFile({ fileName: OUT });
  await applyTheme(OUT, THEME);
  console.log("written " + OUT);
})();
