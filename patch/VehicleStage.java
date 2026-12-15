package com.overdrive.remote.alive;

import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.ImageView;
import com.overdrive.remote.Prefs;
import com.overdrive.remote.api.CarSnapshot;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Read-only Home artwork. No JS bridge, external resources or vehicle commands. */
final class VehicleStage extends FrameLayout {
    private static final String ORIGIN = "https://appassets.androidplatform.net/";
    private final ImageView photo;
    private WebView web;
    private String model = "", state = "";
    private boolean ready;
    private View reflection;
    private CarSnapshot last;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener listener =
        new android.content.SharedPreferences.OnSharedPreferenceChangeListener() {
            public void onSharedPreferenceChanged(android.content.SharedPreferences p, String key) {
                if (last != null && ("home3d".equals(key) || "paintIndex".equals(key))) bind(photo, last, reflection);
            }
        };

    VehicleStage(ImageView image) {
        super(image.getContext());
        photo = image;
        addView(photo, new LayoutParams(-1, -1));
    }

    static void bind(ImageView image, CarSnapshot snapshot, View mirror) {
        if (!(image.getParent() instanceof VehicleStage)) return;
        VehicleStage stage = (VehicleStage) image.getParent();
        stage.reflection = mirror;
        stage.last = snapshot;
        try {
            Prefs prefs = new Prefs(image.getContext());
            String id = prefs.getVehicleModel();
            if (id == null || id.isEmpty()) id = prefs.getVehicleName();
            String key = id == null ? "" : id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "").replaceFirst("^byd", "");
            String selected = "";
            for (String item : "atto2 atto3 atto3-evo destroyer dolphin han m6 seagull seal seal-u seal-u-dmi seal6-gt sealion7 tang".split(" ")) {
                if (item.replace("-", "").equals(key)) selected = item;
            }
            if (!GarageSettings.enabled(image.getContext())) selected = "";
            stage.state = encode(image.getContext(), snapshot);
            if (!selected.equals(stage.model)) {
                stage.release();
                stage.model = selected;
            }
            stage.showModel();
            stage.update();
        } catch (Exception ignored) { stage.release(); }
    }

    private static String encode(Context c, CarSnapshot s) throws Exception {
        JSONObject out = new JSONObject();
        out.put("paint", GarageSettings.COLORS[GarageSettings.selection(c)]);
        out.put("lock", s.getLockOverall()).put("ac", s.getAcOn())
           .put("charging", s.getCharging()).put("sentry", s.getSentryEnabled());
        JSONArray windows = new JSONArray();
        Map values = s.getWindowsPercent();
        for (String key : new String[]{"lf","rf","lr","rr"}) {
            Object v = values == null ? null : values.get(key);
            windows.put(v instanceof Number ? Math.max(0, Math.min(100, ((Number)v).intValue())) / 100.0 : 0);
        }
        int[] levels = new int[4];
        if (s.getTyres() != null) for (CarSnapshot.Tyre tyre : s.getTyres()) {
            if (tyre == null || tyre.getName() == null) continue;
            String key = tyre.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
            int i = key.matches("frontleft|fl|lf") ? 0 : key.matches("frontright|fr|rf") ? 1 :
                    key.matches("rearleft|rl|lr") ? 2 : key.matches("rearright|rr") ? 3 : -1;
            Double k = tyre.getKPa();
            if (k == null && tyre.getPsi() != null) k = tyre.getPsi() * 6.89476;
            if (i >= 0 && k != null && k >= 20 && k < Notif.lowKpa(c)) levels[i] = 1;
        }
        return out.put("windows", windows).put("tyres", new JSONArray(levels)).toString();
    }

    private void update() {
        if (reflection != null) reflection.setVisibility(ready ? INVISIBLE : VISIBLE);
        if (ready && web != null) web.evaluateJavascript("window.updateVehicle(" + state + ")", null);
    }

    private void showModel() {
        if (!isAttachedToWindow() || model.isEmpty() || web != null) return;
        try {
            web = new WebView(getContext());
            web.setBackgroundColor(Color.TRANSPARENT);
            web.setAlpha(0f);
            web.setContentDescription("3D car");
            WebSettings settings = web.getSettings();
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setJavaScriptEnabled(true);
            web.setWebViewClient(new LocalAssets(getContext()));
            web.setWebChromeClient(new WebChromeClient() {
                @Override public void onReceivedTitle(WebView v, String title) {
                    if (v != web) return;
                    if ("vehicle-failed".equals(title)) { release(); return; }
                    if (!"vehicle-ready".equals(title)) return;
                    ready = true;
                    update();
                    v.setAlpha(1f);
                    photo.setVisibility(INVISIBLE);
                }
            });
            web.setOnTouchListener(new OnTouchListener() {
                float x,y;
                public boolean onTouch(View v, MotionEvent e) {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x=e.getX(); y=e.getY(); }
                    if (e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(e.getX()-x)>Math.abs(e.getY()-y))
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    return false;
                }
            });
            addView(web, new LayoutParams(-1,-1));
            web.loadUrl(ORIGIN + "index.html#" + model);
        } catch (RuntimeException ignored) { release(); }
    }

    private void release() {
        ready = false;
        photo.setVisibility(VISIBLE);
        if (reflection != null) reflection.setVisibility(VISIBLE);
        if (web != null) {
            WebView old = web;
            web = null;
            removeView(old);
            old.destroy();
        }
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow();
        GarageSettings.prefs(getContext()).registerOnSharedPreferenceChangeListener(listener);
        if (last != null) bind(photo, last, reflection); }
    @Override protected void onDetachedFromWindow() { GarageSettings.prefs(getContext()).unregisterOnSharedPreferenceChangeListener(listener);
        release(); super.onDetachedFromWindow(); }

    private static final class LocalAssets extends WebViewClient {
        private final Context context;
        LocalAssets(Context c) { context = c.getApplicationContext(); }
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) { return true; }
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            String path = uri.getPath();
            if (uri.toString().startsWith(ORIGIN) && path != null && path.matches("/[a-zA-Z0-9_./-]+") && !path.contains("..")) {
                try {
                    InputStream stream = context.getAssets().open("garage" + path);
                    String mime = path.endsWith(".html") ? "text/html" : path.endsWith(".js") ? "text/javascript" :
                            path.endsWith(".wasm") ? "application/wasm" : "model/gltf-binary";
                    return new WebResourceResponse(mime, mime.startsWith("text") ? "UTF-8" : null, stream);
                } catch (java.io.IOException ignored) {}
            }
            return new WebResourceResponse("text/plain", "UTF-8", null);
        }
    }
}
