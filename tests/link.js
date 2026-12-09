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
await pages[1].$eval('#lkName',e=>{e.value='Steadi';e.dispatchEvent(new Event('change'));});await sl(4500);
await pages[0].evaluate(()=>document.querySelector('#syScroll').scrollTop=999);await sl(300);await pages[0].screenshot({path:'lm2.png'});
const nm=await pages[0].$$eval('.row .n',e=>e.map(x=>x.textContent).join(','));console.log(/Steadi/.test(nm)?'ok name reaches the master':'FAIL name '+nm);if(!/Steadi/.test(nm))process.exitCode=1;
const bb=await (await pages[0].$('#lkAdd')).boundingBox();await pages[0].mouse.move(bb.x+20,bb.y+10);await pages[0].mouse.down();await sl(500);await pages[0].screenshot({path:'lm4.png'});await sl(1200);await pages[0].mouse.up();await sl(1500);
const ah=await pages[0].$$eval('#lkOpen',e=>e.length);console.log(ah===1?'ok hold closes the link':'FAIL hold');if(ah!==1)process.exitCode=1;
await pages[0].screenshot({path:'lm5.png'});return await b.close();await pages[1].screenshot({path:'lm3.png'});await pages[1].evaluate(()=>document.querySelector('#lkAny'));for(const p of pages)console.log(await p.$eval('#syScroll',e=>e.innerText.replace(/\n/g,' | ')));
for(const p of pages){await p.evaluate(()=>document.querySelector('#shClose')&&document.querySelector('#shClose').click());await sl(300);}
await pages[0].evaluate(()=>window.__slate.doMark(null,'btn'));await sl(3500);
await pages[1].evaluate(()=>window.__slate.doMark(null,'btn'));await sl(3500);
await pages[0].evaluate(()=>document.querySelector('#bReport').click());await sl(800);
console.log('list0',await pages[0].$$eval('.mr',e=>e.map(x=>x.innerText.replace(/\n/g,' '))));
for(const [i,p] of pages.entries()){console.log(i,await p.evaluate(()=>window.__slate.marks.map(m=>m.tc+' '+(m.links||[]).map(l=>l.status+l.late).join(','))));}
console.log('errors',err);await b.close();})();