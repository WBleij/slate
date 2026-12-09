const pup=require('puppeteer-core');const sl=ms=>new Promise(r=>setTimeout(r,ms));
(async()=>{
const b=await pup.launch({executablePath:'/usr/bin/google-chrome',args:['--no-sandbox','--disable-background-timer-throttling','--disable-renderer-backgrounding','--disable-backgrounding-occluded-windows']});
const pages=[];const err=[];
for(const id of [0,1]){
  const cx=await b.createBrowserContext();const p=await cx.newPage();await p.setViewport({width:412,height:880,isMobile:true,hasTouch:true});
  p.on('pageerror',e=>err.push(id+': '+e.message));
  await p.exposeFunction('bridge',(hex)=>{const o=pages[1-id];if(!o)return;
    for(let k=0;k<5;k++){if(Math.random()<0.3)continue;setTimeout(()=>o.evaluate(h=>window.__linkRx(h,-60,5),hex).catch(()=>{}),20+Math.random()*150+k*100);}});
  await p.evaluateOnNewDocument((id)=>{localStorage.setItem('x','');window.SlateNative={linkStart(){},linkStop(){},linkSend(h,ms){window.bridge(h);},speak(){},setVol(){}};},id);
  await p.goto('file://'+require('path').resolve(__dirname,'../index.html')+'?fake');pages.push(p);
}
await sl(9000);for(const p of pages)console.log('lock',await p.evaluate(()=>JSON.stringify({l:__slate.est.locked,u:__slate.units.length,t:__slate.units.map(x=>x.state||x.on||x.q).join(',')})));
for(const p of pages){await p.evaluate(()=>document.querySelector('#bLink').click());await sl(300);}
await pages[0].screenshot({path:'lm0.png'});await pages[0].evaluate(()=>document.querySelector('#lkOpen').click());await sl(300);await pages[0].screenshot({path:'lm1.png'});
const code=await pages[0].evaluate(()=>__slate.settings?__slate.settings.groupCode:document.querySelector('.n').textContent);
console.log('code',code,await pages[0].$eval('#syScroll',e=>e.innerText.replace(/\n/g,' | ')));
await pages[1].evaluate(()=>document.querySelector('#lkJoin').click());await sl(5000);
console.log('masters',await pages[1].$$eval('[data-m]',e=>e.length));
await pages[1].$eval('#lkCode',(e,c)=>{e.value=c;},code);
await pages[1].evaluate(()=>document.querySelector('[data-m]').click());await sl(5000);
await pages[1].evaluate(()=>{__slate.units.forEach(u=>u.on=false);__slate.resetEst();});
await sl(20000);
const W=Date.now();
const pos=[];for(const p of pages)pos.push(await p.evaluate((W)=>{const t=performance.now();return {p:__slate.dispPos(t)+__slate.src.cfg.rate*(W-Date.now())/1000,locked:__slate.est.locked,der:__slate.est.derived,txt:__slate.est.txt,e:__slate.est.e,q:__slate.est.q,n:__slate.DV.s.length};},W));
const dm=(pos[1].p-pos[0].p)*1000/25;const good=pos[1].der&&Math.abs(dm)<100;console.log(good?'ok derived follows within '+dm.toFixed(0)+' ms':'FAIL derived '+JSON.stringify(pos));if(!good)process.exitCode=1;
await pages[1].evaluate(()=>{document.querySelector('#shClose')&&document.querySelector('#shClose').click();});
await pages[0].evaluate(()=>window.__slate.doMark(null,'btn'));await sl(3000);
console.log('marks', await pages[0].evaluate(()=>__slate.marks.map(m=>m.tc+' '+m.q)), await pages[1].evaluate(()=>__slate.marks.map(m=>m.tc+' '+m.q+' '+m.der+' '+m.e)));
await pages[1].evaluate(()=>document.querySelector('#bReport').click());await sl(600);
const row=(await pages[1].$$eval('.mr',e=>e.map(x=>x.innerText))).join(' ');console.log(/derived/.test(row)?'ok mark row says derived':'FAIL row '+row);if(!/derived/.test(row))process.exitCode=1;
await pages[1].screenshot({path:'dv1.png'});
console.log('errors',err);await b.close();})();