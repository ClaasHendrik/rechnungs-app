// Renders PNG exports of every logo and the PDF of the guide.
// Usage: node brand/tools/render.js [screenshotDir]
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const root = path.join(__dirname, '..', 'drive-in');
const shots = process.argv[2];

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ deviceScaleFactor: 1 });

  // PNG logos: 1024 px on the long side, transparent background
  const dir = path.join(root, 'logos');
  for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.svg'))) {
    const svg = fs.readFileSync(path.join(dir, f), 'utf8');
    const [, , w, h] = svg.match(/viewBox="([^"]+)"/)[1].split(' ').map(Number);
    const s = 1024 / Math.max(w, h);
    const W = Math.round(w * s), H = Math.round(h * s);
    await page.setViewportSize({ width: W, height: H });
    await page.setContent(`<html><body style="margin:0;background:transparent">${svg.replace('<svg ', `<svg style="display:block;width:${W}px;height:${H}px" `)}</body></html>`);
    await page.screenshot({ path: path.join(dir, 'png', f.replace('.svg', '.png')), omitBackground: true });
  }

  // Guide PDF
  await page.setViewportSize({ width: 1200, height: 900 });
  await page.goto('file://' + path.join(root, 'index.html'));
  await page.evaluate(() => document.fonts.ready);
  if (shots) {
    const pages = await page.$$('.page');
    for (let i = 0; i < pages.length; i++) await pages[i].screenshot({ path: path.join(shots, `p${String(i + 1).padStart(2, '0')}.png`) });
  }
  await page.emulateMedia({ media: 'print' });
  await page.pdf({ path: path.join(root, 'Coors-CHC-Brand-System-Drive-In.pdf'), width: '297mm', height: '210mm', printBackground: true, preferCSSPageSize: true });
  await browser.close();
})();
