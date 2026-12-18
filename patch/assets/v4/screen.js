"use strict";
const main=document.querySelector("main"), page=document.title, blank="—";
const valid=x=>typeof x==="number" && Number.isFinite(x);
const fmt=(x,n=0)=>valid(x)?x.toFixed(n):blank;
const clock=t=>valid(t)&&t>0?new Date(t).toLocaleTimeString([],{hour:"2-digit",minute:"2-digit"}):blank;
const route=id=>{location.href="odview://"+id};
const link=(node,id)=>{node.dataset.go=id;node.setAttribute("role","button");node.tabIndex=0};
document.addEventListener("click",e=>{
 const t=e.target.closest("[data-page],[data-go]");
 if(t){e.preventDefault();route(t.dataset.go||t.dataset.page)}
});
document.addEventListener("keydown",e=>{if(e.key==="Enter"&&e.target.matches('[role="button"]'))e.target.click()});
function add(parent,kind,label,id){
 const el=document.createElement("div");el.className=kind;el.textContent=label;
 if(id)link(el,id);parent.appendChild(el);return el;
}
function row(parent,label,value,id){
 const el=add(parent,"valueRow",label,id);
 const b=document.createElement("b");b.textContent=value;el.appendChild(b);
}
function replace(root,dict){
 const walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
 let t;while((t=walker.nextNode())){
  const key=t.nodeValue.trim();if(Object.prototype.hasOwnProperty.call(dict,key))t.nodeValue=t.nodeValue.replace(key,()=>dict[key]);
 }
}
function segments(el,percent){
 const bars=el.querySelectorAll(".seg i");
 bars.forEach((b,i)=>b.style.background=valid(percent)&&i<Math.round(bars.length*percent/100)?"var(--accent)":"#1E3A40");
}
const samples=[];
function showFour(view){
 const root=document.getElementById("art").content.firstElementChild.cloneNode(true);
 const a=Array.from(root.children), demo=view.demo;
 document.documentElement.style.setProperty("--accent",demo?"#5EEAD4":view.accent||"#5EEAD4");
 if(!demo&&page!=="Daylight"){
  root.querySelectorAll("[style]").forEach(x=>x.setAttribute("style",x.getAttribute("style").replace(/#5eead4\b/ig,"var(--accent)")));
 }
 const d=view.data||{}, c=d.car||{}, pack=(d.pack||{}).telemetry||{}, tyres=c.tyres||{};
 const range=fmt(c.range), soc=fmt(c.soc)+"%", lock=c.lock===1?"Locked":c.lock===2?"Unlocked":blank;
 const inside=fmt(c.temp)+" °C", car=c.name||"My car", win=c.windows==null?blank:c.windows?"Open":"Shut";
 const pair=side=>fmt(tyres[side+" L"],1)+" / "+fmt(tyres[side+" R"],1);
 const trips=((d.drive||{}).trips||[]).filter(t=>t&&t.startTime>0).sort((x,y)=>y.startTime-x.startTime);
 const latest=(d.chosenTrip?trips.find(t=>t.id===d.chosenTrip):trips[0])||{}, today=trips.filter(t=>new Date(t.startTime).toDateString()===new Date().toDateString());
 const total=(ts,key)=>ts.length&&ts.every(t=>valid(t[key])&&t[key]>=0)?ts.reduce((s,t)=>s+t[key],0):null;
 const energy=ts=>valid(total(ts,"energyUsedKwh"))?total(ts,"energyUsedKwh"):ts.length&&ts.every(t=>valid(t.energyPerKm)&&valid(t.distanceKm))?ts.reduce((s,t)=>s+t.energyPerKm*t.distanceKm,0):null;
 const age=valid(c.time)?Math.max(0,Math.floor((Date.now()-c.time)/1000)):null;
 const ageLabel=age===null?"No snapshot":age<60?age+" s ago":Math.floor(age/60)+" min ago";
 const clips=((d.clips||{}).recordings||[]).filter(r=>r&&r.timestamp>0&&/sentry|surveillance|proximity/i.test(r.type||"")).sort((x,y)=>y.timestamp-x.timestamp);
 const key=r=>/^\/video\/id\/[a-f0-9]{32}$/.test(r.videoUrl)?r.videoUrl.slice(10):"";
 const detail=r=>key(r)?"clip"+key(r):"clips";
 const recent=clips.filter(r=>r.timestamp>=Date.now()-7200000&&r.timestamp<=Date.now());
 const seen=r=>["person","animal","vehicle","bike"].filter(k=>r[k+"Count"]>0).join(", ")||r.type||"Recording";
 const button=(label,id)=>add(root,"action",label,id);
 const note=label=>add(root,"note",label);
 if(!demo)root.classList.add("feature",page+"Feature");
 if(page==="Surround"){
  link(a[1].children[0],"demo");link(a[1].children[1],"live");
  if(!demo){
   Object.assign(a[1].children[0].style,{background:"#10252B",color:"#8FB3B5"});
   Object.assign(a[1].children[1].style,{background:"var(--accent)",color:"#06231F"});
   assist(a[2],d,pack);
   a[3].textContent="Delayed vehicle readings for review only. A missing alert does not mean the area is clear. Lane and object tracks are unavailable.";
  }
 }else if(page==="Wheel"){
  wheel(root);
 }else if(!demo){
  switch(page){
   case "Main":{
    replace(a[0],{"● ARMED · REC":(c.sentry||blank).toUpperCase()});link(a[0],"sentrysettings");
    const side=r=>["front","rear","left","right"].find(k=>new RegExp("(^|[^a-z])"+k+"([^a-z]|$)","i").test(r.cameraName||r.side||r.filename||""));
    ["front","rear","left","right"].forEach((dir,i)=>{
     const box=a[1].children[i];const known=recent.some(r=>side(r));
     box.firstElementChild.textContent=known?recent.filter(r=>side(r)===dir).length:blank;
     const active=known&&recent.some(r=>side(r)===dir);
     box.style.background=active?"#155055":"#10252B";box.style.color=active?"#5eead4":"#E9FFFB";
     for(const item of box.children)item.style.color="inherit";
     replace(box,{people:""});
    });
    a[2].textContent=d.clips?recent.length+" recent Sentry clips in the latest page · sides shown only when reported.":"Sentry recordings unavailable.";
    const bar=a[3].children[1];bar.textContent="";
    recent.forEach(r=>{const mark=add(bar,"","",detail(r));mark.style.cssText="position:absolute;top:3px;height:16px;width:4px;left:"+Math.min(99,100-(Date.now()-r.timestamp)/72000)+"%;background:"+(r.personCount?"#FFC857":r.animalCount?"#68DFFF":"#5EEAD4")});
    a[4].textContent="";
    recent.slice(0,2).forEach((r,i)=>row(a[4],clock(r.timestamp),seen(r)+" ›",detail(r)));
    if(!recent.length)row(a[4],"Latest recording","View ›","Recordings");
    replace(a[0],{"Around the car":"Sentry","Sentry":"Surveillance"});
    const zones=a[1];Array.from(zones.children).slice(4).forEach(x=>x.remove());
    vehicle(zones,true);a[5].style.marginTop="8px";
    button("SENTRY SETTINGS","sentrysettings");break;
   }
   case "Recordings":{
    const r=(d.selected?clips.find(x=>key(x)===d.selected):clips[0])||{};
    const play=key(r)?"play"+key(r):"clips";
    replace(root,{"18 Dec · 21:18":r.timestamp?new Date(r.timestamp).toLocaleString():"No Sentry clip loaded","Person, left side":r.timestamp?seen(r):blank,"Sentry":r.type||blank,"16 MB":r.sizeFormatted||blank,"Near":r.peakProximity||blank,"▶ PLAY":key(r)?"PLAY RECORDING ›":"OPEN RECORDINGS ›","What was seen, and when":"Event timeline"});
    a[4].textContent="Event timeline";
    if(d.thumb&&key(r)&&d.thumb===key(r)+".jpg"){
     const img=document.createElement("img");img.src=d.thumb;img.alt="Recording thumbnail";img.style.cssText="width:100%;border-radius:14px";link(img,play);a[1].before(img);
    }
    a[5].textContent="";link(a[3],play);
    const events=((d.events||{}).events||[]).filter(e=>valid(e.start)&&e.start>=0).sort((x,y)=>x.start-y.start);
    for(const e of events){
     const sec=Math.floor(e.start/1000), time=Math.floor(sec/60)+":"+String(sec%60).padStart(2,"0");
     const sides=Array.isArray(e.cameras)?e.cameras.join(", "):"";
     row(a[5],time+" · "+(e.type||"Motion"),sides||blank);
    }
    a[6].textContent=events.length?"Times are relative to the recording.":"No event timeline available.";
    add(root,"cap","Recent recordings");
    clips.slice(0,10).forEach(x=>row(root,new Date(x.timestamp).toLocaleDateString()+" · "+clock(x.timestamp),seen(x)+" ›",detail(x)));
    button("ALL RECORDINGS","clips");break;
   }
   case "Battery":{
    const low=pack.cell_v_min,high=pack.cell_v_max;
    replace(root,{"SHARE":"DETAILS ›","97":fmt(pack.soh,1),"≈58.7 of 60.5 kWh":valid(pack.capacity)?fmt(pack.capacity,1)+" kWh":"Capacity unavailable","still usable":"reported capacity","14 mV spread":fmt(valid(high)&&valid(low)?(high-low)*1000:null)+" mV spread","lowest 3.312 V":"lowest "+fmt(low,3)+" V","highest 3.326 V":"highest "+fmt(high,3)+" V","Pack 402 V":"Pack "+fmt(pack.hv_pack_v)+" V","0.4%/day":blank,"12.7 V":fmt(pack.volt_12v,1)+" V","22–25 °C":fmt(pack.cell_t_min)+"–"+fmt(pack.cell_t_max)+" °C","64%":soc});
    replace(a[0],{"Health check":"Battery report"});
    a[1].replaceChildren();gauge(a[1],pack.soh,"Battery health",fmt(pack.capacity,1)+" kWh");
    segments(root,pack.soh);a[2].children[1].style.display="none";link(a[0],"health");link(a[4],"history");link(a[5],"health");break;
   }
   case "Charging":{
    const kw=c.charging?c.kw:null;
    if(valid(kw)&&valid(c.time)&&Date.now()-c.time<90000&&(!samples.length||c.time>samples[samples.length-1].t)){samples.push({t:c.time,v:kw});if(samples.length>40)samples.shift()}
    if(c.charging===false)samples.length=0;
    const eta=valid(pack.charging_eta_minutes)&&c.charging?(pack.charging_eta_hours||0)*60+pack.charging_eta_minutes:null;
    a[0].replaceChildren();add(a[0],"heading",car);add(a[0],"sub",c.charging?"Charging":c.charging===false?"Not charging":"Charging unavailable");
    a[1].removeAttribute("style");a[1].replaceChildren();
    gauge(a[1],c.soc,fmt(kw,1)+" kW",valid(eta)?fmt(eta)+" min remaining":"");
    row(a[1],"Energy added",fmt(pack.charging_capacity_kwh,1)+" kWh");
    const cap=d.cap||{}, enabled=cap.supported!==false&&cap.enabled===true;
    const reported=enabled?cap.percent:cap.enabled===false?null:pack.target_soc;
    const limit=valid(reported)&&reported>=50&&reported<=100?reported:null;
    a[2].querySelectorAll("svg").forEach(s=>s.remove());
    const graph=add(a[2],"","");graph.style.cssText="display:flex;align-items:end;height:52px;gap:3px";
    if(samples.length<2)add(graph,"sub","Waiting for more power samples");else samples.forEach(s=>{const bar=add(graph,"","");bar.style.cssText="flex:1;background:var(--accent);height:"+Math.max(1,s.v/Math.max(1,...samples.map(x=>x.v))*100)+"%"});
    a[3].textContent="";row(a[3],enabled||cap.enabled===false?"Charge limit":"Reported target",cap.enabled===false?"Off":limit===null?blank:limit+"%");button("CHARGING CONTROLS ›","controls");link(a[4],"history");break;
   }
   case "Trip":{
    replace(root,{"Trip log · Today":d.chosenTrip&&latest.startTime?new Date(latest.startTime).toLocaleDateString():"Latest trip","18:04 → 18:51":clock(latest.startTime)+" → "+clock(latest.endTime),"38.6":fmt(latest.distanceKm,1),"16.2":fmt(valid(latest.energyPerKm)?latest.energyPerKm*100:null,1),"$2.40":fmt(latest.tripCost,2)+" "+(latest.currency||"")});
    if(d.trace&&d.trace.length>1){
     tripPlot(a[2],a[3],a[4].querySelector("svg"),d.trace);
    }else a.slice(2).forEach(el=>el.remove());
    row(root,"Average speed",fmt(latest.avgSpeedKmh)+" km/h");row(root,"Peak speed",fmt(latest.maxSpeedKmh)+" km/h");
    row(root,"Battery",fmt(latest.socStart)+"% → "+fmt(latest.socEnd)+"%");
    if(a[4].parentNode)a[1].before(a[4]);
    button("DRIVING SCORES ›","Score");button("ALL TRIPS ›","trips");
    add(root,"cap","Recent trips");trips.slice(0,6).forEach(t=>row(root,new Date(t.startTime).toLocaleDateString()+" · "+clock(t.startTime),fmt(t.distanceKm,1)+" km ›",Number.isSafeInteger(t.id)&&t.id>0?"trip"+t.id:"trips"));break;
   }
   case "Score":{
    const timing=d.timing||{}, timed=valid(timing.full);
    replace(root,{"Trip log · further down":"Trip · driving scores","Best sprint, 0 → 100 km/h":timed?"0 → 100 km/h · estimated":"Peak speed","6.1":timed?fmt(timing.full,1):fmt(latest.maxSpeedKmh),"s":timed?"s":"km/h","40 → 80: 2.9 s · from the recorded samples, so approximate":valid(timing.mid)?"40 → 80 km/h · about "+fmt(timing.mid,1)+" s":"Recorded during this trip","92/100":fmt(latest.smoothnessScore)+"/100","84":fmt(latest.anticipationScore),"88":fmt(latest.efficiencyScore),"95":fmt(latest.speedDisciplineScore)});
    a[0].textContent="Driving score";a[0].className="heading";
    const ring=document.createElement("div");a[1].before(ring);gauge(ring,latest.smoothnessScore,"Smoothness","Trip score");
    a[4].remove();segments(root,latest.smoothnessScore);link(a[7],"trips");break;
   }
   case "Savings":{
    const dist=total(trips,"distanceKm"),cost=total(trips,"tripCost"),currency=latest.currency||"";
    const ok=view.price>0&&view.use>0&&dist>0&&valid(cost)&&trips.every(t=>t.currency===latest.currency);
    const petrol=ok?dist*view.price*view.use/100:null;
    replace(root,{"LAST 30 DAYS ▾":"30 DAYS · "+trips.length+" TRIPS","Your car · 188 kWh":"Your car · "+fmt(energy(trips),1)+" kWh","$71":fmt(cost,2)+" "+currency,"Petrol car · 7.2 L/100 km":"Petrol · "+(view.use||blank)+" L/100 km","$164":fmt(petrol,2)+" "+currency,"1,184 km · 43% of the petrol cost":fmt(dist,1)+" km · loaded trips","$93":ok?fmt(petrol-cost,2)+" "+currency:blank,"Petrol price: $1.92/L":"Petrol price: "+(view.price||blank)+" "+currency+"/L"});
    [1,3].forEach((k,i)=>{const bar=a[1].children[k];if(bar)bar.style.width=ok?100*(i?petrol:cost)/Math.max(cost,petrol)+"%":"0%"});
    link(a[4],"rates");if(!ok)note("Set fuel rates and load trips with recorded costs to compare.");break;
   }
   case "Automations":{
    a.slice(1,6).forEach(x=>x.remove());const rules=Object.values(d.rules||{}).filter(r=>r&&typeof r==="object"&&!Array.isArray(r));
    const items=document.createElement("div");a[6].before(items);
    replace(a[0],{"Rules":"Automations"});
    add(items,"note",d.rules?rules.length+" rules on the car":"Rules unavailable");
    const counts=add(items,"grid3","");
    for(const [k,list] of [["Automatic",rules.filter(r=>!r.disabled&&!r.manualOnly)],["Manual",rules.filter(r=>!r.disabled&&r.manualOnly)],["Off",rules.filter(r=>r.disabled)]]){
     const box=add(counts,"note",k);add(box,"number",d.rules?list.length:blank);
    }
    rules.forEach(r=>{row(items,r.name||"Rule",r.disabled?"Off":r.manualOnly?"By hand":"Automatic","rules");if(r.lastTriggered>0)add(items,"note","Last ran "+new Date(r.lastTriggered).toLocaleString())});
    link(a[6],"rules");break;
   }
   case "Watch":case "CommandCentre":case "OneHand":case "Daylight":case "Map":
    homeLayout(root,page,{car,lock,range,soc,inside,win,ageLabel,c,tyres,today,total,energy,d});break;
  }
 }
 const go={"WATCH LIVE":"camera","ALL RECORDINGS":"clips","CHARGE HISTORY ›":"history","BATTERY SETTINGS ›":"health","FIND MY CAR":"find","ALL TRIPS":"trips","SENTRY":"Main","UNLOCK":"controls","LOCK":"controls","LOCKS":"controls","BOOT":"controls","VENT":"controls","CLOSE":"controls","FLASH":"controls","CLIMATE":"climate","A/C ON":"climate","COOL":"climate","▶ PLAY":"clips","TRIP DETAILS AND OPTIONS ›":"trips","+ NEW RULE, EDIT OR TEST":"rules","SET PETROL PRICE AND USE":"rates"};
 root.querySelectorAll("button,span,a").forEach(el=>{
  const id=go[el.textContent.trim()]||go[((el.firstChild||{}).nodeValue||"").trim()];
  if(id&&!el.closest("[data-go]"))link(el.closest("button")||el,id);
 });
 if(page==="Trip"&&demo)button("DRIVING SCORES ›","Score");
 main.textContent="";main.appendChild(root);
}

function svgShape(svg,tag,props){
 const item=document.createElementNS("http://www.w3.org/2000/svg",tag);
 Object.keys(props).forEach(key=>item.setAttribute(key,props[key]));svg.appendChild(item);return item;
}
function routePlot(svg,points,w,h){
 svg.textContent="";
 svg.setAttribute("aria-label","Last recorded trip");
 const good=p=>!p.nl&&valid(p.la)&&valid(p.lo)&&Math.abs(p.la)<=90&&Math.abs(p.lo)<=180&&(p.la!==0||p.lo!==0);
 const loc=points.filter(good);if(loc.length<2)return null;
 const x=loc.map(v=>v.lo),y=loc.map(v=>v.la);
 const cx=(Math.min(...x)+Math.max(...x))/2,cy=(Math.min(...y)+Math.max(...y))/2;
 const adj=Math.cos(cy*Math.PI/180),scale=Math.min((w-54)/Math.max(.0001,(Math.max(...x)-Math.min(...x))*adj),(h-72)/Math.max(.0001,Math.max(...y)-Math.min(...y)));
 const pos=v=>[w/2+(v.lo-cx)*adj*scale,h/2+14-(v.la-cy)*scale];
 let prev=null;
 for(const v of points){
  if(!good(v)){prev=null;continue}
  const now=pos(v);
  if(prev)svgShape(svg,"line",{x1:prev[0],y1:prev[1],x2:now[0],y2:now[1],stroke:v.s>=80?"#ffc857":v.s>=40?"#5eead4":"#68deff","stroke-width":4,"stroke-linecap":"round"});
  prev=now;
 }
 const dot=svgShape(svg,"circle",{r:6,fill:"#081418",stroke:"#ffc857","stroke-width":3});
 const set=v=>{dot.style.display=good(v)?"":"none";if(good(v)){const xy=pos(v);dot.setAttribute("cx",xy[0]);dot.setAttribute("cy",xy[1])}};
 set(loc[loc.length-1]);return set;
}
function tripPlot(title,grid,map,points){
 const focus=routePlot(map,points,354,200);
 if(!focus)map.parentElement.textContent="Route unavailable";
 const rows=Array.from(grid.children),cursors=[];
 const fields=["s","so","a","b"];
 const value=(p,k)=>p.pu&&(k==="a"||k==="b")?null:p[k];
 fields.forEach((k,i)=>{
  const svg=rows[2*i+1];svg.textContent="";
  const arr=points.map(p=>value(p,k)),series=arr.filter(valid),h=+svg.getAttribute("height"),base=k==="so"?Math.min(...series):0,scale=Math.max(1,Math.max(...series)-base);
  let path="",move=true;
  arr.forEach((v,j)=>{if(!valid(v)){move=true;return}
   path+=(move?"M":"L")+(282*j/(arr.length-1))+" "+(h-2-(v-base)*(h-4)/scale);move=false});
  if(series.length)svgShape(svg,"path",{d:path,stroke:["#5eead4","#68deff","#ffc857","#ff8a7e"][i],"stroke-width":2,fill:"none"});
  cursors.push(svgShape(svg,"line",{y1:0,y2:h,stroke:"white"}));
 });
 const select=j=>{
  const v=points[j];title.firstElementChild.textContent=valid(v.t)?new Date(v.t).toLocaleTimeString():blank;
  fields.forEach((k,i)=>{const n=value(v,k);rows[i*2].lastElementChild.textContent=valid(n)?fmt(n)+(i?"%":""):blank;
   cursors[i].setAttribute("x1",282*j/(points.length-1));cursors[i].setAttribute("x2",282*j/(points.length-1))});
  if(focus)focus(v);
 };
 grid.style.touchAction="pan-y";grid.onpointerdown=e=>{grid.setPointerCapture(e.pointerId);grid.onpointermove(e)};
 grid.onpointermove=e=>{if(grid.hasPointerCapture(e.pointerId)){const r=rows[1].getBoundingClientRect();select(Math.round(Math.max(0,Math.min(1,(e.clientX-r.left)/r.width))*(points.length-1)))}};
 select(points.length-1);
}
// Home layouts share the live snapshot, native navigation and vehicle artwork.
function homeLayout(root,page,m){
 const {car,lock,range,soc,inside,win,ageLabel,c,tyres,today,total,energy,d}=m;
 const light=page==="Map"||page==="Daylight";
 root.removeAttribute("style");root.replaceChildren();root.className="home "+page+(light?" light":"");
 const el=(kind,text,id,parent=root)=>add(parent,kind,text,id);
 const group=kind=>el(kind,"");
 const tile=(p,k,v,id)=>{const x=el("tile","",id,p);el("sub",k,null,x);el("number",v,null,x);return x};
 const meter=p=>{let track=el("track","",null,p);el("fill","",null,track).style.width=(valid(c.soc)?Math.max(0,Math.min(100,c.soc)):0)+"%"};
 const head=()=>{let h=group("between");el("eyebrow",car,null,h);el("sub",ageLabel+"   ↻","refresh",h)};
 const distance=p=>{let r=el("between","","Battery",p);let v=el("distance",range,null,r);el("units","km",null,v);el("number",soc,null,r);meter(p)};
 const quick=()=>{const q=group("quick");for(const [icon,text,id] of [["⌑","Locks","controls"],["❄","Climate","climate"],["◉","Sentry","Main"],["↯","Charge","Charging"],["◎","Locate","find"]]){
  const x=el("key","",""+id,q);el("disc",icon,null,x);el("sub",text,null,x)}};
 const summary=()=>{const q=group("grid3");tile(q,"Today",fmt(total(today,"distanceKm"),1)+" km","Trip");tile(q,"Energy",fmt(energy(today),1)+" kWh","Trip");tile(q,"Cost",fmt(total(today,"tripCost"),2),"Savings")};
 if(page==="Watch"){
  head();el("heading",c.acc===false?"ACC off":c.acc===true?"ACC on":"Vehicle status");
  el("sub",lock+"  ·  "+soc+"  ·  "+range+" km");
  const radar=group("watchGrid");
  for(const [i,k] of ["Front L","Front R","Rear L","Rear R"].entries()){
   const t=tile(radar,k,fmt(tyres[k],1),"controls");t.style.gridArea=(1+Math.floor(i/2))+" / "+(i%2?3:1)
  }
  vehicle(radar,true);el("sub","Tyre pressure in bar");
  const list=group("sheet");row(list,"Sentry",c.sentry||blank,"Main");row(list,"Cabin",inside,"climate");row(list,"Windows",win,"controls");row(list,"Battery",soc,"Battery");
  quick();
 }else if(page==="CommandCentre"){
  head();const top=group("grid2");const rangeCard=el("tile","","Battery",top);distance(rangeCard);
  const pair=k=>fmt(tyres[k+" L"],1)+" / "+fmt(tyres[k+" R"],1);
  const spec=tile(top,"Tyres · bar",pair("Front"),"controls");el("number",pair("Rear"),null,spec);
  const section=group("grid2");tile(section,"Cabin",inside,"climate");tile(section,"Windows",win,"controls");tile(section,"Locks",lock,"controls");tile(section,"Sentry",c.sentry||blank,"Main");
  const keys=group("grid2");for(const [title,id] of [["Vehicle controls","controls"],["Climate","climate"],["Live cameras","camera"],["Charging","Charging"],["Trip log","Trip"],["Command wheel","Wheel"]])el("button",title,id,keys);
 }else if(page==="OneHand"){
  head();el("heading",lock+" · "+(c.sentry||"Sentry unavailable"));distance(root);vehicle(root);
  el("eyebrow","Controls");quick();
  row(root,"Cabin",inside+"  ›","climate");row(root,"Windows",win+"  ›","controls");
  row(root,"Recent trips","View  ›","Trip");el("button","Command wheel","Wheel");
 }else if(page==="Daylight"){
  head();el("heading",lock+"  ·  "+soc);el("sub",range+" km of range");vehicle(root);
  const hero=group("hero");distance(hero);const q=el("grid2","",null,hero);tile(q,"Cabin",inside,"climate");tile(q,"Sentry",c.sentry||blank,"Main");
  quick();summary();el("button","View trip log","Trip");
 }else{
  const panel=group("mapPanel");const svg=svgShape(panel,"svg",{viewBox:"0 0 354 300",width:354,height:300});
  const plot=routePlot(svg,d.trace||[],354,300);
  svg.querySelectorAll("line").forEach(x=>x.setAttribute("stroke","#5754dc"));
  el("mapTag",plot?"Latest trip":"Route unavailable","Trip",panel);el("locate","Find my car  ›","find",panel);
  head();distance(root);el("sub",lock+"  ·  "+inside);vehicle(root);el("button","All trips","trips");
 }
}
function vehicle(p,top=false){
 const box=add(p,top?"vehicle top":"vehicle","","controls");
 // Offline fallback silhouette. Replace with the app's cached car render when available.
 const svg=svgShape(box,"svg",{viewBox:top?"0 0 100 200":"0 0 340 128",width:"100%",height:"100%"});
 const shape=(d,fill)=>svgShape(svg,"path",{d,fill});
 if(top){
  svgShape(svg,"rect",{x:12,y:7,width:76,height:186,rx:29,fill:"#aac5cd"});
  shape("M19 62 Q50 42 81 62 L75 86 H25Z M24 143 H76 L81 162 Q50 176 19 162Z M17 73 L23 97 V140 L17 151Z M83 73 L77 97 V140 L83 151Z","#152431");
  shape("M20 24 L37 20 V25 L21 31Z M80 24 L63 20 V25 L79 31Z","#fff");
 }else{
  svgShape(svg,"ellipse",{cx:170,cy:105,rx:145,ry:7,fill:"#172637",opacity:.18});
  shape("M15 84 L24 61 L87 48 L133 21 Q195 13 244 25 L306 46 L323 71 L319 92 L300 96 H36 L14 91Z","#91aaba");
  shape("M101 49 L139 26 Q181 21 235 29 L273 47 Z","#152635");
  shape("M176 22 L184 22 L182 50 H174Z M225 26 L230 26 L244 50 H238Z","#829dad");
  shape("M23 65 L306 54 L310 60 L75 71 Z","#c9d9e3");
  shape("M22 67 L61 66 L48 72 L20 73Z","#fff");
  shape("M293 52 L311 54 L315 62 L299 60Z","#f77668");
  for(const cx of [76,262])for(const [r,fill] of [[26,"#0d1921"],[16,"#99abb8"],[11,"#354551"],[4,"#bdceda"]])svgShape(svg,"circle",{cx,cy:88,r,fill});
 }
 if(page==="Surround")return;
 const img=document.createElement("img");img.alt="Vehicle";img.onload=()=>svg.replaceWith(img);img.src="vehicle.png";
}
function assist(panel,d,pack){
 const o=d.assist||{}, age=Date.now()-o.ts;
 const live=valid(o.ts)&&age>=-1000&&age<3000;
 const bs=live?o.blindSpot:null;
 const current=live&&valid(pack.vd_timestamp)&&Math.abs(Date.now()-1000*pack.vd_timestamp)<15000;
 panel.replaceChildren();panel.className="assist";panel.removeAttribute("style");
 const top=add(panel,"between","");add(top,"big",fmt(live?o.speedKmh:null)+" km/h");add(top,"sub",live?"Sample · "+clock(o.ts):"No recent sample");
 const radar=add(panel,"zones","");
 const zone=k=>add(radar,"zone"+(bs&&bs[k]===1?" alert":""),k.toUpperCase()+(bs&&bs[k]===1?" ALERT":""));
 zone("left");vehicle(radar,true);zone("right");
 const msg=bs&&bs.any===1?"Blind-spot alert · side unspecified":bs&&(bs.left===1||bs.right===1)?"Blind-spot alert reported":bs?"No alert reported":"Blind-spot data unavailable";
 add(panel,"sub",msg);
 row(panel,"Gear · steering",(current&&pack.gear!=null?pack.gear:blank)+" · "+fmt(current?pack.steering_deg:null,1)+"°");
 row(panel,"Pack power",fmt(live?o.packKw:null,1)+" kW");
 row(panel,"Accelerator · brake",fmt(live?o.accelPct:null)+"%  ·  "+fmt(live?o.brakePct:null)+"%");
 if(live)setTimeout(()=>{if(panel.isConnected)assist(panel,{},{});},Math.max(1,3000-age));
}

function gauge(parent,value,label,detail){
 const arc=add(parent,"gauge","");
 const svg=svgShape(arc,"svg",{viewBox:"0 0 240 205",width:"100%",height:"100%"});
 const path={d:"M43 181 A100 100 0 1 1 197 181",fill:"none","stroke-width":12,"stroke-linecap":"round",pathLength:100};
 svgShape(svg,"path",{...path,stroke:"#203d45"});
 if(valid(value)&&value>0)svgShape(svg,"path",{...path,stroke:"var(--accent)","stroke-dasharray":Math.min(value,100)+" 100"});
 const center=add(arc,"gaugeValue",fmt(value)+"%");
 add(center,"gaugeText",label);add(center,"gaugeText",detail);
}
function wheel(root){
 root.removeAttribute("style");root.replaceChildren();root.className="wheel";
 add(root,"heading","Choose a command");add(root,"sub","Drag to a shortcut or tap it to open controls.");
 const pad=add(root,"wheelPad","");
 const paths=svgShape(pad,"svg",{viewBox:"0 0 350 350",width:350,height:350});
 const spoke=svgShape(paths,"line",{x1:175,y1:175,x2:175,y2:175,stroke:"var(--accent)","stroke-width":5});
 const items=[["Locks","controls"],["Climate","climate"],["Boot","controls"],["Live view","camera"],["Vent","controls"],["ADAS","Surround"]];
 const spots=items.map(([label,id],i)=>{
  const angle=i*Math.PI/3,x=175+126*Math.sin(angle),y=175-126*Math.cos(angle);
  const el=add(pad,"wheelKey",label,id);el.style.left=x+"px";el.style.top=y+"px";return {x,y,el,id};
 });
 const handle=add(pad,"wheelKey center","Drag");let selected;
 handle.onpointerdown=e=>{selected=null;handle.setPointerCapture(e.pointerId);e.preventDefault()};
 handle.onpointermove=e=>{
  if(!handle.hasPointerCapture(e.pointerId))return;
  const b=pad.getBoundingClientRect(),x=e.clientX-b.left,y=e.clientY-b.top;
  selected=spots.find(s=>Math.hypot(s.x-x,s.y-y)<48);
  spots.forEach(s=>s.el.classList.toggle("target",s===selected));
  spoke.setAttribute("x2",selected?selected.x:Math.max(0,Math.min(350,x)));
  spoke.setAttribute("y2",selected?selected.y:Math.max(0,Math.min(350,y)));
 };
 handle.onpointerup=handle.onpointercancel=e=>{
  spoke.setAttribute("x2",175);spoke.setAttribute("y2",175);spots.forEach(s=>s.el.classList.remove("target"));
  if(e.type==="pointerup"&&selected)route(selected.id);selected=null;
 };
}

window.showFour=showFour;
