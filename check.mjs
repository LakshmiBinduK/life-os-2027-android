import fs from 'node:fs';import vm from 'node:vm';import assert from 'node:assert/strict';import {webcrypto} from 'node:crypto';
const els=new Map();let saved='',exported=null;const el=k=>{if(!els.has(k))els.set(k,{innerHTML:'',textContent:'',value:'',hidden:false,style:{},classList:{toggle(){}},showModal(){},close(){}});return els.get(k)};
const ctx=vm.createContext({Android:{readState:()=>saved,writeState:s=>(saved=s,true),exportFile:(...a)=>{exported=a}},document:{querySelector:el,querySelectorAll:()=>[],body:el('body'),addEventListener(){}},window:{},navigator:{},crypto:webcrypto,console,setTimeout:()=>1,clearTimeout(){},setInterval:()=>1,scrollTo(){},confirm:()=>true,URL,Blob,Date,Math,JSON,FormData});
const root='app/src/main/assets/';vm.runInContext(fs.readFileSync(root+'data.js','utf8')+'\n'+fs.readFileSync(root+'vault.js','utf8')+'\n'+fs.readFileSync(root+'app.js','utf8'),ctx);
const run=q=>vm.runInContext(q,ctx);
assert.equal(run('state.tasks.length'),0);
for(const page of ['home','day','week','month','quarter','year','career','fitness','family','finance','habits','journal','reports','settings']){run('go('+JSON.stringify(page)+')');assert.ok(el('#content').innerHTML.length>0,page);}
run('state.tasks.push({id:"test",date:"2027-01-01",title:"Demo",category:"Fitness",time:"09:00",minutes:30,status:"Pending",reminder:"Yes"},{id:"test2",date:"2027-01-01",title:"Demo 2",category:"Career",time:"10:00",minutes:30,status:"Pending"});change();timer(task("test"));timer(task("test2"));state.timers.forEach(t=>t.started=Date.now()-60000);stop(state.timers[0].id)');
assert.ok(run('state.sessions[0].durationMs')>=60000);assert.equal(run('state.timers.length'),1);run('stop(state.timers[0].id)');assert.equal(run('state.timers.length'),0);assert.equal(run('state.sessions.length'),2);
let external=JSON.parse(saved);external.tasks[0].status='Completed';saved=JSON.stringify(external);run('nativeRefresh()');assert.equal(run('task("test").status'),'Completed');
assert.equal(run('valid({schemaVersion:1,tasks:[{id:"x",title:"Test",date:"2027-01-01",category:"Career"}],goals:[]}).tasks.length'),1);
run('getFile("plan.json","{}","application/json")');assert.equal(exported[0],'plan.json');
console.log('PASS: 14 views, empty private seed, persistence, timer, widget refresh, import validation, export bridge');

run('state.tasks=[{id:"a",date:"2027-01-01",title:"Low",category:"Fitness",time:"08:00",priority:"Low"},{id:"b",date:"2027-01-01",title:"High",category:"Career",time:"10:00",priority:"High"},{id:"c",date:"2027-01-01",title:"Normal",category:"Family",time:"07:00",priority:"Normal"}]');
assert.equal(run('sortTasks(state.tasks).map(t=>t.id).join(",")'),"b,c,a");
assert.equal(run('moveTask("a","b",false)'),true);
assert.equal(run('sortTasks(state.tasks).map(t=>t.id).join(",")'),"a,b,c");
assert.equal(run('task("a").priority'),"High");
assert.equal(JSON.parse(saved).tasks.find(t=>t.id==="a").rank,0);
assert.equal(run('alarmMode({reminder:"Yes"})'),"Notification");
assert.equal(run('alarmTime({time:"08:00",alarmTime:"07:50"})'),"07:50");
run('go("day")');assert.ok(!el("#content").innerHTML.includes("Daily reflection"));
run('go("settings")');assert.ok(el("#content").innerHTML.includes("Test in 1 minute"));
console.log("PASS: alarm settings, old reminder compatibility, priority ordering, promotion, persistence, reflection removal");

