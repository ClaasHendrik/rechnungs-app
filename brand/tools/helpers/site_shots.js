const {chromium}=require('playwright');
(async()=>{const b=await chromium.launch();const dir=process.argv[2],out=process.argv[3];
for (const pg of process.argv.slice(4)){ for (const [w,sfx,scheme] of [[1280,'d','light'],[390,'m','light'],[1280,'k','dark']]){
 const p=await b.newPage({viewport:{width:w,height:900},colorScheme:scheme});
 await p.goto('file://'+dir+'/'+pg+'.html');await p.evaluate(async()=>{for(let y=0;y<document.body.scrollHeight;y+=600){window.scrollTo(0,y);await new Promise(r=>setTimeout(r,60));}window.scrollTo(0,0);});await p.waitForTimeout(1200);
 await p.screenshot({path:`${out}/${pg}-${sfx}.png`,fullPage:true});await p.close();}}
await b.close()})()
