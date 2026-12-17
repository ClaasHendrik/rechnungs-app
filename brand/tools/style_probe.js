// Reads the computed CSS of every style element from brand/styles/_probe.html (written by style_spec.py).
const { chromium } = require('playwright'); const fs=require('fs');
const SEL={screen:'', bar:'.bar', barTitle:'.bar h1', greeting:'.greet', heading:'.h2', card:'.card:not(.odc)', keyCard:'.kpi .card:first-child',
 overdueCard:'.odc', label:'.lbl', bigFigure:'.big', amount:'.amt', button:'.btn:not(.p)', mainButton:'.btn.p', chip:'.chip:not(.on)', chipActive:'.chip.on',
 fab:'.fab', input:'.in', badgeOverdue:'.st.od', badge:'.st:not(.od)', nav:'.nav', navActivePill:'.nav a.on span.pill', avatar:'.av', note:'.note', row:'.row'};
const P=['backgroundColor','backgroundImage','color','fontFamily','fontWeight','fontSize','fontStyle','textTransform','letterSpacing','borderTopWidth','borderTopStyle','borderTopColor','borderBottomWidth','borderBottomColor','borderRadius','boxShadow','textShadow','clipPath','transform','outline'];
(async()=>{const b=await chromium.launch();const p=await b.newPage();await p.goto('file://'+require('path').join(__dirname,'..','styles','_probe.html')+'');await p.evaluate(()=>document.fonts.ready);
const r=await p.evaluate(([SEL,P])=>{const out={};for(const ph of document.querySelectorAll('[data-k]')){const k=ph.dataset.k,l=ph.dataset.l;out[k]=out[k]||{};out[k][l]=out[k][l]||{};
 for(const [n,s] of Object.entries(SEL)){if(out[k][l][n])continue;const e=s?ph.querySelector(s):ph;if(!e)continue;const cs=getComputedStyle(e);const o={};for(const q of P){const v=cs[q];if(v&&!['none','normal','0px','auto','rgba(0, 0, 0, 0)'].includes(v))o[q]=v;}
 if(n==='bar'){const a=getComputedStyle(e,'::after');if(a.content&&a.content!=='none'&&a.backgroundImage!=='none')o.after=a.backgroundImage;}
 out[k][l][n]=o;}}return out;},[SEL,P]);
fs.writeFileSync(require('path').join(__dirname,'..','styles','_probe.json'),JSON.stringify(r,null,1));await b.close();})();
