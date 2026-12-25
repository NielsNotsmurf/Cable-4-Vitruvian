// Records the real app (the hosted web build, in its store look) with invented lifters into store/raw/en/<source>/.
// Run on the play-store branch, whose exercise list has no Vitruvian media: node store/capture.cjs iphone|ipad|android [abc]
// Clicks go by position, so check the pictures after a layout change.
const {chromium}=require('playwright');const path=require('path');
const N='l-1',A='l-2',i32=x=>x|0,day=864e5,now=new Date(new Date().toISOString().slice(0,10)+'T09:41:00+01:00').getTime();
const E={bench:['ZZ92N8QsBdp6HCh3','Bench Press',62,34],squat:['UjIGHxCav-lS9B2I','Squat',88,52],row:['cJt26IdtckFcJsq1','Bent Over Row',56,31],rdl:['WAB_Z7EUGeUxF9ce','Romanian Deadlift',74,44],ohp:['0040d53f-85c7-4564-b14e-9b38c979b461','Shoulder Press',36,18],curl:['k-PGXPztgc5uS42S','Bicep Curl',22,11.5],inc:['aR4mXWcgsqNaxw4C','Incline Bench Press',52,28],calf:['j3Y1MpvaeGPy0o99','Calf Raise',70,45],hip:['T6Vf4-OIurKVfECK','Hip Thrust',95,68],lat:['8WHxwWifeoVP8vLq','Lateral Raise',13,7]};
const hist=[];let n=0;
const add=(k,t,f)=>{const g='g'+n++;[[N,2],[A,3]].forEach(([l,c])=>hist.push({id:g+l,lifterId:l,exerciseId:E[k][0],exerciseName:E[k][1],timestamp:Math.round(t),mode:'Old School',sets:3,reps:24,topKg:Math.round(E[k][c]*f*2)/2,durationMs:420000,groupId:g}))};
add('bench',now-14*6e4,.76);add('row',now-31*6e4,.76);add('squat',now-49*6e4,.78);
const split=[['squat','rdl','calf'],['bench','ohp','lat'],['row','curl','hip'],['inc','squat','row']];
for(let d=1,k=0;d<80;d+=(k%3?2:3),k++)split[k%4].forEach((x,j)=>add(x,now-d*day-(j*14)*6e4,.76-d*.0018));
const ui={},put=(k,t,v)=>ui[k]={t,v};
const d=new Date(now);put('onboarded','b',true);put('last_account','s',N);put('donate_month','i',d.getUTCFullYear()*100+d.getUTCMonth()+1);put('donate_no_extra','b',true);put('treck_promo_dismissed','b',true);
[N,A].forEach((l,i)=>{put('tour|'+l,'s','done:'+(now-20*day));Object.values(E).forEach((e,j)=>{const id=l+'::'+e[0];put('orm|'+id,'f',e[2+i]);put('orm_src|'+id,'s','BENCHMARK');put('orm_at|'+id,'l',now-(4+j*3)*day)})});
const gw={lifters:[{id:N,name:'Alex',color:i32(0xFF2563EB)},{id:A,name:'Emma',color:i32(0xFFD9467A)}],active:[N,A],favorites:[E.bench[0],E.squat[0],E.row[0],E.hip[0]],history:hist,settings:{autoplay:true}};
const open=async(w,h,s,bt)=>{const b=await chromium.launch();
 const c=await b.newContext({viewport:{width:w,height:h},deviceScaleFactor:s,timezoneId:'Europe/Amsterdam',locale:'en-GB',serviceWorkers:'block'});
 const p=await c.newPage();await p.clock.install({time:now});
 await p.route('**/*',r=>{const u=r.request().url();
  if(u.includes('exercise_dump.json'))return r.fulfill({path:path.join(__dirname,'../app/src/main/assets/exercise_dump.json'),contentType:'application/json'});
  if(!u.startsWith('https://nielsnotsmurf.github.io/')&&!u.startsWith('data:')&&!u.startsWith('blob:'))return r.abort();r.continue()});
 if(bt)await p.addInitScript(()=>Object.defineProperty(navigator,'bluetooth',{configurable:true,value:{getAvailability:async()=>true,getDevices:async()=>[],requestDevice:()=>new Promise(()=>{}),addEventListener(){}}}));
 await p.addInitScript(([g,u])=>{window.Capacitor={isNativePlatform:()=>true,Plugins:{},registerPlugin:()=>({})};if(!localStorage.getItem('web_gateway')){localStorage.setItem('web_gateway',g);localStorage.setItem('clean_ui',u)}localStorage.setItem('web_stats_off','true')},[JSON.stringify(gw),JSON.stringify(ui)]);
 p.on('pageerror',e=>console.log('E',e.message.slice(0,200)));
 await p.goto('https://nielsnotsmurf.github.io/Cable-4-Vitruvian/app/');await p.waitForTimeout(12000);return {b,p}};
const src=process.argv[2];const [W,H,s]={iphone:[440,897,3],android:[412,800,3],ipad:[834,1088,2]}[src],wide=W>=600;
(async()=>{const jobs=[];const run=(f,bt)=>jobs.push((async()=>{const {b,p}=await open(W,H,+s,bt);const sh=async k=>{await p.mouse.move(1,1);await p.waitForTimeout(400);return p.screenshot({path:path.join(__dirname,'raw','en',src,k+'.png')})};
 const w8=ms=>new Promise(r=>setTimeout(r,ms));
 const tab=async i=>{if(wide)await p.mouse.click(44,H/2+(i-2)*66);else await p.mouse.click(W*(i*2+1)/10,H-31);await w8(2500)};
 try{await f(p,sh,w8,tab)}finally{await b.close()}})());
const part=process.argv[3]||'abc';
if(part.includes('a'))run(async(p,sh,w8,tab)=>{await sh('train');await tab(0);await sh('history');await tab(1);await sh('analytics')},1);
if(part.includes('b'))run(async(p,sh,w8,tab)=>{await tab(3);await p.mouse.click(wide?W/2:150,250);await w8(4000);await p.mouse.move(W/2,H*.6);for(let i=0;i<(wide?2:3);i++){await p.mouse.wheel(0,900);await w8(1200)};await sh('setup');
 await p.mouse.click(W/2,H-40);await w8(3000);await p.mouse.click(W/2,H-231);await w8(19000);await sh('live')});
if(part.includes('c'))run(async(p,sh,w8,tab)=>{const n=wide?0:W<430?2:1;await p.mouse.move(W/2,H/2);for(let i=0;i<n;i++){await p.mouse.wheel(0,900);await w8(1200)}
 const y=wide?630:n>1?443:556;await p.mouse.click(wide?155:75,y);await w8(700);await p.mouse.click(wide?395:258,y);await w8(1500);await sh('build');await p.mouse.click(wide?460:220,wide?783:n>1?638:751);await w8(3500);await sh('plan')},1);
await Promise.all(jobs)})()
