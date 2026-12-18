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
    static final String[] LABEL = {"Sentry","Recording","Battery","Charging","Trip log","Scores","Savings","Surround","Quick shift","Rules","Sentinel","Pit wall","Thumb","Daylight","Route"};
    static final String ORIGIN = "https://appassets.androidplatform.net/";
    static final int BG = 0xff081418, MINT=0xff5eead4, SOFT=0xff8fb3b5;
    final MainActivity act;
    final boolean root;
    int index, generation;
    boolean demo, visible, ready;
    WebView web;
    LinearLayout tabs;
    TextView mode, state, pin;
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
        row.addView(t,new LinearLayout.LayoutParams(0,-1,1f));
    }
    public boolean isRoot(){return root;}
    public String getTitle(){return "Overdrive 4.0";}
    int dp(int n){return Math.round(n*act.getResources().getDisplayMetrics().density);}
    TextView chip(LinearLayout row,String title,final Runnable run){
        TextView t=new TextView(act);t.setText(title);t.setTextColor(MINT);t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD);t.setGravity(Gravity.CENTER);t.setSingleLine();
        t.setPadding(dp(10),0,dp(10),0);t.setMinHeight(dp(44));
        if(run!=null)t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){run.run();}});
        row.addView(t,new LinearLayout.LayoutParams(-2,dp(44)));return t;
    }
    public View build(){
        LinearLayout col=new LinearLayout(act);col.setOrientation(LinearLayout.VERTICAL);col.setBackgroundColor(BG);
        final HorizontalScrollView strip=new HorizontalScrollView(act);strip.setHorizontalScrollBarEnabled(false);
        tabs=new LinearLayout(act); strip.addView(tabs);col.addView(strip,new LinearLayout.LayoutParams(-1,dp(44)));
        for(int i=0;i<KEYS.length;i++){final int n=i;chip(tabs,LABEL[i],new Runnable(){public void run(){open(n);}});}
        LinearLayout bar=new LinearLayout(act);bar.setBackgroundColor(0xff10252b);col.addView(bar);
        mode=chip(bar,"",new Runnable(){public void run(){demo=!demo;reload();}});
        state=chip(bar,"",new Runnable(){public void run(){if(!demo)refresh();}});
        state.setLayoutParams(new LinearLayout.LayoutParams(0,dp(44),1));state.setTextColor(SOFT);
        pin=chip(bar,"",new Runnable(){public void run(){
            if(index<10||demo)return;
            if(prefs(act).getInt("mobile4",-1)==index)clearHome(act);
            else prefs(act).edit().putInt("mobile4",index).apply();
            act.recreate();
        }});
        web=new WebView(act);web.setBackgroundColor(BG);
        WebSettings cfg=web.getSettings();cfg.setJavaScriptEnabled(true);cfg.setAllowFileAccess(false);
        cfg.setAllowContentAccess(false);cfg.setBlockNetworkLoads(true);cfg.setUseWideViewPort(true);
        cfg.setLoadWithOverviewMode(true);cfg.setDomStorageEnabled(false);
        web.setWebViewClient(new WebViewClient(){
            public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                Uri u=req.getUrl();String file=u.getLastPathSegment();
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
                if(url.equals(ORIGIN+KEYS[index]+".html")){ready=true;render();}
            }
        });
        col.addView(web,new LinearLayout.LayoutParams(-1,0,1));reload();return col;
    }
    void open(int n){index=n;reload();}
    void reload(){
        generation++;ready=false;data=new JSONObject();web.removeCallbacks(poll);
        mode.setText(demo?"DEMO  â€¢  Exit":"Preview");mode.setTextColor(demo?0xffffc857:MINT);
        state.setText(demo?"Sample data":index==7?"Feed unavailable":"Connectingâ€¦");
        pin.setVisibility(index>=10&&!demo?View.VISIBLE:View.GONE);
        pin.setText(prefs(act).getInt("mobile4",-1)==index?"Reset home":"Set home");
        for(int i=0;i<tabs.getChildCount();i++)((TextView)tabs.getChildAt(i)).setTextColor(i==index?MINT:SOFT);
        tabs.post(new Runnable(){public void run(){View t=tabs.getChildAt(index);t.requestRectangleOnScreen(new Rect(0,0,t.getWidth(),t.getHeight()));}});
        web.loadUrl(ORIGIN+KEYS[index]+".html");
        if(visible)refresh();
    }
    void route(String id){
        if(id==null)return;
        for(int i=0;i<KEYS.length;i++)if(KEYS[i].equalsIgnoreCase(id)){open(i);return;}
        if(id.equals("demo")||id.equals("live")){demo=id.equals("demo");reload();return;}
        if(demo){Toast.makeText(act,"Preview only Â· exit demo to use car features",Toast.LENGTH_SHORT).show();return;}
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
    public void onHidden(){visible=false;generation++;if(web!=null){web.removeCallbacks(poll);web.onPause();}}
    public void destroy(){onHidden();if(web!=null){if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);web.destroy();web=null;}super.destroy();}
    public void onRefresh(){refresh();}
    public void onSnapshot(CarSnapshot s){if(visible&&!demo&&index!=7&&s!=null)update(s);}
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
            c.put("tyres",t);data.put("car",c);state.setText("Updated Â· â†»");render();
        }catch(Exception ignored){state.setText("Data unavailable");}
    }
    void loadTrip(JSONObject list, final int g) throws JSONException {
        JSONArray arr=list.optJSONArray("trips");
        JSONObject latest=null;
        for(int i=0;arr!=null&&i<arr.length();i++){
            JSONObject t=arr.optJSONObject(i);
            if(t!=null&&(latest==null||t.optLong("startTime")>latest.optLong("startTime")))latest=t;
        }
        long id=latest==null?-1:latest.optLong("id",-1);
        if(id<=0){data.remove("trace");return;}
        if(data.optLong("traceId",-1)==id&&data.has("trace"))return;
        data.put("traceId",id);data.remove("trace");
        get("/api/trips/"+id+"/telemetry",new Function2<JSONObject,String,Unit>(){
            public Unit invoke(JSONObject o,String error){
                if(g!=generation||!visible||demo||o==null)return Unit.INSTANCE;
                try{
                    JSONArray raw=o.optJSONArray("telemetry");
                    if(raw==null)return Unit.INSTANCE;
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
                if(key.equals("drive")&&(index==4||index==14)){
                    if(data.has(key))loadTrip(o,g);else data.remove("trace");
                }
                render();
            }catch(JSONException ignored){}
            return Unit.INSTANCE;
        }});
    }
    void refresh(){
        if(!visible||web==null||demo||index==7)return;
        final int g=++generation;web.removeCallbacks(poll);web.postDelayed(poll,30000);
        CarRepo.INSTANCE.refresh(act,new Function2<CarSnapshot,Exception,Unit>(){
            public Unit invoke(CarSnapshot s,Exception e){
                if(visible&&g==generation&&!demo){
                    if(e==null&&s!=null)update(s);
                    else{state.setText("Offline Â· retry");data=new JSONObject();render();}
                }return Unit.INSTANCE;
            }});
        switch(index){
            case 0:case 1:case 10:read("clips","/api/recordings?page=1&pageSize=100",g);break;
            case 2:case 3:case 11:read("pack","/api/mqtt/telemetry",g);break;
            case 4:case 5:case 6:case 13:case 14:read("drive","/api/trips?days=30&limit=100&offset=0",g);break;
            case 9:read("rules","/api/automations/list",g);break;
        }
    }
    void render(){
        if(!ready||web==null)return;
        try{
            JSONObject view=new JSONObject();view.put("demo",demo);
            if(!demo){view.put("data",data);view.put("price",prefs(act).getString("v4rate0",""));view.put("use",prefs(act).getString("v4rate1",""));}
            view.put("accent",String.format(Locale.US,"#%06x",Th.ACCENT&0xffffff));
            web.evaluateJavascript("window.showFour && window.showFour(JSON.parse("+JSONObject.quote(view.toString())+"))",null);
        }catch(JSONException ignored){}
    }
}
