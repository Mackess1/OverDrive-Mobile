package com.overdrive.remote.alive;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import com.overdrive.remote.*;
import com.overdrive.remote.api.CarSnapshot;
import com.overdrive.remote.ux.Page;
import com.overdrive.remote.pages.*;
import java.io.*;
import java.util.*;
import kotlin.Unit;
import kotlin.jvm.functions.Function2;
import org.json.*;

/** Mobile 4 pages. Local art only. The page never receives credentials or a command bridge. */
public final class MobileFour extends Page {
    static final String[] KEYS = {"Main","Recordings","Battery","Charging","Trip","Score","Savings","Surround","Wheel","Automations","Watch","CommandCentre","OneHand","Daylight","Map"};
    static final String[] LABEL = {"Sentry","Recording","Battery","Charging","Trip log","Scores","Savings","ADAS · Surround view","Command wheel","Rules","Watch","Command Centre","One Hand","Daylight","Map"};
    static final String ORIGIN = "https://appassets.androidplatform.net/";
    static final int BG = 0xff081418, MINT=0xff5eead4, SOFT=0xff8fb3b5;
    final MainActivity act;
    final boolean root;
    int index, generation;
    boolean demo, visible, ready;
    WebView web;
    TextView state;
    JSONObject data=new JSONObject();
    final Runnable poll=new Runnable(){public void run(){ refresh(); }};
    MobileFour(MainActivity a,int i,boolean home){super(a);act=a;index=i;root=home;}
    static SharedPreferences prefs(Context a){return a.getSharedPreferences("od_style",0);}
    public static Page home(MainActivity a){
        int n=prefs(a).getInt("mobile4",-1);
        return n>=10 && n<KEYS.length ? new MobileFour(a,n,true):null;
    }
    public static void clearHome(Context a){prefs(a).edit().remove("mobile4").apply();}
    public static void install(View bar){
        if(!(bar instanceof LinearLayout)||!(bar.getContext() instanceof MainActivity)) return;
        LinearLayout row=(LinearLayout)bar;
        if(row.findViewWithTag("od4-sentry")!=null || row.getChildCount()!=5)return;
        final MainActivity a=(MainActivity)bar.getContext();
        TextView t=new TextView(a);
        t.setTag("od4-sentry"); t.setText(Tr.ts("Sentry")); t.setTextSize(11);
        t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextColor(Th.ACCENT); t.setGravity(Gravity.CENTER);
        int id=a.getResources().getIdentifier("ux_shield","drawable",a.getPackageName());
        if(id!=0){
            android.graphics.drawable.Drawable icon=a.getDrawable(id).mutate();
            int d=(int)(20*a.getResources().getDisplayMetrics().density);
            icon.setBounds(0,0,d,d);icon.setTint(Th.ACCENT);t.setCompoundDrawables(null,icon,null,null);
        }
        t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){a.push(new MobileFour(a,0,false));}});
        row.addView(t,row.getChildCount()-1,new LinearLayout.LayoutParams(0,-1,1f));
    }
    public boolean isRoot(){return root;}
    public String getTitle(){return Tr.ts(LABEL[index]);}
    int dp(int n){return Math.round(n*act.getResources().getDisplayMetrics().density);}
    public static String styleName(Context a,String fallback){
        int n=prefs(a).getInt("mobile4",-1);
        return n>=10&&n<LABEL.length?LABEL[n]:fallback;
    }
    public static int styleIndex(Context a,int fallback){
        return prefs(a).getInt("mobile4",-1)>=10?-1:fallback;
    }
    static void choices(LinearLayout body,int[] ids,boolean style){
        if(!(body.getContext() instanceof MainActivity))return;
        final MainActivity a=(MainActivity)body.getContext();
        int unit=Math.round(12*a.getResources().getDisplayMetrics().density);
        LinearLayout group=new LinearLayout(a);group.setOrientation(1);
        for(final int n:ids){
            TextView t=new TextView(a);
            boolean active=style&&prefs(a).getInt("mobile4",-1)==n;
            t.setText((active?"✓  ":"")+Tr.ts(LABEL[n])+"    ›");
            t.setTextColor(active?MINT:0xffe5f4f4);t.setTextSize(15);t.setTypeface(Typeface.DEFAULT_BOLD);
            android.graphics.drawable.GradientDrawable card=new android.graphics.drawable.GradientDrawable();
            card.setCornerRadius(unit);card.setColor(n>=13?0xffedf4fa:0xff10252b);
            if(active)card.setStroke(Math.max(2,unit/10),MINT);
            if(n>=13)t.setTextColor(0xff123349);
            t.setBackground(card);t.setPadding(unit,unit,unit,unit);
            t.setMinHeight(unit*4);t.setGravity(Gravity.CENTER_VERTICAL);
            t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){a.push(new MobileFour(a,n,false));}});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=unit/3;
            group.addView(t,lp);
        }
        if(style)body.addView(group);else body.addView(group,0);
    }
    public static void styles(LinearLayout body){choices(body,new int[]{10,11,12,13,14},true);}
    public static void features(Object page,View view){
        if(!(view instanceof LinearLayout))return;
        int[] ids;
        switch(page.getClass().getSimpleName()){
            case "MorePage":ids=new int[]{2,3,4,5,6,7,8,9};break;
            case "ControlsPage":ids=new int[]{8};break;
            case "ClipsPage":ids=new int[]{1};break;
            case "ChargingPage":ids=new int[]{3,2};break;
            case "TripsPage":ids=new int[]{4,5,6};break;
            case "AutomationsPage":ids=new int[]{9};break;
            default:return;
        }
        choices((LinearLayout)view,ids,false);
    }
    public View build(){
        LinearLayout col=new LinearLayout(act);col.setOrientation(LinearLayout.VERTICAL);col.setBackgroundColor(BG);
        state=new TextView(act);
        if(!root&&index>=10){
            state.setText(prefs(act).getInt("mobile4",-1)==index?"Restore previous home":"Use "+LABEL[index]+" as home");
            state.setTextSize(15);state.setTextColor(BG);state.setBackgroundColor(MINT);state.setGravity(Gravity.CENTER);
            state.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
                if(prefs(act).getInt("mobile4",-1)==index)clearHome(act);
                else prefs(act).edit().putInt("mobile4",index).apply();
                act.recreate();
            }});
            col.addView(state,new LinearLayout.LayoutParams(-1,dp(48)));
        }
        web=new WebView(act);web.setBackgroundColor(BG);
        WebSettings cfg=web.getSettings();cfg.setJavaScriptEnabled(true);cfg.setAllowFileAccess(false);
        cfg.setAllowContentAccess(false);cfg.setBlockNetworkLoads(true);cfg.setUseWideViewPort(true);
        cfg.setLoadWithOverviewMode(true);cfg.setDomStorageEnabled(false);
        web.setWebViewClient(new WebViewClient(){
            public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                Uri u=req.getUrl();String file=u.getLastPathSegment();
                if(thumbnail!=null&&(ORIGIN+thumbKey+".jpg").equals(u.toString()))
                    return new WebResourceResponse("image/jpeg",null,new ByteArrayInputStream(thumbnail));
                if((ORIGIN+"vehicle.png").equals(u.toString())){
                    Bitmap car=index==10?Car.top(act):Car.snapshot(act);
                    if(car==null&&index!=10)car=Car.image(act);
                    if(car!=null&&!car.isRecycled()){
                        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                        car.compress(Bitmap.CompressFormat.PNG,100,bytes);
                        return new WebResourceResponse("image/png",null,new ByteArrayInputStream(bytes.toByteArray()));
                    }
                }
                if("https".equals(u.getScheme())&&"appassets.androidplatform.net".equals(u.getHost())&&file!=null&&file.matches("[a-zA-Z0-9.-]+[.](html|js|css|woff2)")){
                    String mime=file.endsWith(".js")?"application/javascript":file.endsWith(".css")?"text/css":file.endsWith(".woff2")?"font/woff2":"text/html";
                    try{return new WebResourceResponse(mime,"UTF-8",act.getAssets().open("v4/"+file));}catch(IOException ignored){}
                }
                return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
            }
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                if(r.isForMainFrame()&&r.hasGesture()&&"odview".equals(r.getUrl().getScheme()))route(r.getUrl().getHost());
                return true;
            }
            public void onPageFinished(WebView v,String url){
                if(web==v&&url.equals(ORIGIN+KEYS[index]+".html")){ready=true;render();}
            }
        });
        col.addView(web,new LinearLayout.LayoutParams(-1,0,1));reload();return col;
    }
    String clipId="";
    long tripId;
    void open(int n){
        MobileFour next=new MobileFour(act,n,false);
        if(n==1)next.clipId=clipId;
        if(n==4||n==5)next.tripId=tripId;
        act.push(next);
    }
    void reload(){
        generation++;ready=false;data=new JSONObject();web.removeCallbacks(adas);web.removeCallbacks(poll);
        web.setBackgroundColor(index>=13?0xfff2f6fa:BG);
        web.loadUrl(ORIGIN+KEYS[index]+".html");
        if(visible)refresh();
    }
    void route(String id){
        if(id==null)return;
        if(id.equals("refresh")){refresh();return;}
        for(int i=0;i<KEYS.length;i++)if(KEYS[i].equalsIgnoreCase(id)){open(i);return;}
        if(id.equals("demo")||id.equals("live")){demo=id.equals("demo");reload();return;}
        if(demo){Toast.makeText(act,"Preview only · exit demo to use car features",Toast.LENGTH_SHORT).show();return;}
        if(id.matches("trip[0-9]{1,18}")){
            tripId=Long.parseLong(id.substring(4));open(4);return;
        }
        if(id.matches("(clip|play)[0-9a-f]{32}")){
            String key=id.substring(4);
            JSONObject r=findClip(key);
            if(r==null){Toast.makeText(act,"Recording unavailable",Toast.LENGTH_SHORT).show();return;}
            clipId=key;
            if(id.startsWith("clip"))open(1);
            else if(index==1){
                ClipPlayer.note(r);
                act.startActivity(new Intent().setClassName(act,"com.overdrive.remote.live.PlayerActivity")
                    .putExtra("path","/video/id/"+key).putExtra("title",r.optString("filename","Sentry")));
            }
            return;
        }
        switch(id){
            case "clips":act.selectTab(3);break;
            case "camera":act.openLive(0);break;
            case "controls":act.selectTab(1);break;
            case "climate":act.selectTab(2);break;
            case "sentrysettings":push(MorePageKt.SentryPage(act));break;
            case "health":push(MorePageKt.BatteryPage(act));break;
            case "history":push(new ChargingPage(act));break;
            case "trips":push(new TripsPage(act));break;
            case "rules":push(new AutomationsPage(act));break;
            case "find":push(new FindCarPage(act));break;
            case "rates":rates();break;
        }
    }
    void rates(){
        LinearLayout col=new LinearLayout(act);col.setOrientation(1);col.setPadding(dp(22),dp(8),dp(22),0);
        final EditText[] inputs={new EditText(act),new EditText(act)};
        for(int i=0;i<2;i++){
            inputs[i].setInputType(8194); inputs[i].setHint(i==0?"Petrol price per litre":"Litres per 100 km");
            inputs[i].setText(prefs(act).getString("v4rate"+i,""));col.addView(inputs[i]);
        }
        new android.app.AlertDialog.Builder(act).setTitle("Use your trip cost currency").setView(col)
        .setNegativeButton(android.R.string.cancel,null).setPositiveButton("Save",new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface d,int b){
                SharedPreferences.Editor ed=prefs(act).edit();
                try{for(int i=0;i<2;i++){double val=Double.parseDouble(inputs[i].getText().toString().replace(',','.'));
                    if(!(val>0&&val<100000))throw new NumberFormatException();
                    ed.putString("v4rate"+i,Double.toString(val));}
                    ed.apply();render();
                }catch(NumberFormatException bad){Toast.makeText(act,"Enter two positive numbers",Toast.LENGTH_SHORT).show();}
            }}).show();
    }
    public void onShown(){visible=true;if(web!=null){web.onResume();refresh();}}
    public void onHidden(){visible=false;generation++;if(web!=null){web.removeCallbacks(adas);web.removeCallbacks(poll);web.onPause();}}
    public void destroy(){onHidden();if(web!=null){if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);web.destroy();web=null;}super.destroy();}
    public void onRefresh(){refresh();}
    public void onSnapshot(CarSnapshot s){if(visible&&!demo&&s!=null)update(s);}
    void update(CarSnapshot s){
        try{
            JSONObject c=new JSONObject();c.put("name",VehicleProfile.INSTANCE.name(act));
            c.put("time",s.getUpdatedAt());c.put("range",s.getRangeKm());c.put("soc",s.getSoc());
            c.put("lock",s.getLockOverall());c.put("ac",s.getAcOn());c.put("acc",s.getAccOn());
            c.put("windows",s.getWindowsPercent()!=null&&!s.getWindowsPercent().isEmpty()?s.getAnyWindowOpen():null);
            c.put("temp",s.getInsideTempC());c.put("charging",s.getCharging());c.put("kw",s.getChargingKw());
            c.put("sentry",s.getSentryRecording()?"Recording":s.getSentryActive()?"Watching":s.getSentryEnabled()?"Armed":"Off");
            JSONObject t=new JSONObject();
            if(s.getTyres()!=null)for(CarSnapshot.Tyre tyre:s.getTyres()){
                Double k=tyre.getKPa();if(k==null&&tyre.getPsi()!=null)k=tyre.getPsi()*6.89476;
                if(k!=null&&k>20)t.put(tyre.getName(),k/100);
            }
            c.put("tyres",t);data.put("car",c);render();
        }catch(Exception ignored){}
    }
    JSONObject findClip(String key){
        JSONObject list=data.optJSONObject("clips");
        JSONArray a=list==null?null:list.optJSONArray("recordings");
        JSONObject latest=null;
        for(int i=0;a!=null&&i<a.length();i++){
            JSONObject r=a.optJSONObject(i);
            if(r==null||!r.optString("type").matches("(?i).*(sentry|surveillance|proximity).*"))continue;
            if(!key.isEmpty()){
                if(("/video/id/"+key).equals(r.optString("videoUrl")))return r;
            }else if(latest==null||r.optLong("timestamp")>latest.optLong("timestamp"))latest=r;
        }
        return latest;
    }
    volatile byte[] thumbnail;
    volatile String thumbKey="";
    void timeline(final int g)throws JSONException{
        JSONObject r=findClip(clipId);
        String path=r==null?"":r.optString("videoUrl");
        data.remove("events");
        data.put("selected",clipId);
        if(!path.matches("/video/id/[0-9a-f]{32}"))return;
        final String key=path.substring(10);
        if(!key.equals(thumbKey)&&("/thumb/id/"+key).equals(r.optString("thumbnailUrl"))){
            bg(new kotlin.jvm.functions.Function1<com.overdrive.remote.api.Api,byte[]>(){
                public byte[] invoke(com.overdrive.remote.api.Api api){
                    Bitmap image=api.getBitmap("/thumb/id/"+key,360);
                    if(image==null)return null;
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    image.compress(Bitmap.CompressFormat.JPEG,90,bytes);return bytes.toByteArray();
                }
            },new Function2<byte[],Exception,Unit>(){
                public Unit invoke(byte[] bytes,Exception e){
                    if(g==generation&&visible&&bytes!=null){thumbnail=bytes;thumbKey=key;render();}
                    return Unit.INSTANCE;
                }
            });
        }
        data.put("selected",key);
        if(("/api/events/id/"+key).equals(r.optString("eventUrl")))read("events","/api/events/id/"+key,g);
    }
    // Use consecutive, increasing-speed samples only. Never bridge a telemetry gap.
    static Double elapsed(JSONArray raw,int from,int to){
        long last=0;
        double prev=-1,start=-1,best=Double.POSITIVE_INFINITY;
        for(int i=0;i<raw.length();i++){
            JSONObject pt=raw.optJSONObject(i);
            long t=pt==null?0:pt.optLong("t");
            double speed=pt==null?-1:pt.optDouble("s",-1);
            if(t<=last||t-last>2000||prev<0||speed<0||speed<prev||speed-prev>40*(t-last)/1000.0){
                start=-1;
            }else if(speed>prev){
                if(prev<=from&&speed>from)start=last+(t-last)*(from-prev)/(speed-prev);
                if(start>0&&prev<to&&speed>=to){
                    double end=last+(t-last)*(to-prev)/(speed-prev);
                    best=Math.min(best,(end-start)/1000.0);
                    start=-1;
                }
            }
            last=t;prev=speed;
        }
        return Double.isInfinite(best)?null:Double.valueOf(best);
    }
    void loadTrip(JSONObject list, final int g) throws JSONException {
        JSONArray arr=list.optJSONArray("trips");
        JSONObject latest=null;
        for(int i=0;arr!=null&&i<arr.length();i++){
            JSONObject t=arr.optJSONObject(i);
            if(t!=null&&(tripId==0||tripId==t.optLong("id"))&&(latest==null||t.optLong("startTime")>latest.optLong("startTime")))latest=t;
        }
        long id=latest==null?-1:latest.optLong("id",-1);
        data.put("chosenTrip",tripId);
        if(id<=0){data.remove("trace");data.remove("timing");return;}
        if(data.optLong("traceId",-1)==id&&data.has("trace"))return;
        data.put("traceId",id);data.remove("trace");data.remove("timing");
        get("/api/trips/"+id+"/telemetry",new Function2<JSONObject,String,Unit>(){
            public Unit invoke(JSONObject o,String error){
                if(g!=generation||!visible||demo||o==null)return Unit.INSTANCE;
                try{
                    JSONArray raw=o.optJSONArray("telemetry");
                    if(raw==null)return Unit.INSTANCE;
                    if(index==5){
                        data.put("timing",new JSONObject().put("full",elapsed(raw,0,100)).put("mid",elapsed(raw,40,80)));
                        data.put("trace",new JSONArray());render();return Unit.INSTANCE;
                    }
                    JSONArray trace=new JSONArray();
                    int step=Math.max(1,(raw.length()+599)/600);
                    for(int i=0;i<raw.length();i+=step){
                        JSONObject v=raw.optJSONObject(i);
                        if(v!=null)trace.put(new JSONObject(v,new String[]{"t","s","a","b","bp","pu","so","la","lo","nl"}));
                    }
                    data.put("trace",trace);render();
                }catch(JSONException ignored){}
                return Unit.INSTANCE;
            }
        });
    }
    void read(final String key,String path,final int g){
        get(path,new Function2<JSONObject,String,Unit>(){public Unit invoke(JSONObject o,String error){
            if(visible&&g==generation&&!demo)try{
                if(o!=null&&o.optBoolean("success",true))data.put(key,o);
                else data.remove(key);
                if(key.equals("clips")&&index==1)timeline(g);
                if(key.equals("drive")&&(index==4||index==5||index==14)){
                    if(data.has(key))loadTrip(o,g);else {data.remove("trace");data.remove("timing");}
                }
                render();
            }catch(JSONException ignored){}
            return Unit.INSTANCE;
        }});
    }
    final Runnable adas=new Runnable(){public void run(){
        if(!visible||demo||index!=7||web==null)return;
        final int g=generation;
        get("/api/widgets/live?dyn=1",new Function2<JSONObject,String,Unit>(){
            public Unit invoke(JSONObject o,String error){
                if(g!=generation||!visible||demo||web==null)return Unit.INSTANCE;
                data.remove("assist");
                try{
                    if(o!=null&&Math.abs(System.currentTimeMillis()-o.optLong("ts"))<3000)
                        data.put("assist",new JSONObject(o,new String[]{"ts","speedKmh","packKw","blindSpot","accelPct","brakePct"}));
                }catch(JSONException ignored){}
                render();web.postDelayed(adas,o==null?5000:1000);
                return Unit.INSTANCE;
            }
        });
    }};
    void refresh(){
        if(!visible||web==null||demo)return;
        final int g=++generation;web.removeCallbacks(adas);web.removeCallbacks(poll);web.postDelayed(poll,30000);
        if(index==7){
            web.removeCallbacks(poll);web.postDelayed(poll,10000);
            read("pack","/api/mqtt/telemetry",g);
            adas.run();return;
        }
        CarRepo.INSTANCE.refresh(act,new Function2<CarSnapshot,Exception,Unit>(){
            public Unit invoke(CarSnapshot s,Exception e){
                if(visible&&g==generation&&!demo){
                    if(e==null&&s!=null)update(s);
                    else{data=new JSONObject();render();}
                }return Unit.INSTANCE;
            }});
        switch(index){
            case 0:case 1:case 10:read("clips","/api/recordings?page=1&pageSize=100",g);break;
            case 3:read("cap","/api/vehicle/charge-cap",g);
            case 2:case 11:read("pack","/api/mqtt/telemetry",g);break;
            case 4:case 5:case 6:case 13:case 14:read("drive","/api/trips?days=30&limit=100&offset=0",g);break;
            case 9:read("rules","/api/automations/list",g);break;
        }
    }
    void project(JSONObject display,String key,String field,String names)throws JSONException{
        JSONObject src=data.optJSONObject(key);
        JSONArray a=src==null?null:src.optJSONArray(field);
        if(a==null)return;
        JSONArray out=new JSONArray();
        String[] fields=names.split(" ");
        for(int i=0;i<Math.min(a.length(),100);i++){
            JSONObject item=a.optJSONObject(i);
            if(item!=null)out.put(new JSONObject(item,fields));
        }
        display.put(key,new JSONObject().put(field,out));
    }
    void render(){
        if(!ready||web==null)return;
        try{
            JSONObject view=new JSONObject();view.put("demo",demo);view.put("style",prefs(act).getInt("mobile4",-1));
            if(!demo){JSONObject display=new JSONObject(data,new String[]{"car","trace","chosenTrip","selected","timing","cap","assist"});
                JSONObject rules=data.optJSONObject("rules");
                if(rules!=null){
                    JSONObject safe=new JSONObject();
                    Iterator<String> keys=rules.keys();
                    while(keys.hasNext()){
                        String k=keys.next();
                        JSONObject obj=rules.optJSONObject(k);
                        if(obj!=null)safe.put(k,new JSONObject(obj,new String[]{"name","disabled","manualOnly","lastTriggered"}));
                    }
                    display.put("rules",safe);
                }
                if(!thumbKey.isEmpty()&&thumbKey.equals(data.optString("selected")))display.put("thumb",thumbKey+".jpg");
                project(display,"clips","recordings","timestamp type filename sizeFormatted peakProximity videoUrl personCount animalCount vehicleCount bikeCount cameraName side");
                project(display,"events","events","start end type cameras maxCount");
                project(display,"drive","trips","id startTime endTime distanceKm energyPerKm energyUsedKwh tripCost currency avgSpeedKmh maxSpeedKmh socStart socEnd smoothnessScore anticipationScore efficiencyScore speedDisciplineScore");
                JSONObject pack=data.optJSONObject("pack");
                JSONObject tele=pack==null?null:pack.optJSONObject("telemetry");
                if(tele!=null)display.put("pack",new JSONObject().put("telemetry",new JSONObject(tele,
                    "utc vd_timestamp speed steering_deg gear target_soc charging_eta_hours charging_eta_minutes charging_capacity_kwh cell_v_min cell_v_max cell_t_min cell_t_max hv_pack_v volt_12v soh capacity".split(" "))));
                view.put("data",display);view.put("price",prefs(act).getString("v4rate0",""));view.put("use",prefs(act).getString("v4rate1",""));}
            view.put("accent",String.format(Locale.US,"#%06x",Th.ACCENT&0xffffff));
            web.evaluateJavascript("window.showFour && window.showFour(JSON.parse("+JSONObject.quote(view.toString())+"))",null);
        }catch(JSONException ignored){}
    }
}
