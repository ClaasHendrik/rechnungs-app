const { chromium } = require('playwright');
(async () => { const b = await chromium.launch(); const p = await b.newPage();
  for (const [html, pdf] of JSON.parse(process.argv[2])) {
    await p.goto('file://' + html); await p.pdf({ path: pdf, format: 'A4', printBackground: true,
      displayHeaderFooter: true, headerTemplate: '<span></span>',
      footerTemplate: '<div style="font-size:7pt;color:#4C566B;width:100%;padding:0 16mm;display:flex;justify-content:space-between;font-family:Arial"><span>Kontor · Begleitdokument · intern</span><span class="pageNumber"></span></div>',
      margin: { top: '16mm', bottom: '16mm', left: '0', right: '0' } }); }
  await b.close(); })();
