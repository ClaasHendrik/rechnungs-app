const { chromium } = require('playwright');
(async () => {
  const b = await chromium.launch(); const p = await b.newPage();
  await p.goto('file://' + process.argv[2]); await p.waitForTimeout(800);
  await p.pdf({ path: process.argv[3], width: '297mm', height: '210mm', printBackground: true, preferCSSPageSize: true });
  await p.setViewportSize({ width: 1123, height: 794 });
  const n = await p.$$eval('section.page', s => s.length);
  for (let i = 0; i < n; i++) { const el = (await p.$$('section.page'))[i]; await el.screenshot({ path: process.argv[4] + '/p' + String(i+1).padStart(2,'0') + '.png' }); }
  await b.close();
})();