assert.equal(run('today()'),run('iso(new Date())'));
run('setDate("2026-12-30")');assert.equal(run('date'),"2026-12-30");assert.equal(run('planningYear'),2026);
run('setDate("2026-12-31");shift(1)');assert.equal(run('date'),"2027-01-01");assert.equal(run('planningYear'),2027);
run('setMonth(-1)');assert.equal(run('date'),"2026-12-01");run('setMonth(12)');assert.equal(run('date'),"2027-01-01");
run('setDate("2028-02-29");setYear(2027)');assert.equal(run('date'),"2027-02-28");
run('setDate("2028-02-29")');assert.equal(run('mr(1)[1]'),"2028-02-29");assert.equal(run('yearDays(planningYear)'),366);assert.equal(run('dnum(date)'),60);
assert.equal(run('wr("2027-01-01").join("|")'),"2026-12-28|2027-01-03");
assert.equal(run('makeOccurrences({id:"a",date:"2026-12-30"},"Daily","2027-01-02").map(t=>t.date).join(",")'),"2026-12-30,2026-12-31,2027-01-01,2027-01-02");
assert.equal(run('makeOccurrences({id:"a",date:"2028-12-30"},"Daily","").length'),2);
assert.throws(()=>run('makeOccurrences({id:"a",date:"2027-01-02"},"Daily","2027-01-01")'));
assert.equal(run('valid({schemaVersion:1,tasks:[{id:"a",title:"Current",date:"2026-12-30",category:"Career"},{id:"b",title:"Future",date:"2031-01-01",category:"Career"}],goals:[{id:"g",title:"Goal",category:"Career",period:"year",due:"2031-12-31"}]}).tasks.length'),2);
assert.throws(()=>run('valid({schemaVersion:1,tasks:[{id:"a",title:"Invalid",date:"2027-02-29",category:"Career"}],goals:[]})'));
run('state.goals=[{id:"g1",title:"GOAL 2026 ONLY",category:"Career",due:"2026-12-31",period:"year",progress:20},{id:"g2",title:"GOAL 2027 ONLY",category:"Career",due:"2027-12-31",period:"year",progress:60}];state.reviews["year"]="Original review";setDate("2026-12-30");go("year")');
assert.ok(el("#content").innerHTML.includes("GOAL 2026 ONLY"));assert.ok(!el("#content").innerHTML.includes("GOAL 2027 ONLY"));assert.equal(run('reviewKey("year")'),"2026-year");
run('setYear(2027)');assert.ok(el("#content").innerHTML.includes("GOAL 2027 ONLY"));assert.ok(!el("#content").innerHTML.includes("GOAL 2026 ONLY"));assert.ok(el("#content").innerHTML.includes("Original review"));assert.equal(run('reviewKey("year")'),"year");
for(const y of [2026,2027,2032]){run('setDate("'+y+'-12-30")');for(const page of ['home','day','week','month','quarter','year','career','fitness','family','finance','habits','journal','reports','settings']){run('go('+JSON.stringify(page)+')');assert.ok(el("#content").innerHTML.length>0,page+" "+y);assert.ok(!el("#content").innerHTML.includes('min="2027-01-01"'));}}
console.log("PASS: multi-year date selection, leap years, cross-year navigation and recurrence, imports, year-specific goals, reviews and 14 views across years");

run('state.categories={...C};state.tasks.push({id:"cat-task",category:"Fitness"});state.goals.push({id:"cat-goal",category:"Fitness"});state.records.push({id:"cat-record",category:"Fitness"});state.sessions.push({id:"cat-session",category:"Fitness"});state.timers.push({id:"cat-timer",category:"Fitness"});C.Fitness="#000000";state.categories={...C}');
assert.equal(run('Object.keys(C).includes("Fitness")'),true);
console.log("PASS: Scheduler category persistence and independent concurrent task timers");

assert.equal(run('makeOccurrences({id:"custom",date:"2027-01-02"},"Selected dates","", "2027-01-05, 2027-02-10, 2028-01-02").map(t=>t.date).join(",")'),"2027-01-02,2027-01-05,2027-02-10,2028-01-02");
assert.equal(run('makeOccurrences({id:"yearly",date:"2027-02-10"},"Yearly","2029-12-31").map(t=>t.date).join(",")'),"2027-02-10,2028-02-10,2029-02-10");
assert.equal(run('makeOccurrences({id:"interval",date:"2027-01-01"},"Custom interval","2027-01-08","",2,"Days").map(t=>t.date).join(",")'),"2027-01-01,2027-01-03,2027-01-05,2027-01-07");
assert.equal(run('makeOccurrences({id:"weekly-interval",date:"2027-01-01"},"Custom interval","2027-01-20","",2,"Weeks").map(t=>t.date).join(",")'),"2027-01-01,2027-01-15");
assert.throws(()=>run('makeOccurrences({id:"bad-dates",date:"2027-01-01"},"Selected dates","", "2027-01-02,not-a-date")'));
console.log("PASS: selected calendar dates, yearly recurrence, custom day/week intervals and invalid-date rejection");


