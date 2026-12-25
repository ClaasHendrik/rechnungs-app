const {chromium}=require('playwright'); const S=process.argv[2]; const B='http://127.0.0.1:8773/', T='50-TESTTESTTE', U=B+'?t='+T; const fs=require('fs');
const ok=(n,c,x='')=>console.log((c?'ok   ':'FAIL ')+n+(x!==''?' :: '+x:''));
(async()=>{const b=await chromium.launch(); const c=await b.newContext({viewport:{width:1280,height:800},acceptDownloads:true});
const errs=[]; const page=async(x=c)=>{const p=await x.newPage(); p.on('pageerror',e=>errs.push(e.message)); return p};
const load=async()=>(await (await c.request.get(B+'api.php?a=load&t='+T)).json()); const of=(l,id)=>l.log.filter(e=>e.case===id);
const post=async(d)=>(await c.request.post(B+'api.php?a=save',{data:{t:T,build:'771',status:'offen',area:'',device:'tablet',...d}}));
// 1 CSV
await post({case:'tf10',note:'x\\";=1+1;',sid:'aaaaaaaa1',n:1}); fs.writeFileSync(S+'/t.csv',await (await c.request.get(B+'api.php?a=csv&t=ADMIN-TESTTESTTE')).body());
// server rules
await post({case:'tf11',note:'TEST eins zwei drei',sid:'bbbbbbbb1',n:2}); let r=await (await post({case:'tf11',note:'TEST eins',sid:'bbbbbbbb1',n:1})).json();
let l=await load(); ok('3 late older save is ignored',of(l,'tf11').at(-1).note==='TEST eins zwei drei'&&r.ok&&r.entry.note==='TEST eins zwei drei');
await post({case:'tf12',note:'TEST Tablet',sid:'cccccccc1',n:1}); await post({case:'tf12',note:'TEST Telefon',status:'fehler',sid:'dddddddd1',n:1}); await post({case:'tf12',note:'TEST Tablet',status:'ok',sid:'cccccccc1',n:2});
l=await load(); ok('4 two devices: the last one counts, nothing lost',of(l,'tf12').slice(-3).map(e=>e.status).join()==='offen,fehler,ok');
await post({case:'tf13',note:'TEST Die Liste springt nach oben',sid:'eeeeeeee1',n:1}); await post({case:'tf13',note:'TEST ganz anderer Text hier drin!',sid:'eeeeeeee1',n:2}); ok('rewritten text: the old one stays',of(await load(),'tf13').slice(-2).length===2&&of(await load(),'tf13').at(-2).note.includes('springt'));
r=await c.request.get(B+'api.php?a=load&t[]=1'); ok('list instead of a code',r.status()===403,await r.text());
r=await c.request.post(B+'api.php?a=save',{data:{t:[1],case:'tf10'}}); ok('list as code when saving',r.status()===403);
r=await post({case:['x'],note:['y']}); ok('lists as values',r.status()===400,await r.text()); r=await post({case:'tf10',area:['app'],note:'TEST',sid:'ffffffff1',n:1}); ok('list as subject',r.status()===200);
// 2 strange answer with 200
let p=await page(); await p.goto(U+'#tf20'); await p.waitForSelector('#note'); await p.route('**/api.php?a=save',x=>x.fulfill({status:200,contentType:'text/html',body:'<br><b>Warning</b>: something'}));
await p.locator('#note').click(); await p.keyboard.type('TEST bleibt da'); await p.keyboard.press('Control+Enter'); await p.waitForTimeout(400); ok('2 strange answer: not „Gespeichert“',(await p.locator('#msg').innerText()).startsWith('Noch nicht gespeichert'),await p.locator('#msg').innerText());
await p.unroute('**/api.php?a=save'); await p.reload(); await p.waitForSelector('#note'); ok('2 text still there after reload',await p.inputValue('#note')==='TEST bleibt da'); await p.waitForTimeout(1500); ok('2 message fits',!(await p.locator('#msg').innerText()).startsWith('Noch nicht')); ok('2 and then saved once',of(await load(),'tf20').filter(e=>e.note==='TEST bleibt da').length===1&&await p.evaluate(()=>Object.keys(localStorage).filter(k=>k.startsWith('kontor-draft')).length)===0,await p.locator('#msg').innerText());
// 5 drafts of the old kind: earlier build, same case; and same build
await p.evaluate(()=>{localStorage.setItem('kontor-draft-50-tf21',JSON.stringify({build:'770',status:'fehler',note:'TEST aus Build 770',area:null,sid:'gggggggg1',device:'tablet'}));localStorage.setItem('kontor-draft-50-tf22',JSON.stringify({build:'771',status:'ok',note:'TEST alt heute',area:null,sid:'hhhhhhhh1',device:'tablet'}))});
await p.goto('about:blank'); await p.goto(U+'#tf21'); await p.waitForSelector('#note'); ok('5 box empty for the new build',await p.inputValue('#note')===''); await p.locator('#note').click(); await p.keyboard.type('N'); await p.waitForTimeout(1200);
l=await load(); ok('5 text of the earlier build arrived',of(l,'tf21').some(e=>e.build==='770'&&e.note==='TEST aus Build 770'&&e.status==='fehler')); ok('old draft of another case arrived',of(l,'tf22').some(e=>e.note==='TEST alt heute')); await p.close();
// 3 two tabs, slow line (server waits 3 s with this text)
p=await page(); await p.goto(U+'#tf23'); await p.waitForSelector('#note'); await p.locator('#note').click(); await p.keyboard.type('TEST erster Satz LANGSAM'); await p.keyboard.press('Control+Enter'); await p.waitForTimeout(200);
let q=await page(); await q.goto(U+'#tf24'); await q.waitForSelector('#note'); await q.waitForTimeout(300); // sends the draft of the first tab as well
await p.locator('#note').click(); await p.keyboard.type(' und der letzte Satz'); await p.keyboard.press('Control+Enter'); await p.waitForTimeout(7500);
l=await load(); ok('3 two tabs: the last sentence stays',of(l,'tf23').at(-1).note==='TEST erster Satz LANGSAM und der letzte Satz'&&of(l,'tf23').filter(e=>e.sid===of(l,'tf23').at(-1).sid).length===1,await p.locator('#msg').innerText());
// both tabs at the same case
await q.fill('#tfnr','23'); await q.keyboard.press('Enter'); await q.locator('.choices button[data-s=ok]').click(); await p.locator('#note').click(); await p.keyboard.type('!'); await p.waitForTimeout(3500); l=await load(); ok('same case in two tabs: both kept',of(l,'tf23').some(e=>e.status==='ok')&&of(l,'tf23').at(-1).note.endsWith('Satz!'));
await q.close();
// 7 closed while a save is under way
await p.fill('#tfnr','25'); await p.keyboard.press('Enter'); await p.locator('#note').click(); await p.keyboard.type('TEST eins LANGSAM'); await p.keyboard.press('Control+Enter'); await p.waitForTimeout(150); await p.keyboard.type(' zwei'); await p.close({runBeforeUnload:false}); await new Promise(r=>setTimeout(r,4500));
l=await load(); ok('7 closed meanwhile: last words arrived',of(l,'tf25').at(-1)?.note==='TEST eins LANGSAM zwei',JSON.stringify(of(l,'tf25').map(e=>e.note)));
// type, on, and back at once: one entry
p=await page(); await p.goto(U+'#tf26'); await p.waitForSelector('#note'); const n26=of(await load(),'tf26').length; await p.locator('#note').fill('TEST hin und her'); await p.locator('.pn.top .next').click(); await p.locator('.pn.top .prev').click(); await p.waitForTimeout(1500); ok('on and back at once: one entry',of(await load(),'tf26').length===n26+1&&await p.inputValue('#note')==='TEST hin und her',await p.locator('#msg').innerText());
// 6 upload fails after leaving
await p.route('**/api.php?a=datei*',async x=>{await new Promise(r=>setTimeout(r,600)); await x.abort()}); await p.setInputFiles('#file',[S+'/shot.png']); await p.locator('.pn.top .next').click(); await p.waitForTimeout(1200); ok('6 failed upload is told',await p.locator('#notice').isVisible(),await p.locator('#notice span').innerText()); await p.screenshot({path:S+'/n1.png'}); await p.locator('#notice button').click(); ok('6 can be closed',await p.locator('#notice').count()===0);
await p.unroute('**/api.php?a=datei*'); await p.route('**/api.php?a=datei*',x=>x.fulfill({status:200,body:'<b>x'})); await p.setInputFiles('#file',[S+'/shot.png']); await p.waitForTimeout(400); ok('2 strange answer to an upload',(await p.locator('#msg').innerText()).includes('nicht angehängt'),await p.locator('#msg').innerText()); await p.unroute('**/api.php?a=datei*');
// 9 addresses
await p.setInputFiles('#file',[S+'/shot.png']); await p.waitForTimeout(900); const links=x=>x.evaluate(()=>[...document.querySelectorAll('article .files *,header *')].map(e=>(e.getAttribute('href')||'')+(e.getAttribute('src')||'')).filter(t=>/TESTTESTTE/.test(t)).length);
ok('9 no code in addresses (tester)',await links(p)===0); const [w]=await Promise.all([c.waitForEvent('page'),p.locator('.files .f button[data-q]').first().click()]); await w.waitForTimeout(500); ok('9 picture opens in a tab',w.url().startsWith('blob:'),w.url().slice(0,40)); await w.close();
await p.goto(B+'?t=ADMIN-TESTTESTTE'); await p.waitForSelector('table'); await p.locator('.files .f img').first().scrollIntoViewIfNeeded(); await p.waitForTimeout(600); ok('9 no code in addresses (overview), picture drawn',await links(p)===0&&await p.locator('.files .f img').first().evaluate(i=>i.naturalWidth>0));
const [dl]=await Promise.all([p.waitForEvent('download'),p.locator('header button.btn').click()]); await dl.saveAs(S+'/dl.csv'); ok('CSV button',fs.statSync(S+'/dl.csv').size>1000,dl.suggestedFilename());
// file that cannot be read
const F=S+'/web771zb/testing/daten/tester-50.json', keepIt=fs.readFileSync(F); fs.writeFileSync(F,'{"kaputt'); r=await post({case:'tf10',note:'TEST'}); ok('unreadable results are not replaced',r.status()===500&&fs.readFileSync(F,'utf8')==='{"kaputt',await r.text()); fs.writeFileSync(F,keepIt);
ok('no script errors',errs.length===0,errs.join(' / ')); await b.close();})().catch(e=>{console.log('STOP',e.message);process.exit(1)});
