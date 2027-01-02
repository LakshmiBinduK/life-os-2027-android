const C={Career:"#6756df",Architecture:"#2476d4",AI:"#a045be",Leadership:"#cf8a17",Fitness:"#169a76",Finance:"#e09127",Family:"#d64d86",Habits:"#0899a3",Wellbeing:"#7283b7"};
const M=["January","February","March","April","May","June","July","August","September","October","November","December"];
const R=M.map(m=>m+" goals");
const $=s=>document.querySelector(s), E=v=>String(v??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const id=()=>crypto.randomUUID?crypto.randomUUID():Date.now()+"-"+Math.random();
const iso=d=>String(d.getFullYear()).padStart(4,"0")+"-"+String(d.getMonth()+1).padStart(2,"0")+"-"+String(d.getDate()).padStart(2,"0");
const parse=d=>new Date(d+"T12:00:00"), yearOf=d=>Number(String(d).slice(0,4));
const dateOf=(y,m,day=1)=>{let d=new Date(2000,0,1,12);d.setFullYear(y,m,day);return d};
const dateOk=d=>typeof d==="string"&&/^\d{4}-\d{2}-\d{2}$/.test(d)&&yearOf(d)>0&&!isNaN(parse(d))&&iso(parse(d))===d;
const today=()=>iso(new Date()),mo=d=>Number(d.slice(5,7))-1,qt=d=>Math.floor(mo(d)/3)+1;
const fmt=d=>parse(d).toLocaleDateString("en-IN",{weekday:"long",day:"numeric",month:"long",year:"numeric"});
const dur=m=>Math.floor(m/60)+"h "+Math.round(m%60)+"m", clock=ms=>[Math.floor(ms/3600000),Math.floor(ms/60000)%60,Math.floor(ms/1000)%60].map(n=>String(n).padStart(2,"0")).join(":");
const pct=(a,b)=>b?Math.round(a/b*100):0,dnum=d=>Math.round((parse(d)-dateOf(yearOf(d),0,1))/86400000)+1;
const yearDays=y=>(y%4===0&&(y%100!==0||y%400===0)?366:365);
const mr=(m,y=planningYear)=>[iso(dateOf(y,m,1)),iso(dateOf(y,m+1,0))],qr=(q,y=planningYear)=>[iso(dateOf(y,(q-1)*3,1)),iso(dateOf(y,q*3,0))],yr=(y=planningYear)=>[iso(dateOf(y,0,1)),iso(dateOf(y,11,31))];
const goalYear=g=>dateOk(g.due)?yearOf(g.due):2027;
const reviewKey=k=>planningYear===2027?k:planningYear+"-"+k;
function wr(d){let a=parse(d);a.setDate(a.getDate()-(a.getDay()+6)%7);let b=new Date(a);b.setDate(b.getDate()+6);return [iso(a),iso(b)]}
function seed(){return {schemaVersion:1,categories:{...C},goals:[],tasks:[],sessions:[],timers:[],habits:[],habitLogs:{},journal:{},records:[],reviews:{},theme:"light",busy:false,modifiedAt:0};}
const KEY="life-os-2027-v1";let state,revision=0,dirty=false,conflict=null,busySync=false,saveDelay,view="home",date=today(),planningYear=yearOf(date),month=mo(date),quarter=qt(date),filter="All",installEvent;
try{state=JSON.parse(Android.readState()||"null")||seed();}catch{state=seed();}
function normalizeState(){if(!state.categories||typeof state.categories!=="object"||Array.isArray(state.categories))state.categories={...C};for(const k of Object.keys(C))delete C[k];for(const [k,v] of Object.entries(state.categories))if(k&&typeof v==="string"&&/^#[0-9a-f]{6}$/i.test(v))C[k]=v;if(!Object.keys(C).length){Object.assign(C,{Career:"#6756df",Architecture:"#2476d4",AI:"#a045be",Leadership:"#cf8a17",Fitness:"#169a76",Finance:"#e09127",Family:"#d64d86",Habits:"#0899a3",Wellbeing:"#7283b7"});state.categories={...C};}state.timers=Array.isArray(state.timers)?state.timers:(state.timer?[state.timer]:[]);delete state.timer;}
normalizeState();
function status(v){$("#sync").textContent=v}function toast(v){let x=$("#toast");x.textContent=v;x.style.display="block";clearTimeout(toast.t);toast.t=setTimeout(()=>x.style.display="none",3500)}
function saveLocal(){try{if(!Android.writeState(JSON.stringify(state)))throw Error("Save failed");status("Saved on device");return true;}catch(e){status("Save failed");toast("Could not save changes to this device. Please export a backup and try again.");return false;}}
function change(){state.modifiedAt=Date.now();const saved=saveLocal();draw();return saved;}
function sync(){status("Saved on device");}
function nativeRefresh(){try{let s=JSON.parse(Android.readState()||"null");if(s){state=s;normalizeState();draw();status("Saved on device");}}catch{}}
const tasks=(a,b=a)=>state.tasks.filter(t=>t.date>=a&&t.date<=b), task=id=>state.tasks.find(t=>t.id===id);
const stats=ts=>({done:ts.filter(t=>t.status==="Completed").length,total:ts.filter(t=>t.status!=="Skipped").length,get p(){return pct(this.done,this.total)}});
const mins=(a,b,c)=>state.sessions.filter(s=>s.date>=a&&s.date<=b&&(!c||c===s.category)).reduce((x,s)=>x+s.durationMs/60000,0), taskMins=id=>state.sessions.filter(s=>s.taskId===id).reduce((x,s)=>x+s.durationMs/60000,0);
function elapsed(t){return t?Math.max(0,(+t.acc||0)+(t.started?Date.now()-t.started:0)):0;}
function timer(t){if(!t)return;let active=state.timers.find(x=>x.taskId===t.id);if(active){if(active.started){active.acc=elapsed(active);active.started=null;}else active.started=Date.now();}else{state.timers.push({id:id(),taskId:t.id,title:t.title,category:t.category,date:t.date,start:Date.now(),started:Date.now(),acc:0});if(t.status==="Pending")t.status="In progress";}change();}
function stop(timerId){let i=state.timers.findIndex(x=>x.id===timerId||x.taskId===timerId);if(i<0)return;let t=state.timers[i],duration=elapsed(t),end=Date.now();state.sessions.push({id:id(),taskId:t.taskId,title:t.title,category:t.category,date:t.date,start:t.start,end,durationMs:duration,notes:""});state.timers.splice(i,1);change();toast("Session saved");}
function getFile(name,data,mime){Android.exportFile(name,data,mime); }
const csv=r=>r.map(a=>a.map(x=>'"'+String(x??"").replaceAll('"','""')+'"').join(",")).join("\r\n");
