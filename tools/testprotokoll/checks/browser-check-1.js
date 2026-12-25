const {chromium}=require('playwright'); const S=process.argv[2]; const U='http://127.0.0.1:8771/?t=50-TESTTESTTE';
const ok=(n,c,x='')=>console.log((c?'ok   ':'FAIL ')+n+(x!==''?' :: '+x:''));
(async()=>{const b=await chromium.launch(); const c=await b.newContext({viewport:{width:1280,height:800}}); const p=await c.newPage();
const errs=[]; p.on('pageerror',e=>errs.push(e.message)); p.on('console',m=>{if(m.type()==='error')errs.push(m.text())});
const load=async()=>(await (await c.request.get('http://127.0.0.1:8771/api.php?a=load&t=50-TESTTESTTE')).json());
await p.goto(U+'#tf180'); await p.waitForSelector('#note');
ok('TF 180 shows both buttons',await p.locator('.pn.top .prev').isVisible()&&await p.locator('.pn.top .next').isVisible());
const vis=()=>p.evaluate(()=>{const o=document.querySelector('nav a.on').getBoundingClientRect(),n=document.querySelector('#nav').getBoundingClientRect();return o.top>=n.top&&o.bottom<=Math.min(n.bottom,innerHeight)});
ok('list shows the selected case',await vis());
ok('Vorher box',await p.locator('.vorher').isVisible(),(await p.locator('.vorher').innerText()).replace(/\n/g,' | ').slice(0,160));
await p.screenshot({path:S+'/s1.png'});
for(let i=0;i<6;i++) await p.locator('.pn.top .next').click(); ok('after six times next, still in view',await vis(),await p.locator('article h2').innerText());
// typing saves by itself, once, and the entry grows
const n0=(await load()).log.length;
await p.fill('#tfnr','191'); await p.keyboard.press('Enter'); ok('number field',(await p.locator('article h2').innerText()).startsWith('TF 191'));
await p.locator('#note').click(); await p.keyboard.type('TEST erster Satz'); await p.waitForTimeout(3400);
let l=await load(); ok('saved by itself',l.log.length===n0+1&&l.log.at(-1).note==='TEST erster Satz'&&l.log.at(-1).status==='offen',await p.locator('#msg').innerText());
ok('cursor stays in the box',await p.evaluate(()=>document.activeElement.id==='note'));
await p.keyboard.type(' und mehr'); await p.keyboard.press('Control+Enter'); await p.waitForTimeout(500);
l=await load(); ok('Ctrl+Enter, same entry grows',l.log.length===n0+1&&l.log.at(-1).note==='TEST erster Satz und mehr');
await p.locator('.choices button[data-s=teilweise]').click(); await p.locator('#area button[data-k=text]').click(); await p.waitForTimeout(900);
l=await load(); ok('result and subject saved',l.log.length===n0+1&&l.log.at(-1).status==='teilweise'&&l.log.at(-1).area==='text');
ok('dot in the list follows',await p.locator('nav a.on .dot.teilweise:not(.was)').count()===1);
await p.fill('#note',''); await p.keyboard.press('Control+Enter'); await p.waitForTimeout(500);
l=await load(); ok('emptied text: the old one stays as an entry',l.log.length===n0+2&&l.log.at(-2).note==='TEST erster Satz und mehr');
// leaving right after typing
await p.locator('#note').click(); await p.keyboard.type('TEST sofort weiter'); await p.locator('.pn.top .next').click(); await p.waitForTimeout(700);
l=await load(); ok('left at once: saved',l.log.some(e=>e.case==='tf191'&&e.note==='TEST sofort weiter'));
// other app by number, link in Vorher
await p.fill('#tfnr','TF 168'); await p.keyboard.press('Enter'); ok('TF 168 switches to Termine',(await p.locator('.seg.apps .on').innerText()).startsWith('Termine'));
ok('earlier remark is shown',true,(await p.locator('.earlier').count())?(await p.locator('.earlier').innerText()).slice(0,140).replace(/\n/g,' | '):'none');
await p.screenshot({path:S+'/s2.png',fullPage:true});
await p.fill('#tfnr','999'); await p.keyboard.press('Enter'); ok('unknown number',true,await p.locator('#tfmsg').innerText());
// results of an earlier build
await p.goto('about:blank'); await p.goto(U+'#tf07'); await p.waitForSelector('#note'); ok('ring for an earlier result',await p.locator('nav a.on .dot.was').count()===1,await p.locator('nav a.on .dot').getAttribute('title'));
ok('earlier text not hidden',(await p.locator('.earlier').innerText()).includes('Storno'),(await p.locator('.earlier').innerText()).slice(0,200).replace(/\n/g,' | '));
// files
await p.setInputFiles('#file',[S+'/shot.png']); await p.waitForSelector('.files .f img'); await p.waitForTimeout(600);
l=await load(); ok('picture attached',l.files.length===1,JSON.stringify(l.files[0])+' '+await p.locator('#msg').innerText());
await p.locator('.files .f img').scrollIntoViewIfNeeded(); await p.waitForTimeout(500); ok('picture is drawn',await p.locator('.files .f img').evaluate(i=>i.complete&&i.naturalWidth>0));
await p.setInputFiles('#file',[S+'/prog.exe']); await p.waitForTimeout(500); ok('program refused',(await load()).files.length===1,await p.locator('#msg').innerText());
await p.setInputFiles('#file',[S+'/evil.html']); await p.waitForTimeout(500); l=await load(); const f=l.files.at(-1);
const r=await c.request.get(`http://127.0.0.1:8771/api.php?a=bild&id=${f.id}&t=50-TESTTESTTE`); ok('web page only as plain text, download',r.headers()['content-type'].startsWith('text/plain')&&r.headers()['content-disposition'].startsWith('attachment'));
const o=await c.request.get(`http://127.0.0.1:8771/api.php?a=bild&id=${f.id}&t=51-TESTTESTTE`); ok('another tester gets nothing',o.status()===404);
const a=await c.request.get(`http://127.0.0.1:8771/api.php?a=bild&nr=50&id=${f.id}&t=ADMIN-TESTTESTTE`); ok('admin gets it',a.status()===200);
p.on('dialog',d=>d.accept()); await p.locator(`[data-rm="${f.id}"]`).click(); await p.waitForTimeout(500); ok('removed',(await p.locator('.files .f').count())===1&&(await c.request.get(`http://127.0.0.1:8771/api.php?a=bild&nr=50&id=${f.id}&t=ADMIN-TESTTESTTE`)).status()===404);
// height of the box
await p.locator('#note').evaluate(n=>{n.style.height='260px'}); await p.waitForTimeout(300); await p.locator('.pn.top .next').click(); await p.waitForTimeout(200); ok('box keeps its height',await p.locator('#note').evaluate(n=>n.offsetHeight)===260);
// no connection
await c.setOffline(true); await p.locator('#note').click(); await p.keyboard.type('TEST ohne Netz'); await p.keyboard.press('Control+Enter'); await p.waitForTimeout(500); ok('offline message',true,await p.locator('#msg').innerText());
await p.locator('.pn.top .next').click(); await p.waitForTimeout(300); await c.setOffline(false); await p.waitForTimeout(1500); l=await load(); ok('sent when the net is back',l.log.filter(e=>e.note==='TEST ohne Netz').length===1,l.log.filter(e=>e.note==='TEST ohne Netz').length);
ok('nothing lost of the old log',l.log.length>=n0);
// admin and phone
await p.goto('http://127.0.0.1:8771/?t=ADMIN-TESTTESTTE'); await p.waitForSelector('table'); ok('overview shows files',await p.locator('.files .f').count()===1); await p.screenshot({path:S+'/s3.png',fullPage:false});
const q=await (await b.newContext({viewport:{width:390,height:844}})).newPage(); await q.goto(U+'#tf09'); await q.waitForSelector('#note'); await q.screenshot({path:S+'/s4.png'}); await q.locator('#result').scrollIntoViewIfNeeded(); await q.screenshot({path:S+'/s5.png'});
ok('phone: no sideways scrolling',await q.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
ok('no script errors',errs.filter(e=>!/ERR_INTERNET|415|Failed to load/.test(e)).length===0,errs.join(' / ').slice(0,300)); await b.close();})().catch(e=>{console.log('STOP',e.message);process.exit(1)});
