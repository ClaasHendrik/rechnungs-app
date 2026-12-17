// Renders brand/styles/styles-full.html to the decision-sheet PDF.  Usage: node brand/tools/render_full.js <out.pdf>
const { chromium } = require('playwright'); const path = require('path');
(async () => {
  const b = await chromium.launch(); const p = await b.newPage();
  await p.goto('file://' + path.join(__dirname, '..', 'styles', 'styles-full.html')); await p.evaluate(() => document.fonts.ready);
  await p.pdf({ path: process.argv[2], width: '297mm', height: '210mm', printBackground: true }); await b.close();
})();
