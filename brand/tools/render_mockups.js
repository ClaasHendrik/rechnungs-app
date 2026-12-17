// Renders brand/drive-in/mockups/screens.html to PDF and each screen (light + dark) to PNG.
const { chromium } = require('playwright');
const fs = require('fs'); const path = require('path');
(async () => {
  const dir = path.join(__dirname, '..', 'drive-in', 'mockups');
  const b = await chromium.launch();
  const p = await b.newPage();
  await p.goto('file://' + path.join(dir, 'screens.html')); await p.evaluate(() => document.fonts.ready);
  await p.pdf({ path: path.join(dir, 'Kontor-App-Screens-Drive-In.pdf'), width: '297mm', height: '210mm', printBackground: true });
  fs.mkdirSync(path.join(dir, 'png'), { recursive: true });
  const names = ['01-start','02-rechnungen','03-rechnung','04-neue-rechnung','05-kunden','06-kunde','07-angebot','08-zahlungen','09-e-rechnung','10-zeiten'];
  for (let i = 0; i < names.length; i++) for (const d of ['', 'd']) {
    const q = await b.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2 });
    const f = path.join(dir, `_s${String(i).padStart(2, '0')}${d}.html`);
    await q.goto('file://' + f); await q.evaluate(() => document.fonts.ready);
    await q.screenshot({ path: path.join(dir, 'png', `${names[i]}${d ? '-dark' : ''}.png`) }); await q.close(); fs.unlinkSync(f);
  }
  await b.close();
})();
