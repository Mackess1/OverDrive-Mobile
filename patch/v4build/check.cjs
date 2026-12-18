const fs=require("node:fs"),{JSDOM}=require("jsdom"),assert=require('node:assert');
const dir=__dirname+"/../assets/v4/";
for(let f of fs.readdirSync(dir).filter(n=>n.endsWith('.html'))){
 let dom=new JSDOM(fs.readFileSync(dir+f,"utf8"),{runScripts:"outside-only"});
 let w=dom.window;w.eval(fs.readFileSync(dir+"screen.js","utf8"));
 for(let demo of [true,false,false]){
 const data=demo?{}:{};
 w.showFour({demo,data,accent:"#009988"});
 let root=w.document.querySelector("main");
 if(!demo)console.log(f,root.textContent.replace(/\s+/g," ").slice(0,275));
 assert(root.children.length===1);
 if(!demo)assert(!/214 km|18:04|21:18|3\.312|14 mV|32 m|31 °C|31°|92\/100|2\.5 \/|2\.9 \/|58\.7|97%|402 V|80%|2 s ago|1,184/.test(root.textContent),f);
 }
 w.showFour({demo:false,price:"2",use:"8",data:{car:{soc:73,range:321,temp:20,lock:1,tyres:{"Front L":2.6}},drive:{trips:[{startTime:Date.now(),distanceKm:25,tripCost:3,currency:"USD",energyPerKm:0.16}]},rules:{one:{name:"<script>"}},pack:{telemetry:{soh:95,cell_v_min:3.4,cell_v_max:3.42}},clips:{recordings:[{type:"sentry",timestamp:Date.now(),filename:"rear.mp4",personCount:1}]}}});
 assert(!w.document.querySelector("main script"));
 dom.window.close()
}