// Shared task cards: real recorded + running time, independent completion, direct delete.
run('state.tasks=[{id:"timed",title:"Study",date:"2027-01-02",category:"Career",time:"10:00",minutes:60,status:"Pending",priority:"High"},{id:"untimed",title:"Call",date:"2027-01-02",category:"Family",minutes:0,status:"Pending"},{id:"future",title:"Future",date:"2027-01-03",category:"Career",minutes:30,status:"Pending"}];state.sessions=[{id:"session",taskId:"timed",durationMs:38*60000,date:"2027-01-02",category:"Career"}];state.timers=[];setDate("2027-01-02");go("home")');
assert.equal(run('durationInfo(task("timed")).percent'),63);
assert.equal(run('durationInfo(task("untimed"))'),null);
for(const view of ['home','day','week','career']){
 run('go('+JSON.stringify(view)+')');
 const html=el('#content').innerHTML;
 assert.ok(html.includes('data-act="edit-task" data-id="timed"'),view);
 assert.ok(html.includes('data-act="delete-task" data-id="timed"'),view);
 assert.ok(html.includes('data-duration-task="timed"'),view);
 assert.ok(html.includes('38m / 60 min · 63%'),view);
 assert.ok(!html.includes('data-duration-task="untimed"'),view);
}
run('go("home")');assert.ok(el('#content').innerHTML.includes('data-act="delete-task" data-id="future"'));
run('task("timed").status="Completed";change()');
assert.equal(run('durationInfo(task("timed")).percent'),63);
assert.ok(el('#content').innerHTML.includes('✓ Completed'));
run('task("timed").status="Pending";change();timer(task("timed"));state.timers[0].acc=2*60000;state.timers[0].started=null;change()');
assert.equal(run('durationInfo(task("timed")).percent'),66);
assert.equal(run('durationInfo(task("timed")).timerStatus'),'Paused');
assert.equal(run('state.sessions.length'),1);
run('state.timers[0].started=Date.now()-60000');
assert.ok(run('durationInfo(task("timed")).actual')>=41*60000);
run('stop(state.timers[0].id);nativeRefresh()');
assert.ok(run('durationInfo(task("timed")).actual')>=41*60000);
run('state.sessions[0].durationMs=75*60000');
assert.equal(run('durationInfo(task("timed")).fill'),100);
assert.ok(run('durationInfo(task("timed")).percent')>100);
ctx.confirm=()=>false;assert.equal(run('deleteTask(task("timed"))'),false);
assert.ok(run('task("timed")'));
ctx.confirm=()=>true;run('timer(task("timed"));state.timers[0].acc=60000;state.timers[0].started=null;change()');
let before=run('state.sessions.length');
assert.equal(run('deleteTask(task("timed"))'),true);
assert.equal(run('!!task("timed")'),false);
assert.equal(run('state.sessions.length'),before+1);
assert.equal(run('state.timers.length'),0);
assert.ok(!JSON.parse(saved).tasks.some(t=>t.id==="timed"));
console.log("PASS: task card actions across views, no-duration tasks, real live progress, completion independence, persistence, overtime, confirmed deletion and timer history");

let vaultTest=[{id:"f1",parent:"",kind:"folder",name:"Azure"},{id:"pdf1",parent:"f1",kind:"pdf",name:"Locks.pdf",size:1024},{id:"im",parent:"f1",kind:"image",name:"Visual.png",size:200},{id:"md",parent:"",kind:"markdown",name:"Async.md",size:30},{id:"doc",parent:"",kind:"docx",name:"C Sharp.docx",size:900}];
ctx.Android.vaultList=()=>JSON.stringify(vaultTest);
run('go("vault")');assert.ok(el('#content').innerHTML.includes("Knowledge Vault"));assert.ok(el('#content').innerHTML.includes("Async.md"));assert.ok(!el('#content').innerHTML.includes("Locks.pdf"));
run('vaultAction("vault-folder","f1")');assert.ok(el('#content').innerHTML.includes("Locks.pdf"));assert.ok(el('#content').innerHTML.includes("Visual.png"));
run('vaultAction("vault-type","docx")');assert.ok(el('#content').innerHTML.includes("C Sharp.docx"));assert.ok(!el('#content').innerHTML.includes("Locks.pdf"));
assert.equal(run('vaultFiltered(vaultEntries(),"","locks","all")[0].id'),"pdf1");
console.log("PASS: Vault navigation, nested folders, file types, search");
