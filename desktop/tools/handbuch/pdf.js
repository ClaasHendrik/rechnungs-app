// Renders docs/desktop/handbuch/erste-schritte-<app>.html to a PDF (D-W11) with the current screenshots of that app.
// Run after `./gradlew -p desktop :<app>:test`:  node desktop/tools/handbuch/pdf.js <out.pdf> [buero|verwaltung]
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path'), os = require('os');
const root = path.resolve(__dirname, '../../..');
const app = process.argv[3] || 'buero', appName = app === 'buero' ? 'Büro' : 'Verwaltung';
const version = /val (?:bueroVersion|appVersion) = "([^"]+)"/.exec(fs.readFileSync(path.join(root, `desktop/${app}/build.gradle.kts`), 'utf8'))[1];
const d = new Date(), p = n => String(n).padStart(2, '0'), date = `${p(d.getDate())}.${p(d.getMonth() + 1)}.${d.getFullYear()}`;
const work = fs.mkdtempSync(path.join(os.tmpdir(), 'handbuch-'));
fs.mkdirSync(path.join(work, 'bilder'));
const shots = path.join(root, `desktop/${app}/build/shots/1366x768`);
for (const f of fs.readdirSync(shots)) if (f.endsWith('.png')) fs.copyFileSync(path.join(shots, f), path.join(work, 'bilder', f));
fs.copyFileSync(path.join(root, 'desktop/buero/packaging/linux/kontor-buero.png'), path.join(work, 'bilder/kontor-icon.png'));
const fonts = path.join(root, 'app/src/main/res/font');
const faces = [['dm_sans_regular.ttf', 400], ['dm_sans_medium.ttf', 500], ['dm_sans_bold.ttf', 700]].map(([f, w]) => {
  fs.copyFileSync(path.join(fonts, f), path.join(work, f));
  return `@font-face{font-family:"DM Sans";src:url("${f}");font-weight:${w}}`;
}).join('');
const html0 = fs.readFileSync(path.join(root, `docs/desktop/handbuch/erste-schritte-${app}.html`), 'utf8').replaceAll('{{VERSION}}', version).replaceAll('{{DATUM}}', date);
const html = html0.replace('<style>', '<style>' + faces);
fs.writeFileSync(path.join(work, 'index.html'), html);
(async () => {
  const b = await chromium.launch(); const pg = await b.newPage();
  await pg.goto('file://' + path.join(work, 'index.html')); await pg.waitForTimeout(500);
  await pg.pdf({ path: process.argv[2], format: 'A4', printBackground: true, displayHeaderFooter: true, headerTemplate: '<span></span>',
    footerTemplate: `<div style="font:8px Arial;color:#5b6478;width:100%;padding:0 16mm;display:flex;justify-content:space-between"><span>Kontor ${appName} ${version} – Erste Schritte</span><span>Seite <span class="pageNumber"></span> von <span class="totalPages"></span></span></div>`,
    margin: { top: '16mm', bottom: '18mm', left: '16mm', right: '16mm' } });
  await b.close(); console.log('PDF', process.argv[2], 'version', version);
})();
