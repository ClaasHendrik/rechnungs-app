// Renders brand/styles/styles.html to PDF and every style sample screen to PNG.
const { chromium } = require('playwright');
const fs = require('fs'); const path = require('path');
(async () => {
  const dir = path.join(__dirname, '..', 'styles');
  const b = await chromium.launch();
  const p = await b.newPage();
  await p.goto('file://' + path.join(dir, 'styles.html')); await p.evaluate(() => document.fonts.ready);
  await p.pdf({ path: path.join(dir, 'Kontor-Style-Samples.pdf'), width: '297mm', height: '210mm', printBackground: true });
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
