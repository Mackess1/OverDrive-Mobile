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

import org.json.JSONArray;
import org.json.JSONObject;

/** Read-only Home artwork. No JS bridge, external resources or vehicle commands. */
final class VehicleStage extends FrameLayout {
    static final String ORIGIN = "https://appassets.androidplatform.net/";
    private final ImageView photo;
    private WebView web;
    private ImageView preview;
    private String previewKey;

    private void clearPreview() {
        if (preview == null) return;
        removeView(preview);
        preview.setImageDrawable(null);
        preview = null;
        previewKey = null;
    }

    /** The still shows a closed car, so it must not stand in for one with a door or the boot open. */
    private boolean closed() {
        try {
            JSONObject s = new JSONObject(state);
            JSONArray doors = s.optJSONArray("doors");
            for (int i = 0; doors != null && i < doors.length(); i++) if (doors.optBoolean(i)) return false;
            return !s.optBoolean("trunk");
        } catch (org.json.JSONException e) { return false; }
    }

    // Use the existing keyed, closed-door artwork. Never infer vehicle state from it.
    private void previewWhileLoading(final WebView target) {
        final Context app = getContext().getApplicationContext();
        final float[] place = Car.snapPlace(app);
        if (place == null || !closed()) return;
        final String key = Car.snapKey(app);
        android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
            if (!Car.snapFresh(app)) return;
            android.graphics.Bitmap still = android.graphics.BitmapFactory.decodeFile(Car.snapFile(app).getPath());
            if (still == null) return;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (web != target || ready || !isAttachedToWindow() || getWidth() == 0 || !closed() ||
                        !key.equals(Car.snapKey(app)) || !Car.snapFresh(app)) return;
                clearPreview();
                previewKey = key;
                preview = new ImageView(getContext());
                preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                preview.setImageBitmap(still);
                preview.setAlpha(.58f);
                preview.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                // Exactly where the 3D car will appear.
                int w = getWidth(), h = getHeight();
                LayoutParams at = new LayoutParams(Math.round((place[2] - place[0]) * w), Math.round((place[3] - place[1]) * h), android.view.Gravity.LEFT | android.view.Gravity.TOP);
                at.leftMargin = Math.round(place[0] * w);
                at.topMargin = Math.round(place[1] * h);
                addView(preview, indexOfChild(target), at);
            });
        });
    }
    private String model = "", state = "";
    private boolean ready, failed;
    private View reflection;
    private CarSnapshot last;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener listener =
        new android.content.SharedPreferences.OnSharedPreferenceChangeListener() {
            public void onSharedPreferenceChanged(android.content.SharedPreferences p, String key) {
                if (last != null && ("home3d".equals(key) || "paintIndex".equals(key) || "paintCustom".equals(key) || "evoDecals".equals(key))) bind(photo, last, reflection);
            }
        };

    /** From above with the roof cut away (the Cabin style), instead of from the side. */
    private final boolean inside;

    VehicleStage(ImageView image) { this(image, false); }

    VehicleStage(ImageView image, boolean inside) {
        super(image.getContext());
        this.inside = inside;
        photo = image;
        addView(photo, new LayoutParams(-1, -1));
    }

    static void bind(ImageView image, CarSnapshot snapshot, View mirror) {
        if (!(image.getParent() instanceof VehicleStage)) return;
        VehicleStage stage = (VehicleStage) image.getParent();
        stage.reflection = mirror;
        stage.last = snapshot;
        try {
            String selected = modelId(image.getContext());
            if (!GarageSettings.enabled(image.getContext())) selected = "";
            stage.state = encode(image.getContext(), snapshot);
            if (stage.preview != null && (!stage.closed() || !Car.snapKey(image.getContext()).equals(stage.previewKey))) stage.clearPreview();
            if (!selected.equals(stage.model)) {
                stage.release();
                stage.model = selected;
                stage.failed = false;
            }
            // 3D on: never show the photo first, even before the view is attached.
            if (!selected.isEmpty() && !stage.failed) {
                image.setVisibility(INVISIBLE);
                if (mirror != null) mirror.setVisibility(INVISIBLE);
            }
            stage.showModel();
            stage.update();
        } catch (Exception ignored) { stage.release(); }
    }

    static String modelKey(Context context) {
        Prefs prefs = new Prefs(context);
        String id = prefs.getVehicleModel();
        if (id == null || id.isEmpty()) id = prefs.getVehicleName();
        return id == null ? "" : id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "").replaceFirst("^byd", "");
    }

    /** The 3D model for this car, or "" when there is none. */
    static String modelId(Context context) {
        String key = modelKey(context);
        for (String item : "atto2 atto3 atto3-evo destroyer dolphin han m6 seagull seal seal-u seal-u-dmi seal6-gt sealion7 tang".split(" "))
            if (item.replace("-", "").equals(key)) return item;
        return "";
    }

    static String encode(Context c, CarSnapshot s) throws Exception {
        JSONObject out = new JSONObject();
        int paint = GarageSettings.selection(c);
        out.put("paint", GarageSettings.color(c, paint));
        out.put("decals", paint == GarageSettings.EVO_BLACK);
        out.put("lock", s.getLockOverall()).put("ac", s.getAcOn())
           .put("charging", s.getCharging()).put("sentry", s.getSentryEnabled());
        PanelState.encode(s, out);
        int[] levels = new int[4];
        // Pressure beside each wheel: bar, or psi when the car uses miles.
        Units.init(c);
        JSONArray values = new JSONArray();
        String[] shown = new String[4];
        if (s.getTyres() != null) for (CarSnapshot.Tyre tyre : s.getTyres()) {
            if (tyre == null || tyre.getName() == null) continue;
            int i = wheelIndex(tyre.getName());
            if (i < 0) continue;
            if (lowPressure(tyre.getKPa(), tyre.getPsi(), Notif.lowKpa(c))) levels[i] = 1;
            Double kpa = tyre.getKPa();
            if (kpa == null && tyre.getPsi() != null) kpa = tyre.getPsi() * 6.89476;
            if (kpa != null && kpa > 20) {
                shown[i] = Units.pValue(kpa);
                if (kpa < Notif.lowKpa(c) * 0.75) levels[i] = 2;
            }
        }
        for (String v : shown) values.put(v == null ? JSONObject.NULL : v);
        out.put("pressures", values).put("pressureUnit", Units.pUnit(s));
        return out.put("tyres", new JSONArray(levels)).toString();
    }

    // The live CarSnapshot parser uses Front L, Front R, Rear L and Rear R.
    static int wheelIndex(String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        switch (key) {
            case "frontl": case "frontleft": case "fl": case "lf": return 0;
            case "frontr": case "frontright": case "fr": case "rf": return 1;
            case "rearl": case "rearleft": case "rl": case "lr": return 2;
            case "rearr": case "rearright": case "rr": return 3;
            default: return -1;
        }
    }

    static boolean lowPressure(Double kpa, Double psi, int threshold) {
        if (kpa == null && psi != null) kpa = psi * 6.89476;
        return kpa != null && kpa > 20 && kpa < threshold;
    }

    private void update() {
        // While the 3D car is on (loading or shown), the photo and its reflection stay hidden.
        if (reflection != null) reflection.setVisibility(web != null ? INVISIBLE : VISIBLE);
        if (ready && web != null) web.evaluateJavascript("window.updateVehicle(" + state + ")", null);
    }

    private int originalHeight;
    private void expandHero(boolean expand) {
        android.view.ViewGroup.LayoutParams slot = getLayoutParams();
        if (slot == null) return;
        if (expand && originalHeight == 0 && slot.height > 0) {
            originalHeight = slot.height;
            slot.height = Math.round(224 * getResources().getDisplayMetrics().density);
        } else if (!expand && originalHeight != 0) {
            slot.height = originalHeight;
            originalHeight = 0;
        } else return;
        setLayoutParams(slot);
    }

    /** Saves a still of the car for the widgets once per model and paint (and weekly), when the car is closed and parked. */
    private int snapTries;
    private final Runnable snapshot = new Runnable() { public void run() {
        final WebView w = web;
        if (w == null || !ready || snapTries++ > 30) return;
        final boolean top = Car.snapFresh(getContext()) && Car.snapPlace(getContext()) != null;
        if (top && Car.topFresh(getContext())) return;
        // First the side still for widgets, then the top-down one for the Live aerial view.
        w.evaluateJavascript(top ? "window.carTopSnapshot?window.carTopSnapshot():''" : "window.carSnapshot?[window.carSnapshot(),window.carSnapshotFit||'']:''", new android.webkit.ValueCallback<String>() {
            public void onReceiveValue(String v) {
                try {
                    Object got = new org.json.JSONArray("[" + v + "]").get(0);
                    JSONArray side = got instanceof JSONArray ? (JSONArray) got : null;
                    String url = side == null ? String.valueOf(got) : side.getString(0);
                    final String fit = side == null ? "" : side.getString(1);
                    int comma = url.indexOf(',');
                    if (!url.startsWith("data:image") || comma < 0) { postDelayed(snapshot, 30000); return; }
                    byte[] png = android.util.Base64.decode(url.substring(comma + 1), android.util.Base64.DEFAULT);
                    final android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length);
                    if (b == null) return;
                    final Context app = getContext().getApplicationContext();
                    new Thread(new Runnable() { public void run() { if (top) Car.saveTop(app, b); else Car.saveSnapshot(app, b, fit); } }).start();
                    if (!top) postDelayed(snapshot, 1500);
                } catch (Throwable ignored) {}
            }
        });
    } };

    private void showModel() {
        if (!isAttachedToWindow() || model.isEmpty() || web != null || failed) return;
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
                    if ("vehicle-failed".equals(title)) { failed = true; release(); return; }
                    if (!"vehicle-ready".equals(title)) return;
                    ready = true;
                    // Fade the still out under the 3D car as it fades in.
                    final ImageView still = preview;
                    if (still != null) still.animate().alpha(0f).setDuration(380).withEndAction(() -> { if (preview == still) clearPreview(); }).start();
                    removeCallbacks(giveUp);
                    update();
                    snapTries = 0;
                    removeCallbacks(snapshot);
                    if (!inside) postDelayed(snapshot, 2600);
                    v.animate().alpha(1f).setDuration(380).start();
                }
            });
            web.setOnTouchListener(new OnTouchListener() {
                float x,y;
                public boolean onTouch(View v, MotionEvent e) {
                    if (inside) return true; // it does not turn
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x=e.getX(); y=e.getY(); }
                    if (e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(e.getX()-x)>Math.abs(e.getY()-y))
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    return false;
                }
            });
            // Hide the photo now and size the stage for 3D before it loads, so nothing
            // jumps or flashes when the car appears.
            photo.setVisibility(INVISIBLE);
            if (reflection != null) reflection.setVisibility(INVISIBLE);
            // Hero uses a 180dp slot at y=16 in a 244dp stage. Its ring is centred at y=203.
            int style = Sty.get(getContext());
            boolean large = style == Sty.HERO && "atto3-evo".equals(model);
            expandHero(large);
            float offset = large ? 4f : style == Sty.HERO ? 49f : style == Sty.SPORT ? 28f : 0f;
            setTranslationY(offset * getResources().getDisplayMetrics().density);
            postDelayed(giveUp, 12000);
            addView(web, new LayoutParams(-1,-1));
            if (!inside && style == Sty.HERO) previewWhileLoading(web);
            web.loadUrl(ORIGIN + "index.html?style=" + Sty.get(getContext()) + (inside ? "&view=inside" : "") + "#" + model);
        } catch (RuntimeException ignored) { release(); }
    }

    /** If the 3D car hasn't appeared after 12 s, show the photo instead. */
    private final Runnable giveUp = new Runnable() { public void run() { if (!ready) { failed = true; release(); } } };

    private void release() {
        clearPreview();
        removeCallbacks(giveUp);
        expandHero(false);
        ready = false;
        setTranslationY(0f);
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

    static final class LocalAssets extends WebViewClient {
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
