/* Knowledge Vault metadata lives in private Android storage, separate from planner JSON. */
let vaultFolder="",vaultQuery="",vaultType="all";
const vaultKinds={folder:["Folder","📁"],pdf:["PDF","📕"],markdown:["Markdown","📝"],docx:["Word","📘"],image:["Image","🖼️"]};
function vaultEntries(){try{const entries=JSON.parse(Android.vaultList());return Array.isArray(entries)?entries:[]}catch{return []}}
function vaultParent(entries,id){return entries.find(x=>x.id===id&&x.kind==="folder")?.parent||""}
function vaultFiltered(entries,folder,query,type){
 const q=query.trim().toLowerCase();
 return entries.filter(x=>(q||type!=="all"||x.parent===folder)&&(!q||x.name.toLowerCase().includes(q))&&(type==="all"||x.kind===type)).sort((a,b)=>(a.kind==="folder"?0:1)-(b.kind==="folder"?0:1)||a.name.localeCompare(b.name));
}
function vaultTrail(entries,folder){
 let chain=[],seen=new Set();
 for(let k=folder;k&&!seen.has(k);){seen.add(k);let f=entries.find(x=>x.id===k&&x.kind==="folder");if(!f)break;chain.unshift(f);k=f.parent||"";}
 return chain;
}
function vaultBytes(n){return n>=1048576?(n/1048576).toFixed(1)+" MB":Math.max(1,Math.ceil(n/1024))+" KB"}
function vaultPage(){
 const all=vaultEntries();if(vaultFolder&&!all.some(x=>x.id===vaultFolder&&x.kind==="folder"))vaultFolder="";
 return '<section class="vault-banner"><div><h2>Knowledge Vault</h2><p>Your study library, available offline.</p></div><span class="vault-banner-icon" aria-hidden="true">📚</span></section>'+
 '<div class="vault-toolbar">'+btn("vault-import","＋ Import file","","primary")+btn("vault-new-folder","＋ Folder")+'</div>'+
 '<div class="vault-filters">'+[["all","All"],["pdf","PDF"],["markdown","Markdown"],["docx","Word"],["image","Images"]].map(([k,l])=>btn("vault-type",l,k,vaultType===k?"primary small":"small")).join("")+'</div>'+
 '<div class="row vault-search"><input type="search" id="vaultSearch" placeholder="Search your vault" aria-label="Search Knowledge Vault" value="'+E(vaultQuery)+'">'+btn("vault-search","Search")+(vaultQuery?btn("vault-clear","Clear"):"")+'</div>'+
 '<div class="vault-path">'+btn("vault-folder","Vault","", "small quiet")+vaultTrail(all,vaultFolder).map(f=>'<span aria-hidden="true">›</span>'+btn("vault-folder",E(f.name),f.id,"small quiet")).join("")+'</div>'+
 '<div class="card vault-list"><div class="between"><h2>'+(vaultQuery||vaultType!=="all"?"Results":vaultFolder?"Folder contents":"Study library")+'</h2><span class="muted">'+vaultFiltered(all,vaultFolder,vaultQuery,vaultType).length+' items</span></div>'+
 (vaultFiltered(all,vaultFolder,vaultQuery,vaultType).map(vaultRow).join("")||'<div class="empty vault-empty"><div aria-hidden="true">📂</div><p>'+(vaultQuery||vaultType!=="all"?"No matching study materials.":"Import a PDF, Markdown, Word document or image, or create a folder.")+'</p></div>')+'</div>'+
 '<p class="muted">Imported files are copied to private app storage. Export originals before uninstalling; the planner JSON backup does not contain study files.</p>';
}
function vaultRow(x){
 const [label,icon]=vaultKinds[x.kind]||["File","📄"];
 return '<div class="vault-item"><button type="button" class="vault-item-open" data-act="'+(x.kind==="folder"?"vault-folder":"vault-open")+'" data-id="'+E(x.id)+'" aria-label="Open '+E(x.name)+'"><span class="vault-icon vault-'+E(x.kind)+'" aria-hidden="true">'+icon+'</span><span class="grow"><strong>'+E(x.name)+'</strong><span class="muted">'+label+(x.kind==="folder"?"":" · "+vaultBytes(x.size||0))+'</span></span><span aria-hidden="true">›</span></button><div class="vault-item-actions">'+btn("vault-rename","✎",x.id,"small")+(x.kind!=="folder"?btn("vault-export","⇩",x.id,"small"):"")+btn("vault-delete","🗑",x.id,"small danger")+'</div></div>';
}
function vaultRefresh(message){if(message)toast(message);if(view==="vault")draw();}
function vaultResult(action){try{const err=action();if(err){toast(err);return false;}vaultRefresh();return true;}catch{toast("Could not complete this vault action.");return false;}}
function vaultAction(a,k){
 const all=vaultEntries(),entry=all.find(x=>x.id===k);
 switch(a){
 case"vault-folder":vaultFolder=k;vaultQuery="";vaultType="all";draw();break;
 case"vault-type":vaultType=k;draw();break;
 case"vault-search":vaultQuery=$("#vaultSearch").value.trim();draw();break;
 case"vault-clear":vaultQuery="";vaultType="all";draw();break;
 case"vault-import":Android.pickVaultFile(vaultFolder);break;
 case"vault-open":if(entry)Android.openVaultFile(k);break;
 case"vault-export":if(entry)Android.exportVaultFile(k);break;
 case"vault-new-folder":modal("New folder",field("Folder name","name","","text",'required maxlength="120"'),fd=>vaultResult(()=>Android.createVaultFolder(vaultFolder,fd.get("name").trim())));break;
 case"vault-rename":if(entry)modal("Rename "+(entry.kind==="folder"?"folder":"file"),field("Name","name",entry.name,"text",'required maxlength="180"'),fd=>vaultResult(()=>Android.renameVaultEntry(k,fd.get("name").trim())));break;
 case"vault-delete":if(entry&&confirm("Delete "+entry.name+"?"+(entry.kind==="folder"?" The folder must be empty.":" This removes the saved copy, not your original file.")))vaultResult(()=>Android.deleteVaultEntry(k));break;
 }
}
