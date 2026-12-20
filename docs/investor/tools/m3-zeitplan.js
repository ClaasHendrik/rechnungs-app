// M3 timeline v03 (critical path to launch 31.03.2027) – generator (pptxgenjs). P session.
const pptxgen = require("pptxgenjs");
const React = require("react");
const RDS = require("react-dom/server");
const sharp = require("sharp");
const md = require("react-icons/md");
const path = require("path");
const { applyTheme } = require(process.env.SKILL + "/scripts/apply_theme.js");

const IMG = process.env.IMG; // screenshot folder
const OUT = process.argv[2];

// Nordlicht II
const K = {
  midnight: "101A33", snow: "F5F6F8", white: "FFFFFF", coral: "E85A4A", coralDeep: "C2412F", coralLight: "F2826F",
  dusk: "4C566B", frost: "A9B2C3", line: "DDE1E8", sunken: "ECEEF2", raised: "1A2647",
  mint: "8FD6C0", mustard: "F2C94C", purple: "B6A7F2", sky: "6FB8F0", orange: "F59A4A", cherry: "E7849E", lime: "A8DC6A",
  rose: "F28DB2", success: "2B7449",
};
const THEME = {
  name: "Nordlicht II", headFontFace: "Arial", bodyFontFace: "Arial",
  colors: { dk1: K.midnight, lt1: K.white, dk2: K.dusk, lt2: K.snow, accent1: K.coral, accent2: K.coralDeep,
    accent3: K.mint, accent4: K.mustard, accent5: K.sky, accent6: K.purple, hlink: K.coralDeep, folHlink: K.dusk },
};

// App family – colours and icons from S (brand/icons/CHC-KON-App-Icons-261220-v1, 20.12.): Zeiten Purple, Termine Cherry
const ICONS = process.env.ICONS || "/tmp/claude-0/s/862880627162/scratchpad/m1/icons";
const FN_NET = "* Stand heute (Build 765) ohne Internet-Berechtigung. Für die Abo-Abrechnung über Google Play könnte später eine eng begrenzte Verbindung nötig sein – wird getestet. Betriebsdaten werden nie automatisch gesendet; anonymisierte Daten nur zu Support-Zwecken und nur nach Bestätigung durch den Betrieb.";
const APPS = {
  kontor: { name: "Kontor", sub: "Haupt-App", color: K.coral, icon: "MdEuro" },
  belege: { name: "Belege & Ausgaben", sub: "Modul", color: K.orange, icon: "MdReceiptLong" },
  scanner: { name: "Scanner", sub: "Modul", color: K.sky, icon: "MdDocumentScanner" },
  zeiten: { name: "Zeiten & Projekte", sub: "Modul", color: K.purple, icon: "MdTimer" },
  einkauf: { name: "Einkauf & Lager", sub: "Modul", color: K.mustard, icon: "MdInventory2" },
  termine: { name: "Termine", sub: "Modul", color: K.cherry, icon: "MdEventAvailable" },
};

const iconCache = {};
async function icon(name, color, size = 256) {
  const key = name + color;
  if (iconCache[key]) return iconCache[key];
  const svg = RDS.renderToStaticMarkup(React.createElement(md[name], { color: "#" + color, size }));
  const buf = await sharp(Buffer.from(svg)).png().toBuffer();
  return (iconCache[key] = "image/png;base64," + buf.toString("base64"));
}

