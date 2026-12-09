// 6 simulated phones (1 master, 5 slaves), 30% lost messages: does every phone get every mark?
const pup=require('puppeteer-core');const sl=ms=>new Promise(r=>setTimeout(r,ms));
const N=6;
(async()=>{
const b=await pup.launch({executablePath:'/usr/bin/google-chrome',args:['--no-sandbox','--disable-background-timer-throttling','--disable-renderer-backgrounding','--disable-backgrounding-occluded-windows']});
const pages=[];const err=[];
for(let id=0;id<N;id++){
  const cx=await b.createBrowserContext();const p=await cx.newPage();await p.setViewport({width:412,height:880,isMobile:true,hasTouch:true});
  p.on('pageerror',e=>err.push(id+': '+e.message));
  await p.exposeFunction('bridge',(hex)=>{for(let j=0;j<N;j++){if(j===id||!pages[j])continue;
    for(let k=0;k<5;k++){if(Math.random()<0.3)continue;setTimeout(()=>pages[j].evaluate(h=>window.__linkRx(h,-60,5,Math.random()<.5?1:0),hex).catch(()=>{}),20+Math.random()*150+k*100);}}});
  await p.evaluateOnNewDocument(()=>{window.SlateNative={linkStart(){},linkStop(){},linkSend(h,ms){window.bridge(h);},speak(){},setVol(){}};});
  await p.goto('file://'+require('path').resolve(__dirname,'../index.html')+'?fake');pages.push(p);
}
await sl(8000);
for(const p of pages){await p.evaluate(()=>document.querySelector('#bLink').click());await sl(200);}
await pages[0].evaluate(()=>document.querySelector('#lkOpen').click());await sl(300);
const code=await pages[0].evaluate(()=>__slate.settings.groupCode);
for(const p of pages.slice(1)){await p.evaluate(()=>document.querySelector('#lkJoin').click());}
await sl(6000);
for(const p of pages.slice(1)){await p.$eval('#lkCode',(e,c)=>{e.value=c;},code);await p.evaluate(()=>{const m=document.querySelector('[data-m]');m&&m.click();});await sl(300);}
await sl(9000);
const linked=await Promise.all(pages.map(p=>p.evaluate(()=>__slate.peers.filter(x=>x.on).length)));
console.log('linked peers per phone',linked.join(','));
for(const p of pages)await p.evaluate(()=>document.querySelector('#shClose')&&document.querySelector('#shClose').click());
for(let i=0;i<3;i++){await pages[0].evaluate(()=>window.__slate.doMark(null,'btn'));await sl(3500);}
const got=await Promise.all(pages.map(p=>p.evaluate(()=>__slate.marks.length)));
const st=await pages[0].evaluate(()=>__slate.marks.map(m=>(m.links||[]).map(l=>l.status).join('/')));
console.log('marks per phone',got.join(','));console.log('master statuses',JSON.stringify(st));
const okAll=got.every(g=>g===3);console.log(okAll?'ok every phone got every mark':'FAIL some marks did not arrive');if(!okAll)process.exitCode=1;
console.log('errors',err);await b.close();})();
