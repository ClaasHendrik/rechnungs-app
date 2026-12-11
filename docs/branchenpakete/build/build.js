// Builds the review outputs of the industry packages from one data file per package.
// Usage: node build.js [p1 p2 p3 p4 p5 p6 p7 p8]   (default: all)
// Writes to ../review/:
//   CHC-KON-M11-<ID>-Review-<yymmdd>-v<n>.html      interactive review page (offline, self-contained except the web font)
//   CHC-KON-M11-<ID>-Pruefliste-<yymmdd>-v<n>.pdf   expert checklist (German), the review page in #expert mode
//   CHC-KON-M11-<ID>-UseCases-<yymmdd>-v<n>.html/.pdf  use cases with process-flow diagrams
//   ... and the same review page and use cases in German (…-Review-DE-…, …-UseCases-DE-…),
//   built from <id>.de.js (German texts for every English field) and i18n.de.js (template texts).
// Then ./pack.sh <folder> writes one zip per package (spec .md + all outputs, latest versions).
// Needs Playwright with Chromium (preinstalled in the cloud sessions).
const fs = require('fs'), path = require('path'), { chromium } = require('playwright');
const here = __dirname, out = path.join(here, '..', 'review');
const ids = process.argv.slice(2).length ? process.argv.slice(2) : ['p1', 'p2', 'p3', 'p4', 'p5', 'p6', 'p7', 'p8'];

const dict = require('./i18n.de.js');
const inline = (tpl, pkg, title, lang) => {
  const json = JSON.stringify(pkg).replace(/</g, '\\u003c');
  let html = fs.readFileSync(path.join(here, tpl + '.template.html'), 'utf8');
  if (lang === 'de') for (const [en, de] of dict[tpl]) {
    if (!html.includes(en)) throw new Error(`i18n.de.js: "${en.slice(0, 60)}" not found in ${tpl}.template.html`);
    html = html.split(en).join(de);
  }
  return html.replace('__TITLE__', title).replace('/*PKG*/', 'const PKG=' + json + ';');
};
// German package = English data with every English field replaced from <id>.de.js.
const german = (en, de) => {
  const { uc, guideNotes, qNotes, priceTable, ...rest } = de;
  const ids = en.uc.map(u => u.id);
  for (const k of Object.keys(uc)) if (!ids.includes(k)) throw new Error(`${en.id}.de.js: unknown use case ${k}`);
  return { ...en, ...rest, lang: 'de',
    questions: en.questions.map(q => q.note ? { ...q, note: qNotes[q.id] } : q),
    guides: en.guides.map((g, i) => [g[0], g[1], g[2], guideNotes[i], g[4]]),
    priceTable: { ...en.priceTable, ...priceTable },
    uc: en.uc.map(u => { if (!uc[u.id]) throw new Error(`${en.id}.de.js: use case ${u.id} missing`); return { ...u, ...uc[u.id] }; }) };
};

(async () => {
  const browser = await chromium.launch();
  for (const id of ids) {
    const pkg = require('./' + id + '.js'), pkgDe = german(pkg, require('./' + id + '.de.js'));
    const ymd = pkg.date.split('.').reverse().join('').slice(2); // 09.12.2026 -> 261209
    const base = n => path.join(out, `CHC-KON-M11-${pkg.id}-${n}-${ymd}-v${pkg.ver}`);
    const review = base('Review') + '.html', uc = base('UseCases') + '.html';
    const reviewDe = base('Review-DE') + '.html', ucDe = base('UseCases-DE') + '.html';
    fs.writeFileSync(review, inline('review', pkg, `Paket ${pkg.id} ${pkg.short} – Review`));
    fs.writeFileSync(uc, inline('usecases', pkg, `Paket ${pkg.id} ${pkg.short} – Use Cases`));
    fs.writeFileSync(reviewDe, inline('review', pkgDe, `Paket ${pkg.id} ${pkg.short} – Übersicht`, 'de'));
    fs.writeFileSync(ucDe, inline('usecases', pkgDe, `Paket ${pkg.id} ${pkg.short} – Anwendungsfälle`, 'de'));
    const page = await browser.newPage();
    const errors = [];
    page.on('pageerror', e => errors.push(e.message));
    await page.goto('file://' + review + '#expert', { waitUntil: 'networkidle' });
    await page.emulateMedia({ media: 'print', colorScheme: 'light' });
    await page.pdf({ path: base('Pruefliste') + '.pdf', format: 'A4', printBackground: true,
      margin: { top: '16mm', bottom: '16mm', left: '14mm', right: '14mm' } });
    await page.goto('file://' + uc, { waitUntil: 'networkidle' });
    await page.pdf({ path: base('UseCases') + '.pdf', format: 'A4', printBackground: true,
      margin: { top: '12mm', bottom: '12mm', left: '14mm', right: '14mm' } });
    await page.goto('file://' + reviewDe, { waitUntil: 'networkidle' });
    await page.goto('file://' + ucDe, { waitUntil: 'networkidle' });
    await page.pdf({ path: base('UseCases-DE') + '.pdf', format: 'A4', printBackground: true,
      margin: { top: '12mm', bottom: '12mm', left: '14mm', right: '14mm' } });
    await page.close();
    if (errors.length) { console.error(pkg.id, 'page errors:', errors); process.exitCode = 1; }
    console.log(pkg.id, 'done:', path.basename(review), path.basename(uc));
  }
  await browser.close();
})();