(async () => {
  const pres = new pptxgen();
  pres.layout = "LAYOUT_WIDE"; // 13.333 x 7.5
  pres.title = "Kontor – Zeitplan und kritischer Pfad";
  pres.author = "Claas Coors";
  pres.company = "Coors Software";
  pres.theme = { headFontFace: "Arial", bodyFontFace: "Arial" };
  const C = pres.SchemeColor;
  const W = 13.333, H = 7.5, M = 0.6;
  const FOOT = "Kontor · Zeitplan v05 · Stand 20.12.2026 · vertraulich";

  pres.defineSlideMaster({
    title: "DARK", background: { color: K.midnight },
    objects: [
      { placeholder: { options: { name: "title", type: "title", x: M, y: 2.3, w: 9.5, h: 1.6, fontSize: 44, bold: true, color: C.background1, valign: "top", align: "left" }, text: "" } },
      { placeholder: { options: { name: "body", type: "body", x: M, y: 4.0, w: 9.5, h: 1.2, fontSize: 20, color: "A9B2C3", valign: "top", align: "left" }, text: "" } },
    ],
  });
  pres.defineSlideMaster({
    title: "CONTENT", background: { color: K.snow },
    margin: [0.5, 0.6, 0.6, 0.6],
    objects: [
      { placeholder: { options: { name: "title", type: "title", x: M, y: 0.35, w: W - 2 * M, h: 0.8, fontSize: 30, bold: true, color: C.text1, valign: "middle", margin: 0, align: "left" }, text: "" } },
      { placeholder: { options: { name: "kicker", type: "body", x: M, y: 1.1, w: W - 2 * M, h: 0.45, fontSize: 15, color: C.text2, valign: "top", margin: 0, align: "left" }, text: "" } },
      { text: { text: FOOT, options: { x: M, y: H - 0.42, w: 8, h: 0.3, fontSize: 10, color: K.dusk, margin: 0 } } },
    ],
    slideNumber: { x: W - M - 0.6, y: H - 0.42, w: 0.6, h: 0.3, fontSize: 10, color: K.dusk, align: "right" },
  });

  const sec = (t) => pres.addSection({ title: t });
  let curSec = "";
  const slide = (master, title, kicker, s) => {
    const sl = pres.addSlide({ masterName: master, sectionTitle: s || curSec });
    sl.addText(title, { placeholder: "title" });
    if (kicker) sl.addText(kicker, { placeholder: master === "DARK" ? "body" : "kicker" });
    return sl;
  };
  const txt = (sl, text, o) => sl.addText(text, Object.assign({ isTextBox: true, margin: 0, fontSize: 15, color: K.midnight, valign: "top" }, o));
  const footnote = (sl, text) => txt(sl, text, { x: M, y: 6.42, w: 12.1, h: 0.5, fontSize: 10, color: K.dusk });
  const card = (sl, x, y, w, h, fill = K.white, name) =>
    sl.addShape(pres.shapes.ROUNDED_RECTANGLE, { x, y, w, h, rectRadius: 0.12, fill: { color: fill }, line: { color: fill === K.white ? K.line : fill, width: 0.75 }, objectName: name });
  const dot = async (sl, x, y, d, fill, ic, icColor = K.white) => {
    sl.addShape(pres.shapes.OVAL, { x, y, w: d, h: d, fill: { color: fill }, line: { color: fill } });
    sl.addImage({ data: await icon(ic, icColor), x: x + d * 0.22, y: y + d * 0.22, w: d * 0.56, h: d * 0.56 });
  };
  const appTile = async (sl, app, x, y, s = 1.1, label = true, dark = false) => {
    const a = APPS[app];
    sl.addImage({ path: path.join(ICONS, app + ".png"), x, y, w: s, h: s, altText: a.name + " App-Icon" });
    if (label) txt(sl, [{ text: a.name, options: { bold: true, breakLine: true } }, { text: a.sub, options: { color: dark ? K.frost : K.dusk, fontSize: 11 } }],
      { x: x - 0.35, y: y + s + 0.08, w: s + 0.7, h: 0.6, fontSize: 12, align: "center", color: dark ? K.white : K.midnight });
  };
  const shot = (sl, file, x, y, h, ratio) =>
    sl.addImage({ path: path.join(IMG, file), x, y, w: h * ratio, h, shadow: { type: "outer", color: "101A33", opacity: 0.18, blur: 8, offset: 2, angle: 90 } });
  const bigStat = (sl, x, y, w, from, to, label, color = K.coralDeep, fs = 40) => {
    card(sl, x, y, w, 2.0);
    txt(sl, [{ text: from + "  →  ", options: { color: K.frost, fontSize: 26 } }, { text: to, options: { color, fontSize: fs, bold: true } }], { x: x + 0.3, y: y + 0.3, w: w - 0.6, h: 0.9, valign: "middle" });
    txt(sl, label, { x: x + 0.3, y: y + 1.2, w: w - 0.6, h: 0.65, fontSize: 14, color: K.dusk });
  };

  const DATA = require(path.join(__dirname, "tl-data.json"));
  const pd = (d) => { const [dd, mm, yy] = d.split(".").map(Number); return Date.UTC(yy, mm - 1, dd); };
  const DAY = 86400000;
  const T0 = pd("14.12.2026"), T1 = pd("12.04.2027"); // KW51 2026 … end KW14 2027
  const TAGC = { "neu": K.success, "geändert": "B7791F", "verschoben": "4F5BD5" };

  // ---------- 1 Cover
  curSec = "Überblick"; sec(curSec);
  let s = slide("DARK", "Start am 31.03.2027 – mit rund vier Wochen Puffer", "Zeitplan und kritischer Pfad · v05 · Stand 20.12.2026");
  const cov = [["14", "Wochen bis zum Start"], ["≈ 4 Wochen", "Puffer auf dem kritischen Pfad"], ["29.01.", "Feature Freeze"], ["01.02.", "geschlossener Test = Beta"]];
  cov.forEach(([n, l], i) => {
    const x = M + i * 3.05;
    s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x, y: 5.3, w: 2.8, h: 1.35, rectRadius: 0.12, fill: { color: K.raised }, line: { color: K.raised } });
    txt(s, n, { x: x + 0.25, y: 5.42, w: 2.4, h: 0.6, fontSize: 28, bold: true, color: i === 1 ? K.coralLight : K.white });
    txt(s, l, { x: x + 0.25, y: 6.05, w: 2.4, h: 0.45, fontSize: 13, color: K.frost });
  });
  s.addNotes("Fortschreibung von v02 (17.12.). Bedingung für den 31.03.: Abrechnung, Store-Eintrag und 20 Tester bis 29.01.");

  // ---------- 2 Critical chain
  s = slide("CONTENT", "Die kritische Kette", "Bis 22.02. verschiebt jede Woche Verzug den Start – danach fangen rund vier Wochen Puffer Verzug auf");
  const chain = [
    ["bis 29.01.", "Abrechnung, Store-Eintrag, 20 Tester", "MdChecklist"],
    ["29.01.", "Feature Freeze", "MdLock"],
    ["01.–15.02.", "Geschlossener Test (Beta)", "MdGroups"],
    ["≤ 22.02.", "Produktionszugang", "MdVerified"],
    ["26.02.", "Release-Kandidat", "MdRocketLaunch"],
    ["31.03.", "Start auf Google Play", "MdStorefront"],
  ];
  const cw = 1.78, cg = 0.27;
  for (const [i, [d, t, ic]] of chain.entries()) {
    const x = M + i * (cw + cg);
    card(s, x, 1.95, cw, 2.35, i === 5 ? K.midnight : K.white);
    await dot(s, x + 0.55, 2.15, 0.68, i === 5 ? K.coral : K.coral, ic);
    txt(s, d, { x: x + 0.12, y: 2.95, w: cw - 0.24, h: 0.45, fontSize: 18, bold: true, align: "center", color: i === 5 ? K.coralLight : K.coralDeep });
    txt(s, t, { x: x + 0.12, y: 3.42, w: cw - 0.24, h: 0.8, fontSize: 13, align: "center", color: i === 5 ? K.white : K.midnight });
    if (i < 5) s.addShape(pres.shapes.CHEVRON, { x: x + cw + 0.07, y: 3.02, w: 0.14, h: 0.24, fill: { color: K.frost }, line: { color: K.frost } });
  }
  // buffer bar
  const bx0 = M, bw = W - 2 * M, by = 4.85;
  const tl0 = pd("01.02.2027"), tl1 = pd("31.03.2027"), sc = bw / (tl1 - tl0);
  const X = (d) => bx0 + (pd(d) - tl0) * sc;
  s.addShape(pres.shapes.RECTANGLE, { x: X("01.02.2027"), y: by, w: X("15.02.2027") - X("01.02.2027"), h: 0.42, fill: { color: K.coral }, line: { color: K.coral } });
  s.addShape(pres.shapes.RECTANGLE, { x: X("15.02.2027"), y: by, w: X("22.02.2027") - X("15.02.2027"), h: 0.42, fill: { color: K.coralLight }, line: { color: K.coralLight } });
  s.addShape(pres.shapes.RECTANGLE, { x: X("22.02.2027"), y: by, w: X("26.02.2027") - X("22.02.2027"), h: 0.42, fill: { color: K.coralDeep }, line: { color: K.coralDeep } });
  s.addShape(pres.shapes.RECTANGLE, { x: X("26.02.2027"), y: by, w: X("26.03.2027") - X("26.02.2027"), h: 0.42, fill: { color: K.mint }, line: { color: K.mint } });
  s.addShape(pres.shapes.RECTANGLE, { x: X("26.03.2027"), y: by, w: X("31.03.2027") - X("26.03.2027"), h: 0.42, fill: { color: K.midnight }, line: { color: K.midnight } });
  txt(s, "Test", { x: X("01.02.2027") + 0.1, y: by + 0.08, w: 1.5, h: 0.3, fontSize: 12, bold: true, color: K.white });
  txt(s, "≈ 4 Wochen Puffer", { x: X("26.02.2027") + 0.15, y: by + 0.08, w: X("26.03.2027") - X("26.02.2027") - 0.3, h: 0.3, fontSize: 12, bold: true, color: K.midnight });
  for (const [d, l] of [["01.02.2027", "01.02."], ["15.02.2027", "15.02."], ["22.02.2027", "22.02."], ["26.02.2027", "26.02."], ["26.03.2027", "26.03."], ["31.03.2027", "31.03."]])
    txt(s, l, { x: X(d) - 0.4, y: by + 0.5, w: 0.8, h: 0.3, fontSize: 11, color: K.dusk, align: "center" });
  txt(s, "Der Puffer fängt eine Wiederholung des geschlossenen Tests oder einen späten Release-Kandidaten auf. Läuft nichts schief, wird ein früherer Start (Mitte März) möglich – Entscheidung Claas. Termine für Googles Prüfungen sind Planwerte: Identität ≈ 3 Arbeitstage, D-U-N-S bis 30 Tage, Produktionszugang bis etwa eine Woche.",
    { x: M, y: 5.7, w: W - 2 * M, h: 0.9, fontSize: 13, color: K.dusk });

  // ---------- 3–5 Gantt
  curSec = "Zeitplan"; sec(curSec);
  const titles = {
    1: ["Zeitplan 1/3: App und Tests", "Koralle = kritischer Pfad · Raute = Prüfpunkt · gestrichelt = laufend, offen oder Risiko"],
    2: ["Zeitplan 2/3: Google Play, Recht und Steuer", "Der Store-Eintrag braucht vorher ein verifiziertes Konto und eine Datenschutz-URL"],
    3: ["Zeitplan 3/3: Website, Werbung und Offenes", "Website und Werbung liegen neben dem kritischen Pfad – bis auf die Datenschutzseiten"],
  };
  const LX = M, LW = 4.55, GX = M + LW + 0.1, GW = W - M - GX, GS = GW / (T1 - T0);
  const gX = (d) => GX + (pd(d) - T0) * GS;
  for (const page of [1, 2, 3]) {
    s = slide("CONTENT", titles[page][0], titles[page][1]);
    const groups = DATA.groups.filter((g) => g.slide === page);
    const nRows = groups.reduce((a, g) => a + g.rows.length + 1, 0);
    const top = 2.15, bottom = 6.85, rh = Math.min(0.34, (bottom - top) / nRows);
    // month + week axis
    const months = [["14.12.2026", "Dez"], ["01.01.2027", "Jan 2027"], ["01.02.2027", "Feb"], ["01.03.2027", "Mär"], ["01.04.2027", "Apr"]];
    for (const [d, l] of months) {
      const x = Math.max(gX(d), GX);
      txt(s, l, { x: x + 0.03, y: 1.62, w: 0.9, h: 0.22, fontSize: 10, bold: true, color: K.midnight });
      s.addShape(pres.shapes.LINE, { x, y: 1.62, w: 0, h: 0.2, line: { color: K.frost, width: 0.75 } });
    }
    // Christmas band, week grid
    s.addShape(pres.shapes.RECTANGLE, { x: gX("24.12.2026"), y: 1.88, w: gX("04.01.2027") - gX("24.12.2026"), h: bottom - 1.88, fill: { color: K.sunken }, line: { color: K.sunken } });
    for (let t = T0, kw = 51; t < T1; t += 7 * DAY) {
      const x = GX + (t - T0) * GS;
      s.addShape(pres.shapes.LINE, { x, y: 1.88, w: 0, h: bottom - 1.88, line: { color: K.line, width: 0.5 } });
      txt(s, String(kw), { x, y: 1.88, w: 7 * DAY * GS, h: 0.2, fontSize: 9, color: K.dusk, align: "center" });
      kw = kw === 53 ? 1 : kw + 1;
    }
    txt(s, "KW", { x: LX, y: 1.88, w: 1, h: 0.2, fontSize: 9, color: K.dusk });
    let y = top;
    for (const g of groups) {
      txt(s, g.name, { x: LX, y, w: LW, h: rh, fontSize: 11, bold: true, color: K.midnight, valign: "middle" });
      s.addShape(pres.shapes.LINE, { x: LX, y: y + rh, w: W - 2 * M, h: 0, line: { color: K.frost, width: 0.75 } });
      y += rh;
      for (const r of g.rows) {
        const bold = r.kind === "crit";
        const lab = [{ text: r.t, options: { bold, color: r.kind === "done" ? K.success : K.midnight } }];
        if (r.tag) lab.push({ text: "  " + r.tag, options: { fontSize: 8, bold: true, color: TAGC[r.tag] } });
        txt(s, lab, { x: LX, y, w: LW, h: rh, fontSize: 10, valign: "middle" });
        const cy = y + rh / 2;
        if (r.type === "bar") {
          const x0 = gX(r.s), x1 = gX(r.e) + DAY * GS;
          const o = { x: x0, y: cy - rh * 0.3, w: Math.min(x1, GX + GW) - x0, h: rh * 0.6 };
          if (r.kind === "crit") s.addShape(pres.shapes.ROUNDED_RECTANGLE, { ...o, rectRadius: 0.04, fill: { color: K.coral }, line: { color: K.coral } });
          else if (r.kind === "other") s.addShape(pres.shapes.ROUNDED_RECTANGLE, { ...o, rectRadius: 0.04, fill: { color: K.frost }, line: { color: K.frost } });
          else s.addShape(pres.shapes.ROUNDED_RECTANGLE, { ...o, rectRadius: 0.04, fill: { color: K.white }, line: { color: K.dusk, width: 0.75, dashType: "dash" } });
        } else {
          const d = rh * 0.62, x = gX(r.d) + DAY * GS / 2;
          const col = r.kind === "crit" ? K.coral : r.kind === "done" ? K.success : K.midnight;
          s.addShape(pres.shapes.DIAMOND, { x: x - d / 2, y: cy - d / 2, w: d, h: d, fill: { color: col }, line: { color: col } });
          const lbl = r.d.slice(0, 6) + (r.kind === "done" ? " erledigt" : "");
          const right = x + 1.0 < GX + GW;
          txt(s, lbl, { x: right ? x + d / 2 + 0.04 : x - d / 2 - 1.14, y: cy - 0.11, w: 1.1, h: 0.22, fontSize: 9, bold: true, color: r.kind === "crit" ? K.coralDeep : col, align: right ? "left" : "right" });
        }
        y += rh;
      }
    }
    // today + launch lines
    for (const [d, l, c] of [["21.12.2026", "Heute", K.midnight], ["31.03.2027", "Start", K.coralDeep]]) {
      const x = gX(d);
      s.addShape(pres.shapes.LINE, { x, y: 1.88, w: 0, h: bottom - 1.88, line: { color: c, width: 1.25 } });
      txt(s, l, { x: x - 0.5, y: bottom + 0.02, w: 1, h: 0.2, fontSize: 9, bold: true, color: c, align: "center" });
    }
  }

  // ---------- 6 Gates
  curSec = "Prüfpunkte und Risiken"; sec(curSec);
  s = slide("CONTENT", "Zehn Prüfpunkte entscheiden, ob der Termin hält", "Koralle = auf dem kritischen Pfad");
  const gates = [
    ["01.01.", "Pilotbetrieb live", "Echte Nutzung mit Rechnung 2027-001. Jeder Fehler konkurriert mit der Januar-Arbeit.", 0],
    ["14.01.", "Paketnamen", "App-IDs ab dem ersten Upload dauerhaft. Ein Schlüssel für alle Apps steht seit 19.12.", 0],
    ["15.01.", "Konto verifiziert", "Start-Umfang prüfen – Arbeitsannahme: Kontor allein. Preis steht seit 20.12.", 0],
    ["25.01.", "Datenschutzseiten", "Online; der Store-Eintrag braucht die Datenschutz-URL.", 1],
    ["29.01.", "Feature Freeze", "v1.0 gebaut, Abrechnung getestet, Store-Eintrag fertig, 20+ Tester, Release-Schlüssel.", 1],
    ["01.02.", "Geschlossener Test", "Beta auf der geschlossenen Spur: 12+ Tester 14 Tage ohne Unterbrechung.", 1],
    ["22.02.", "Produktionszugang", "Antrag am 15.02., Prüfung bis etwa eine Woche. Ab hier ≈ 4 Wochen Puffer.", 1],
    ["26.02.", "Release-Kandidat", "Beta-Korrekturen und endgültige Rechtstexte in der App.", 1],
    ["26.03.", "Go / No-Go", "Release geprüft und zurückgehalten; kein offener Blocker; Website und Kampagne bereit.", 1],
    ["31.03.", "Start", "Kontor erscheint auf Google Play; Korrekturen danach sind eingeplant.", 1],
  ];
  const gw = 2.24, gh = 2.2, gg = 0.2;
  gates.forEach(([d, t, l, crit], i) => {
    const x = M + (i % 5) * (gw + gg), y = 1.85 + Math.floor(i / 5) * (gh + 0.25);
    card(s, x, y, gw, gh);
    txt(s, d, { x: x + 0.2, y: y + 0.15, w: gw - 0.4, h: 0.45, fontSize: 22, bold: true, color: crit ? K.coralDeep : K.midnight });
    txt(s, t, { x: x + 0.2, y: y + 0.62, w: gw - 0.4, h: 0.4, fontSize: 13, bold: true });
    txt(s, l, { x: x + 0.2, y: y + 1.02, w: gw - 0.4, h: 1.1, fontSize: 11, color: K.dusk });
  });

  // ---------- 7 Risks
  s = slide("CONTENT", "Wo es rutschen kann", "Sechs Risiken – und was sie abfedert");
  const risks = [
    ["MdEventBusy", "Der Januar ist zu voll", "v1.0-Rest, Abrechnung, Pakete, Pilotbetrieb. Arbeitsannahme: Zusatz-Apps erst nach dem Start. Bis 15.01. entscheiden, was als erstes Update kommen darf.", 1],
    ["MdWifiOff", "Abrechnung und Internet-Berechtigung", "Abo-Abrechnung ohne Internet-Berechtigung ist nicht von Google bestätigt. Test auf der internen Spur; falls nötig, eng begrenzte Verbindung.", 1],
    ["MdPersonOff", "Tester springen ab", "12 müssen 14 Tage am Stück dabei sein. 20+ einladen, 5 Reserve, an Tag 1, 7 und 12 erinnern. Kanzleien als zweite Quelle.", 1],
    ["MdReplay", "Google will mehr Tests", "Produktionszugang kann bei schwachen Tests abgelehnt werden. Die ≈ 4 Wochen Puffer tragen eine Wiederholung.", 1],
    ["MdApps", "Zusatz-Apps nach dem Start", "Gilt die 12-Tester-Regel je App, braucht jede Zusatz-App ihren eigenen Test vor dem Store-Eintrag – nach der Arbeitsannahme erst nach dem 31.03. Zu prüfen.", 0],
    ["MdGavel", "Antworten von Experten und Anwalt spät", "Kassenregel (§ 146a AO) betrifft die ganze App. Ungeprüfte Pakettexte bleiben draußen; vorläufige Datenschutzerklärung trägt den Store-Eintrag.", 0],
  ];
  const rw = 3.85, rhh = 2.0;
  for (const [i, [ic, t, l, crit]] of risks.entries()) {
    const x = M + (i % 3) * (rw + 0.27), y = 1.85 + Math.floor(i / 3) * (rhh + 0.25);
    card(s, x, y, rw, rhh);
    await dot(s, x + 0.2, y + 0.2, 0.6, crit ? K.coral : K.midnight, ic);
    txt(s, t, { x: x + 0.95, y: y + 0.2, w: rw - 1.15, h: 0.6, fontSize: 14, bold: true, valign: "middle" });
    txt(s, l, { x: x + 0.2, y: y + 0.95, w: rw - 0.4, h: 1.2, fontSize: 12, color: K.dusk });
  }
  footnote(s, "D-U-N-S spät: kein Einfluss auf den Termin – das private Konto trägt den Start, der Wechsel aufs Organisationskonto kommt danach.");

  // ---------- 8 Scenarios
  s = slide("CONTENT", "Starttermin: drei Szenarien", "Schätzung (Claude) aus v02, unverändert – Arbeitsannahme: Start mit Kontor allein");
  s.addChart(pres.charts.BAR, [{ name: "Wahrscheinlichkeit", labels: ["Niedrig: April bis Anfang Mai", "Mitte: 31.03. hält", "Hoch: Mitte März möglich"], values: [30, 50, 20] }], {
    x: M, y: 1.8, w: 6.4, h: 4.4, barDir: "bar", chartColors: [K.frost, K.coral, K.mint], varyColors: true,
    showValue: true, dataLabelPosition: "outEnd", dataLabelFormatCode: '0" %"', dataLabelFontSize: 14, dataLabelColor: K.midnight, dataLabelFontFace: "+mn-lt",
    catAxisLabelColor: K.midnight, catAxisLabelFontSize: 13, catAxisLabelFontFace: "+mn-lt", valAxisHidden: true, valAxisMaxVal: 60, valAxisMinVal: 0,
    valGridLine: { style: "none" }, catGridLine: { style: "none" }, showLegend: false, showTitle: false,
  });
  const scen = [
    ["Hoch ≈ 20 %", "Januar-Arbeit komplett, geschlossener Test klappt beim ersten Mal.", K.success],
    ["Mitte ≈ 50 %", "Etwas Verzug im Januar oder eine Runde Rückfragen von Google.", K.coralDeep],
    ["Niedrig ≈ 30 %", "Januar-Umfang bis 29.01. nicht fertig oder Test zweimal wiederholt.", K.dusk],
  ];
  scen.forEach(([t, l, c], i) => {
    const y = 1.85 + i * 1.3;
    card(s, 7.4, y, 5.33, 1.12);
    txt(s, t, { x: 7.6, y: y + 0.12, w: 4.9, h: 0.35, fontSize: 15, bold: true, color: c });
    txt(s, l, { x: 7.6, y: y + 0.5, w: 4.9, h: 0.55, fontSize: 12, color: K.dusk });
  });
  footnote(s, "Kommen Zusatz-Apps doch zum Start dazu, steigt die Januar-Last und das niedrige Szenario wird wahrscheinlicher. Vergleich v01 (17.12. morgens): ≈ 35 % für den 31.03.");

  // ---------- 9 Changes
  curSec = "Änderungen und offene Punkte"; sec(curSec);
  s = slide("CONTENT", "Was sich seit v02 (17.12.) geändert hat", "Der Termin bleibt – neu sind vor allem die Zusatz-Apps");
  const ch = [
    ["MdApps", "Fünf Zusatz-Apps gebaut", "Belege, Scanner, Zeiten, Einkauf & Lager, Termine – nicht in v02. Arbeitsannahme: sie kommen nach dem Start.", "neu"],
    ["MdMergeType", "Zusammenführung am 21.12.", "Alle Apps auf einem Stand (Build 765) – Basis für den Januar.", "neu"],
    ["MdKey", "Ein Schlüssel für alle Apps", "Am 19.12. entschieden; der Prüfpunkt 14.01. betrifft nur noch Paketnamen.", "neu"],
    ["MdEuro", "Preis entschieden", "8 € im Monat, 10 % Rabatt bei Jahreszahlung, Gratis-Version statt Testzeitraum (20.12.; ersetzt 7,99 €).", "geändert"],
    ["MdWifiOff", "Internet-Berechtigung", "Kein festes Versprechen mehr: Abrechnung wird auf der internen Spur getestet.", "geändert"],
    ["MdGroups", "Tester ab sofort", "Suche beginnt am 21.12. statt Januar – auch über Kanzleien und ihre Mandanten.", "verschoben"],
    ["MdAccountBalance", "Steuerseite früher", "Steuerfragen und ein DATEV-Testimport mit einer Kanzlei ab 21.12.", "geändert"],
    ["MdLanguage", "Website-Anpassung", "Modul-Stand und Preis auf der Website nachziehen, vor der Versionswahl am 11.01.", "neu"],
  ];
  const chw = 2.9, chh = 2.15;
  for (const [i, [ic, t, l, tag]] of ch.entries()) {
    const x = M + (i % 4) * (chw + 0.2), y = 1.85 + Math.floor(i / 4) * (chh + 0.25);
    card(s, x, y, chw, chh);
    await dot(s, x + 0.2, y + 0.2, 0.55, K.midnight, ic);
    txt(s, tag, { x: x + chw - 1.2, y: y + 0.28, w: 1.0, h: 0.3, fontSize: 10, bold: true, color: TAGC[tag], align: "right" });
    txt(s, t, { x: x + 0.2, y: y + 0.85, w: chw - 0.4, h: 0.35, fontSize: 13, bold: true });
    txt(s, l, { x: x + 0.2, y: y + 1.22, w: chw - 0.4, h: 0.88, fontSize: 11, color: K.dusk });
  }

  // ---------- 10 Open decisions
  s = slide("CONTENT", "Offene Entscheidungen", "Je früher entschieden, desto ruhiger der Januar – geplant wird mit dem, was sicher lieferbar ist");
  const od = [
    ["Welche Zusatz-Apps zum Start?", "bis 15.01.", "Arbeitsannahme: Kontor allein am 31.03., Zusatz-Apps danach – so planen wir nur, was sicher lieferbar ist. Anpassung nach dem Gespräch mit Jens möglich."],
        ["Gilt die 12-Tester-Regel je App?", "vor 15.01.", "In der Play-Console-Hilfe prüfen (von hier aus nicht erreichbar). Davon hängt ab, was eine Zusatz-App zum Start kosten würde."],
    ["Paketnamen und App-IDs", "bis 14.01.", "Dauerhaft ab dem ersten Upload; gleiche Namen wie beim Pilotbetrieb erlauben ihm das Update auf die Store-Version."],
    ["Desktop-App (Windows/Linux)", "offen", "Am 10.12. als Teil des Release beschlossen, aber in keinem Zeitplan. Im Release oder danach?"],
    ["Früherer Start?", "nach 22.02.", "Rutscht bis zum Produktionszugang nichts, ist Mitte März möglich."],
  ];
  od.forEach(([t, d, l], i) => {
    const y = 1.8 + i * 0.9;
    card(s, M, y, W - 2 * M, 0.78);
    txt(s, t, { x: M + 0.25, y: y + 0.08, w: 3.9, h: 0.62, fontSize: 14, bold: true, valign: "middle" });
    txt(s, d, { x: M + 4.2, y: y + 0.1, w: 1.3, h: 0.62, fontSize: 13, bold: true, color: K.coralDeep, valign: "middle" });
    txt(s, l, { x: M + 5.6, y: y + 0.1, w: W - 2 * M - 5.85, h: 0.62, fontSize: 12, color: K.dusk, valign: "middle" });
  });
  footnote(s, "Quellen: v02 vom 17.12.2026; Entscheidungslog bis 20.12.2026; Play-Console-Hilfe (12 Tester / 14 Tage, Kontowechsel) wie in v02 geprüft am 17.12.");

  await pres.writeFile({ fileName: OUT });
  await applyTheme(OUT, THEME);
  console.log("written " + OUT);
})();
