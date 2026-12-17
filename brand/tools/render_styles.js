// Renders brand/styles/styles.html (round 1) and styles-2.html (round 2) to PDF and every style sample screen to PNG.
// Usage: node brand/tools/render_styles.js [1] [2]   (default: both rounds that have an HTML file)
const { chromium } = require('playwright');
const fs = require('fs'); const path = require('path');
const DOCS = { 1: ['styles.html', 'Kontor-Style-Samples.pdf'], 2: ['styles-2.html', 'Kontor-Style-Samples-2.pdf'] };
(async () => {
  const dir = path.join(__dirname, '..', 'styles');
  const rounds = process.argv.slice(2).length ? process.argv.slice(2) : Object.keys(DOCS);
  const b = await chromium.launch();
  for (const r of rounds) {
    const [html, pdf] = DOCS[r];
    if (!fs.existsSync(path.join(dir, html))) continue;
    const p = await b.newPage();
    await p.goto('file://' + path.join(dir, html)); await p.evaluate(() => document.fonts.ready);
    await p.pdf({ path: path.join(dir, pdf), width: '297mm', height: '210mm', printBackground: true }); await p.close();
  }
  fs.mkdirSync(path.join(dir, 'png'), { recursive: true });
  const names = ['1-start', '2-rechnungen', '3-neue-rechnung', '4-zeiten'];
  for (const f of fs.readdirSync(dir).filter(f => /^_.*\.html$/.test(f))) {
    const [, key, i] = f.match(/^_(\w+)-(\d)\.html$/);
    const q = await b.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2 });
    await q.goto('file://' + path.join(dir, f)); await q.evaluate(() => document.fonts.ready);
    await q.screenshot({ path: path.join(dir, 'png', `${key}-${names[+i]}.png`) }); await q.close(); fs.unlinkSync(path.join(dir, f));
  }
  await b.close();
})();
