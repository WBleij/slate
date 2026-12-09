// chain of 3 phones: master A hears only B, C hears only B. A mark of A must reach C through B (relay). Also the master slate warning.
const pup=require('puppeteer-core');const sl=ms=>new Promise(r=>setTimeout(r,ms));
const HEAR={0:[1],1:[0,2],2:[1]}; // who hears whom
(async()=>{
const b=await pup.launch({executablePath:'/usr/bin/google-chrome',args:['--no-sandbox','--disable-background-timer-throttling','--disable-renderer-backgrounding','--disable-backgrounding-occluded-windows']});
const pages=[];const err=[];
for(let id=0;id<3;id++){
  const cx=await b.createBrowserContext();const p=await cx.newPage();await p.setViewport({width:412,height:880,isMobile:true,hasTouch:true});
  p.on('pageerror',e=>err.push(id+': '+e.message));
  await p.exposeFunction('bridge',(hex)=>{for(const j of HEAR[id]){
    for(let k=0;k<5;k++){if(Math.random()<0.2)continue;setTimeout(()=>pages[j].evaluate(h=>window.__linkRx(h,-60,5,0),hex).catch(()=>{}),20+Math.random()*60+k*100);}}});
  await p.evaluateOnNewDocument(()=>{window.SlateNative={linkStart(){},linkStop(){},linkSend(h,ms){window.bridge(h);},speak(){},setVol(){}};});
  await p.goto('file://'+require('path').resolve(__dirname,'../index.html')+'?fake');pages.push(p);
}
await sl(8000);
for(const p of pages){await p.evaluate(()=>document.querySelector('#bLink').click());await sl(200);}
await pages[0].evaluate(()=>document.querySelector('#lkOpen').click());await sl(300);
const code=await pages[0].evaluate(()=>__slate.settings.groupCode);
// B joins (hears A); C hears only B, so it cannot see the master's Hello: give C the master id and code by hand (a real C joins while it is near the master)
await pages[1].evaluate(()=>document.querySelector('#lkJoin').click());await sl(5000);
await pages[1].$eval('#lkCode',(e,c)=>{e.value=c;},code);await pages[1].evaluate(()=>document.querySelector('[data-m]').click());
const mid=await pages[0].evaluate(()=>__slate.settings.linkId);
await pages[2].evaluate((c,m)=>{__slate.settings.groupCode=c;__slate.settings.linkRole='slave';__slate.settings.linkMaster=m;},code,mid);
await sl(12000);
for(const p of pages)await p.evaluate(()=>document.querySelector('#shClose')&&document.querySelector('#shClose').click());
await pages[0].evaluate(()=>{__slate.slate.take=9;});console.log('master take now',await pages[0].evaluate(()=>__slate.slate.take));await sl(3000);console.log('master take later',await pages[0].evaluate(()=>__slate.slate.take),JSON.stringify(await pages[1].evaluate(()=>__slate.LK.slate)));
for(let i=0;i<3;i++){await pages[0].evaluate(()=>window.__slate.doMark(null,'btn'));await sl(3500);}
console.log('LK.slate B,C',JSON.stringify(await pages[1].evaluate(()=>__slate.LK.slate)),JSON.stringify(await pages[2].evaluate(()=>__slate.LK.slate)));const got=await Promise.all(pages.map(p=>p.evaluate(()=>__slate.marks.length)));
console.log('marks per phone',got.join(','));
const okC=got[2]>=2;console.log(okC?'ok the far phone got marks through the relay':'FAIL relay');if(!okC)process.exitCode=1;
const sdB=await pages[1].evaluate(()=>__slate.marks.map(m=>m.sd?1:0).join('')),sdC=await pages[2].evaluate(()=>__slate.marks.map(m=>m.sd?1:0).join(''));console.log('slate differs flags B,C',sdB,sdC);const okS=/1/.test(sdB)&&/1/.test(sdC);console.log(okS?'ok slate warning on both slaves':'FAIL slate warning');if(!okS)process.exitCode=1;
const st=await pages[0].evaluate(()=>__slate.marks.map(m=>(m.links||[]).map(l=>l.name+':'+l.status+(l.late?'('+l.late+')':'')).join(' ')));console.log(JSON.stringify(st));
const dd=await pages[0].evaluate(()=>__slate.marks.flatMap(m=>(m.links||[]).filter(l=>l.dm!==undefined).map(l=>l.dm+'ms/'+l.fr+'fr/err'+l.er+'/fd'+l.fd)));console.log('frame diff reports',JSON.stringify(dd));const okD=dd.length>=2;console.log(okD?'ok master got frame diff reports':'FAIL no frame diff reports');if(!okD)process.exitCode=1;
console.log('errors',err);await b.close();})();
