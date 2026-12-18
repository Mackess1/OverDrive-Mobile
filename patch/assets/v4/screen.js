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
 if(page==="Surround"){
  link(a[1].children[0],"demo");link(a[1].children[1],"live");
  if(!demo){
   a[1].children[0].style.cssText+=";background:#10252B;color:#8FB3B5";
   a[1].children[1].style.cssText+=";background:var(--accent);color:#06231F";
   a[2].textContent="";a[2].style.cssText+=";display:grid;place-items:center";
   const stamp=pack.vd_timestamp||pack.utc;
   const ageMs=Date.now()-stamp*1000;
   const fresh=valid(stamp)&&ageMs>=0&&ageMs<60000;
   const panel=add(a[2],"","");panel.style.width="85%";
   add(panel,"cap",fresh?"Last vehicle sample · "+clock(stamp*1000):"No recent vehicle sample");
   row(panel,"Speed",fmt(fresh?pack.speed:null)+" km/h");
   row(panel,"Gear",fresh&&pack.gear!=null?String(pack.gear):blank);
   row(panel,"Steering",fmt(fresh?pack.steering_deg:null,1)+"°");
   add(panel,"note","Lane and traffic data unavailable");
   a[3].textContent="This phone connection does not provide lane or vehicle tracks. Select Demo to see the example.";
  }
 }else if(page==="Wheel"){
  const targets=["controls","climate","controls","controls","camera","controls"];
  replace(root,{"Let go to send. Back to the middle cancels.":"Release to open controls. Return to center to cancel.","release to send":"open controls","CLIMATE 22°":"CLIMATE"});
  for(let k=0;k<6;k++)link(a[4+k],targets[k]);
  const handle=a[11];
  if(!demo){a[10].style.display="none";handle.style.top="488px";handle.style.left="149px";handle.style.width="92px";handle.style.borderRadius="28px";}handle.style.touchAction="none";
  let selected=-1;
  handle.onpointerdown=e=>{selected=-1;handle.setPointerCapture(e.pointerId);e.preventDefault()};
  handle.onpointermove=e=>{
   if(!handle.hasPointerCapture(e.pointerId))return;
   const box=root.getBoundingClientRect(),x=e.clientX-box.left,y=e.clientY-box.top;
   selected=-1;
   for(let i=0;i<6;i++){
    const zone=a[4+i];const hit=Math.abs(x-(85+110*(i%3)))<54&&Math.abs(y-(i<3?387:631))<82;
    zone.style.color=hit?"#FFC857":"";if(hit)selected=i;
   }
   handle.style.transform="translate("+Math.max(-110,Math.min(110,x-195))+"px,"+Math.max(-114,Math.min(114,y-510))+"px)";
  };
  handle.onpointercancel=handle.onpointerup=e=>{
   handle.style.transform="";for(let i=4;i<10;i++)a[i].style.color="";
   if(e.type==="pointerup"&&selected>=0)route(targets[selected]);selected=-1;
  };
 }else if(!demo){
  switch(page){
   case "Main":{
    replace(a[0],{"● ARMED · REC":(c.sentry||blank).toUpperCase()});link(a[0],"sentrysettings");
    const side=r=>["front","rear","left","right"].find(k=>new RegExp("(^|[^a-z])"+k+"([^a-z]|$)","i").test(r.cameraName||r.side||r.filename||""));
    ["front","rear","left","right"].forEach((dir,i)=>{
     const box=a[1].children[i];const known=recent.some(r=>side(r));
     box.firstElementChild.textContent=known?recent.filter(r=>side(r)===dir).length:blank;
     if(i===2){box.style.background="#10252B";box.style.color="#E9FFFB";replace(box,{people:""});}
    });
    a[2].textContent=d.clips?recent.length+" recent Sentry clips in the latest page · sides shown only when reported.":"Sentry recordings unavailable.";
    const bar=a[3].children[1];bar.textContent="";
    recent.forEach(r=>{const mark=add(bar,"","",detail(r));mark.style.cssText="position:absolute;top:3px;height:16px;width:4px;left:"+Math.min(99,100-(Date.now()-r.timestamp)/72000)+"%;background:"+(r.personCount?"#FFC857":r.animalCount?"#68DFFF":"#5EEAD4")});
    a[4].textContent="";
    recent.slice(0,2).forEach((r,i)=>row(a[4],clock(r.timestamp),seen(r)+" ›",detail(r)));
    if(!recent.length)row(a[4],"Latest recording","View ›","Recordings");
    button("SENTRY SETTINGS","sentrysettings");break;
   }
   case "Recordings":{
    const r=(d.selected?clips.find(x=>key(x)===d.selected):clips[0])||{};
    const play=key(r)?"play"+key(r):"clips";
    replace(root,{"18 Dec · 21:18":r.timestamp?new Date(r.timestamp).toLocaleString():"No Sentry clip loaded","Person, left side":r.timestamp?seen(r):blank,"Sentry":r.type||blank,"16 MB":r.sizeFormatted||blank,"Near":r.peakProximity||blank,"▶ PLAY":key(r)?"PLAY RECORDING ›":"OPEN RECORDINGS ›","What was seen, and when":"Event timeline"});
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
    segments(root,pack.soh);a[2].children[1].style.display="none";link(a[0],"health");link(a[4],"history");link(a[5],"health");break;
   }
   case "Charging":{
    const kw=c.charging?c.kw:null;
    if(valid(kw)&&valid(c.time)&&Date.now()-c.time<90000&&(!samples.length||c.time>samples[samples.length-1].t)){samples.push({t:c.time,v:kw});if(samples.length>40)samples.shift()}
    if(c.charging===false)samples.length=0;
    const eta=valid(pack.charging_eta_minutes)&&c.charging?(pack.charging_eta_hours||0)*60+pack.charging_eta_minutes:null;
    replace(root,{"● Charging · DC fast":c.charging?"● Charging":"Battery","Filling up":c.charging?"Filling up":c.charging===false?"Not charging":"Charging","52":fmt(c.soc),"71":fmt(kw,1),"peak 86 kW":"peak "+fmt(Math.max(...samples.map(x=>x.v)),1)+" kW","14 min":fmt(eta)+" min","ready about 21:58 · estimate":"vehicle estimate","To your limit":"Remaining","+18.4 kWh":fmt(pack.charging_capacity_kwh,1)+" kWh"});
    const tank=a[1].children[0];tank.children[0].style.height=(valid(c.soc)?3.14*Math.max(0,Math.min(100,c.soc)):0)+"px";
    const cap=d.cap||{}, enabled=cap.supported!==false&&cap.enabled===true;
    const reported=enabled?cap.percent:cap.enabled===false?null:pack.target_soc;
    const limit=valid(reported)&&reported>=50&&reported<=100?reported:null;
    if(limit!==null){
     const y=8+3.14*(100-limit);
     tank.children[1].style.top=y+"px";tank.children[2].style.top=Math.max(1,y-18)+"px";tank.children[2].textContent=limit+"%";
    }else Array.from(tank.children).slice(1).forEach(e=>e.remove());
    a[2].querySelectorAll("svg").forEach(s=>s.remove());
    const graph=add(a[2],"","");graph.style.cssText="display:flex;align-items:end;height:52px;gap:3px";
    samples.forEach(s=>{const bar=add(graph,"","");bar.style.cssText="flex:1;background:var(--accent);height:"+Math.max(1,s.v/Math.max(1,...samples.map(x=>x.v))*100)+"%"});
    a[3].textContent="";row(a[3],enabled||cap.enabled===false?"Charge limit":"Reported target",cap.enabled===false?"Off":limit===null?blank:limit+"%");button("CHARGING CONTROLS ›","controls");link(a[4],"history");break;
   }
   case "Trip":{
    replace(root,{"Trip log · Today":d.chosenTrip&&latest.startTime?new Date(latest.startTime).toLocaleDateString():"Latest trip","18:04 → 18:51":clock(latest.startTime)+" → "+clock(latest.endTime),"38.6":fmt(latest.distanceKm,1),"16.2":fmt(valid(latest.energyPerKm)?latest.energyPerKm*100:null,1),"$2.40":fmt(latest.tripCost,2)+" "+(latest.currency||"")});
    if(d.trace&&d.trace.length>1){
     tripPlot(a[2],a[3],a[4].querySelector("svg"),d.trace);
    }else a.slice(2).forEach(el=>el.remove());
    row(root,"Average speed",fmt(latest.avgSpeedKmh)+" km/h");row(root,"Peak speed",fmt(latest.maxSpeedKmh)+" km/h");
    row(root,"Battery",fmt(latest.socStart)+"% → "+fmt(latest.socEnd)+"%");
    button("DRIVING SCORES ›","Score");button("ALL TRIPS ›","trips");
    add(root,"cap","Recent trips");trips.slice(0,6).forEach(t=>row(root,new Date(t.startTime).toLocaleDateString()+" · "+clock(t.startTime),fmt(t.distanceKm,1)+" km ›",Number.isSafeInteger(t.id)&&t.id>0?"trip"+t.id:"trips"));break;
   }
   case "Score":{
    const timing=d.timing||{}, timed=valid(timing.full);
    replace(root,{"Trip log · further down":"Trip · driving scores","Best sprint, 0 → 100 km/h":timed?"0 → 100 km/h · estimated":"Peak speed","6.1":timed?fmt(timing.full,1):fmt(latest.maxSpeedKmh),"s":timed?"s":"km/h","40 → 80: 2.9 s · from the recorded samples, so approximate":valid(timing.mid)?"40 → 80 km/h · about "+fmt(timing.mid,1)+" s":"Recorded during this trip","92/100":fmt(latest.smoothnessScore)+"/100","84":fmt(latest.anticipationScore),"88":fmt(latest.efficiencyScore),"95":fmt(latest.speedDisciplineScore)});
    a[4].remove();segments(root,latest.smoothnessScore);link(a[7],"trips");break;
   }
   case "Savings":{
    const dist=total(trips,"distanceKm"),cost=total(trips,"tripCost"),currency=latest.currency||"";
    const ok=view.price>0&&view.use>0&&dist>0&&valid(cost)&&trips.every(t=>t.currency===latest.currency);
    const petrol=ok?dist*view.price*view.use/100:null;
    replace(root,{"LAST 30 DAYS ▾":"30 DAYS · "+trips.length+" TRIPS","Your car · 188 kWh":"Your car · "+fmt(energy(trips),1)+" kWh","$71":fmt(cost,2)+" "+currency,"Petrol car · 7.2 L/100 km":"Petrol · "+(view.use||blank)+" L/100 km","$164":fmt(petrol,2)+" "+currency,"1,184 km · 43% of the petrol cost":fmt(dist,1)+" km · loaded trips","$93":ok?fmt(petrol-cost,2)+" "+currency:blank,"Petrol price: $1.92/L":"Petrol price: "+(view.price||blank)+" "+currency+"/L"});
    [1,3].forEach((k,i)=>{const bar=a[1].children[k];if(bar&&bar.firstElementChild)bar.firstElementChild.style.width=ok?100*(i?petrol:cost)/Math.max(cost,petrol)+"%":"0%"});
    link(a[4],"rates");if(!ok)note("Set fuel rates and load trips with recorded costs to compare.");break;
   }
   case "Automations":{
    a.slice(1,6).forEach(x=>x.remove());const rules=Object.values(d.rules||{}).filter(r=>r&&typeof r==="object"&&!Array.isArray(r));
    const items=document.createElement("div");a[6].before(items);
    add(items,"note",d.rules?rules.length+" rules on the car":"Rules unavailable");
    rules.forEach(r=>{row(items,r.name||"Rule",r.disabled?"Off":r.manualOnly?"By hand":"Automatic","rules");if(r.lastTriggered>0)add(items,"note","Last ran "+new Date(r.lastTriggered).toLocaleString())});
    link(a[6],"rules");break;
   }
   case "Watch":{
    replace(root,{"● Live":ageLabel,"Locked · 64% · 214 km":lock+" · "+soc+" · "+range+" km","Parked for":"Sentry","01:38":c.sentry||blank,"since 20:04 · end of the last drive":"Latest recording · "+clock((clips[0]||{}).timestamp)});
    a[2].querySelector("span").remove();a[2].querySelectorAll("path").forEach(path=>path.setAttribute("stroke","#1E3A40"));
    ["Front L","Front R","Rear L","Rear R"].forEach((k,i)=>a[3].children[i].lastElementChild.textContent=fmt(tyres[k],1));break;
   }
   case "CommandCentre":{
    replace(root,{"Atto 3 EVO":car,"● 2 s ago":ageLabel,"214":range,"64% · 38.7 kWh":soc,"LOCKED":lock,"31 °C":inside,"OFF · SET 22°":c.ac==null?blank:c.ac?"On":"Off","2.5 / 2.5":pair("Front"),"2.9 / 2.9":pair("Rear"),"ARMED · 2 EVENTS":c.sentry||blank});
    const closed=Array.from(root.querySelectorAll("*")).filter(e=>!e.children.length&&e.textContent.trim()==="CLOSED");
    closed.forEach((el,i)=>el.textContent=i?blank:win);break;
   }
   case "OneHand":
    replace(root,{"All shut, locked,":lock+" ·","214 km":range+" km","64%":soc,"Locked now · hold to unlock":lock+" · open controls","CLIMATE 22°":"CLIMATE","Inside is 31 °C":"Inside "+inside,"hold":"controls","find it":"controls"});break;
   case "Daylight":
    replace(root,{"Daylight · Atto 3 EVO":"Daylight · "+car,"214":range,"64%":soc,"LOCKED":lock,"WINDOWS SHUT":"Windows "+win,"INSIDE 31°":"Inside "+inside,"58.7":fmt(total(today,"distanceKm"),1),"9.1":fmt(energy(today),1),"2.18":fmt(total(today,"tripCost"),2)});break;
   case "Map":{
    replace(root,{"ROUTE · TODAY 58.7 KM":"ROUTE · TODAY "+fmt(total(today,"distanceKm"),1)+" KM","214":range,"64% · parked, locked":soc+" · "+lock});
    a[0].querySelectorAll("text,path,rect,circle").forEach(el=>{if(!el.closest('g[stroke="#15313a"]'))el.remove()});
    const plot=routePlot(a[0],d.trace||[],390,620);
    const info=add(root,"note",plot?"Latest trip · open Find my car":"Open Find my car for the vehicle’s map.","find");info.style.cssText="position:absolute;top:10%;left:36px;right:36px;text-align:center";break;
   }
  }
  if(["Map","CommandCentre","Daylight","OneHand"].includes(page))segments(root,c.soc);
  if(["Daylight","CommandCentre","Watch","OneHand"].includes(page)){
   replace(root,{"UNLOCK":c.lock===1?"UNLOCK":c.lock===2?"LOCK":"LOCKS","A/C ON":"CLIMATE","COOL":"CLIMATE"});
  }
 }
 if(!demo&&["CommandCentre","Watch","OneHand"].includes(page))note("Tap a shortcut to open the corresponding vehicle controls.");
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
window.showFour=showFour;
