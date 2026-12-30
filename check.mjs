import fs from 'node:fs';import vm from 'node:vm';import assert from 'node:assert/strict';import {webcrypto} from 'node:crypto';
const els=new Map();let saved='',exported=null;const el=k=>{if(!els.has(k))els.set(k,{innerHTML:'',textContent:'',value:'',hidden:false,style:{},classList:{toggle(){}},showModal(){},close(){}});return els.get(k)};
const ctx=vm.createContext({Android:{readState:()=>saved,writeState:s=>(saved=s,true),exportFile:(...a)=>{exported=a}},document:{querySelector:el,body:el('body'),addEventListener(){}},window:{},navigator:{},crypto:webcrypto,console,setTimeout:()=>1,clearTimeout(){},setInterval:()=>1,scrollTo(){},confirm:()=>true,URL,Blob,Date,Math,JSON,FormData});
const root='app/src/main/assets/';vm.runInContext(fs.readFileSync(root+'data.js','utf8')+'\n'+fs.readFileSync(root+'app.js','utf8'),ctx);
const run=q=>vm.runInContext(q,ctx);
assert.equal(run('state.tasks.length'),0);
for(const page of ['home','day','week','month','quarter','year','career','fitness','family','finance','habits','journal','reports','settings']){run('go('+JSON.stringify(page)+')');assert.ok(el('#content').innerHTML.length>0,page);}
run('state.tasks.push({id:"test",date:"2027-01-01",title:"Demo",category:"Fitness",time:"09:00",minutes:30,status:"Pending",reminder:"Yes"});change();timer(task("test"));state.timer.started=Date.now()-60000;stop()');
assert.ok(run('state.sessions[0].durationMs')>=60000);assert.equal(run('state.timer'),null);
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
