// Prints the storyboard HTML to PDF (A4 landscape). Test/dev tool only, never shipped.
const { chromium } = require('playwright');
(async () => {
  const [html, pdf] = process.argv.slice(2);
  const b = await chromium.launch();
  const p = await b.newPage();
  await p.goto('file://' + require('path').resolve(html));
  await p.pdf({ path: pdf, width: '297mm', height: '210mm', printBackground: true });
  await b.close();
})();
