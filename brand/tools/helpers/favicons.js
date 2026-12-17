const {chromium}=require('playwright');const fs=require('fs');
(async()=>{const b=await chromium.launch();const svg=fs.readFileSync(process.argv[2],'utf8');
for (const [s,out] of [[32,'favicon-32.png'],[48,'f48.png'],[180,'apple-touch-icon.png'],[256,'f256.png']]){
 const p=await b.newPage({viewport:{width:s,height:s}});
 const inner = out==='apple-touch-icon.png' ? `<div style="width:180px;height:180px;background:#22282B;display:grid;place-items:center">${svg.replace('<svg ','<svg style="width:180px;height:180px" ')}</div>` : svg.replace('<svg ',`<svg style="width:${s}px;height:${s}px;display:block" `);
 await p.setContent(`<body style="margin:0;background:transparent">${inner}</body>`);
 await p.screenshot({path:process.argv[3]+'/'+out,omitBackground:true,clip:{x:0,y:0,width:s,height:s}});await p.close();}
await b.close()})()
