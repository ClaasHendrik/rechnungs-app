const { chromium } = require('playwright');
(async () => {
  const dir = process.argv[2];
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1200, height: 900 }, deviceScaleFactor: 1 });
  await p.goto('file://' + dir + '/index.html'); await p.waitForTimeout(1500);
  await p.screenshot({ path: dir + '/../hw-shot.png', fullPage: true });
  await p.emulateMedia({ media: 'print', colorScheme: 'light' });
  await p.pdf({ path: dir + '/handwerk-zahlen.pdf', format: 'A4', landscape: true, scale: 0.8, printBackground: true, margin: { top: '14mm', bottom: '14mm', left: '14mm', right: '14mm' } });
  await b.close();
})();
