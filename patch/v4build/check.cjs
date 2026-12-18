const fs=require("node:fs"),{JSDOM}=require("jsdom"),assert=require('node:assert');
const dir=__dirname+"/../assets/v4/";
for(let f of fs.readdirSync(dir).filter(n=>n.endsWith('.html'))){
 let dom=new JSDOM(fs.readFileSync(dir+f,"utf8"),{runScripts:"outside-only"});
 let w=dom.window;w.eval(fs.readFileSync(dir+"screen.js","utf8"));
 for(let demo of [true,false]){
 const data={};
 w.showFour({demo,data,accent:"#009988"});
 let root=w.document.querySelector("main");
 if(!demo)console.log(f,root.textContent.replace(/\s+/g," ").slice(0,275));
 assert(root.children.length===1);
 if(!demo)assert(!/214 km|18:04|21:18|3\.312|14 mV|32 m|31 °C|31°|92\/100|2\.5 \/|2\.9 \/|58\.7|97%|402 V|80%|2 s ago|1,184/.test(root.textContent),f);
 }
 w.showFour({demo:false,price:"2",use:"8",data:{car:{charging:true,time:Date.now(),kw:22,soc:73,range:321,temp:20,lock:1,tyres:{"Front L":2.6}},drive:{trips:[{id:123,startTime:Date.now(),distanceKm:25,tripCost:3,currency:"USD",energyPerKm:0.16}]},rules:{one:{name:"<script>"}},assist:{ts:Date.now(),speedKmh:42,blindSpot:{left:1,right:0}},cap:{enabled:true,percent:87},events:{events:[{start:65000,type:"person",cameras:["right"]}]},trace:[{t:1,s:5,la:1,lo:2},{t:2,s:10,la:2,lo:3}],pack:{telemetry:{utc:Date.now()/1000,speed:42,gear:"D",soh:95,cell_v_min:3.4,cell_v_max:3.42}},clips:{recordings:[{type:"sentry",videoUrl:"/video/id/"+"a".repeat(32),timestamp:Date.now(),filename:"rear.mp4",personCount:1}]}}});
 assert(!w.document.querySelector("main script"));
 const root=w.document.querySelector("main");
 const linked=id=>!!root.querySelector('[data-go="'+id+'"]');
 const has=text=>assert(root.textContent.includes(text),f+" "+root.textContent);
 if(f==="Main.html")assert(linked("clip"+"a".repeat(32)));
 if(f==="Recordings.html"){has("1:05");has("right");assert(linked("play"+"a".repeat(32)))}
 if(f==="Charging.html"){has("87%");has("22.0")}
 if(f==="Surround.html"){
  has("42 km/h");has("LEFT ALERT");
  w.showFour({demo:false,data:{assist:{ts:Date.now()-8000,speedKmh:90,blindSpot:{left:1}}}});
  assert(!root.querySelector(".alert"));assert(!root.textContent.includes("90 km/h"));
 }
 if(f==="Trip.html"){assert(linked("trip123"));assert(root.querySelector("svg line"))}
 if(f==="Battery.html")has("20 mV");
 assert(!/NaN|undefined|\[object Object\]/.test(root.textContent),f);
 console.log(f,Array.from(root.querySelectorAll("[data-go]"),x=>x.dataset.go).join(" "));
 dom.window.close()
}
