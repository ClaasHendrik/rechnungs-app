// M1 talk deck for Jens, 21.12.2026 – generator (pptxgenjs). P session.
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
  pres.title = "Kontor – Gesprächsgrundlage für Jens";
  pres.author = "Claas Coors";
  pres.company = "Coors Software";
  pres.theme = { headFontFace: "Arial", bodyFontFace: "Arial" };
  const C = pres.SchemeColor;
  const W = 13.333, H = 7.5, M = 0.6;
  const FOOT = "Kontor · Gesprächsgrundlage · 21.12.2026 · vertraulich";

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

  // ---------- 1 Title
  curSec = "Einstieg";
  sec(curSec);
  let s = slide("DARK", "Kontor – das Büro für Kleinunternehmen", "Stand, Ideen und Fragen");
  for (const [i, a] of ["kontor", "belege", "scanner", "zeiten", "einkauf", "termine"].entries()) await appTile(s, a, M + i * 1.05, 5.55, 0.8, false, true);
  txt(s, "Kontor by Coors Software · ein Unternehmen der CHC Solutions", { x: M, y: 6.6, w: 8, h: 0.4, fontSize: 13, color: K.frost });
  s.addNotes("Gesprächsgrundlage, kein Pitch. Ziel: Jens versteht den Stand, kann ihn weitertragen, und wir finden gemeinsam Ansätze, die wir selbst noch nicht sehen.");

  // ---------- 2 Agenda
  s = slide("CONTENT", "Agenda", "Elf kurze Punkte – Fragen jederzeit");
  const agenda = [
    ["MdUpdate", "Seit unserem letzten Gespräch"], ["MdApps", "Eine Haupt-App, fünf Zusatz-Apps"], ["MdSmartphone", "Das Büro in der Hosentasche"],
    ["MdFavorite", "Was Betriebe davon haben"], ["MdGroups", "Was „andere“ davon haben"], ["MdAccountBalance", "Was Steuerkanzleien davon haben"], ["MdInsights", "Der Start-Markt: Handwerk und Bau"],
    ["MdBrandingWatermark", "White Label: drei Optionen"], ["MdPeople", "Tester finden"], ["MdHandshake", "Wobei Du helfen könntest"], ["MdTimeline", "Der Weg zum Roll-Out"],
  ];
  for (const [i, [ic, t]] of agenda.entries()) {
    const col = i < 6 ? 0 : 1, row = i < 6 ? i : i - 6;
    const x = M + col * 6.1, y = 1.75 + row * 0.84;
    await dot(s, x, y, 0.66, i === 6 ? K.coral : K.midnight, ic);
    txt(s, [{ text: String(i + 1).padStart(2, "0") + "  ", options: { color: K.coralDeep, bold: true } }, { text: t }], { x: x + 0.9, y: y + 0.12, w: 5, h: 0.5, fontSize: 18, valign: "middle" });
  }

  // ---------- 3 Since 12.12.
  curSec = "Stand";
  sec(curSec);
  s = slide("CONTENT", "Seit unserem letzten Gespräch: von einer App zu sechs", "Gemessen am Stand vom 02.12.2026");
  bigStat(s, M, 1.85, 3.9, "1", "6", "Apps – Kontor plus fünf Zusatz-Apps, alle basierend auf einer gemeinsamen Datenbank im Gerät");
  bigStat(s, M + 4.1, 1.85, 3.9, "123", "585", "automatische Tests für Kontor, alle grün vor jeder Auslieferung – dazu eigene Tests je Zusatz-App");
  bigStat(s, M + 8.2, 1.85, 3.9, "0.9.1", "0.9.49", "Version von Kontor – 54 einzeln geprüfte Versionsstände seit dem 02.12. (Build 711 → 765)", K.coralDeep, 30);
  card(s, M, 4.15, 12.1, 2.35);
  await dot(s, M + 0.35, 4.5, 0.75, K.coral, "MdEuro");
  txt(s, [{ text: "Preis (aktueller Plan): 8 € im Monat", options: { bold: true, fontSize: 20, breakLine: true } },
    { text: "für Endnutzer, Haupt-App; 10 % Rabatt bei Jahreszahlung. Runde Preise ohne ,99 (17.12.), endgültige Zahl offen. Kostenlos starten mit 3 Kunden und je 3 Rechnungen.", options: { color: K.dusk } }], { x: M + 1.35, y: 4.45, w: 4.7, h: 1.9 });
  await dot(s, M + 6.35, 4.5, 0.75, K.midnight, "MdRocketLaunch");
  txt(s, [{ text: "Marktstart geplant: 31.03.2027", options: { bold: true, fontSize: 20, breakLine: true } },
    { text: "Google Play, mit etwa vier Wochen Puffer. Vorher: Funktionsstopp 29.01., geschlossener Test ab 01.02.", options: { color: K.dusk } }], { x: M + 7.35, y: 4.45, w: 4.6, h: 1.9 });

  // ---------- 4a New in Kontor since 02.12.
  s = slide("CONTENT", "Neu in Kontor seit dem 02.12.", "Eine Auswahl aus der Haupt-App – alles im Test, alles mit automatischen Tests abgesichert");
  const kNew = [
    ["MdMarkEmailRead", "E-Rechnung empfangen", "lesen, prüfen, verständlich anzeigen, drucken"],
    ["MdTableView", "DATEV-Format", "Export auf dem Gerät – Vorschau bis zum Testimport in einer Kanzlei"],
    ["MdGavel", "GoBD-Härtung", "nach externem Code-Review: Sperre, Prüfsumme, Storno, Protokoll"],
    ["MdRepeat", "Wiederkehrende Rechnungen", "Wartung, Pflege, Miete – Entwurf zum Termin"],
    ["MdConstruction", "Abschlag & Schluss", "Abschlags- und Schlussrechnungen für das Handwerk"],
    ["MdUploadFile", "Umstieg aus Excel/CSV", "Kunden, Artikel und alte Rechnungen übernehmen"],
    ["MdBackup", "Sicherungs-Assistent", "täglich automatisch, Ziel nach Wahl, auf Wunsch verschlüsselt"],
    ["MdCardGiftcard", "Kostenlose Version", "3 Kunden mit je 3 Rechnungen – ohne Zeitlimit"],
  ];
  for (const [i, [ic, t, d]] of kNew.entries()) {
    const col = i % 4, row = Math.floor(i / 4);
    const x = M + col * 3.05, y = 1.8 + row * 2.4;
    card(s, x, y, 2.85, 2.2);
    await dot(s, x + 0.25, y + 0.25, 0.65, i === 0 ? K.coral : K.midnight, ic);
    txt(s, [{ text: t, options: { bold: true, fontSize: 16, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 13 } }], { x: x + 0.25, y: y + 1.05, w: 2.4, h: 1.05 });
  }
  s.addNotes("Stand 02.12.: eine App, 123 Tests. Alles hier ist zwischen dem 02.12. und dem 20.12. dazugekommen (Builds 711–765). Quelle: decisions-log.");

  // ---------- 4 What's new
  s = slide("CONTENT", "Neu dazu: fünf Zusatz-Apps", "Eine Auswahl – alles im Test, alles mit automatischen Tests abgesichert");
  const news = [
    ["einkauf", "Einkauf & Lager", "Lieferanten, Bestellungen, Lieferantenrechnungen, Bestand in Packungen"],
    ["termine", "Termine", "Wochen- und Mitarbeiteransicht; „Erledigt“ legt den Rechnungsentwurf an"],
    ["scanner", "Scanner", "Foto oder PDF → Text-Vorschläge, die Kontor übernimmt"],
    ["belege", "Belege & Ausgaben", "jetzt eine eigene App; Daten liegen in Kontor"],
    ["zeiten", "Zeiten & Projekte", "eigene App; offene Stunden werden zum Rechnungsentwurf"],
    ["kontor", "Kontor (die Haupt-App)", "ordnet Lieferantenrechnungen der passenden Bestellung zu – der Nutzer bestätigt"],
  ];
  for (const [i, [a, t, d]] of news.entries()) {
    const col = i % 2, row = Math.floor(i / 2);
    const x = M + col * 6.15, y = 1.8 + row * 1.6;
    card(s, x, y, 5.95, 1.4);
    await appTile(s, a, x + 0.25, y + 0.25, 0.9, false);
    txt(s, [{ text: t, options: { bold: true, fontSize: 17, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 14 } }], { x: x + 1.4, y: y + 0.22, w: 4.35, h: 1.05 });
  }

  // ---------- 5 Suite (hub)
  curSec = "Suite";
  sec(curSec);
  s = slide("CONTENT", "Eine Haupt-App, fünf Zusatz-Apps", "Jeder Betrieb installiert nur, was er braucht – die Daten bleiben an einem Ort");
  const cx = 3.9, cy = 4.35;
  s.addShape(pres.shapes.OVAL, { x: cx - 2.15, y: cy - 2.15, w: 4.3, h: 4.3, fill: { color: K.white }, line: { color: K.line, width: 1, dashType: "dash" } });
  await appTile(s, "kontor", cx - 0.7, cy - 0.75, 1.4, false);
  txt(s, "Kontor · alle Daten", { x: cx - 1.2, y: cy + 0.7, w: 2.4, h: 0.35, fontSize: 12, bold: true, align: "center" });
  const ring = ["belege", "scanner", "zeiten", "einkauf", "termine"];
  for (const [i, a] of ring.entries()) {
    const ang = (-90 + i * 72) * Math.PI / 180, r = 2.15;
    const x = cx + r * Math.cos(ang) - 0.45, y = cy + r * Math.sin(ang) - 0.45;
    s.addShape(pres.shapes.LINE, { x: cx, y: cy, w: (x + 0.45) - cx, h: (y + 0.45) - cy, line: { color: K.frost, width: 1 }, flipH: false });
    await appTile(s, a, x, y, 0.9, false);
  }
  // re-draw centre on top of lines
  await appTile(s, "kontor", cx - 0.7, cy - 0.75, 1.4, false);
  const legend = [["Kontor", "Rechnungen, Angebote, Aufträge, Kunden, Zahlungen, E-Rechnung, Export"], ["Belege & Ausgaben", "Belege, Ausgaben, Kontoauszüge"],
    ["Scanner", "Papier und PDF lesen"], ["Zeiten & Projekte", "Arbeitszeit je Projekt, abrechnen"], ["Einkauf & Lager", "Bestellen, Lieferantenrechnungen, Bestand"], ["Termine", "Woche, Mitarbeiter, erledigt → Rechnung"]];
  const keys = ["kontor", "belege", "scanner", "zeiten", "einkauf", "termine"];
  for (const [i, [n, d]] of legend.entries()) {
    const y = 1.85 + i * 0.78;
    s.addShape(pres.shapes.OVAL, { x: 7.4, y: y + 0.1, w: 0.28, h: 0.28, fill: { color: APPS[keys[i]].color }, line: { color: APPS[keys[i]].color } });
    txt(s, [{ text: n, options: { bold: true, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 13 } }], { x: 7.85, y, w: 4.9, h: 0.72, fontSize: 15 });
  }

  // ---------- 6 Suite how it works
  s = slide("CONTENT", "So arbeiten die Apps zusammen", "Alles auf dem Gerät des Betriebs – nichts geht ohne seinen Willen in eine fremde Cloud. Wir erhalten nie Betriebsdaten.*");
  card(s, M, 1.8, 7.2, 4.45, K.white);
  txt(s, "Tablet oder Smartphone des Betriebs (Android zum Start, iOS folgt)", { x: M + 0.3, y: 1.95, w: 6, h: 0.4, fontSize: 14, color: K.dusk, bold: true });
  const mini = ["belege", "scanner", "zeiten", "einkauf", "termine"];
  for (const [i, a] of mini.entries()) await appTile(s, a, M + 0.35 + i * 1.35, 2.55, 0.85, false);
  for (let i = 0; i < 5; i++) s.addShape(pres.shapes.LINE, { x: M + 0.78 + i * 1.35, y: 3.45, w: 0, h: 0.55, line: { color: K.frost, width: 1.25, endArrowType: "triangle" } });
  s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: M + 0.35, y: 4.05, w: 6.5, h: 1.0, rectRadius: 0.1, fill: { color: K.midnight }, line: { color: K.coral, width: 2.5 } });
  await appTile(s, "kontor", M + 0.48, 4.13, 0.84, false);
  txt(s, [{ text: "Kontor", options: { bold: true, color: K.coralLight, fontSize: 18, breakLine: true } }, { text: "Haupt-App · eine Datenbank für alle Apps, geschützte Schnittstelle nur für unsere Apps", options: { color: K.frost, fontSize: 12 } }], { x: M + 1.5, y: 4.1, w: 5.25, h: 0.9, valign: "middle" });
  s.addShape(pres.shapes.LINE, { x: M + 3.6, y: 5.05, w: 0, h: 0.5, line: { color: K.coral, width: 1.5, endArrowType: "triangle" } });
  txt(s, "Sicherung (Ordner, USB, Cloud-Ordner nach Wahl) · Export an die Steuerberatung", { x: M + 0.35, y: 5.62, w: 6.6, h: 0.55, fontSize: 13, color: K.coralDeep, bold: true, align: "center" });
  const facts6 = [["MdWifiOff", "Kontor hat keine Internet-Berechtigung*", "wird bei jedem Build geprüft"], ["MdNoAccounts", "Kein Konto, kein Hersteller-Server", "wir sehen keine Kundendaten – nie"], ["MdExtension", "Jede Zusatz-App eine eigene App", "eigenes Symbol, eigener Store-Eintrag, gemeinsame Daten"], ["MdVerifiedUser", "Nur freie Lizenzen", "niemand kann Rechte am Code geltend machen"]];
  for (const [i, [ic, t, d]] of facts6.entries()) {
    const y = 1.85 + i * 1.2;
    await dot(s, 8.25, y, 0.7, i === 0 ? K.coral : K.midnight, ic);
    txt(s, [{ text: t, options: { bold: true, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 13 } }], { x: 9.15, y: y + 0.02, w: 3.6, h: 1.0, fontSize: 15 });
  }
  footnote(s, FN_NET);

  // ---------- 7 Mobile first
  curSec = "Mobil";
  sec(curSec);
  s = slide("CONTENT", "Das Büro in der Hosentasche", "Smartphone und Tablet sind das Hauptgerät – nicht der Zusatz zum PC");
  const scenes = [["MdLocalShipping", "Im Transporter", "Beleg fotografieren, bevor er im Fußraum verschwindet"], ["MdHomeWork", "Bei der Kundschaft", "Angebot zeigen und den Auftrag gleich erfassen"],
    ["MdSignalCellularOff", "Im Funkloch", "läuft komplett offline – die Nummern bleiben lückenlos"], ["MdKeyboard", "Abends am Schreibtisch", "Tablet mit Tastatur wird zum Arbeitsplatz"]];
  for (const [i, [ic, t, d]] of scenes.entries()) {
    const y = 1.8 + i * 1.18;
    card(s, M, y, 6.9, 1.02);
    await dot(s, M + 0.2, y + 0.16, 0.7, K.coral, ic);
    txt(s, [{ text: t, options: { bold: true, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 14 } }], { x: M + 1.1, y: y + 0.14, w: 5.6, h: 0.8, fontSize: 16 });
  }
  shot(s, "p01.png", 7.9, 1.75, 4.6, 540 / 1170);
  shot(s, "t01.png", 10.25, 2.9, 1.5, 1600 / 960);
  txt(s, "Gleiche App auf Smartphone und Tablet (Testdaten)", { x: 7.95, y: 6.6, w: 4.8, h: 0.3, fontSize: 11, color: K.dusk });

  // ---------- 8 Mobile first – why it matters
  s = slide("CONTENT", "Warum mobil zuerst?", "Die Zielgruppe hat das Smartphone immer dabei – einen PC meist nicht");
  const why = [["MdPhoneAndroid", "Das Gerät ist schon da", "keine Anschaffung, kein Einrichten eines Büro-PCs"], ["MdTouchApp", "Für einfache Bedienung gebaut", "große Schaltflächen, kurze Wege, bestehende Datensätze, wenig tippen"], ["MdTimer", "Erledigt, wo es anfällt", "Rechnung direkt nach dem Auftrag statt abends am Küchentisch"], ["MdCloudOff", "Unabhängig vom Netz", "Baustelle, Keller, Land – Arbeit geht immer weiter (Versand der Rechnung, z. B. per E-Mail-App, braucht Netz)"]];
  for (const [i, [ic, t, d]] of why.entries()) {
    const x = M + i * 3.05;
    card(s, x, 1.9, 2.85, 3.3);
    await dot(s, x + 0.3, 2.2, 0.85, i % 2 ? K.midnight : K.coral, ic);
    txt(s, [{ text: t, options: { bold: true, fontSize: 18, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 14 } }], { x: x + 0.3, y: 3.3, w: 2.3, h: 1.8 });
  }
  card(s, M, 5.5, 12.1, 1.05, K.midnight);
  txt(s, [{ text: "Zum Start: Android (Smartphone und Tablet). ", options: { bold: true, color: K.white } }, { text: "Datensicherung nach Wunsch auf USB, in einen lokalen Ordner oder einen Cloud-Ordner bekannter Anbieter nach Wahl des Betriebs – nach Bedarf verschlüsselt (individuelle Anbindung, z. B. per API, in Planung).", options: { color: K.frost } }], { x: M + 0.35, y: 5.6, w: 11.4, h: 0.85, fontSize: 15, valign: "middle" });

  // ---------- 9 Customer USPs overview
  curSec = "Nutzen";
  sec(curSec);
  s = slide("CONTENT", "Für Betriebe: fünf Versprechen und ein fairer Preis", "Keines steht über den anderen – zusammen machen sie Kontor aus");
  const usps = [["MdLock", "Die Daten bleiben im Betrieb", "kein Konto, keine fremden Server"], ["MdTouchApp", "Einfach vom ersten Tag an", "üben mit Übungsdaten, dann loslegen"], ["MdRule", "Regeln und Formate erledigt", "Pflichtangaben, E-Rechnung, Export"],
    ["MdHistory", "Alte Rechnungen kommen mit", "das Jahr ist vom ersten Tag an vollständig"], ["MdConstruction", "Passt zum Beruf", "acht kostenlose Branchenpakete"], ["MdSavings", "Fairer Preis", "rund 8 € im Monat, kostenlos starten"]];
  for (const [i, [ic, t, d]] of usps.entries()) {
    const col = i % 3, row = Math.floor(i / 3);
    const x = M + col * 4.07, y = 1.85 + row * 2.4;
    card(s, x, y, 3.87, 2.2, i === 5 ? K.midnight : K.white);
    await dot(s, x + 0.3, y + 0.3, 0.8, i === 5 ? K.coral : K.midnight, ic);
    txt(s, [{ text: (i < 5 ? "Versprechen " + (i + 1) : "Und:"), options: { fontSize: 11, color: i === 5 ? K.coralLight : K.coralDeep, bold: true, breakLine: true } },
      { text: t, options: { bold: true, fontSize: 17, breakLine: true, color: i === 5 ? K.white : K.midnight } }, { text: d, options: { fontSize: 13, color: i === 5 ? K.frost : K.dusk } }], { x: x + 1.25, y: y + 0.3, w: 2.45, h: 1.75 });
  }

  // ---------- 10 USP detail 1-3
  s = slide("CONTENT", "Versprechen 1–3 im Detail", "Daten, Bedienung, Vorschriften");
  const det1 = [["MdLock", "Die Daten bleiben im Betrieb", ["Kontor hat keine Internet-Berechtigung* und kann keine vertraulichen Daten versenden oder teilen, auch nicht aus Versehen", "kein Konto, kein Hersteller-Server, niemand außer dem Betrieb sieht die Kundschaft – die Datenkontrolle liegt komplett beim Betrieb", "Sicherung täglich automatisch – wohin der Betrieb will"]],
    ["MdTouchApp", "Einfach vom ersten Tag an", ["Kunden aus den Kontakten, Positionen aus der Preisliste, Rechnungsnummern automatisch", "aus dem Angebot wird mit wenigen Fingertipps oder Klicks die Rechnung", "erst mit Übungsdaten üben, dann mit echten Daten starten"]],
    ["MdRule", "Regeln und Formate erledigt", ["Pflichtangaben werden vor dem Abschließen geprüft", "E-Rechnung senden (ZUGFeRD, XRechnung) und empfangen", "abgeschlossene Rechnungen unveränderbar, Korrektur per Storno"]]];
  for (const [i, [ic, t, items]] of det1.entries()) {
    const x = M + i * 4.07;
    card(s, x, 1.85, 3.87, 4.4);
    await dot(s, x + 0.3, 2.1, 0.75, K.coral, ic);
    txt(s, t, { x: x + 0.3, y: 3.0, w: 3.3, h: 0.7, bold: true, fontSize: 18 });
    txt(s, items.map((b, j) => ({ text: b, options: { bullet: true, breakLine: j < items.length - 1 } })), { x: x + 0.3, y: 3.7, w: 3.35, h: 2.5, fontSize: 13, color: K.dusk, paraSpaceAfter: 4 });
  }
  footnote(s, FN_NET);

  // ---------- 11 USP detail 4-6
  s = slide("CONTENT", "Versprechen 4–5 und der Preis", "Umstieg, Branche, Kosten");
  const det2 = [["MdHistory", "Alte Rechnungen kommen mit", ["Nummern der bisherigen Rechnungen fortführen", "alte Rechnungen mit Foto, Betrag und Zahlungsstand erfassen", "Import aus Excel/CSV – auch sie landen im Export"]],
    ["MdConstruction", "Passt zum Beruf", ["acht Grundpakete: Brennholz, Handwerk, Hausmeister, Kosmetik, Design, IT, Unterricht, Reinigung", "Einheiten, typische Positionen, Texte – geladen statt abgetippt", "kostenlos (entschieden 12.12.)"]],
    ["MdSavings", "Fairer Preis", ["rund 8 € im Monat für die Haupt-App, runde Preise ohne ,99 – endgültige Zahl offen", "kostenlos starten: 3 Kunden mit je 3 Rechnungen", "nach dem Abo: lesen, PDF, Export und Sicherung bleiben immer möglich"]]];
  for (const [i, [ic, t, items]] of det2.entries()) {
    const x = M + i * 4.07;
    card(s, x, 1.85, 3.87, 4.75, i === 2 ? K.midnight : K.white);
    await dot(s, x + 0.3, 2.1, 0.75, i === 2 ? K.coral : K.midnight, ic);
    txt(s, t, { x: x + 0.3, y: 3.0, w: 3.3, h: 0.7, bold: true, fontSize: 18, color: i === 2 ? K.white : K.midnight });
    txt(s, items.map((b, j) => ({ text: b, options: { bullet: true, breakLine: j < items.length - 1 } })), { x: x + 0.3, y: 3.75, w: 3.35, h: 2.7, fontSize: 13, color: i === 2 ? K.frost : K.dusk, paraSpaceAfter: 6 });
  }

  // ---------- 11b Price comparison
  s = slide("CONTENT", "Fairer Preis im Vergleich", "Monatliche Listenpreise netto, Stand Dezember 2026 – vor externer Nutzung beim Anbieter prüfen");
  const prices = [["Kontor (8 € inkl. MwSt.)", 6.72], ["WISO MeinBüro Web XS (Jahresabo)", 9.00], ["Accountable Rechnungen Plus (Jahresabo)", 9.90], ["sevDesk „Rechnung“", 11.90], ["Lexware Office M", 12.90], ["Odoo Standard (US-$, je Nutzer)", 24.90], ["plancraft Business", 74.90], ["ToolTime Solo", 89.00]];
  s.addChart(pres.charts.BAR, [{ name: "€ netto / Monat", labels: prices.map(p => p[0]), values: prices.map(p => p[1]) }], {
    x: M, y: 1.75, w: 7.4, h: 4.6, barDir: "bar", catAxisOrientation: "maxMin", chartColors: [K.coral, K.dusk, K.dusk, K.dusk, K.dusk, K.frost, K.frost, K.frost],
    showValue: true, dataLabelPosition: "outEnd", dataLabelFormatCode: "#,##0.00 €", dataLabelFontSize: 12, dataLabelColor: K.midnight, dataLabelFontFace: "+mn-lt",
    catAxisLabelFontSize: 11, catAxisLabelColor: K.midnight, catAxisLabelFontFace: "+mn-lt", valAxisHidden: true, valGridLine: { style: "none" }, catGridLine: { style: "none" },
    showLegend: false, barGapWidthPct: 40, objectName: "Preisvergleich" });
  card(s, M + 7.7, 1.75, 4.4, 4.6, K.midnight);
  txt(s, "Im Grundpreis von Kontor", { x: M + 8.0, y: 1.95, w: 3.9, h: 0.5, bold: true, fontSize: 17, color: K.white });
  const incl = ["E-Rechnung senden und empfangen", "acht Branchenpakete, kostenlos", "offline, ohne Konto, ohne Hersteller-Server", "Export für die Kanzlei, DATEV-Format (Vorschau)", "kostenlos starten, ohne Zeitlimit"];
  txt(s, incl.map((b, j) => ({ text: b, options: { bullet: true, breakLine: j < incl.length - 1 } })), { x: M + 8.0, y: 2.55, w: 3.9, h: 2.4, fontSize: 14, color: K.frost, paraSpaceAfter: 6 });
  txt(s, [{ text: "Unser Anspruch: ", options: { bold: true, color: K.coralLight } }, { text: "die bessere App zum Einstieg – mehr Qualität für weniger Geld.", options: { color: K.white } }], { x: M + 8.0, y: 5.15, w: 3.9, h: 1.0, fontSize: 14 });
  footnote(s, "Preise laut Anbieterseiten (Accountable, Odoo) und Vergleichsportalen (u. a. trusted.de, norman.finance, kostenlose-erechnung.de); Kontor netto = 8 € / 1,19. Mehrere Anbieter haben auch einen kostenlosen Einstiegstarif. Funktionsumfang unterschiedlich.");
  s.addNotes("Claas 20.12.: Vergleich mit Wettbewerbspreisen, Kontor als „die bessere App zum Einstieg – höhere Qualität für weniger Geld“. Hinweis P: Die Qualitätsaussage ist als Anspruch formuliert, nicht als belegter Vergleich (Regel: keine unbelegten Vergleiche). Preise aus Drittquellen, teils widersprüchlich (HERO: 59–69 € je nach Quelle, deshalb weggelassen). Lexware Office S kann keine Rechnungen schreiben, daher M. sevDesk hat einen dauerhaft kostenlosen Tarif (3 Rechnungen/Monat).");

  // ---------- 11c Free plans
  s = slide("CONTENT", "Kostenlos einsteigen: im Markt üblich", "Gratis-Tarife und Testphasen im Vergleich – Stand Dezember 2026, vor externer Nutzung prüfen");
  const fp = [
    ["Kontor", "0 €", "3 Kunden mit je 3 Rechnungen – ohne Zeitlimit; Angebote, Aufträge, Export und Sicherung ohne Grenze", true],
    ["sevDesk Free", "0 €", "bis zu 3 Rechnungen bzw. E-Rechnungen pro Monat, dauerhaft", false],
    ["Accountable „Rechnungen Free“", "0 €", "App auf dem Smartphone, 1 Bankkonto; Grenzen laut Anbieterseite prüfen", false],
    ["Odoo „One App Free“", "0 €", "eine App, beliebig viele Nutzer, in der Odoo-Cloud", false],
    ["Papierkram", "ab 0 €", "kostenloser Einstieg, Bezahltarif ab 9,90 € – Grenzen prüfen", false],
    ["Lexware Office · WISO MeinBüro", "Test", "kein Gratis-Tarif: 30 Tage (Lexware) bzw. 14 Tage (WISO) zum Testen", false],
  ];
  for (const [i, [n, big, d, hi]] of fp.entries()) {
    const col = i % 3, row = Math.floor(i / 3), x = M + col * 4.07, y = 1.8 + row * 2.2;
    card(s, x, y, 3.87, 2.0, hi ? K.midnight : K.white);
    txt(s, big, { x: x + 0.3, y: y + 0.2, w: 1.6, h: 0.6, fontSize: 28, bold: true, color: hi ? K.coralLight : K.coralDeep, valign: "middle" });
    txt(s, [{ text: n, options: { bold: true, breakLine: true, color: hi ? K.white : K.midnight } }, { text: d, options: { color: hi ? K.frost : K.dusk, fontSize: 12 } }], { x: x + 0.3, y: y + 0.85, w: 3.3, h: 1.1, fontSize: 14 });
  }
  card(s, M, 6.25, 12.1, 0.7, K.sunken);
  txt(s, [{ text: "Unterschied bei Kontor: ", options: { bold: true } }, { text: "kein Konto, keine Cloud, alle Funktionen schon in der Gratis-Version – begrenzt ist nur die Zahl der Kunden und Rechnungen." }], { x: M + 0.3, y: 6.25, w: 11.5, h: 0.7, fontSize: 13, valign: "middle" });
  s.addNotes("Quellen: Anbieterseiten (sevDesk via Vergleichsportale, Accountable, Odoo) und Vergleichsportale – siehe docs/investor/quellen/CHC-KON-Quellen-Wettbewerbspreise. Ehrlicher Hinweis (P): sevDesk Free erlaubt 3 Rechnungen pro Monat dauerhaft – auf ein Jahr gesehen mehr als Kontors 3 × 3 insgesamt. Unser Vorteil ist der Funktionsumfang ohne Konto/Cloud, nicht die Menge.");

  // ---------- 12 Stakeholders map
  s = slide("CONTENT", "Was andere davon haben", "Der Betrieb steht im Zentrum – alle Stakeholder profitieren, z. B. durch saubere Daten");
  const hx = 4.0, hy = 4.05;
  s.addShape(pres.shapes.OVAL, { x: hx - 1.05, y: hy - 1.05, w: 2.1, h: 2.1, fill: { color: K.midnight }, line: { color: K.midnight } });
  s.addImage({ data: await icon("MdStorefront", K.white), x: hx - 0.4, y: hy - 0.7, w: 0.8, h: 0.8 });
  txt(s, "Betrieb mit Kontor", { x: hx - 1, y: hy + 0.15, w: 2, h: 0.5, fontSize: 13, bold: true, color: K.white, align: "center" });
  const st = [["MdPerson", "Privatkundschaft", K.lime], ["MdBusiness", "Firmenkunden", K.sky], ["MdAccountBalance", "Öffentliche Auftraggeber", K.purple],
    ["MdLocalShipping", "Lieferanten", K.orange], ["MdBadge", "Mitarbeitende", K.cherry], ["MdCalculate", "Steuerberatung", K.coral]];
  for (const [i, [ic, t, col]] of st.entries()) {
    const ang = (-90 + i * 60) * Math.PI / 180, r = 2.0;
    const x = hx + r * Math.cos(ang), y = hy + r * Math.sin(ang);
    s.addShape(pres.shapes.LINE, { x: Math.min(hx, x), y: Math.min(hy, y), w: Math.abs(x - hx), h: Math.abs(y - hy), line: { color: K.frost, width: 1 }, flipH: (x < hx) !== (y < hy) ? true : false });
  }
  for (const [i, [ic, t, col]] of st.entries()) {
    const ang = (-90 + i * 60) * Math.PI / 180, r = 2.0;
    const x = hx + r * Math.cos(ang), y = hy + r * Math.sin(ang);
    await dot(s, x - 0.4, y - 0.4, 0.8, col, ic, K.midnight);
    txt(s, t, { x: x - 1.1, y: y + 0.42, w: 2.2, h: 0.35, fontSize: 12, bold: true, align: "center" });
  }
  s.addShape(pres.shapes.OVAL, { x: hx - 1.05, y: hy - 1.05, w: 2.1, h: 2.1, fill: { color: K.midnight }, line: { color: K.midnight } });
  s.addImage({ data: await icon("MdStorefront", K.white), x: hx - 0.4, y: hy - 0.7, w: 0.8, h: 0.8 });
  txt(s, "Betrieb mit Kontor", { x: hx - 1, y: hy + 0.15, w: 2, h: 0.5, fontSize: 13, bold: true, color: K.white, align: "center" });
  const stTxt = [["Privatkundschaft", "klare Rechnungen, Angebote vor Ort; Arbeitskosten getrennt ausweisbar; niedrige Hürden bei digitalen Anforderungen"], ["Firmenkunden", "E-Rechnung, von der Buchhaltung direkt einlesbar"], ["Öffentliche Auftraggeber", "XRechnung mit Leitweg-ID"],
    ["Lieferanten", "empfangene E-Rechnungen lesbar, der jeweiligen Bestellung automatisch vorgeschlagen – der Betrieb bestätigt"], ["Mitarbeitende", "Termine und Arbeitszeiten im Blick; Urlaub und Krankheit: geplant"], ["Steuerberatung", "eine vollständige, konsistente Lieferung je Zeitraum – mehr auf den nächsten Seiten"]];
  for (const [i, [t, d]] of stTxt.entries()) {
    txt(s, [{ text: t, options: { bold: true, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 12 } }], { x: 7.75, y: 1.8 + i * 0.8, w: 5.2, h: 0.78, fontSize: 14 });
  }

  // ---------- 13 Stakeholders: why it matters now (e-invoice)
  s = slide("CONTENT", "Warum jetzt: E-Rechnung für jeden Betrieb – und mehr folgt", "§ 14 UStG in der Fassung des Wachstumschancengesetzes");
  const tl = [["2025", "Empfangen", "Seit 1. Januar muss jeder Betrieb E-Rechnungen annehmen können – Kleinunternehmer eingeschlossen."], ["2027", "Senden ab 800.000 €", "Pflicht zum Ausstellen für Betriebe über 800.000 € Vorjahresumsatz."], ["2028", "Senden für alle", "Alle übrigen Betriebe; Kleinunternehmer nach § 19 UStG sind vom Ausstellen ausgenommen."]];
  s.addShape(pres.shapes.LINE, { x: M + 0.5, y: 2.55, w: 11.1, h: 0, line: { color: K.frost, width: 2 } });
  for (const [i, [y_, t, d]] of tl.entries()) {
    const x = M + i * 4.07;
    s.addShape(pres.shapes.OVAL, { x: x + 0.3, y: 2.3, w: 0.5, h: 0.5, fill: { color: i === 0 ? K.coral : K.midnight }, line: { color: K.white, width: 2 } });
    txt(s, y_, { x: x + 0.3, y: 1.72, w: 2, h: 0.55, fontSize: 30, bold: true, color: i === 0 ? K.coralDeep : K.midnight, valign: "middle" });
    card(s, x, 3.15, 3.87, 2.2);
    txt(s, [{ text: t, options: { bold: true, fontSize: 18, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 14 } }], { x: x + 0.3, y: 3.35, w: 3.3, h: 1.9 });
  }
  card(s, M, 5.6, 12.1, 0.95, K.midnight);
  txt(s, [{ text: "Papier, Word und Excel erfüllen das nicht. ", options: { bold: true, color: K.white } }, { text: "Das betrifft Betriebe, ihre Kunden, Lieferanten – und die Kanzleien, die die Daten bekommen.", options: { color: K.frost } }], { x: M + 0.35, y: 5.65, w: 11.4, h: 0.85, fontSize: 15, valign: "middle" });

  // ---------- 14 Tax advisors 1: the package
  curSec = "Steuerberatung";
  sec(curSec);
  s = slide("CONTENT", "Für Kanzleien: eine Lieferung, alles drin", "Jeden Monat, jedes Quartal oder jedes Jahr dieselbe saubere Übergabe");
  const steps = [["MdDateRange", "Zeitraum wählen", "Monat, Quartal oder Jahr"], ["MdFactCheck", "Vollständigkeit prüfen", "Entwürfe, Nummernlücken, offene Posten, fehlende Kontoauszüge – Hinweise zuerst"], ["MdSend", "Paket senden", "per E-Mail, USB-Stick oder Cloud-Ordner, den der Mandant wählt"]];
  for (const [i, [ic, t, d]] of steps.entries()) {
    const y = 1.85 + i * 1.6;
    await dot(s, M, y, 0.85, K.coral, ic);
    txt(s, [{ text: (i + 1) + "  " + t, options: { bold: true, fontSize: 18, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 14 } }], { x: M + 1.1, y: y, w: 4.3, h: 1.3 });
    if (i < 2) s.addShape(pres.shapes.LINE, { x: M + 0.42, y: y + 0.95, w: 0, h: 0.55, line: { color: K.frost, width: 1.5, endArrowType: "triangle" } });
  }
  card(s, 6.4, 1.85, 6.33, 4.75);
  s.addImage({ data: await icon("MdFolderZip", K.coral), x: 6.7, y: 2.05, w: 0.6, h: 0.6 });
  txt(s, "Inhalt des Pakets (eine ZIP-Datei)", { x: 7.45, y: 2.12, w: 5, h: 0.5, bold: true, fontSize: 16, valign: "middle" });
  const zip = [["Rechnungen und Stornos", "CSV + PDF/E-Rechnung"], ["Zahlungseingänge, auch Teil- und Abschlagszahlungen", "CSV"], ["Summen nach Steuersatz und Zeitraum", "CSV"], ["Empfangene E-Rechnungen", "Original (XML/ZUGFeRD)"], ["Belege und Ausgaben mit Foto, Kontoauszüge", "CSV + Bild"], ["Buchungsdaten", "DATEV-Format (Vorschau)"]];
  for (const [i, [a, b]] of zip.entries()) {
    const y = 2.85 + i * 0.6;
    s.addShape(pres.shapes.LINE, { x: 6.7, y: y - 0.06, w: 5.75, h: 0, line: { color: K.line, width: 0.75 } });
    txt(s, a, { x: 6.7, y, w: 3.6, h: 0.5, fontSize: 13 });
    txt(s, b, { x: 10.3, y, w: 2.2, h: 0.5, fontSize: 12, color: K.coralDeep, bold: true, align: "right" });
  }

  // ---------- 15 Tax advisors 2: before/after + order
  s = slide("CONTENT", "Für Kanzleien: weniger Nachfragen, weniger Abtippen", "Was sich für die Kanzlei ändert – und was eingebaut ist");
  const ba = [["Belege im Schuhkarton, Rechnungen in Word", "eine Datei je Zeitraum, immer gleich aufgebaut"], ["Abtippen und Nachfragen", "Import ohne Abtippen (CSV, DATEV-Format)"], ["fehlende Nummern, nachträglich geänderte Rechnungen", "lückenlos, unverändert, Storno statt Löschen"], ["Rückfrage per Telefon, Antwort nach Tagen", "Mandant reicht den Beleg per Foto aus der App nach"]];
  txt(s, "Vorher", { x: M, y: 1.8, w: 3.4, h: 0.4, bold: true, color: K.dusk });
  txt(s, "Mit Kontor", { x: M + 3.8, y: 1.8, w: 3.4, h: 0.4, bold: true, color: K.coralDeep });
  for (const [i, [a, b]] of ba.entries()) {
    const y = 2.25 + i * 1.05;
    card(s, M, y, 3.4, 0.9, K.sunken);
    txt(s, a, { x: M + 0.2, y: y + 0.1, w: 3.0, h: 0.7, fontSize: 13, color: K.dusk, valign: "middle" });
    s.addImage({ data: await icon("MdArrowForward", K.coral), x: M + 3.47, y: y + 0.27, w: 0.36, h: 0.36 });
    card(s, M + 3.9, y, 3.4, 0.9);
    txt(s, b, { x: M + 4.1, y: y + 0.1, w: 3.0, h: 0.7, fontSize: 13, valign: "middle" });
  }
  card(s, 8.25, 1.8, 4.48, 4.8, K.midnight);
  txt(s, "Eingebaut", { x: 8.55, y: 2.0, w: 3.9, h: 0.45, bold: true, fontSize: 18, color: K.white });
  const built = ["Pflichtangaben nach § 14 Abs. 4 UStG vor dem Abschluss geprüft", "§ 19, 19 % und 7 %, § 13b, steuerfrei", "abgeschlossene Rechnungen unveränderbar, Korrektur per Storno", "Export-Protokoll mit Prüfsumme", "E-Rechnung geprüft mit dem Mustang-Validator (EN 16931, KoSIT-Regeln)"];
  txt(s, built.map((b, j) => ({ text: b, options: { bullet: true, breakLine: j < built.length - 1 } })), { x: 8.55, y: 2.5, w: 3.95, h: 2.9, fontSize: 13, color: K.frost, paraSpaceAfter: 6 });
  txt(s, [{ text: "Offen: ", options: { bold: true, color: K.coralLight } }, { text: "Testimport des DATEV-Formats in einer Kanzlei – bis dahin als Vorschau gekennzeichnet.", options: { color: K.white } }], { x: 8.55, y: 5.45, w: 3.95, h: 1.0, fontSize: 13 });

  // ---------- 15a Market: size
  curSec = "Markt";
  sec(curSec);
  s = slide("CONTENT", "Der Markt: rund 830.000 kleine Handwerksbetriebe", "Unsere Zielgruppe: Handwerk und Bau mit weniger als 10 Beschäftigten – viele noch auf Papier");
  const funnel = [
    ["rund 1 Mio.", "Handwerksbetriebe in Deutschland", "ZDH, Stand 2025", 1.0, K.dusk],
    ["rund 830.000", "davon unter 10 Beschäftigte – unsere Zielgruppe", "ZDH: rund 80 % der Betriebe haben weniger als 10 Beschäftigte", 0.8, K.coral],
    ["Ausbau", "das Ausbaugewerbe ist die größte Gruppe im Handwerk", "Destatis, Handwerkszählung 2024 – Bau-Anteil in Zahlen folgt", 0.55, K.midnight],
  ];
  for (const [i, [big, t, src, f, col]] of funnel.entries()) {
    const y = 1.85 + i * 1.5, w = 7.2 * f;
    s.addShape(pres.shapes.ROUNDED_RECTANGLE, { x: M, y, w, h: 1.25, rectRadius: 0.12, fill: { color: col }, line: { color: col } });
    txt(s, big, { x: M + 0.3, y, w: w - 0.4, h: 1.25, fontSize: i === 2 ? 26 : 32, bold: true, color: K.white, valign: "middle" });
    txt(s, [{ text: t, options: { bold: true, breakLine: true } }, { text: src, options: { color: K.dusk, fontSize: 12 } }], { x: M + 7.45, y: y + 0.12, w: 4.6, h: 1.1, fontSize: 15 });
  }
  card(s, M, 6.35, 12.1, 0.55, K.sunken);
  txt(s, [{ text: "Dazu: ", options: { bold: true } }, { text: "30 % der Handwerksbetriebe machen ihre Buchhaltung noch mit Stift und Zettel (HERO-Studie) – und ab 2028 gilt die E-Rechnungspflicht im B2B für alle außer Kleinunternehmern." }], { x: M + 0.3, y: 6.38, w: 11.6, h: 0.5, fontSize: 13, valign: "middle" });
  s.addNotes("Quellen: ZDH Zeitreihen (Betriebe 2025 = 1.038.126, Fortschreibung – auf der Folie bewusst gerundet); ZDH Verteilung nach Beschäftigtengrößenklassen 2021; Destatis Pressemitteilung PD26_143 (April 2026); HERO-Studie via Handwerksblatt. Achtung: ZDH zählt eingetragene Betriebe (Handwerksrolle); die Destatis-Handwerkszählung zählt nur wirtschaftlich aktive Unternehmen und kommt auf eine deutlich kleinere Zahl – noch zu prüfen.");

  // ---------- 15b Market: what 0.1 / 1 / 2 % mean
  s = slide("CONTENT", "Was 0,1 %, 1 % und 2 % bedeuten würden", "Rechenbeispiel, keine Prognose – Anteil an rund 830.000 Zielbetrieben × rund 8 € im Monat");
  const sc = [
    ["0,1 %", "rund 830", "6.600 €", "4.700 €", "Firma gründen, Support-Abläufe, Steuerberatung für uns selbst", K.white, K.midnight],
    ["1 %", "rund 8.300", "66.000 €", "47.000 €", "Support-Team, lokale KI als Hilfe für den Support, erste Mitarbeitende, Finanzierung", K.midnight, K.white],
    ["2 %", "rund 16.600", "133.000 €", "95.000 €", "größeres Team, iPhone/iPad, weitere Länder (DACH)", K.white, K.midnight],
  ];
  for (const [i, [pct, users, gross, net, dec, fill, fg]] of sc.entries()) {
    const x = M + i * 4.07, dark = fill === K.midnight;
    card(s, x, 1.8, 3.87, 4.6, fill);
    txt(s, pct, { x: x + 0.3, y: 1.95, w: 3.3, h: 0.7, fontSize: 36, bold: true, color: dark ? K.coralLight : K.coralDeep });
    txt(s, [{ text: users, options: { bold: true, fontSize: 22, color: fg, breakLine: true } }, { text: "zahlende Betriebe", options: { fontSize: 12, color: dark ? K.frost : K.dusk } }], { x: x + 0.3, y: 2.7, w: 3.3, h: 0.75 });
    txt(s, [{ text: gross + " / Monat", options: { bold: true, fontSize: 17, color: fg, breakLine: true } }, { text: "brutto, inkl. MwSt.", options: { fontSize: 12, color: dark ? K.frost : K.dusk, breakLine: true } },
      { text: "≈ " + net + " / Monat", options: { bold: true, fontSize: 17, color: fg, breakLine: true } }, { text: "netto nach MwSt. und 15 % Google-Gebühr", options: { fontSize: 12, color: dark ? K.frost : K.dusk } }], { x: x + 0.3, y: 3.5, w: 3.3, h: 1.5 });
    txt(s, [{ text: "Dann zu entscheiden: ", options: { bold: true } }, { text: dec }], { x: x + 0.3, y: 5.15, w: 3.3, h: 1.15, fontSize: 12, color: dark ? K.frost : K.dusk });
  }
  card(s, M, 6.55, 12.1, 0.45, K.sunken);
  txt(s, "Basis: rund 830.000 Handwerksbetriebe mit weniger als 10 Beschäftigten (ZDH). 1 % im ersten Jahr wäre der beste Fall; zahlende Betriebe sind weniger als Nutzer (kostenlose Version).", { x: M + 0.3, y: 6.57, w: 11.6, h: 0.42, fontSize: 11, color: K.dusk, valign: "middle" });
  s.addNotes("Netto je Abo: 8 € / 1,19 = 6,72 € ohne MwSt.; minus 15 % Google-Servicegebühr für Abos = ≈ 5,71 €. Jahreswerte netto: 0,1 % ≈ 57.000 €, 1 % ≈ 570.000 €, 2 % ≈ 1,1 Mio. €. Bewusst gerundet, Basis bewusst nur die Zielgruppe unter 10 Beschäftigten (Claas 20.12.). Kosten (Support, KI, Team, Steuern) sind nicht abgezogen. Für Investoren führt der niedrige Fall.");

  // ---------- 16 White label: three ways
  curSec = "White Label";
  sec(curSec);
  s = slide("CONTENT", "White Label: drei Optionen, über die wir sprechen können", "Deine Idee vom Dezember – noch nicht durchgerechnet, bewusst ohne Preise");
  const wl = [["MdRecommend", "A · Empfehlen", "Die Kanzlei empfiehlt Kontor ihren Mandanten.", ["Musterexport zum Testen, Mandanten-Flyer", "Einrichtung auf Wunsch durch chc-advisory", "Preis je nach Aufwand und Nutzen"], K.white],
    ["MdHandshake", "B · Gemeinsame Edition", "„Kontor – empfohlen von Kanzlei X“ oder „Xyz – eine App von Kanzlei H“", ["Name/Logo der Kanzlei in App und Export", "Kontenwünsche der Kanzlei voreingestellt", "für uns: mittlerer Aufwand"], K.white],
    ["MdStars", "C · Eigene Marke", "Die App erscheint unter dem Namen der Kanzlei – „Xyz – eine App von Kanzlei H“, inkl. individueller Funktionen.", ["eigener Name, eigene Funktionen, eigene Farben", "eigener Store-Eintrag oder eigene Verteilung", "für uns: höchster Aufwand, technisch zu klären"], K.white]];
  for (const [i, [ic, t, lead, items]] of wl.entries()) {
    const x = M + i * 4.07;
    card(s, x, 1.85, 3.87, 4.75);
    await dot(s, x + 0.3, 2.1, 0.8, i === 1 ? K.coral : K.midnight, ic);
    txt(s, [{ text: t, options: { bold: true, fontSize: 19, breakLine: true } }, { text: lead, options: { color: K.dusk, fontSize: 13 } }], { x: x + 0.3, y: 3.05, w: 3.3, h: 1.35 });
    txt(s, items.map((b, j) => ({ text: b, options: { bullet: true, breakLine: j < items.length - 1 } })), { x: x + 0.3, y: 4.5, w: 3.35, h: 1.95, fontSize: 13, paraSpaceAfter: 6 });
  }

  // ---------- 17 White label: questions for pricing
  s = slide("CONTENT", "Was wir für ein Preismodell klären müssten", "Fragen, keine Antworten – gern gemeinsam, wie am 03.12. besprochen");
  const q = [["MdPayments", "Wer zahlt?", "die Kanzlei, der Mandant oder beide? Wie wird der Preis auf die Mandantschaft umgelegt? Was ist der Nutzen der Kanzlei, in Zahlen?"], ["MdStackedBarChart", "Wie wird abgerechnet?", "je Mandant, je Kanzlei, gestaffelt?"], ["MdSupportAgent", "Was ist enthalten?", "Einrichtung, Schulung, Unterstützung – von wem?"],
    ["MdMap", "Exklusiv?", "regional oder je Kanzlei – oder bewusst offen für alle? Individuelle Preise oder Standardangebot?"], ["MdLock", "Daten", "bleiben beim Mandanten – auch nicht bei der Kanzlei, nur per Export. Vorteil oder Hürde? Andere Funktionen für eine „andere App“?"], ["MdBalance", "Fair für den Betrieb", "zahlt der Mandant über die Kanzlei gleich viel wie im Store?"]];
  for (const [i, [ic, t, d]] of q.entries()) {
    const col = i % 2, row = Math.floor(i / 2);
    const x = M + col * 6.15, y = 1.85 + row * 1.6;
    card(s, x, y, 5.95, 1.4);
    await dot(s, x + 0.25, y + 0.3, 0.8, K.midnight, ic);
    txt(s, [{ text: t, options: { bold: true, fontSize: 17, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 14 } }], { x: x + 1.3, y: y + 0.25, w: 4.5, h: 1.0 });
  }

  // ---------- 18 Testers
  curSec = "Tester";
  sec(curSec);
  s = slide("CONTENT", "Tester finden: zwei Gruppen, ein Pflichttermin", "Google verlangt für neue Entwicklerkonten einen geschlossenen Test vor dem Marktstart");
  const tg = [["MdCalculate", "Steuerberaterinnen und Steuerberater", ["prüfen, was aus der App herauskommt – und was sie wirklich brauchen", "zeigen, wie ihre Mandanten denken"], K.coral],
    ["MdConstruction", "Betriebe aus der Mandantschaft", ["Handwerk und ähnliche Betriebe – genau unsere Zielgruppe", "nutzen Kontor im Alltag"], K.midnight]];
  for (const [i, [ic, t, items, col]] of tg.entries()) {
    const x = M + i * 3.3;
    card(s, x, 1.85, 3.1, 3.3);
    await dot(s, x + 0.3, 2.1, 0.8, col, ic);
    txt(s, t, { x: x + 0.3, y: 3.0, w: 2.6, h: 0.75, bold: true, fontSize: 16 });
    txt(s, items.map((b, j) => ({ text: b, options: { bullet: true, breakLine: j < items.length - 1 } })), { x: x + 0.3, y: 3.75, w: 2.6, h: 1.35, fontSize: 13, color: K.dusk, paraSpaceAfter: 4 });
  }
  card(s, 7.3, 1.85, 5.43, 3.3, K.midnight);
  txt(s, [{ text: "12+", options: { fontSize: 54, bold: true, color: K.coralLight } }, { text: "  Tester", options: { fontSize: 20, color: K.white } }], { x: 7.6, y: 2.0, w: 4.9, h: 1.0, valign: "middle" });
  txt(s, [{ text: "14 Tage ohne Unterbrechung im geschlossenen Test", options: { color: K.white, breakLine: true } }, { text: "Unser Ziel: 20 und mehr, dazu 5 in Reserve – Start 01.02.2027", options: { color: K.frost } }], { x: 7.6, y: 3.05, w: 4.9, h: 1.9, fontSize: 15 });
  const ph = [["jetzt", "Testrunden mit Pilotbetrieb und Testern"], ["ab 01.01.", "Alltag: Pilotbetrieb geht live"], ["01.–15.02.", "geschlossener Test bei Google"], ["bis 31.03.", "Rückmeldungen laufen weiter"]];
  s.addShape(pres.shapes.LINE, { x: M + 0.2, y: 5.6, w: 11.7, h: 0, line: { color: K.frost, width: 2 } });
  for (const [i, [d, t]] of ph.entries()) {
    const x = M + i * 3.05;
    s.addShape(pres.shapes.OVAL, { x: x + 0.05, y: 5.45, w: 0.3, h: 0.3, fill: { color: i === 2 ? K.coral : K.midnight }, line: { color: K.white, width: 1.5 } });
    txt(s, [{ text: d, options: { bold: true, breakLine: true } }, { text: t, options: { color: K.dusk, fontSize: 12 } }], { x: x + 0.45, y: 5.35, w: 2.55, h: 0.9, fontSize: 14 });
  }

  // ---------- 19 Where you could help
  curSec = "Zusammenarbeit";
  sec(curSec);
  s = slide("CONTENT", "Wobei Du helfen könntest", "Wenn die Kanzlei zufrieden ist, sinkt die Hürde für den Betrieb noch weiter");
  const help = [["MdPeople", "Tester", "aus Kanzleien und Mandantschaft"], ["MdFactCheck", "Ausgabe prüfen", "Paket und DATEV-Testimport aus Kanzleisicht"], ["MdHub", "Netzwerk", "Kolleginnen, Kollegen, weitere Gruppen"], ["MdBrandingWatermark", "White Label", "gemeinsam durchdenken"], ["MdEuro", "Preismodell", "wie am 03.12. verabredet"]];
  for (const [i, [ic, t, d]] of help.entries()) {
    const x = M + i * 2.44;
    s.addShape(pres.shapes.OVAL, { x: x + 0.27, y: 1.95, w: 1.7, h: 1.7, fill: { color: i === 0 ? K.coral : K.midnight }, line: { color: i === 0 ? K.coral : K.midnight } });
    s.addImage({ data: await icon(ic, K.white), x: x + 0.72, y: 2.4, w: 0.8, h: 0.8 });
    txt(s, [{ text: t, options: { bold: true, fontSize: 17, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 13 } }], { x, y: 3.85, w: 2.24, h: 1.2, align: "center" });
  }
  card(s, M, 5.35, 12.1, 1.2, K.white);
  txt(s, [{ text: "Gemeinsamer Nenner: ", options: { bold: true, color: K.coralDeep } }, { text: "Die Mandanten der Kanzleien sind unsere Nutzer. Was die Kanzlei an Klärungsaufwand spart, macht dem Betrieb den Einstieg leichter – und umgekehrt. „Alle so zufrieden wie möglich“ ist das Prinzip hinter Kontor." }], { x: M + 0.35, y: 5.45, w: 11.4, h: 1.0, fontSize: 15, valign: "middle" });

  // ---------- 20 Timeline
  curSec = "Weg";
  sec(curSec);
  s = slide("CONTENT", "Der Weg zum Roll-Out", "Die wichtigsten Prüfpunkte – die kritische Kette läuft über Abo, Store-Eintrag und 20 Tester");
  const gates = [["01.01.", "Pilotbetrieb live", "Rechnung 2027-001"], ["14.01.", "Paketname und Signatur", "dauerhaft ab dem 1. Upload"], ["15.01.", "Konto verifiziert", "Testphase entschieden"], ["29.01.", "Funktionsstopp", "alles gebaut, Abo getestet"], ["01.02.", "Geschlossener Test", "12+ Tester, 14 Tage"],
    ["22.02.", "Freigabe Google", "Produktionszugang"], ["26.02.", "Release-Kandidat", "Rechtstexte final"], ["26.03.", "Go / No-Go", "Release geprüft und bereit"], ["31.03.", "Marktstart", "Google Play"]];
  s.addShape(pres.shapes.LINE, { x: M, y: 3.6, w: 12.1, h: 0, line: { color: K.midnight, width: 2.5 } });
  for (const [i, [d, t, sub]] of gates.entries()) {
    const x = M + 0.05 + i * 1.36;
    const crit = [3, 4, 5, 8].includes(i);
    s.addShape(pres.shapes.DIAMOND, { x: x + 0.38, y: 3.4, w: 0.4, h: 0.4, fill: { color: crit ? K.coral : K.midnight }, line: { color: K.white, width: 1.5 } });
    const up = i % 2 === 0;
    txt(s, [{ text: d, options: { bold: true, fontSize: 16, color: crit ? K.coralDeep : K.midnight, breakLine: true } }, { text: t, options: { bold: true, fontSize: 11, breakLine: true } }, { text: sub, options: { fontSize: 10, color: K.dusk } }],
      { x: x - 0.12, y: up ? 1.95 : 4.0, w: 1.4, h: 1.35, align: "center", valign: up ? "bottom" : "top" });
  }
  card(s, M, 5.6, 12.1, 0.95, K.white);
  txt(s, [{ text: "Koralle = kritische Kette. ", options: { bold: true, color: K.coralDeep } }, { text: "Jede Woche Verzug dort verschiebt den Marktstart. Puffer heute: etwa vier Wochen. Daten für Googles Prüfungen sind Planwerte." }], { x: M + 0.35, y: 5.65, w: 11.4, h: 0.85, fontSize: 14, valign: "middle" });

  // ---------- 21 Further ideas
  s = slide("CONTENT", "Weitere Ideen – bewusst noch nicht durchgerechnet", "Für später; hier nur, damit Du das Bild hast");
  const ideas = [["MdStorefront", "Franchise-Systeme", "Partnerbetriebe nutzen Kontor; eine zentrale Auswertung führt die Daten der „Satelliten-Apps“ zusammen.", "Idee · keine Marktrecherche bisher"],
    ["MdAccountBalance", "Bank", "Kontoauszüge direkt von der Bank holen, Zahlungen automatisch zuordnen – der einzige Teil, der online ginge, nach Wahl des Nutzers.", "geparkt"],
    ["MdBadge", "Personal", "Arbeitszeit, Urlaub, Übergabe an die Lohnabrechnung (Lohn selbst über Partner).", "Idee"],
    ["MdRoute", "Fahrer-App", "Lieferungen unterwegs: heutige Touren, Bestätigung vor Ort.", "Idee"]];
  for (const [i, [ic, t, d, tag]] of ideas.entries()) {
    const col = i % 2, row = Math.floor(i / 2);
    const x = M + col * 6.15, y = 1.85 + row * 2.4;
    card(s, x, y, 5.95, 2.2, i === 0 ? K.white : K.sunken);
    await dot(s, x + 0.3, y + 0.3, 0.8, i === 0 ? K.coral : K.dusk, ic);
    txt(s, [{ text: t, options: { bold: true, fontSize: 18, breakLine: true } }, { text: d, options: { color: K.dusk, fontSize: 13, breakLine: true } }, { text: tag, options: { color: K.coralDeep, fontSize: 12, bold: true } }], { x: x + 1.35, y: y + 0.28, w: 4.4, h: 1.8 });
  }

  // ---------- 22 Close
  curSec = "Abschluss";
  sec(curSec);
  s = slide("DARK", "Danke – lass uns reden", "Was davon interessiert Dich am meisten? Wo siehst Du Chancen, die wir noch nicht sehen?");
  txt(s, "Claas Coors · Kontor by Coors Software", { x: M, y: 6.4, w: 8, h: 0.4, fontSize: 14, color: K.frost });

  await pres.writeFile({ fileName: OUT });
  await applyTheme(OUT, THEME);
  console.log("written", OUT);
})();
